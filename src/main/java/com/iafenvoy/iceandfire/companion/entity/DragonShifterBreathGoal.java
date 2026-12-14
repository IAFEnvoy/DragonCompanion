package com.iafenvoy.iceandfire.companion.entity;

import com.iafenvoy.iceandfire.companion.animation.DragonShifter.Posture;
import com.iafenvoy.iceandfire.config.IafCommonConfig;
import com.iafenvoy.iceandfire.data.DragonType;
import com.iafenvoy.iceandfire.data.component.ChainData;
import com.iafenvoy.iceandfire.entity.DragonBaseEntity;
import com.iafenvoy.iceandfire.item.block.entity.DragonForgeInputBlockEntity;
import com.iafenvoy.iceandfire.network.payload.LightningBoltS2CPayload;
import com.iafenvoy.iceandfire.particle.DragonFlameParticleType;
import com.iafenvoy.iceandfire.particle.DragonFrostParticleType;
import com.iafenvoy.iceandfire.registry.IafDamageTypes;
import com.iafenvoy.iceandfire.registry.IafDragonTypes;
import com.iafenvoy.iceandfire.registry.IafMobEffects;
import com.iafenvoy.iceandfire.registry.IafSounds;
import com.iafenvoy.iceandfire.util.DragonTypeProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.util.Tuple;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredHolder;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

public final class DragonShifterBreathGoal extends Goal {
    private static final int FORGE_RANGE = 50;
    private static final double COMBAT_RANGE = 16;
    private static final double COMBAT_START_DISTANCE = 5;
    private static final double COMBAT_STOP_DISTANCE = 3.5;
    // The seated animation opens its mouth at 0.45 s and closes it after 1.24 s.
    private static final int ANIMATION_TICKS = 36;
    private static final int FIRST_BREATH_TICK = 10;
    private static final int LAST_BREATH_TICK = 24;
    private static final int COMBAT_COOLDOWN = 30;
    private static final int FLUTE_PAUSE = 60;

    private final DragonShifterEntity shifter;
    @Nullable
    private DragonForgeInputBlockEntity offeredForge;
    @Nullable
    private DragonForgeInputBlockEntity forge;
    @Nullable
    private LivingEntity enemy;
    private long offerExpires;
    private int ticks;
    private int cooldownUntil;
    private int flutePauseUntil;

    DragonShifterBreathGoal(DragonShifterEntity shifter) {
        this.shifter = shifter;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    public static void offerForge(DragonForgeInputBlockEntity input, ServerLevel level) {
        if (!(input.getBlockState().getBlock() instanceof DragonTypeProvider provider)) return;
        BlockPos pos = input.getBlockPos();
        Vec3 center = Vec3.atCenterOf(pos);
        AABB bounds = new AABB(pos).inflate(FORGE_RANGE);
        DragonShifterEntity candidate = level.getEntitiesOfClass(DragonShifterEntity.class, bounds,
                        shifter -> shifter.getShifterColor().getType() == provider.getDragonType()
                                && shifter.breathGoal().canAccept(input))
                .stream().min(Comparator.comparingDouble(shifter -> shifter.distanceToSqr(center))).orElse(null);
        if (candidate == null || !level.getEntitiesOfClass(DragonBaseEntity.class, bounds,
                dragon -> pos.equals(dragon.burningTarget) && input.canDragonFuel(dragon)).isEmpty()) return;
        candidate.breathGoal().offeredForge = input;
        // The block entity and goal selectors tick at different points in the server tick.
        candidate.breathGoal().offerExpires = level.getGameTime() + 2;
    }

    @Override
    public boolean canUse() {
        if (!this.canBreathe()) return false;
        this.enemy = null;
        this.forge = null;
        LivingEntity target = this.shifter.getTarget();
        if (target != null) {
            if (this.shifter.getShifterPosture() != Posture.STANDING || this.shifter.tickCount < this.cooldownUntil
                    || !this.canAttack(target, COMBAT_START_DISTANCE)) return false;
            this.enemy = target;
            return true;
        }
        if (!this.hasCurrentOffer() || !this.isForgeReachable(this.offeredForge) || !this.offeredForge.isAssembled())
            return false;
        this.forge = this.offeredForge;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        if (!this.canBreathe() || !this.shifter.isBreathing()) return false;
        if (this.enemy != null) {
            return this.ticks < ANIMATION_TICKS && this.enemy == this.shifter.getTarget()
                    && this.canAttack(this.enemy, COMBAT_STOP_DISTANCE);
        }
        return this.forge != null && this.forge == this.offeredForge && this.hasCurrentOffer()
                && this.shifter.getTarget() == null && this.isForgeReachable(this.forge) && this.forge.isAssembled();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        this.ticks = 0;
        this.shifter.getNavigation().stop();
        this.shifter.setBreathing(true);
    }

    @Override
    public void stop() {
        if (this.enemy != null && this.ticks > FIRST_BREATH_TICK)
            this.cooldownUntil = this.shifter.tickCount + COMBAT_COOLDOWN;
        this.shifter.setBreathing(false);
        this.enemy = null;
        this.forge = null;
    }

    void pauseWithFlute() {
        this.flutePauseUntil = this.shifter.tickCount + FLUTE_PAUSE;
        this.offeredForge = null;
        this.stop();
    }

    @Override
    public void tick() {
        if (!this.canContinueToUse()) return;
        Vec3 origin = this.origin();
        Vec3 target = this.enemy != null ? this.aimAt(this.enemy) : Vec3.atCenterOf(this.forge.getBlockPos());
        Vec3 aim = target.subtract(origin);
        float yaw = (float) (Mth.atan2(aim.z, aim.x) * Mth.RAD_TO_DEG) - 90;
        this.shifter.setYRot(yaw);
        this.shifter.setYBodyRot(yaw);
        this.shifter.getLookControl().setLookAt(target.x, target.y + this.shifter.getEyeY() - origin.y, target.z, 180, 85);

        int frame = this.ticks++ % ANIMATION_TICKS;
        if (frame < FIRST_BREATH_TICK || frame > LAST_BREATH_TICK) return;
        if (this.forge != null) this.forge.onHitWithFlame(this.shifter);
        if (this.enemy != null && (frame - FIRST_BREATH_TICK) % 10 == 0) this.hit(this.enemy);
        this.showBreath((ServerLevel) this.shifter.level(), origin, target, frame);
    }

    private boolean canBreathe() {
        return this.shifter.isAlive() && !this.shifter.isNoAi() && this.shifter.getDragonStage() >= 2
                && this.shifter.tickCount >= this.flutePauseUntil && this.shifter.getShifterPosture() != Posture.SLEEPING
                && this.shifter.onGround() && !this.shifter.isInWaterOrBubble() && !this.shifter.isInLava()
                && !this.shifter.isPassenger() && !this.shifter.isVehicle();
    }

    private boolean hasCurrentOffer() {
        return this.offeredForge != null && this.offerExpires >= this.shifter.level().getGameTime();
    }

    private boolean canAccept(DragonForgeInputBlockEntity input) {
        return this.canBreathe() && this.shifter.getTarget() == null
                && (!this.hasCurrentOffer() || this.offeredForge == input) && this.isForgeReachable(input);
    }

    private boolean isForgeReachable(DragonForgeInputBlockEntity input) {
        if (input.isRemoved() || !this.shifter.isTame() && ChainData.get(this.shifter).getChainedTo().isEmpty()) return false;
        BlockPos pos = input.getBlockPos();
        Vec3 target = Vec3.atCenterOf(pos);
        if (this.origin().distanceToSqr(target) > FORGE_RANGE * FORGE_RANGE) return false;
        BlockHitResult trace = this.clip(target);
        return trace.getType() == HitResult.Type.MISS || trace.getBlockPos().equals(pos);
    }

    private boolean canAttack(LivingEntity target, double minimumDistance) {
        double distance = this.shifter.distanceToSqr(target);
        return distance >= minimumDistance * minimumDistance && distance <= COMBAT_RANGE * COMBAT_RANGE
                && target.isAlive() && this.shifter.canAttack(target) && !this.shifter.isWithinMeleeAttackRange(target)
                && this.clip(this.aimAt(target)).getType() == HitResult.Type.MISS;
    }

    private Vec3 origin() {
        // dragon_girl breath_origin pivot is 29.9 px high (~38.6 px total); sitting lowers MAllBody by 16 px.
        double height = this.shifter.getShifterPosture() == Posture.SITTING ? 13.9 : 29.9;
        return new Vec3(this.shifter.getX(), this.shifter.getY(height / 38.6), this.shifter.getZ());
    }

    private Vec3 aimAt(LivingEntity target) {
        return new Vec3(target.getX(), target.getY(0.55), target.getZ());
    }

    private BlockHitResult clip(Vec3 target) {
        return this.shifter.level().clip(new ClipContext(this.origin(), target, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, this.shifter));
    }

    private void hit(LivingEntity target) {
        DragonType type = this.shifter.getShifterColor().getType();
        IafCommonConfig.DragonConfig config = IafCommonConfig.INSTANCE.dragon;
        int stage = this.shifter.getDragonStage();
        if (type == IafDragonTypes.FIRE) {
            if (target.hurt(IafDamageTypes.causeDragonFireDamage(this.shifter), stage * config.attackDamageFire.getValue().floatValue()))
                target.igniteForSeconds(5 + stage * 5);
        } else if (type == IafDragonTypes.ICE) {
            if (target.hurt(IafDamageTypes.causeDragonIceDamage(this.shifter), stage * config.attackDamageIce.getValue().floatValue()))
                target.addEffect(new MobEffectInstance(IafMobEffects.FROZEN, 50 * stage), this.shifter);
        } else if (type == IafDragonTypes.LIGHTNING) {
            if (target.hurt(IafDamageTypes.causeDragonLightningDamage(this.shifter), stage * config.attackDamageLightning.getValue().floatValue()))
                target.knockback(0.3, this.shifter.getX() - target.getX(), this.shifter.getZ() - target.getZ());
        }
    }

    private void showBreath(ServerLevel level, Vec3 origin, Vec3 target, int frame) {
        DragonType type = this.shifter.getShifterColor().getType();
        if ((frame - FIRST_BREATH_TICK) % 8 == 0) {
            DeferredHolder<SoundEvent, SoundEvent> sound = type == IafDragonTypes.FIRE ? IafSounds.FIREDRAGON_BREATH
                    : type == IafDragonTypes.ICE ? IafSounds.ICEDRAGON_BREATH : IafSounds.LIGHTNINGDRAGON_BREATH;
            this.shifter.playSound(sound.get(), 1, 1);
        }
        Vec3 offset = target.subtract(origin);
        double length = offset.length();
        if (length < 0.2) return;
        Vec3 mouth = origin.add(offset.scale(0.13 * this.shifter.getScale() / length));
        if (type == IafDragonTypes.LIGHTNING) {
            if ((frame - FIRST_BREATH_TICK) % 4 == 0)
                PacketDistributor.sendToPlayersTrackingEntity(this.shifter, new LightningBoltS2CPayload(List.of(new Tuple<>(mouth, target))));
            return;
        }
        if (frame % 2 != 0) return;
        float particleScale = this.shifter.getScale() * 0.6F;
        ParticleOptions particle = type == IafDragonTypes.FIRE
                ? new DragonFlameParticleType(particleScale) : new DragonFrostParticleType(particleScale);
        int samples = Mth.ceil(length / 1.1);
        for (int i = 0; i < samples; i++) {
            Vec3 point = mouth.lerp(target, (double) i / samples);
            level.sendParticles(particle, point.x, point.y, point.z, 1, 0.06, 0.06, 0.06, 0.015);
        }
    }
}
