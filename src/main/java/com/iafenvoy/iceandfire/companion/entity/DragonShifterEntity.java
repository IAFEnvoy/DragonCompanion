package com.iafenvoy.iceandfire.companion.entity;

import com.iafenvoy.iceandfire.IceAndFire;
import com.iafenvoy.iceandfire.companion.DragonCompanion;
import com.iafenvoy.iceandfire.companion.animation.DragonShifter;
import com.iafenvoy.iceandfire.companion.screen.DragonShifterMenu;
import com.iafenvoy.iceandfire.companion.mixin.AnimalAccessor;
import com.iafenvoy.iceandfire.config.IafCommonConfig;
import com.iafenvoy.iceandfire.data.DragonColor;
import com.iafenvoy.iceandfire.data.DragonType;
import com.iafenvoy.iceandfire.entity.DragonBaseEntity;
import com.iafenvoy.iceandfire.entity.DragonEggEntity;
import com.iafenvoy.iceandfire.entity.util.HomePosition;
import com.iafenvoy.iceandfire.entity.util.IAnimalFear;
import com.iafenvoy.iceandfire.entity.util.IDeadMob;
import com.iafenvoy.iceandfire.entity.util.IVillagerFear;
import com.iafenvoy.iceandfire.entity.util.dragon.IDragonFlute;
import com.iafenvoy.iceandfire.item.DragonArmorItem;
import com.iafenvoy.iceandfire.registry.IafAttributes;
import com.iafenvoy.iceandfire.registry.IafDragonTypes;
import com.iafenvoy.iceandfire.registry.IafEntities;
import com.iafenvoy.iceandfire.registry.IafItems;
import com.iafenvoy.uranus.object.item.FoodUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Optional;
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
    private static final EntityDataAccessor<Integer> DRAGON_HUNGER = SynchedEntityData.defineId(DragonShifterEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> BREATHING = SynchedEntityData.defineId(DragonShifterEntity.class, EntityDataSerializers.BOOLEAN);
    private static final Posture[] POSTURES = Posture.values();
    private static final Command[] COMMANDS = Command.values();
    private static final String COMMAND = "Command";
    private static final String HAS_HOME = "HasHomePosition";
    private static final String ORIGINAL_DRAGON = "OriginalDragon";
    private static final String STANDALONE_DRAGON = "StandaloneDragon";
    private static final String DRAGON_ATTRIBUTES_SYNCED = "DragonAttributesSynced";
    private static final String AGE_TICKS = "AgeTicks";
    private static final String HUNGER = "Hunger";
    private static final String AGING_DISABLED = "AgingDisabled";
    private static final String BRUSHED_TIME = "BrushedTime";
    private static final String CRYSTAL_BOUND = "CrystalBound";
    private static final String ITEMS = "Items";
    private static final ResourceLocation ARMOR_MODIFIER = ResourceLocation.fromNamespaceAndPath(IceAndFire.MOD_ID, "armor_modifier");
    private static final List<String> BREEDING_TAGS = List.of("Age", "ForcedAge", "InLove", "LoveCause");
    private static final int TICKS_PER_DAY = 24000;
    private static final int FULL_SIZE_AGE_DAYS = 100;
    private static final List<Holder<Attribute>> GROWTH_ATTRIBUTES = List.of(Attributes.MAX_HEALTH, Attributes.ATTACK_DAMAGE, Attributes.ARMOR, Attributes.MOVEMENT_SPEED);
    private static final List<Holder<Attribute>> OTHER_COMBAT_ATTRIBUTES = List.of(Attributes.ARMOR_TOUGHNESS, Attributes.KNOCKBACK_RESISTANCE, Attributes.ATTACK_KNOCKBACK);

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
    private final SimpleContainer dragonInventory = new SimpleContainer(5);
    private CompoundTag standaloneDragon = new CompoundTag();
    @Nullable
    private CompoundTag originalDragon;
    private boolean dragonAttributesSynced;
    private Command command = Command.WANDER;
    private DragonShifterBreathGoal breathGoal;
    @Nullable
    private HomePosition home;

    protected DragonShifterEntity(EntityType<? extends DragonShifterEntity> type, Level level) {
        super(type, level);
        this.standaloneDragon.putInt(HUNGER, 50);
        this.dragonInventory.addListener(container -> this.updateArmor());
        this.updateArmor();
    }

    protected abstract DragonColor defaultColor();

    public static AttributeSupplier.Builder createAttributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, 3).add(IafAttributes.DRAGON_FORGE_SPEED);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.breathGoal = new DragonShifterBreathGoal(this);
        this.goalSelector.addGoal(1, this.breathGoal);
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true) {
            @Override
            public boolean canUse() {
                return DragonShifterEntity.this.canWalk() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return DragonShifterEntity.this.canWalk() && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(3, new BreedGoal(this, 1.0) {
            @Override
            public boolean canUse() {
                return DragonShifterEntity.this.canWalk() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return DragonShifterEntity.this.canMate(this.partner) && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(4, new FollowOwnerGoal(this, 1.15, 5, 2.5F) {
            @Override
            public boolean canUse() {
                return DragonShifterEntity.this.command == Command.FOLLOW && DragonShifterEntity.this.canWalk() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return DragonShifterEntity.this.command == Command.FOLLOW && DragonShifterEntity.this.canWalk() && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 1.0) {
            @Override
            public boolean canUse() {
                return DragonShifterEntity.this.canWander() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return DragonShifterEntity.this.canWander() && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(6, new RandomStrollGoal(this, 0.85, 40, false) {
            @Override
            public boolean canUse() {
                return DragonShifterEntity.this.canWander() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return DragonShifterEntity.this.canWander() && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8) {
            @Override
            public boolean canUse() {
                return DragonShifterEntity.this.canLookAround() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return DragonShifterEntity.this.canLookAround() && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                return DragonShifterEntity.this.canLookAround() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return DragonShifterEntity.this.canLookAround() && super.canContinueToUse();
            }
        });
        this.targetSelector.addGoal(1, new OwnerHurtTargetGoal(this));
        this.targetSelector.addGoal(2, new OwnerHurtByTargetGoal(this));
        this.targetSelector.addGoal(3, new HurtByTargetGoal(this));
    }

    private boolean canWalk() {
        return this.command != Command.STAY && this.getShifterPosture() == Posture.STANDING && !this.isBreathing();
    }

    private boolean canLookAround() {
        return this.getShifterPosture() != Posture.SLEEPING;
    }

    DragonShifterBreathGoal breathGoal() {
        return this.breathGoal;
    }

    private boolean canWander() {
        return this.command == Command.WANDER && this.canWalk();
    }

    @Override
    public boolean canAttack(@NotNull LivingEntity target) {
        if (this.isOrderedToSit() || this.isAlliedTo(target) || target instanceof IDeadMob deadMob && deadMob.isMobDead())
            return false;
        if (target instanceof Player player && this.getOwner() instanceof Player owner && !owner.canHarmPlayer(player))
            return false;
        return super.canAttack(target);
    }

    @Override
    public boolean isFood(@NotNull ItemStack stack) {
        DragonType type = this.defaultColor().getType();
        if (type == IafDragonTypes.FIRE) return stack.is(IafItems.FIRE_STEW.get());
        if (type == IafDragonTypes.ICE) return stack.is(IafItems.FROST_STEW.get());
        return type == IafDragonTypes.LIGHTNING && stack.is(IafItems.LIGHTNING_STEW.get());
    }

    @Override
    public boolean canFallInLove() {
        return this.getDragonStage() >= 4 && super.canFallInLove();
    }

    @Override
    public boolean canMate(@NotNull Animal partner) {
        return partner instanceof DragonShifterEntity shifter && super.canMate(partner)
                && this.isAlive() && shifter.isAlive() && this.isMale() != shifter.isMale()
                && this.getDragonStage() >= 4 && shifter.getDragonStage() >= 4
                && this.canWalk() && shifter.canWalk();
    }

    @Override
    public void spawnChildFromBreeding(@NotNull ServerLevel level, @NotNull Animal partner) {
        if (!(partner instanceof DragonShifterEntity shifter) || !this.canMate(shifter)) return;
        DragonShifterEntity mother = this.isMale() ? shifter : this;
        List<DragonColor> colors = mother.getShifterColor().getType().colors();
        DragonEggEntity egg = IafEntities.DRAGON_EGG.get().create(level);
        if (egg == null) return;
        egg.setEggType(colors.get(this.random.nextInt(colors.size())));
        egg.moveTo(mother.position());
        if (level.addFreshEntity(egg)) this.finalizeSpawnChildFromBreeding(level, shifter, null);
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
        builder.define(DRAGON_HUNGER, 50);
        builder.define(BREATHING, false);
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

    @Override
    public boolean isBreathing() {
        return this.entityData.get(BREATHING);
    }

    @Override
    public boolean isSwingingArm() {
        return this.swinging;
    }

    public void setBreathing(boolean breathing) {
        this.entityData.set(BREATHING, breathing);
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
                && this.getTarget() == null && !this.isBreathing()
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
        if (this.level().isClientSide || !this.isAlive()) return;

        CompoundTag data = this.dragonData();
        int age = data.getInt(AGE_TICKS);
        if (!data.getBoolean(AGING_DISABLED) && age / TICKS_PER_DAY < this.maxDragonAge()) {
            data.putInt(AGE_TICKS, age + 1);
            if ((age + 1) % TICKS_PER_DAY == 0) this.updateGrowth();
        }
        int hungerRate = IafCommonConfig.INSTANCE.dragon.hungerTickRate.getValue();
        if (hungerRate > 0 && this.tickCount % hungerRate == 0) {
            this.setDragonHunger(this.getDragonHunger() - 1);
        }
    }

    private int maxDragonAge() {
        return this.isTame() ? IafCommonConfig.INSTANCE.dragon.maxTamedDragonAge.getValue() : 128;
    }

    public int getDragonAgeInDays() {
        return this.entityData.get(DRAGON_AGE_DAYS);
    }

    public int getDragonStage() {
        return Math.min(5, 1 + this.getDragonAgeInDays() / 25);
    }

    public int getDragonHunger() {
        return this.entityData.get(DRAGON_HUNGER);
    }

    private void setDragonHunger(int hunger) {
        int clamped = Mth.clamp(hunger, 0, 100);
        this.dragonData().putInt(HUNGER, clamped);
        this.entityData.set(DRAGON_HUNGER, clamped);
    }

    private void updateDragonAge() {
        int days = this.dragonData().getInt(AGE_TICKS) / TICKS_PER_DAY;
        this.entityData.set(DRAGON_AGE_DAYS, Mth.clamp(days, 0, this.maxDragonAge()));
    }

    private void updateGrowth() {
        this.updateDragonAge();
        // Use Ice and Fire's species and config values for the new age.
        DragonBaseEntity reference = this.getShifterColor().getType().createEntity(this.level());
        if (reference == null) return;
        reference.setTame(this.isTame(), false);
        reference.setAgeInTicks(this.dragonData().getInt(AGE_TICKS));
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

    void restoreForgeSpeed(DragonBaseEntity dragon) {
        copyAttribute(this, dragon, IafAttributes.DRAGON_FORGE_SPEED);
    }

    @Nullable
    private static CompoundTag readForgeSpeed(CompoundTag tag) {
        String id = IafAttributes.DRAGON_FORGE_SPEED.getId().toString();
        ListTag attributes = tag.getList(ATTRIBUTES_FIELD, Tag.TAG_COMPOUND);
        for (int i = 0; i < attributes.size(); i++) {
            CompoundTag attribute = attributes.getCompound(i);
            if (id.equals(attribute.getString("id"))) return attribute;
        }
        return null;
    }

    private static void copyAttribute(LivingEntity source, LivingEntity destination, Holder<Attribute> attribute) {
        AttributeInstance from = source.getAttribute(attribute);
        AttributeInstance to = destination.getAttribute(attribute);
        if (from == null || to == null) return;
        // The attribute tag includes permanent modifiers, such as the dragon's equipped armor.
        to.removeModifiers();
        to.load(from.save());
    }

    private void updateArmor() {
        if (this.level().isClientSide) return;
        double protection = 1;
        for (int slot = 1; slot < this.dragonInventory.getContainerSize(); slot++) {
            if (this.dragonInventory.getItem(slot).getItem() instanceof DragonArmorItem armor)
                protection += armor.type.protection();
        }
        AttributeInstance armor = this.getAttribute(Attributes.ARMOR);
        armor.removeModifier(ARMOR_MODIFIER);
        armor.addPermanentModifier(new AttributeModifier(ARMOR_MODIFIER, protection, AttributeModifier.Operation.ADD_VALUE));
    }

    @Override
    public @NotNull InteractionResult mobInteract(@NotNull Player player, @NotNull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!this.isAlive() || player.isSpectator()) return InteractionResult.PASS;
        if (stack.is(IafItems.DRAGON_DEBUG_STICK.get())) {
            DragonCompanion.LOGGER.info("Dragon shifter [{}]: age={}, color={}, owner={}, hunger={}, order={}, posture={}, target={}",
                    this.level().isClientSide ? "client" : "server", this.getDragonAgeInDays(), this.getShifterColor().getName(),
                    this.getOwnerUUID(), this.getDragonHunger(), this.command, this.getShifterPosture(), this.getTarget());
            return InteractionResult.SUCCESS;
        }
        if (stack.is(IafItems.DRAGON_STAFF.get())) return this.useDragonStaff(player);
        if (this.isFood(stack)) {
            if (!this.canFallInLove()) return InteractionResult.PASS;
            if (!this.level().isClientSide) {
                stack.consume(1, player);
                this.setInLove(player);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }
        boolean creativeMeal = stack.is(IafItems.CREATIVE_DRAGON_MEAL.get());
        if (!player.getUUID().equals(this.getOwnerUUID()) && !(creativeMeal && !this.isTame()))
            return super.mobInteract(player, hand);
        if (stack.isEmpty() && player.isShiftKeyDown()) {
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.openMenu(new SimpleMenuProvider(
                        (id, inventory, owner) -> new DragonShifterMenu(id, inventory, this, this.dragonInventory),
                        this.getDisplayName()), buffer -> buffer.writeVarInt(this.getId()));
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }
        if (stack.is(Items.BRUSH)) return this.brushScales();
        if (stack.is(IafItems.DRAGON_HORN.get())) return DragonShifterTravel.capture(this, stack);
        if (stack.is(this.defaultColor().getType().getCrystalItem())) return DragonShifterTravel.bind(this, stack);

        boolean growthMeal = stack.is(IafItems.DRAGON_MEAL.get());
        boolean sicklyMeal = stack.is(IafItems.SICKLY_DRAGON_MEAL.get());
        int foodPoints = growthMeal || sicklyMeal || creativeMeal ? 20
                : FoodUtils.getFoodPoints(stack, true, this.defaultColor().getType().piscivore());
        if (foodPoints <= 0) return super.mobInteract(player, hand);
        if (!(this.level() instanceof ServerLevel server)) return InteractionResult.SUCCESS;

        CompoundTag data = this.dragonData();
        int hunger = this.getDragonHunger();
        if (sicklyMeal) {
            if (data.getBoolean(AGING_DISABLED)) return InteractionResult.PASS;
            data.putBoolean(AGING_DISABLED, true);
            this.heal(this.getMaxHealth());
        } else if (growthMeal || creativeMeal) {
            if (growthMeal) {
                int days = this.getDragonAgeInDays();
                if (days < this.maxDragonAge()) {
                    data.putBoolean(AGING_DISABLED, false);
                    data.putInt(AGE_TICKS, (days + 1) * TICKS_PER_DAY);
                    this.updateGrowth();
                }
                data.putInt(BRUSHED_TIME, Math.max(0, data.getInt(BRUSHED_TIME) - 1));
            } else {
                if (!this.isTame()) {
                    this.tame(player);
                    this.updateGrowth();
                    this.updateArmor();
                    this.level().broadcastEntityEvent(this, (byte) 7);
                }
                data.putInt(BRUSHED_TIME, 0);
            }
            this.heal(Math.min(this.getHealth(), (int) (this.getMaxHealth() / 2)));
        } else {
            if (hunger >= 100 && this.getHealth() >= this.getMaxHealth()) return InteractionResult.PASS;
            this.heal(foodPoints / 10F);
        }
        this.setDragonHunger(hunger + foodPoints);
        this.playSound(sicklyMeal ? SoundEvents.ZOMBIE_VILLAGER_CURE : SoundEvents.GENERIC_EAT);
        server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, stack.copyWithCount(1)),
                this.getX(), this.getEyeY(), this.getZ(), 8, 0.12, 0.12, 0.12, 0.03);
        stack.consume(1, player);
        return InteractionResult.CONSUME;
    }

    private InteractionResult brushScales() {
        IafCommonConfig.DragonConfig config = IafCommonConfig.INSTANCE.dragon;
        int stage = this.getDragonStage();
        if (!config.enableBrushDragonScales.getValue() || stage < 3) return InteractionResult.PASS;
        if (this.level().isClientSide) return InteractionResult.SUCCESS;
        CompoundTag data = this.dragonData();
        int brushed = data.getInt(BRUSHED_TIME);
        if (brushed >= stage * config.brushTimesMul.getValue()) return InteractionResult.PASS;
        int count = 1 + this.random.nextInt(Math.max(1, config.maxBrushScalesDropPerTime.getValue()));
        if (this.spawnAtLocation(new ItemStack(this.getShifterColor().getScaleItem(), count)) == null)
            return InteractionResult.PASS;
        data.putInt(BRUSHED_TIME, brushed + 1);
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
            this.breathGoal.stop();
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
        this.breathGoal.pauseWithFlute();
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
                && (this.isBreathing() || this.isAggressive() || this.getTarget() != null);
    }

    @Override
    public boolean shouldAnimalsFear(Entity animal) {
        return this.shouldFear() && !(animal instanceof TamableAnimal pet && pet.isTame()) && !this.isAlliedTo(animal);
    }

    private CompoundTag dragonData() {
        return this.originalDragon == null ? this.standaloneDragon : this.originalDragon;
    }

    private void readDragonInventory() {
        CompoundTag data = this.dragonData();
        if (!data.contains(ITEMS, Tag.TAG_LIST)) return;
        List<ItemStack> items = ItemStack.OPTIONAL_CODEC.listOf()
                .parse(RegistryOps.create(NbtOps.INSTANCE, this.level().registryAccess()), data.get(ITEMS))
                .resultOrPartial(DragonCompanion.LOGGER::warn).orElse(List.of());
        this.dragonInventory.clearContent();
        for (int i = 0; i < Math.min(items.size(), this.dragonInventory.getContainerSize()); i++) {
            this.dragonInventory.setItem(i, items.get(i));
        }
    }

    private CompoundTag saveDragonData() {
        CompoundTag data = this.dragonData().copy();
        ItemStack.OPTIONAL_CODEC.listOf()
                .encodeStart(RegistryOps.create(NbtOps.INSTANCE, this.level().registryAccess()), this.dragonInventory.getItems())
                .resultOrPartial(DragonCompanion.LOGGER::warn).ifPresent(items -> data.put(ITEMS, items));
        return data;
    }

    void copyDragonInventory(DragonBaseEntity dragon) {
        for (int i = 0; i < this.dragonInventory.getContainerSize(); i++) {
            dragon.dragonInventory.setItem(i, this.dragonInventory.getItem(i).copy());
        }
    }

    UUID getCrystalId() {
        return this.originalDragon != null && this.originalDragon.hasUUID("UUID")
                ? this.originalDragon.getUUID("UUID") : this.getUUID();
    }

    boolean isCrystalBound() {
        return this.dragonData().getBoolean(CRYSTAL_BOUND);
    }

    void setCrystalBound(boolean bound) {
        this.dragonData().putBoolean(CRYSTAL_BOUND, bound);
    }

    private void setOriginalDragon(@Nullable CompoundTag snapshot) {
        this.originalDragon = snapshot;
        if (snapshot != null) {
            UUID owner = snapshot.getBoolean("TamedDragon") && snapshot.hasUUID("Owner") ? snapshot.getUUID("Owner") : null;
            this.setOwnerUUID(owner);
            this.setTame(owner != null, false);
        }
        this.updateDragonAge();
        this.entityData.set(DRAGON_HUNGER, Mth.clamp(this.dragonData().getInt(HUNGER), 0, 100));
        this.readDragonInventory();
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
        this.setAge(snapshot.getInt("Age"));
        this.forcedAge = snapshot.getInt("ForcedAge");
        this.setInLoveTime(snapshot.getInt("InLove"));
        if (snapshot.hasUUID("LoveCause"))
            ((AnimalAccessor) this).dragoncompanion$setLoveCause(snapshot.getUUID("LoveCause"));
        this.inheritDragonAttributes(dragon);
        copyAttribute(dragon, this, IafAttributes.DRAGON_FORGE_SPEED);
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
        if (this.originalDragon == null) return Optional.empty();
        CompoundTag original = this.saveDragonData();
        CompoundTag shifter = new CompoundTag();
        super.addAdditionalSaveData(shifter);
        for (String key : BREEDING_TAGS) {
            Tag value = shifter.get(key);
            if (value == null) original.remove(key);
            else original.put(key, value);
        }
        return Optional.of(original);
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("Variant", this.entityData.get(VARIANT));
        tag.putBoolean("Male", this.isMale());
        tag.putString("Posture", this.getShifterPosture().name());
        tag.putInt(COMMAND, this.command.ordinal());
        this.writeHome(tag);
        this.getOriginalDragonData().ifPresentOrElse(original -> {
            tag.put(ORIGINAL_DRAGON, original);
            tag.putBoolean(DRAGON_ATTRIBUTES_SYNCED, this.dragonAttributesSynced);
        }, () -> tag.put(STANDALONE_DRAGON, this.saveDragonData()));
        DragonShifterTravel.rememberPosition(this);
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
        if (tag.contains(STANDALONE_DRAGON, Tag.TAG_COMPOUND))
            this.standaloneDragon = tag.getCompound(STANDALONE_DRAGON).copy();
        this.setOriginalDragon(tag.contains(ORIGINAL_DRAGON, Tag.TAG_COMPOUND) ? tag.getCompound(ORIGINAL_DRAGON).copy() : null);
        this.dragonAttributesSynced = tag.getBoolean(DRAGON_ATTRIBUTES_SYNCED);
        if (this.originalDragon != null && !this.level().isClientSide && readForgeSpeed(tag) == null) {
            CompoundTag forgeSpeed = readForgeSpeed(this.originalDragon);
            if (forgeSpeed != null) this.getAttribute(IafAttributes.DRAGON_FORGE_SPEED).load(forgeSpeed);
        }
        if (!this.dragonAttributesSynced && this.originalDragon != null && this.level() instanceof ServerLevel server) {
            DragonBaseEntity original = DragonTransformation.loadDragon(server, this, this.originalDragon.copy());
            if (original != null) this.inheritDragonAttributes(original);
        }
        this.readBehavior(!tag.contains(COMMAND) && this.originalDragon != null ? this.originalDragon : tag);
        this.setShifterPosture(this.isOrderedToSit() && posture == Posture.STANDING ? Posture.SITTING : posture);
    }
}
