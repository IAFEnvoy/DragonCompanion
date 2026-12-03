package com.iafenvoy.iceandfire.companion.entity;

import com.iafenvoy.iceandfire.companion.animation.DragonShifter;
import com.iafenvoy.iceandfire.config.IafCommonConfig;
import com.iafenvoy.iceandfire.data.DragonColor;
import com.iafenvoy.iceandfire.entity.DragonBaseEntity;
import com.iafenvoy.iceandfire.entity.util.HomePosition;
import com.iafenvoy.iceandfire.entity.util.IAnimalFear;
import com.iafenvoy.iceandfire.entity.util.IDeadMob;
import com.iafenvoy.iceandfire.entity.util.IVillagerFear;
import com.iafenvoy.iceandfire.entity.util.dragon.IDragonFlute;
import com.iafenvoy.iceandfire.registry.IafItems;
import com.iafenvoy.uranus.object.item.FoodUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

public abstract class DragonShifterEntity extends TamableAnimal implements DragonShifter, IDragonFlute, IDeadMob, IVillagerFear, IAnimalFear {
    private enum Command {
        WANDER("stand"), STAY("sit"), FOLLOW("escort");

        private final String message;

        Command(String message) {
            this.message = "dragon.command." + message;
        }
    }

    private static final EntityDataAccessor<String> VARIANT = SynchedEntityData.defineId(DragonShifterEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> MALE = SynchedEntityData.defineId(DragonShifterEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> POSTURE = SynchedEntityData.defineId(DragonShifterEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DRAGON_AGE_DAYS = SynchedEntityData.defineId(DragonShifterEntity.class, EntityDataSerializers.INT);
    private static final Posture[] POSTURES = Posture.values();
    private static final Command[] COMMANDS = Command.values();
    private static final String COMMAND = "Command";
    private static final String HAS_HOME = "HasHomePosition";
    private static final String ORIGINAL_DRAGON = "OriginalDragon";
    private static final String DRAGON_ATTRIBUTES_SYNCED = "DragonAttributesSynced";
    private static final String AGE_TICKS = "AgeTicks";
    private static final String HUNGER = "Hunger";
    private static final String AGING_DISABLED = "AgingDisabled";
    private static final int TICKS_PER_DAY = 24000;
    private static final int FULL_SIZE_AGE_DAYS = 100;
    private static final List<Holder<Attribute>> GROWTH_ATTRIBUTES = List.of(
            Attributes.MAX_HEALTH, Attributes.ATTACK_DAMAGE, Attributes.ARMOR, Attributes.MOVEMENT_SPEED);
    private static final List<Holder<Attribute>> OTHER_COMBAT_ATTRIBUTES = List.of(
            Attributes.ARMOR_TOUGHNESS, Attributes.KNOCKBACK_RESISTANCE, Attributes.ATTACK_KNOCKBACK);

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
    @Nullable
    private CompoundTag originalDragon;
    private boolean dragonAttributesSynced;
    private Command command = Command.WANDER;
    @Nullable
    private HomePosition home;

    protected DragonShifterEntity(EntityType<? extends DragonShifterEntity> type, Level level) {
        super(type, level);
    }

    protected abstract DragonColor defaultColor();

    public static AttributeSupplier.Builder createAttributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, 3);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.15, true) {
            @Override
            public boolean canUse() {
                return canWalk() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return canWalk() && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(2, new FollowOwnerGoal(this, 1.15, 5, 2.5F) {
            @Override
            public boolean canUse() {
                return command == Command.FOLLOW && canWalk() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return command == Command.FOLLOW && canWalk() && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(3, new MoveTowardsRestrictionGoal(this, 1.0) {
            @Override
            public boolean canUse() {
                return canWander() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return canWander() && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(4, new RandomStrollGoal(this, 0.85, 40, false) {
            @Override
            public boolean canUse() {
                return canWander() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return canWander() && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new OwnerHurtTargetGoal(this));
        this.targetSelector.addGoal(2, new OwnerHurtByTargetGoal(this));
        this.targetSelector.addGoal(3, new HurtByTargetGoal(this));
    }

    private boolean canWalk() {
        return this.command != Command.STAY && this.getShifterPosture() == Posture.STANDING;
    }

    private boolean canWander() {
        return this.command == Command.WANDER && this.canWalk();
    }

    @Override
    public boolean canAttack(@NotNull LivingEntity target) {
        if (this.isOrderedToSit() || this.isAlliedTo(target) || target instanceof IDeadMob deadMob && deadMob.isMobDead()) return false;
        if (target instanceof Player player && this.getOwner() instanceof Player owner && !owner.canHarmPlayer(player)) return false;
        return super.canAttack(target);
    }

    @Override
    public boolean isFood(@NotNull ItemStack stack) {
        return false;
    }

    @Nullable
    @Override
    public AgeableMob getBreedOffspring(@NotNull ServerLevel level, @NotNull AgeableMob partner) {
        return null;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.@NotNull Builder builder) {
        super.defineSynchedData(builder);
        builder.define(VARIANT, this.defaultColor().getName());
        builder.define(MALE, true);
        builder.define(POSTURE, Posture.STANDING.ordinal());
        builder.define(DRAGON_AGE_DAYS, 0);
    }

    private DragonColor resolveColor(String variant) {
        DragonColor fallback = this.defaultColor();
        for (DragonColor color : fallback.getType().colors()) {
            if (color.getName().equals(variant)) return color;
        }
        return fallback;
    }

    @Override
    public DragonColor getShifterColor() {
        return this.resolveColor(this.entityData.get(VARIANT));
    }

    @Override
    public boolean isMale() {
        return this.entityData.get(MALE);
    }

    @Override
    public Posture getShifterPosture() {
        return POSTURES[this.entityData.get(POSTURE)];
    }

    public void setShifterPosture(Posture posture) {
        if (this.getShifterPosture() == posture) return;
        this.entityData.set(POSTURE, posture.ordinal());
        if (posture != Posture.STANDING && !this.level().isClientSide) {
            this.getNavigation().stop();
            this.setAggressive(false);
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        boolean nightRest = IafCommonConfig.INSTANCE.dragon.sleep.getValue() && this.level().getSkyDarken() >= 4;
        this.updateHomeRestriction(nightRest);
        boolean shouldSleep = nightRest && this.command != Command.FOLLOW && this.onGround()
                && !this.isInWaterOrBubble() && !this.isInLava() && !this.isPassenger() && !this.isVehicle()
                && this.getTarget() == null && this.getShifterPosture() != Posture.SEATED_BREATH
                && (this.getLastHurtByMob() == null || this.tickCount - this.getLastHurtByMobTimestamp() >= 100)
                && this.hurtTime == 0 && this.isWithinRestriction();
        if (shouldSleep) {
            this.setShifterPosture(Posture.SLEEPING);
        } else if (this.getShifterPosture() == Posture.SLEEPING) {
            this.setShifterPosture(this.command == Command.STAY ? Posture.SITTING : Posture.STANDING);
        }
    }

    private void updateHomeRestriction(boolean nightRest) {
        if (this.command == Command.WANDER && this.home != null
                && this.home.getDimension().equals(this.level().dimension().location().toString())) {
            int radius = nightRest ? 4 : Math.max(1, IafCommonConfig.INSTANCE.dragon.wanderFromHomeDistance.getValue());
            this.restrictTo(this.home.getPosition(), radius);
        } else if (this.hasRestriction()) {
            this.clearRestriction();
        }
    }

    @Override
    public float getScale() {
        float growth = (float) Math.min(this.getDragonAgeInDays(), FULL_SIZE_AGE_DAYS) / FULL_SIZE_AGE_DAYS;
        return super.getScale() * Mth.lerp(growth, 1F, 2.5F);
    }

    @Override
    public void onSyncedDataUpdated(@NotNull EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DRAGON_AGE_DAYS.equals(key)) this.refreshDimensions();
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide || this.originalDragon == null || !this.isAlive()) return;

        int age = this.originalDragon.getInt(AGE_TICKS);
        if (!this.originalDragon.getBoolean(AGING_DISABLED) && age / TICKS_PER_DAY < this.maxDragonAge()) {
            this.originalDragon.putInt(AGE_TICKS, age + 1);
            if ((age + 1) % TICKS_PER_DAY == 0) this.updateGrowth();
        }
        int hungerRate = IafCommonConfig.INSTANCE.dragon.hungerTickRate.getValue();
        if (hungerRate > 0 && this.tickCount % hungerRate == 0) {
            this.originalDragon.putInt(HUNGER, Math.max(0, this.originalDragon.getInt(HUNGER) - 1));
        }
    }

    private int maxDragonAge() {
        return this.originalDragon != null && this.originalDragon.getBoolean("TamedDragon")
                ? IafCommonConfig.INSTANCE.dragon.maxTamedDragonAge.getValue() : 128;
    }

    public int getDragonAgeInDays() {
        return this.entityData.get(DRAGON_AGE_DAYS);
    }

    public int getDragonStage() {
        return Math.min(5, 1 + this.getDragonAgeInDays() / 25);
    }

    public OptionalInt getDragonHunger() {
        return this.originalDragon == null ? OptionalInt.empty() : OptionalInt.of(this.originalDragon.getInt(HUNGER));
    }

    private void updateDragonAge() {
        int days = this.originalDragon == null ? 0 : this.originalDragon.getInt(AGE_TICKS) / TICKS_PER_DAY;
        this.entityData.set(DRAGON_AGE_DAYS, Mth.clamp(days, 0, this.maxDragonAge()));
    }

    private void updateGrowth() {
        this.updateDragonAge();
        // Use Ice and Fire's species and config values for the new age.
        DragonBaseEntity reference = this.getShifterColor().getType().createEntity(this.level());
        if (reference == null) return;
        reference.setTame(this.isTame(), false);
        reference.setAgeInTicks(this.originalDragon.getInt(AGE_TICKS));
        reference.refreshDirtyAttributes();
        for (Holder<Attribute> attribute : GROWTH_ATTRIBUTES) {
            this.getAttribute(attribute).setBaseValue(reference.getAttributeBaseValue(attribute));
        }
        this.setHealth(this.getHealth());
    }

    private void inheritDragonAttributes(DragonBaseEntity dragon) {
        float healthRatio = this.getHealth() / this.getMaxHealth();
        copyCombatAttributes(dragon, this);
        this.setHealth(this.getMaxHealth() * healthRatio);
        this.dragonAttributesSynced = true;
    }

    static void copyCombatAttributes(LivingEntity source, LivingEntity destination) {
        for (Holder<Attribute> attribute : GROWTH_ATTRIBUTES) copyAttribute(source, destination, attribute);
        for (Holder<Attribute> attribute : OTHER_COMBAT_ATTRIBUTES) copyAttribute(source, destination, attribute);
    }

    private static void copyAttribute(LivingEntity source, LivingEntity destination, Holder<Attribute> attribute) {
        AttributeInstance from = source.getAttribute(attribute);
        AttributeInstance to = destination.getAttribute(attribute);
        if (from == null || to == null) return;
        // The attribute tag includes permanent modifiers, such as the dragon's equipped armor.
        to.removeModifiers();
        to.load(from.save());
    }

    @Override
    public @NotNull InteractionResult mobInteract(@NotNull Player player, @NotNull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!this.isAlive()) return super.mobInteract(player, hand);
        if (stack.is(IafItems.DRAGON_STAFF.get())) return this.useDragonStaff(player);
        if (!this.isTame() && this.originalDragon == null && stack.is(IafItems.CREATIVE_DRAGON_MEAL.get())) {
            if (!this.level().isClientSide) {
                this.tame(player);
                stack.consume(1, player);
                this.level().broadcastEntityEvent(this, (byte) 7);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }
        if (!player.getUUID().equals(this.getOwnerUUID())) return super.mobInteract(player, hand);
        boolean growthMeal = stack.is(IafItems.DRAGON_MEAL.get());
        boolean sicklyMeal = stack.is(IafItems.SICKLY_DRAGON_MEAL.get());
        boolean creativeMeal = stack.is(IafItems.CREATIVE_DRAGON_MEAL.get());
        int foodPoints = growthMeal || sicklyMeal || creativeMeal ? 20
                : FoodUtils.getFoodPoints(stack, true, this.defaultColor().getType().piscivore());
        if (foodPoints <= 0) return super.mobInteract(player, hand);
        if (!(this.level() instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        if (this.originalDragon == null) return InteractionResult.PASS;

        int hunger = this.originalDragon.getInt(HUNGER);
        if (sicklyMeal) {
            if (this.originalDragon.getBoolean(AGING_DISABLED)) return InteractionResult.PASS;
            this.originalDragon.putBoolean(AGING_DISABLED, true);
            this.heal(this.getMaxHealth());
        } else if (growthMeal || creativeMeal) {
            if (growthMeal) {
                int days = this.originalDragon.getInt(AGE_TICKS) / TICKS_PER_DAY;
                if (days < this.maxDragonAge()) {
                    this.originalDragon.putBoolean(AGING_DISABLED, false);
                    this.originalDragon.putInt(AGE_TICKS, (days + 1) * TICKS_PER_DAY);
                    this.updateGrowth();
                }
                int brushed = this.originalDragon.getInt("BrushedTime");
                if (brushed > 0) this.originalDragon.putInt("BrushedTime", brushed - 1);
            }
            this.heal(Math.min(this.getHealth(), (int) (this.getMaxHealth() / 2)));
        } else {
            if (hunger >= 100 && this.getHealth() >= this.getMaxHealth()) return InteractionResult.PASS;
            this.heal(foodPoints / 10F);
        }
        this.originalDragon.putInt(HUNGER, Mth.clamp(hunger + foodPoints, 0, 100));
        this.playSound(sicklyMeal ? SoundEvents.ZOMBIE_VILLAGER_CURE : SoundEvents.GENERIC_EAT);
        server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, stack.copyWithCount(1)),
                this.getX(), this.getEyeY(), this.getZ(), 8, 0.12, 0.12, 0.12, 0.03);
        stack.consume(1, player);
        return InteractionResult.CONSUME;
    }

    private InteractionResult useDragonStaff(Player player) {
        if (this.level().isClientSide) return InteractionResult.SUCCESS;
        if (!player.getUUID().equals(this.getOwnerUUID())) {
            player.displayClientMessage(Component.translatable(this.isTame()
                    ? "message.dragon_companion.staff.owner" : "message.dragon_companion.staff.untamed"), true);
            return InteractionResult.FAIL;
        }
        if (player.isShiftKeyDown()) {
            if (this.home == null) {
                BlockPos pos = this.blockPosition();
                this.home = new HomePosition(pos, this.level());
                player.displayClientMessage(Component.translatable("dragon.command.new_home",
                        pos.getX(), pos.getY(), pos.getZ(), this.home.getDimension()), true);
            } else {
                this.home = null;
                player.displayClientMessage(Component.translatable("dragon.command.remove_home"), true);
            }
            if (this.originalDragon != null) this.writeHome(this.originalDragon);
        } else {
            this.command = COMMANDS[(this.command.ordinal() + 1) % COMMANDS.length];
            this.setOrderedToSit(this.command == Command.STAY);
            this.getNavigation().stop();
            if (this.isOrderedToSit()) this.setTarget(null);
            this.setShifterPosture(this.isOrderedToSit() ? Posture.SITTING : Posture.STANDING);
            if (this.originalDragon != null) {
                this.originalDragon.putInt(COMMAND, this.command.ordinal());
                this.originalDragon.putBoolean("Sitting", this.isOrderedToSit());
            }
            this.playSound(SoundEvents.ZOMBIE_INFECT);
            player.displayClientMessage(Component.translatable(this.command.message), true);
        }
        this.updateHomeRestriction(false);
        return InteractionResult.CONSUME;
    }

    @Nullable
    HomePosition getHome() {
        return this.home;
    }

    public int getDragonCommand() {
        return this.command.ordinal();
    }

    private void writeHome(CompoundTag tag) {
        tag.putBoolean(HAS_HOME, this.home != null);
        if (this.home != null) {
            this.home.write(tag);
        } else {
            tag.remove("HomeAreaX");
            tag.remove("HomeAreaY");
            tag.remove("HomeAreaZ");
            tag.remove("HomeDimension");
        }
    }

    private void readBehavior(CompoundTag tag) {
        int id = tag.getInt(COMMAND);
        this.command = id >= 0 && id < COMMANDS.length ? COMMANDS[id] : Command.WANDER;
        this.setOrderedToSit(this.command == Command.STAY);
        this.home = tag.getBoolean(HAS_HOME) && tag.contains("HomeAreaX", Tag.TAG_INT)
                && tag.contains("HomeAreaY", Tag.TAG_INT) && tag.contains("HomeAreaZ", Tag.TAG_INT)
                ? new HomePosition(tag, this.level()) : null;
        this.updateHomeRestriction(false);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animationCache;
    }

    @Override
    public boolean removeWhenFarAway(double distanceSquared) {
        return false;
    }

    @Override
    public boolean isAlliedTo(@NotNull Entity other) {
        UUID ownerId = this.getOwnerUUID();
        if (ownerId != null) {
            if (ownerId.equals(other.getUUID()) || other instanceof OwnableEntity pet && ownerId.equals(pet.getOwnerUUID()))
                return true;
            LivingEntity owner = this.getOwner();
            if (owner != null && owner.isAlliedTo(other)) return true;
        }
        return super.isAlliedTo(other);
    }

    @Override
    public void onHearFlute(Player player) {
        if (this.level().isClientSide || this.isMobDead() || !player.getUUID().equals(this.getOwnerUUID())) return;
        this.getNavigation().stop();
        if (this.getShifterPosture() == Posture.SEATED_BREATH) this.setShifterPosture(Posture.SITTING);
    }

    @Override
    public boolean isMobDead() {
        return !this.isAlive();
    }

    @Override
    protected void tickDeath() {
        if (!(this.level() instanceof ServerLevel server)) {
            super.tickDeath();
            return;
        }
        // Retry a rejected spawn while the original data still lives on the shifter.
        if (++this.deathTime == 1 || this.deathTime >= 100) {
            this.deathTime = 1;
            DragonTransformation.leaveCorpse(server, this);
        }
    }

    @Override
    public boolean shouldFear() {
        Posture posture = this.getShifterPosture();
        return this.isAlive() && posture != Posture.SLEEPING
                && (posture == Posture.SEATED_BREATH || this.isAggressive() || this.getTarget() != null);
    }

    @Override
    public boolean shouldAnimalsFear(Entity animal) {
        return this.shouldFear() && !(animal instanceof TamableAnimal pet && pet.isTame()) && !this.isAlliedTo(animal);
    }

    private void setOriginalDragon(@Nullable CompoundTag snapshot) {
        this.originalDragon = snapshot;
        if (snapshot != null) {
            UUID owner = snapshot.getBoolean("TamedDragon") && snapshot.hasUUID("Owner") ? snapshot.getUUID("Owner") : null;
            this.setOwnerUUID(owner);
            this.setTame(owner != null, false);
        }
        this.updateDragonAge();
    }

    /**
     * Captures the original once. The source dragon and its riders remain in their world.
     */
    public boolean captureOriginalDragon(DragonBaseEntity dragon) {
        if (!(this.level() instanceof ServerLevel) || dragon.level() != this.level() || !dragon.isAlive() || dragon.isMobDead()
                || dragon.dragonType != this.defaultColor().getType() || this.originalDragon != null) return false;

        CompoundTag snapshot = new CompoundTag();
        if (!dragon.save(snapshot)) return false;
        // Riders are independent entities. Restoring their serialized copies would duplicate them.
        snapshot.remove("Passengers");
        this.setOriginalDragon(NbtUtils.addCurrentDataVersion(snapshot));
        this.inheritDragonAttributes(dragon);
        this.setHealth(this.getMaxHealth() * (dragon.getHealth() / dragon.getMaxHealth()));
        this.readBehavior(snapshot);
        this.setShifterPosture(dragon.isSleeping() ? Posture.SLEEPING : this.isOrderedToSit() ? Posture.SITTING : Posture.STANDING);
        this.entityData.set(VARIANT, this.resolveColor(dragon.getVariant()).getName());
        this.entityData.set(MALE, dragon.isMale());
        return true;
    }

    /**
     * A detached copy of the original entity NBT, including its type ID, UUID and data version.
     */
    public Optional<CompoundTag> getOriginalDragonData() {
        return this.originalDragon == null ? Optional.empty() : Optional.of(this.originalDragon.copy());
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("Variant", this.entityData.get(VARIANT));
        tag.putBoolean("Male", this.isMale());
        tag.putString("Posture", this.getShifterPosture().name());
        tag.putInt(COMMAND, this.command.ordinal());
        this.writeHome(tag);
        if (this.originalDragon != null) {
            tag.put(ORIGINAL_DRAGON, this.originalDragon.copy());
            tag.putBoolean(DRAGON_ATTRIBUTES_SYNCED, this.dragonAttributesSynced);
        }
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(VARIANT, this.resolveColor(tag.getString("Variant")).getName());
        this.entityData.set(MALE, !tag.contains("Male", Tag.TAG_ANY_NUMERIC) || tag.getBoolean("Male"));
        String name = tag.getString("Posture");
        Posture posture = Posture.STANDING;
        for (Posture candidate : POSTURES) {
            if (candidate.name().equals(name)) {
                posture = candidate;
                break;
            }
        }
        this.setOriginalDragon(tag.contains(ORIGINAL_DRAGON, Tag.TAG_COMPOUND) ? tag.getCompound(ORIGINAL_DRAGON).copy() : null);
        this.dragonAttributesSynced = tag.getBoolean(DRAGON_ATTRIBUTES_SYNCED);
        if (!this.dragonAttributesSynced && this.originalDragon != null && this.level() instanceof ServerLevel server) {
            DragonBaseEntity original = DragonTransformation.loadDragon(server, this, this.originalDragon.copy());
            if (original != null) this.inheritDragonAttributes(original);
        }
        this.readBehavior(!tag.contains(COMMAND) && this.originalDragon != null ? this.originalDragon : tag);
        this.setShifterPosture(this.isOrderedToSit() && posture == Posture.STANDING ? Posture.SITTING : posture);
    }
}
