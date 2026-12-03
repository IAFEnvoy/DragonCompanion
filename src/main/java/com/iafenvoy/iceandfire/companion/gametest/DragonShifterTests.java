package com.iafenvoy.iceandfire.companion.gametest;

import com.iafenvoy.iceandfire.entity.*;
import com.mojang.authlib.GameProfile;
import com.iafenvoy.iceandfire.companion.DragonCompanion;
import com.iafenvoy.iceandfire.companion.animation.DragonShifter.Posture;
import com.iafenvoy.iceandfire.companion.entity.DragonShifterEntity;
import com.iafenvoy.iceandfire.companion.entity.DragonShifterTravel;
import com.iafenvoy.iceandfire.companion.entity.FireDragonShifterEntity;
import com.iafenvoy.iceandfire.companion.entity.IceDragonShifterEntity;
import com.iafenvoy.iceandfire.companion.entity.LightningDragonShifterEntity;
import com.iafenvoy.iceandfire.companion.screen.DragonShifterMenu;
import com.iafenvoy.iceandfire.companion.registry.DCEntities;
import com.iafenvoy.iceandfire.companion.registry.DCItems;
import com.iafenvoy.iceandfire.companion.registry.tag.DCItemTags;
import com.iafenvoy.iceandfire.data.DragonColor;
import com.iafenvoy.iceandfire.entity.util.dragon.DragonUtils;
import com.iafenvoy.iceandfire.item.block.entity.DragonForgeBlockEntity;
import com.iafenvoy.iceandfire.registry.IafAttributes;
import com.iafenvoy.iceandfire.registry.IafBlocks;
import com.iafenvoy.iceandfire.registry.IafDamageTypes;
import com.iafenvoy.iceandfire.registry.IafDragonColors;
import com.iafenvoy.iceandfire.registry.IafDataComponents;
import com.iafenvoy.iceandfire.registry.IafEntities;
import com.iafenvoy.iceandfire.registry.IafItems;
import com.iafenvoy.iceandfire.registry.IafMobEffects;
import com.iafenvoy.iceandfire.world.DragonPosWorldData;
import com.iafenvoy.iceandfire.world.DragonSummoning;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

@GameTestHolder(DragonCompanion.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DragonShifterTests {
    @GameTest(template = "empty")
    public static void fireRoundTrip(GameTestHelper helper) {
        checkRoundTrip(helper, IafEntities.FIRE_DRAGON.get().create(helper.getLevel()), DCEntities.FIRE.get(), IafDragonColors.BRONZE, false);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void iceRoundTrip(GameTestHelper helper) {
        IceDragonEntity dragon = IafEntities.ICE_DRAGON.get().create(helper.getLevel());
        dragon.setSwimming(true);
        IceDragonEntity restored = (IceDragonEntity) checkRoundTrip(helper, dragon, DCEntities.ICE.get(), IafDragonColors.SILVER, true);
        helper.assertTrue(restored.isSwimming(), "Ice dragon swimming state lost");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void lightningRoundTrip(GameTestHelper helper) {
        checkRoundTrip(helper, IafEntities.LIGHTNING_DRAGON.get().create(helper.getLevel()), DCEntities.LIGHTNING.get(), IafDragonColors.AMETHYST, false);
        helper.succeed();
    }

    private static DragonBaseEntity checkRoundTrip(GameTestHelper helper, DragonBaseEntity dragon,
                                                   EntityType<? extends DragonShifterEntity> targetType, DragonColor color, boolean male) {
        UUID owner = UUID.randomUUID();
        dragon.setOwnerUUID(owner);
        dragon.setTame(true, false);
        dragon.setVariant(color.getName());
        dragon.setGender(male);
        dragon.setAgeInTicks(120005);
        dragon.setHunger(37);
        dragon.setCustomName(Component.literal("Round trip"));
        dragon.dragonInventory.setItem(0, new ItemStack(Items.WHITE_BANNER));
        dragon.getPersistentData().putString("RoundTripMarker", "preserved");
        dragon.moveTo(helper.absolutePos(new BlockPos(1, 1, 1)), 45, 0);
        CompoundTag before = new CompoundTag();
        helper.assertTrue(dragon.save(before), "Original dragon must be serializable");

        DragonShifterEntity shifter = DCEntities.prepareFromDragon(dragon).orElseThrow();
        helper.assertTrue(shifter.getType() == targetType && !dragon.isRemoved(), "Wrong type or source removed");
        helper.assertTrue(!shifter.getUUID().equals(dragon.getUUID()), "The two entities must have independent UUIDs");
        helper.assertTrue(!shifter.captureOriginalDragon(dragon), "An existing snapshot was overwritten");
        helper.assertTrue(helper.getLevel().addFreshEntity(shifter), "Cannot spawn the prepared shifter");
        shifter.setShifterPosture(Posture.SITTING);
        CompoundTag saved = new CompoundTag();
        helper.assertTrue(shifter.save(saved), "Shifter must be serializable");
        DragonShifterEntity loaded = (DragonShifterEntity) EntityType.create(saved, helper.getLevel()).orElseThrow();
        helper.assertTrue(loaded.getType() == targetType && loaded.getShifterPosture() == Posture.SITTING, "Shifter identity or posture lost");
        helper.assertTrue(loaded.getShifterColor() == color && loaded.isMale() == male, "Color or sex lost");
        helper.assertTrue(owner.equals(loaded.getOwnerUUID()), "Shifter lost its owner after reloading");
        CompoundTag snapshot = loaded.getOriginalDragonData().orElseThrow();
        helper.assertTrue(snapshot.getInt("DataVersion") > 0, "Missing data version");
        snapshot.remove("DataVersion");
        helper.assertTrue(before.equals(snapshot), "Original entity NBT changed across save/load");
        snapshot.remove("UUID");
        DragonBaseEntity restored = (DragonBaseEntity) EntityType.create(loaded.getOriginalDragonData().orElseThrow(), helper.getLevel()).orElseThrow();
        helper.assertTrue(restored.getType() == dragon.getType() && restored.getUUID().equals(dragon.getUUID()), "Original identity lost");
        helper.assertTrue(restored.isTame() && owner.equals(restored.getOwnerUUID()), "Ownership lost");
        helper.assertTrue(restored.getHunger() == 37 && restored.getAgeInTicks() == 120005, "Dragon stats lost");
        helper.assertTrue(restored.dragonInventory.getItem(0).is(Items.WHITE_BANNER), "Dragon inventory lost");
        helper.assertTrue(restored.getPersistentData().getString("RoundTripMarker").equals("preserved"), "Mod data lost");
        return restored;
    }

    @GameTest(template = "empty")
    public static void standaloneShifter(GameTestHelper helper) {
        IceDragonShifterEntity ice = DCEntities.ICE.get().create(helper.getLevel());
        helper.assertTrue(!ice.captureOriginalDragon(IafEntities.FIRE_DRAGON.get().create(helper.getLevel())), "Accepted wrong species");
        CompoundTag tag = new CompoundTag();
        ice.save(tag);
        tag.putString("Variant", "red");
        tag.putString("Posture", "unknown");
        tag.remove("Male");
        DragonShifterEntity loaded = (DragonShifterEntity) EntityType.create(tag, helper.getLevel()).orElseThrow();
        helper.assertTrue(loaded.getOriginalDragonData().isEmpty(), "Standalone entity acquired a snapshot");
        helper.assertTrue(loaded.getShifterColor() == IafDragonColors.BLUE && loaded.isMale()
                && loaded.getShifterPosture() == Posture.STANDING, "Invalid or absent fields need species defaults");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void onlyOwnerCanHaltBreathWithFlute(GameTestHelper helper) {
        Player owner = helper.makeMockPlayer(GameType.SURVIVAL);
        Player stranger = helper.makeMockPlayer(GameType.SURVIVAL);
        FireDragonEntity dragon = IafEntities.FIRE_DRAGON.get().create(helper.getLevel());
        dragon.setOwnerUUID(owner.getUUID());
        dragon.setTame(true, false);
        DragonShifterEntity shifter = DCEntities.prepareFromDragon(dragon).orElseThrow();
        shifter.moveTo(helper.absolutePos(new BlockPos(1, 1, 1)), 0, 0);
        helper.assertTrue(helper.getLevel().addFreshEntity(shifter), "Could not spawn shifter for flute test");
        helper.assertTrue(shifter.isAlliedTo(owner) && !shifter.isAlliedTo(stranger), "Incorrect ownership");
        shifter.setBreathing(true);
        playFlute(stranger, shifter);
        helper.assertTrue(shifter.isBreathing(), "Stranger interrupted breath");
        playFlute(owner, shifter);
        helper.assertTrue(!shifter.isBreathing() && shifter.getShifterPosture() == Posture.STANDING,
                "The owner's flute should stop breath without changing the standing pose");
        shifter.setShifterPosture(Posture.SLEEPING);
        playFlute(owner, shifter);
        helper.assertTrue(shifter.getShifterPosture() == Posture.SLEEPING, "Flute disturbed sleep");
        helper.succeed();
    }

    private static void playFlute(Player player, DragonShifterEntity shifter) {
        player.setPos(shifter.position());
        player.setItemInHand(InteractionHand.MAIN_HAND, IafItems.DRAGON_FLUTE.toStack());
        IafItems.DRAGON_FLUTE.get().use(shifter.level(), player, InteractionHand.MAIN_HAND);
    }

    @GameTest(template = "empty")
    public static void fearAndDeathStates(GameTestHelper helper) {
        LightningDragonShifterEntity shifter = DCEntities.LIGHTNING.get().create(helper.getLevel());
        Sheep sheep = EntityType.SHEEP.create(helper.getLevel());
        Wolf pet = EntityType.WOLF.create(helper.getLevel());
        pet.setTame(true, false);
        helper.assertTrue(!shifter.shouldFear() && !shifter.shouldAnimalsFear(sheep), "A calm shifter caused fear");
        shifter.setBreathing(true);
        helper.assertTrue(shifter.shouldFear() && shifter.shouldAnimalsFear(sheep) && !shifter.shouldAnimalsFear(pet), "Incorrect breath threat");
        shifter.setAggressive(true);
        shifter.setShifterPosture(Posture.SLEEPING);
        helper.assertTrue(!shifter.shouldFear() && DragonUtils.isAlive(shifter), "Incorrect sleeping state");
        shifter.setHealth(0);
        helper.assertTrue(shifter.isMobDead() && !DragonUtils.isAlive(shifter) && !shifter.shouldFear(), "Incorrect death state");
        LightningDragonEntity corpse = IafEntities.LIGHTNING_DRAGON.get().create(helper.getLevel());
        corpse.setModelDead(true);
        helper.assertTrue(DCEntities.prepareFromDragon(corpse).isEmpty(), "A dragon corpse became a live shifter");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void ageInDaysControlsHeight(GameTestHelper helper) {
        int[] days = {0, 1, 24, 25, 50, 99, 100, 125};
        float[] heights = {1F, 1.015F, 1.36F, 1.375F, 1.75F, 2.485F, 2.5F, 2.5F};
        for (int i = 0; i < days.length; i++) {
            LightningDragonEntity dragon = IafEntities.LIGHTNING_DRAGON.get().create(helper.getLevel());
            dragon.setAgeInDays(days[i]);
            DragonShifterEntity shifter = DCEntities.prepareFromDragon(dragon).orElseThrow();
            helper.assertTrue(shifter.getDragonAgeInDays() == days[i]
                    && Math.abs(shifter.getBbHeight() - heights[i]) < 0.0001F
                    && Math.abs(shifter.getScale() - heights[i]) < 0.0001F, "Incorrect dimensions or model scale at day " + days[i]);
        }
        LightningDragonEntity dragon = IafEntities.LIGHTNING_DRAGON.get().create(helper.getLevel());
        dragon.setAgeInTicks(24000 - 1);
        DragonShifterEntity shifter = DCEntities.prepareFromDragon(dragon).orElseThrow();
        shifter.setNoAi(true);
        helper.assertTrue(shifter.getBbHeight() == 1F, "Shifter grew before reaching its next day");
        shifter.aiStep();
        helper.assertTrue(Math.abs(shifter.getBbHeight() - 1.015F) < 0.0001F, "Natural aging did not increase height at a new day");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void transformationMealsPreserveFeeding(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player owner = helper.makeMockPlayer(GameType.SURVIVAL);
        Player stranger = helper.makeMockPlayer(GameType.SURVIVAL);
        IceDragonEntity dragon = IafEntities.ICE_DRAGON.get().create(level);
        Vec3 pos = helper.absolutePos(new BlockPos(1, 2, 1)).getBottomCenter();
        dragon.moveTo(pos.x, pos.y, pos.z, 0, 0);
        dragon.setOwnerUUID(owner.getUUID());
        dragon.setTame(true, false);
        dragon.setAgeInDays(24);
        dragon.setVariant("silver");
        dragon.setGender(false);
        dragon.setHunger(4);
        dragon.dragonInventory.setItem(0, new ItemStack(Items.WHITE_BANNER));
        dragon.refreshDirtyAttributes();
        dragon.getAttribute(Attributes.ARMOR).addPermanentModifier(new AttributeModifier(
                ResourceLocation.fromNamespaceAndPath(DragonCompanion.MOD_ID, "test_dragon_armor"), 2, AttributeModifier.Operation.ADD_VALUE));
        dragon.refreshDimensions();
        dragon.setHealth(dragon.getMaxHealth() * 0.25F);
        UUID originalId = dragon.getUUID();
        helper.assertTrue(level.addFreshEntity(dragon), "Source dragon did not spawn");

        ItemStack shiftMeal = DCItems.SHAPESHIFT_MEAL.toStack();
        helper.assertTrue(shiftMeal.is(DCItemTags.SHAPESHIFT_ITEMS)
                && DCItems.RESTORATION_MEAL.toStack().is(DCItemTags.RESTORATION_ITEMS), "Item tags did not load");
        for (String name : new String[]{"shapeshift_meal", "restoration_meal"}) {
            helper.assertTrue(level.getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(DragonCompanion.MOD_ID, name))
                    .isPresent(), "Missing recipe " + name);
        }
        stranger.setItemInHand(InteractionHand.MAIN_HAND, shiftMeal);
        stranger.interactOn(dragon, InteractionHand.MAIN_HAND);
        helper.assertTrue(!dragon.isRemoved() && shiftMeal.getCount() == 1, "Non-owner transformed the dragon");
        owner.setItemInHand(InteractionHand.MAIN_HAND, shiftMeal);
        owner.interactOn(dragon.getParts()[0], InteractionHand.MAIN_HAND);
        helper.assertTrue(dragon.isRemoved() && shiftMeal.isEmpty(), "Owner could not transform the dragon by clicking a body part");

        IceDragonShifterEntity shifter = level.getEntities(DCEntities.ICE.get(), new AABB(pos, pos).inflate(3), e -> true).getFirst();
        helper.assertTrue(Math.abs(shifter.getBbHeight() - 1.36F) < 0.0001F && shifter.getHealth() == dragon.getHealth()
                && shifter.getMaxHealth() == dragon.getMaxHealth(), "Incorrect initial height or health");
        helper.assertTrue(shifter.getAttributeValue(Attributes.ATTACK_DAMAGE) == dragon.getAttributeValue(Attributes.ATTACK_DAMAGE)
                        && shifter.getAttributeValue(Attributes.ARMOR) == dragon.getAttributeValue(Attributes.ARMOR)
                        && shifter.getAttributeValue(Attributes.MOVEMENT_SPEED) == dragon.getAttributeValue(Attributes.MOVEMENT_SPEED),
                "Shifter did not inherit attack, armor or ground speed");
        consumeFood(helper, owner, shifter, new ItemStack(Items.COD));
        helper.assertTrue(shifter.getOriginalDragonData().orElseThrow().getInt("Hunger") > 4
                && shifter.getHealth() > shifter.getMaxHealth() * 0.25F, "Ice dragon fish feeding failed");
        consumeFood(helper, owner, shifter, IafItems.SICKLY_DRAGON_MEAL.toStack());
        helper.assertTrue(shifter.getOriginalDragonData().orElseThrow().getBoolean("AgingDisabled"), "Sickly meal did not stop aging");
        consumeFood(helper, owner, shifter, IafItems.DRAGON_MEAL.toStack());
        CompoundTag progress = shifter.getOriginalDragonData().orElseThrow();
        helper.assertTrue(!progress.getBoolean("AgingDisabled") && progress.getInt("AgeTicks") == 25 * 24000
                && shifter.getBbHeight() == 1.375F, "Dragon meal did not resume growth and increase height");
        dragon.setAgeInDays(25);
        dragon.refreshDirtyAttributes();
        helper.assertTrue(shifter.getMaxHealth() == dragon.getMaxHealth()
                        && shifter.getAttributeValue(Attributes.ATTACK_DAMAGE) == dragon.getAttributeValue(Attributes.ATTACK_DAMAGE)
                        && shifter.getAttributeValue(Attributes.ARMOR) == dragon.getAttributeValue(Attributes.ARMOR),
                "Growth did not use the dragon's new stats");

        CompoundTag save = new CompoundTag();
        helper.assertTrue(shifter.save(save), "Could not save transformed dragon");
        shifter.discard();
        DragonShifterEntity reloaded = (DragonShifterEntity) EntityType.create(save, level).orElseThrow();
        helper.assertTrue(level.addFreshEntity(reloaded) && reloaded.getBbHeight() == 1.375F, "Reload lost age-based height or entity");
        ItemStack restoreMeal = DCItems.RESTORATION_MEAL.toStack();
        owner.setItemInHand(InteractionHand.MAIN_HAND, restoreMeal);
        helper.setBlock(new BlockPos(1, 2, 1), Blocks.STONE);
        owner.interactOn(reloaded, InteractionHand.MAIN_HAND);
        helper.assertTrue(!reloaded.isRemoved() && restoreMeal.getCount() == 1, "Blocked restoration consumed the shifter or the meal");
        helper.setBlock(new BlockPos(1, 2, 1), Blocks.AIR);
        owner.interactOn(reloaded, InteractionHand.MAIN_HAND);
        helper.assertTrue(reloaded.isRemoved() && restoreMeal.isEmpty(), "Owner could not restore the dragon");
        IceDragonEntity restored = (IceDragonEntity) level.getEntity(originalId);
        helper.assertTrue(restored != null && restored.position().equals(pos) && owner.getUUID().equals(restored.getOwnerUUID()),
                "Restoration lost UUID, position or owner");
        helper.assertTrue(restored.getAgeInDays() == 25 && restored.getHunger() == progress.getInt("Hunger")
                        && !restored.isMale() && restored.getVariant().equals("silver") && restored.dragonInventory.getItem(0).is(Items.WHITE_BANNER),
                "Restoration lost progression, appearance or items");
        helper.assertTrue(restored.getHealth() == reloaded.getHealth()
                        && restored.getAttributeValue(Attributes.ARMOR) == reloaded.getAttributeValue(Attributes.ARMOR),
                "Restoration lost health or the permanent armor modifier");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void transformedDeathLeavesHarvestableOriginal(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        FireDragonEntity dragon = IafEntities.FIRE_DRAGON.get().create(level);
        dragon.setAgeInDays(50);
        dragon.setVariant("bronze");
        dragon.setGender(false);
        dragon.setOwnerUUID(player.getUUID());
        dragon.setTame(true, false);
        dragon.setCustomName(Component.literal("Ember"));
        dragon.dragonInventory.setItem(0, new ItemStack(Items.WHITE_BANNER));
        dragon.refreshDirtyAttributes();
        DragonShifterEntity shifter = DCEntities.prepareFromDragon(dragon).orElseThrow();
        Vec3 position = helper.absolutePos(new BlockPos(1, 2, 1)).getBottomCenter();
        shifter.setPos(position);
        helper.assertTrue(level.addFreshEntity(shifter), "Unable to spawn test shifter");
        shifter.hurt(shifter.damageSources().genericKill(), Float.MAX_VALUE);
        helper.startSequence().thenWaitUntil(() -> {
            Entity corpse = level.getEntity(dragon.getUUID());
            helper.assertTrue(corpse instanceof FireDragonEntity && shifter.isRemoved(), "Death did not replace the shifter with its original dragon");
        }).thenExecuteAfter(25, () -> {
            FireDragonEntity corpse = (FireDragonEntity) level.getEntity(dragon.getUUID());
            helper.assertTrue(corpse != null && corpse.isModelDead() && corpse.getHealth() == 0 && corpse.getDeathStage() == 0,
                    "Corpse did not survive the normal death countdown");
            helper.assertTrue(player.getUUID().equals(corpse.getOwnerUUID()) && corpse.getVariant().equals("bronze")
                    && !corpse.isMale() && corpse.dragonInventory.getItem(0).is(Items.WHITE_BANNER), "Corpse lost original dragon data");
            helper.assertTrue(corpse.getCustomName().getString().equals("Ember"), "Corpse lost its name");
            helper.assertItemEntityNotPresent(Items.WHITE_BANNER);
            ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
            player.setItemInHand(InteractionHand.MAIN_HAND, bottle);
            player.interactOn(corpse, InteractionHand.MAIN_HAND);
            helper.assertTrue(corpse.getDeathStage() == 1 && bottle.isEmpty(), "Native corpse harvesting did not work");
        }).thenSucceed();
    }

    @GameTest(template = "empty")
    public static void standaloneHatchlingLeavesCorpse(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        LightningDragonShifterEntity shifter = DCEntities.LIGHTNING.get().create(level);
        shifter.setPos(helper.absolutePos(new BlockPos(1, 2, 1)).getBottomCenter());
        helper.assertTrue(level.addFreshEntity(shifter), "Unable to spawn test hatchling");
        shifter.kill();
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(shifter.isRemoved(), "Hatchling death did not complete"))
                .thenExecuteAfter(25, () -> {
                    List<LightningDragonEntity> corpses = level.getEntitiesOfClass(LightningDragonEntity.class,
                            new AABB(shifter.position(), shifter.position()).inflate(4), LightningDragonEntity::isModelDead);
                    helper.assertTrue(corpses.size() == 1 && corpses.getFirst().getAgeInDays() < 5,
                            "Standalone hatchling did not leave exactly one persistent corpse");
                }).thenSucceed();
    }

    @GameTest(template = "empty")
    public static void legacyShifterGetsDragonAttributes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        LightningDragonEntity dragon = IafEntities.LIGHTNING_DRAGON.get().create(level);
        dragon.setAgeInDays(100);
        dragon.refreshDirtyAttributes();
        dragon.getAttribute(IafAttributes.DRAGON_FORGE_SPEED).setBaseValue(0.25);
        DragonShifterEntity shifter = DCEntities.prepareFromDragon(dragon).orElseThrow();
        shifter.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);
        shifter.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(3);
        shifter.setHealth(10);
        CompoundTag legacy = new CompoundTag();
        helper.assertTrue(shifter.save(legacy), "Could not create legacy shifter fixture");
        legacy.remove("DragonAttributesSynced");
        legacy.getList(LivingEntity.ATTRIBUTES_FIELD, Tag.TAG_COMPOUND).removeIf(attribute ->
                ((CompoundTag) attribute).getString("id").equals(IafAttributes.DRAGON_FORGE_SPEED.getId().toString()));
        DragonShifterEntity loaded = (DragonShifterEntity) EntityType.create(legacy, level).orElseThrow();
        helper.assertTrue(loaded.getMaxHealth() == dragon.getMaxHealth() && loaded.getHealth() == dragon.getMaxHealth() / 2
                        && loaded.getAttributeValue(Attributes.ATTACK_DAMAGE) == dragon.getAttributeValue(Attributes.ATTACK_DAMAGE)
                        && loaded.getAttributeValue(IafAttributes.DRAGON_FORGE_SPEED) == 0.25,
                "Legacy shifter did not recover stats at its age or lost its health ratio");
        helper.succeed();
    }

    private static void consumeFood(GameTestHelper helper, Player owner, DragonShifterEntity shifter, ItemStack food) {
        owner.setItemInHand(InteractionHand.MAIN_HAND, food);
        owner.interactOn(shifter, InteractionHand.MAIN_HAND);
        helper.assertTrue(food.isEmpty(), "Feeding interaction failed");
    }

    @GameTest(template = "empty")
    public static void staffCommandsSurviveReloadAndRestoration(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player owner = helper.makeMockPlayer(GameType.SURVIVAL);
        Player stranger = helper.makeMockPlayer(GameType.SURVIVAL);
        FireDragonEntity dragon = IafEntities.FIRE_DRAGON.get().create(level);
        dragon.setOwnerUUID(owner.getUUID());
        dragon.setTame(true, false);
        dragon.setHealth(dragon.getMaxHealth());
        dragon.setCommand(2);
        Vec3 start = helper.absolutePos(new BlockPos(1, 2, 1)).getBottomCenter();
        dragon.moveTo(start.x, start.y, start.z, 0, 0);
        DragonShifterEntity shifter = DCEntities.prepareFromDragon(dragon).orElseThrow();
        helper.assertTrue(level.addFreshEntity(shifter) && shifter.getDragonCommand() == 2, "Follow order was not inherited");

        useStaff(stranger, shifter, false);
        helper.assertTrue(shifter.getDragonCommand() == 2, "Non-owner changed the dragon's command");
        useStaff(owner, shifter, false);
        helper.assertTrue(shifter.getDragonCommand() == 0 && shifter.getShifterPosture() == Posture.STANDING, "Follow did not cycle to wander");
        useStaff(owner, shifter, true);
        helper.assertTrue(shifter.hasRestriction() && shifter.getRestrictCenter().equals(shifter.blockPosition()), "Staff did not anchor wandering");
        useStaff(owner, shifter, true);
        helper.assertTrue(!shifter.hasRestriction(), "Staff did not clear the home");
        useStaff(owner, shifter, true);
        useStaff(owner, shifter, false);
        helper.assertTrue(shifter.getDragonCommand() == 1 && shifter.getShifterPosture() == Posture.SITTING && shifter.getNavigation().isDone(), "Wander did not cycle to stay");

        CompoundTag nbt = new CompoundTag();
        helper.assertTrue(shifter.save(nbt), "Shifter could not be saved");
        shifter.discard();
        DragonShifterEntity loaded = (DragonShifterEntity) EntityType.create(nbt, level).orElseThrow();
        helper.assertTrue(level.addFreshEntity(loaded) && loaded.getDragonCommand() == 1 && loaded.getShifterPosture() == Posture.SITTING,
                "Stay command was lost after loading");
        useStaff(owner, loaded, false);
        helper.assertTrue(loaded.getDragonCommand() == 2 && loaded.getShifterPosture() == Posture.STANDING, "Stay did not cycle to follow");
        owner.setItemInHand(InteractionHand.MAIN_HAND, DCItems.RESTORATION_MEAL.toStack());
        owner.interactOn(loaded, InteractionHand.MAIN_HAND);
        DragonBaseEntity restored = (DragonBaseEntity) level.getEntity(dragon.getUUID());
        helper.assertTrue(restored != null && restored.getCommand() == 2 && restored.hasHomePosition
                        && restored.homePos.getPosition().equals(BlockPos.containing(start)),
                "Original dragon did not recover its updated command and home");
        helper.succeed();
    }

    @GameTest(template = "shifter_navigation", batch = "shifter_following", timeoutTicks = 200)
    public static void shifterFollowsOnFootAndDefendsOwner(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player owner = helper.makeMockPlayer(GameType.SURVIVAL);
        prepareNavigationFloor(helper);
        Vec3 start = helper.absolutePos(new BlockPos(1, 2, 3)).getBottomCenter();
        Vec3 ownerPos = helper.absolutePos(new BlockPos(9, 2, 3)).getBottomCenter();
        owner.moveTo(ownerPos.x, ownerPos.y, ownerPos.z, 0, 0);
        var shifter = new DragonShifterEntity(DCEntities.ICE.get(), level) {
            @Override
            protected DragonColor defaultColor() {
                return IafDragonColors.BLUE;
            }

            // The test exercises navigation without a NeoForge client attached to the mock player.
            @Override
            public LivingEntity getOwner() {
                return owner.getUUID().equals(this.getOwnerUUID()) ? owner : null;
            }
        };
        shifter.moveTo(start.x, start.y, start.z, 0, 0);
        helper.assertTrue(level.addFreshEntity(shifter), "Could not spawn shifter");
        owner.setItemInHand(InteractionHand.MAIN_HAND, IafItems.CREATIVE_DRAGON_MEAL.toStack());
        owner.interactOn(shifter, InteractionHand.MAIN_HAND);
        helper.assertTrue(shifter.isTame() && owner.getUUID().equals(shifter.getOwnerUUID()), "Creative Dragon Meal did not tame the shifter");
        useStaff(owner, shifter, false);
        useStaff(owner, shifter, false);
        Husk attacker = EntityType.HUSK.create(level);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(shifter.distanceToSqr(owner) < 25 && shifter.distanceToSqr(start) > 9,
                        "Shifter did not follow its owner on foot (distance: " + shifter.distanceTo(owner) + ")"))
                .thenExecute(() -> {
                    attacker.setNoAi(true);
                    attacker.moveTo(shifter.getX(), shifter.getY(), shifter.getZ() + 1.8, 0, 0);
                    helper.assertTrue(level.addFreshEntity(attacker), "Could not spawn test attacker");
                    owner.tickCount = shifter.tickCount;
                    owner.setLastHurtByMob(attacker);
                })
                .thenWaitUntil(() -> helper.assertTrue(attacker.getHealth() < attacker.getMaxHealth(), "Shifter did not defend its owner"))
                .thenSucceed();
    }

    @GameTest(template = "shifter_navigation", batch = "shifter_rest", timeoutTicks = 400)
    public static void shifterWandersAndSleeps(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long originalTime = level.getDayTime();
        helper.setDayTime(1000);
        prepareNavigationFloor(helper);
        Vec3 start = helper.absolutePos(new BlockPos(6, 2, 3)).getBottomCenter();
        FireDragonShifterEntity shifter = DCEntities.FIRE.get().create(level);
        shifter.setPos(start);
        helper.assertTrue(level.addFreshEntity(shifter), "Could not spawn roaming shifter");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(shifter.distanceToSqr(start) > 1, "Shifter did not wander"))
                .thenExecute(() -> helper.setDayTime(18000))
                .thenWaitUntil(() -> helper.assertTrue(shifter.getShifterPosture() == Posture.SLEEPING
                        && shifter.getNavigation().isDone(), "Shifter did not stop and sleep at night"))
                .thenExecute(() -> helper.setDayTime(1000))
                .thenWaitUntil(() -> helper.assertTrue(shifter.getShifterPosture() == Posture.STANDING,
                        "Shifter did not wake in daylight"))
                .thenExecute(() -> level.setDayTime(originalTime))
                .thenSucceed();
    }

    @GameTest(template = "shifter_navigation", batch = "shifter_forge_breath", timeoutTicks = 300)
    public static void matchingShifterFuelsDragonforge(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player owner = helper.makeMockPlayer(GameType.SURVIVAL);
        prepareNavigationFloor(helper);
        BlockPos corePos = new BlockPos(9, 3, 3);
        for (BlockPos block : BlockPos.betweenClosed(corePos.offset(-1, -1, -1), corePos.offset(1, 1, 1))) {
            boolean corner = block.getX() != corePos.getX() && block.getZ() != corePos.getZ();
            helper.setBlock(block, corner && block.getY() != corePos.getY()
                    ? IafBlocks.DRAGON_BONE_BLOCK.get() : IafBlocks.DRAGONFORGE_FIRE_BRICK.get());
        }
        helper.setBlock(corePos, IafBlocks.DRAGONFORGE_FIRE_CORE_DISABLED.get());
        helper.setBlock(corePos.west(), IafBlocks.DRAGONFORGE_FIRE_INPUT.get());
        DragonForgeBlockEntity forge = (DragonForgeBlockEntity) level.getBlockEntity(helper.absolutePos(corePos));
        forge.setItem(0, new ItemStack(Items.IRON_INGOT));
        forge.setItem(1, IafItems.FIRE_DRAGON_BLOOD.toStack());
        helper.assertTrue(forge.assembled() && forge.getCurrentRecipe().isPresent(), "Dragonforge or test recipe is invalid");

        DragonShifterEntity fire = spawnAdultShifter(helper, IafEntities.FIRE_DRAGON.get(), owner, new BlockPos(3, 2, 3));
        DragonShifterEntity ice = spawnAdultShifter(helper, IafEntities.ICE_DRAGON.get(), owner, new BlockPos(7, 2, 4));
        useStaff(owner, fire, false);
        useStaff(owner, ice, false);
        BlockPos obstruction = new BlockPos(5, 2, 3);
        helper.setBlock(obstruction, Blocks.STONE);
        helper.setBlock(obstruction.above(), Blocks.STONE);
        helper.startSequence()
                .thenExecuteAfter(40, () -> {
                    helper.assertTrue(forge.lastDragonFlameTimer == 0 && ice.getShifterPosture() == Posture.SITTING,
                            "The forge drew breath through a wall or from the wrong element");
                    helper.setBlock(obstruction, Blocks.AIR);
                    helper.setBlock(obstruction.above(), Blocks.AIR);
                })
                .thenWaitUntil(() -> helper.assertTrue(forge.lastDragonFlameTimer > 0 && fire.isBreathing(),
                        "The matching shifter did not fuel the dragonforge"))
                .thenExecute(() -> {
                    helper.assertTrue(fire.getShifterPosture() == Posture.SITTING, "Forge breath changed the sitting pose");
                    playFlute(owner, fire);
                    helper.assertTrue(!fire.isBreathing() && fire.getShifterPosture() == Posture.SITTING,
                            "The owner's flute should stop forge breath without changing the sitting pose");
                })
                .thenExecuteAfter(42, () -> {
                    helper.assertTrue(forge.lastDragonFlameTimer == 0, "Shifter resumed after the flute too early");
                    fire.getAttribute(IafAttributes.DRAGON_FORGE_SPEED).setBaseValue(100);
                })
                .thenWaitUntil(() -> helper.assertTrue(forge.getItem(2).is(IafItems.DRAGONSTEEL_FIRE_INGOT.get()),
                        "Breath did not finish the native dragonsteel recipe"))
                .thenWaitUntil(() -> helper.assertTrue(!fire.isBreathing(),
                        "Shifter kept breathing after the forge ran out of ingredients"))
                .thenSucceed();
    }

    @GameTest(template = "shifter_navigation", batch = "shifter_combat_breath", timeoutTicks = 180)
    public static void shifterUsesIceBreathAtRangeAndMeleeUpClose(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player owner = helper.makeMockPlayer(GameType.SURVIVAL);
        prepareNavigationFloor(helper);
        DragonShifterEntity shifter = spawnAdultShifter(helper, IafEntities.ICE_DRAGON.get(), owner, new BlockPos(3, 2, 3));
        shifter.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        Husk enemy = EntityType.HUSK.create(level);
        enemy.setNoAi(true);
        enemy.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(10, 2, 3))));
        helper.assertTrue(level.addFreshEntity(enemy), "Unable to spawn ranged test enemy");
        shifter.setTarget(enemy);
        BlockPos obstruction = new BlockPos(6, 2, 3);
        helper.setBlock(obstruction, Blocks.STONE);
        helper.setBlock(obstruction.above(), Blocks.STONE);
        helper.startSequence()
                .thenExecuteAfter(30, () -> {
                    helper.assertTrue(enemy.getHealth() == enemy.getMaxHealth() && !shifter.isBreathing(),
                            "The shifter used breath through a wall");
                    helper.setBlock(obstruction, Blocks.AIR);
                    helper.setBlock(obstruction.above(), Blocks.AIR);
                })
                .thenWaitUntil(() -> helper.assertTrue(enemy.getLastDamageSource() != null
                                && enemy.getLastDamageSource().is(IafDamageTypes.DRAGON_ICE_TYPE)
                                && enemy.getLastDamageSource().getEntity() == shifter && enemy.hasEffect(IafMobEffects.FROZEN),
                        "The shifter did not deal Ice and Fire breath damage and freeze its distant target"))
                .thenExecute(() -> {
                    helper.assertTrue(shifter.isBreathing() && shifter.getShifterPosture() == Posture.STANDING,
                            "Ranged breath should keep a standing shifter upright");
                    enemy.setPos(shifter.position().add(0.55, 0, 0));
                    enemy.invulnerableTime = 0;
                })
                .thenWaitUntil(() -> helper.assertTrue(shifter.getShifterPosture() == Posture.STANDING
                                && enemy.getLastDamageSource() != null && enemy.getLastDamageSource().is(DamageTypes.MOB_ATTACK),
                        "The shifter did not switch back to melee when its target moved close"))
                .thenSucceed();
    }

    @GameTest(template = "shifter_navigation", batch = "shifter_fire_breath", timeoutTicks = 100)
    public static void fireBreathIgnitesItsTarget(GameTestHelper helper) {
        checkRetaliationBreath(helper, IafEntities.FIRE_DRAGON.get(), IafDamageTypes.DRAGON_FIRE_TYPE, Husk::isOnFire);
    }

    @GameTest(template = "shifter_navigation", batch = "shifter_lightning_breath", timeoutTicks = 100)
    public static void lightningBreathKnocksBackItsTarget(GameTestHelper helper) {
        checkRetaliationBreath(helper, IafEntities.LIGHTNING_DRAGON.get(), IafDamageTypes.DRAGON_LIGHTNING_TYPE,
                enemy -> enemy.getDeltaMovement().horizontalDistanceSqr() > 0);
    }

    private static void checkRetaliationBreath(GameTestHelper helper, EntityType<? extends DragonBaseEntity> type,
                                              ResourceKey<DamageType> damage, Predicate<Husk> effect) {
        ServerLevel level = helper.getLevel();
        Player owner = helper.makeMockPlayer(GameType.SURVIVAL);
        prepareNavigationFloor(helper);
        DragonShifterEntity shifter = spawnAdultShifter(helper, type, owner, new BlockPos(3, 2, 3));
        Husk enemy = EntityType.HUSK.create(level);
        enemy.setNoAi(true);
        enemy.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(9, 2, 3))));
        helper.assertTrue(level.addFreshEntity(enemy), "Unable to spawn breath test enemy");
        // Start the normal retaliation goal after the shifter has settled on the floor.
        helper.runAfterDelay(3, () -> shifter.setLastHurtByMob(enemy));
        helper.succeedWhen(() -> helper.assertTrue(enemy.getLastDamageSource() != null
                        && enemy.getLastDamageSource().is(damage) && enemy.getLastDamageSource().getEntity() == shifter
                        && effect.test(enemy),
                "Retaliation did not apply the shifter's elemental breath"));
    }

    private static DragonShifterEntity spawnAdultShifter(GameTestHelper helper, EntityType<? extends DragonBaseEntity> type,
                                                         Player owner, BlockPos position) {
        DragonBaseEntity dragon = type.create(helper.getLevel());
        dragon.setAgeInDays(50);
        dragon.setOwnerUUID(owner.getUUID());
        dragon.setTame(true, false);
        dragon.refreshDirtyAttributes();
        dragon.setPos(Vec3.atBottomCenterOf(helper.absolutePos(position)));
        DragonShifterEntity shifter = DCEntities.prepareFromDragon(dragon).orElseThrow();
        helper.assertTrue(helper.getLevel().addFreshEntity(shifter), "Unable to spawn adult shifter");
        return shifter;
    }

    @GameTest(template = "shifter_navigation", batch = "shifter_equipment")
    public static void equipmentAndBrushingCarryBackToDragon(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = makeNetworklessPlayer(level);
        Player stranger = helper.makeMockPlayer(GameType.SURVIVAL);
        prepareNavigationFloor(helper);
        FireDragonEntity dragon = IafEntities.FIRE_DRAGON.get().create(level);
        dragon.tame(owner);
        dragon.setAgeInDays(50);
        dragon.refreshDirtyAttributes();
        dragon.dragonInventory.setItem(0, new ItemStack(Items.WHITE_BANNER));
        Vec3 pos = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(6, 2, 3)));
        dragon.setPos(pos);
        owner.setPos(pos.add(2, 0, 0));
        DragonShifterEntity shifter = DCEntities.prepareFromDragon(dragon).orElseThrow();
        helper.assertTrue(level.addFreshEntity(shifter), "Unable to spawn equipment test shifter");
        stranger.setShiftKeyDown(true);
        helper.assertTrue(!stranger.interactOn(shifter, InteractionHand.MAIN_HAND).consumesAction(),
                "Non-owner could open the shifter inventory");
        owner.setShiftKeyDown(true);
        owner.interactOn(shifter, InteractionHand.MAIN_HAND);
        owner.setShiftKeyDown(false);
        helper.assertTrue(owner.containerMenu instanceof DragonShifterMenu, "Sneak-right-click did not open the equipment menu");
        DragonShifterMenu menu = (DragonShifterMenu) owner.containerMenu;
        double armor = shifter.getAttributeValue(Attributes.ARMOR);
        ItemStack helmet = IafItems.DRAGONARMOR_IRON_HEAD.toStack();
        helper.assertTrue(menu.getSlot(0).getItem().is(Items.WHITE_BANNER) && !menu.getSlot(2).mayPlace(helmet),
                "The menu lost the banner or accepted armor in the wrong slot");
        menu.getSlot(5).set(helmet);
        menu.quickMoveStack(owner, 5);
        helper.assertTrue(!menu.getSlot(5).hasItem() && menu.getSlot(1).hasItem()
                        && shifter.getAttributeValue(Attributes.ARMOR) > armor,
                "Shift-click did not equip the armor and apply its protection");
        owner.closeContainer();

        stranger.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BRUSH));
        helper.assertTrue(!stranger.interactOn(shifter, InteractionHand.MAIN_HAND).consumesAction(), "Non-owner could brush the shifter");
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BRUSH));
        helper.assertTrue(owner.interactOn(shifter, InteractionHand.MAIN_HAND).consumesAction(), "Owner could not brush scales");
        helper.assertTrue(shifter.getOriginalDragonData().orElseThrow().getInt("BrushedTime") == 1, "Brush count did not persist");

        owner.setItemInHand(InteractionHand.MAIN_HAND, DCItems.RESTORATION_MEAL.toStack());
        helper.assertTrue(owner.interactOn(shifter, InteractionHand.MAIN_HAND).consumesAction(), "The shifter could not restore its dragon form");
        DragonBaseEntity restored = (DragonBaseEntity) level.getEntity(dragon.getUUID());
        CompoundTag restoredData = new CompoundTag();
        helper.assertTrue(restored != null && restored.save(restoredData) && restoredData.getInt("BrushedTime") == 1,
                "Dragon form did not recover the brush count");
        helper.assertTrue(restored.dragonInventory.getItem(1).is(IafItems.DRAGONARMOR_IRON_HEAD.get())
                && restored.getAttributeValue(Attributes.ARMOR) > armor, "Dragon form did not recover the equipped armor");
        helper.succeed();
    }

    @GameTest(template = "shifter_navigation", batch = "shifter_travel", timeoutTicks = 1600)
    public static void hornAndCrystalKeepStateAcrossFormsAndDimensions(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = makeNetworklessPlayer(level);
        prepareNavigationFloor(helper);
        BlockPos start = helper.absolutePos(new BlockPos(2, 2, 3));
        BlockPos release = helper.absolutePos(new BlockPos(6, 2, 3));
        BlockPos summon = helper.absolutePos(new BlockPos(10, 2, 3));
        owner.setPos(Vec3.atBottomCenterOf(start.offset(0, 0, 2)));
        IceDragonEntity dragon = new IceDragonEntity(IafEntities.ICE_DRAGON.get(), level) {
            @Override
            public LivingEntity getOwner() {
                return owner;
            }
        };
        dragon.tame(owner);
        dragon.setVariant("silver");
        dragon.setGender(false);
        dragon.setAgeInDays(19);
        dragon.setHunger(31);
        dragon.setPos(Vec3.atBottomCenterOf(start));
        helper.assertTrue(level.addFreshEntity(dragon), "Unable to spawn original dragon");
        ItemStack crystal = IafItems.SUMMONING_CRYSTAL_ICE.toStack();
        owner.setItemInHand(InteractionHand.MAIN_HAND, crystal);
        owner.interactOn(dragon, InteractionHand.MAIN_HAND);
        helper.assertTrue(dragon.getUUID().equals(DragonSummoning.boundDragon(crystal)), "Could not bind the original dragon");
        owner.setItemInHand(InteractionHand.MAIN_HAND, DCItems.SHAPESHIFT_MEAL.toStack());
        owner.interactOn(dragon, InteractionHand.MAIN_HAND);
        IceDragonShifterEntity shifter = level.getEntities(DCEntities.ICE.get(), new AABB(start).inflate(2), e -> true).getFirst();
        helper.assertTrue(start.equals(DragonPosWorldData.get(level).getDragonPos(dragon.getUUID())), "Transform lost the crystal bookmark");

        ItemStack horn = IafItems.DRAGON_HORN.toStack();
        owner.setItemInHand(InteractionHand.MAIN_HAND, horn);
        owner.interactOn(shifter, InteractionHand.MAIN_HAND);
        helper.assertTrue(shifter.isRemoved() && horn.has(IafDataComponents.DRAGON_HORN.get()), "Horn did not capture the shifter");
        UseOnContext context = new UseOnContext(owner, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(release.below()), Direction.UP, release.below(), false));
        level.setBlockAndUpdate(release, Blocks.STONE.defaultBlockState());
        IafItems.DRAGON_HORN.get().useOn(context);
        helper.assertTrue(horn.has(IafDataComponents.DRAGON_HORN.get()), "Blocked release emptied the horn");
        level.setBlockAndUpdate(release, Blocks.AIR.defaultBlockState());
        IafItems.DRAGON_HORN.get().useOn(context);
        DragonShifterEntity returned = (DragonShifterEntity) level.getEntity(shifter.getUUID());
        helper.assertTrue(returned != null && !horn.has(IafDataComponents.DRAGON_HORN.get())
                        && returned.getOriginalDragonData().isPresent() && returned.getShifterColor() == IafDragonColors.SILVER
                        && !returned.isMale() && returned.getDragonHunger() == 31,
                "Releasing the horn did not restore the original shifter state");

        owner.setItemInHand(InteractionHand.MAIN_HAND, crystal);
        level.setBlockAndUpdate(summon, Blocks.STONE.defaultBlockState());
        DragonSummoning.request(owner, InteractionHand.MAIN_HAND, summon);
        helper.assertTrue(returned.blockPosition().equals(release) && dragon.getUUID().equals(DragonSummoning.boundDragon(crystal)),
                "A blocked summon moved the shifter or cleared the crystal binding");
        level.setBlockAndUpdate(summon, Blocks.AIR.defaultBlockState());
        DragonSummoning.request(owner, InteractionHand.MAIN_HAND, summon);
        helper.assertTrue(returned.blockPosition().equals(summon) && DragonSummoning.boundDragon(crystal) == null
                        && DragonPosWorldData.get(level).getDragonPos(dragon.getUUID()) == null,
                "The pre-transformation crystal did not summon the horn-released shifter");
        owner.interactOn(returned, InteractionHand.MAIN_HAND);
        helper.assertTrue(dragon.getUUID().equals(DragonSummoning.boundDragon(crystal)), "Could not bind a crystal in humanoid form");
        ServerLevel nether = level.getServer().getLevel(Level.NETHER);
        BlockPos netherPos = new BlockPos(0, 130, 0);
        boolean forced = nether.setChunkForced(0, 0, true);
        UUID shifterId = returned.getUUID();
        helper.assertTrue(returned.changeDimension(new DimensionTransition(nether, Vec3.atBottomCenterOf(netherPos),
                Vec3.ZERO, 0, 0, DimensionTransition.DO_NOTHING)) instanceof DragonShifterEntity, "Could not move the shifter to the Nether");
        helper.assertTrue(netherPos.equals(DragonPosWorldData.get(nether).getDragonPos(dragon.getUUID())),
                "Changing dimensions lost the crystal bookmark");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(DragonShifterTravel.find(nether, dragon.getUUID()) != null,
                        "The shifter did not become active in the Nether (ticking chunk: "
                                + nether.getChunkSource().isPositionTicking(new ChunkPos(netherPos).toLong())
                                + ", entity: " + nether.getEntity(shifterId) + ")"))
                .thenExecute(() -> {
                    DragonSummoning.request(owner, InteractionHand.MAIN_HAND, release);
                    if (forced) nether.setChunkForced(0, 0, false);
                    DragonShifterEntity summoned = (DragonShifterEntity) level.getEntity(shifterId);
                    helper.assertTrue(summoned != null && summoned.blockPosition().equals(release),
                            "The crystal did not bring the shifter back across dimensions");
                    helper.assertTrue(DragonSummoning.boundDragon(crystal) == null
                                    && DragonPosWorldData.get(nether).getDragonPos(dragon.getUUID()) == null,
                            "Summoning across dimensions retained a consumed crystal binding");
                    owner.interactOn(summoned, InteractionHand.MAIN_HAND);
                    owner.setItemInHand(InteractionHand.MAIN_HAND, DCItems.RESTORATION_MEAL.toStack());
                    owner.interactOn(summoned, InteractionHand.MAIN_HAND);
                    helper.assertTrue(level.getEntity(dragon.getUUID()) instanceof DragonBaseEntity restored && restored.isBoundToCrystal()
                                    && release.equals(DragonPosWorldData.get(level).getDragonPos(dragon.getUUID())),
                            "Restoring dragon form lost its crystal binding");
                }).thenSucceed();
    }

    @GameTest(template = "shifter_navigation", batch = "shifter_breeding", timeoutTicks = 200)
    public static void adultShiftersUseSpeciesStewAndLayOneEgg(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        prepareNavigationFloor(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        FireDragonEntity parent = IafEntities.FIRE_DRAGON.get().create(level);
        parent.setAgeInDays(75);
        parent.setGender(false);
        DragonShifterEntity mother = DCEntities.prepareFromDragon(parent).orElseThrow();
        mother.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, 2, 3))));
        parent.setGender(true);
        DragonShifterEntity father = DCEntities.prepareFromDragon(parent).orElseThrow();
        father.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(6, 2, 3))));
        helper.assertTrue(level.addFreshEntity(mother) && level.addFreshEntity(father), "Unable to spawn shifter parents");
        player.setItemInHand(InteractionHand.MAIN_HAND, IafItems.FROST_STEW.toStack());
        player.interactOn(mother, InteractionHand.MAIN_HAND);
        helper.assertTrue(!mother.isInLove(), "A fire shifter accepted ice dragon stew");
        consumeFood(helper, player, mother, IafItems.FIRE_STEW.toStack());
        consumeFood(helper, player, father, IafItems.FIRE_STEW.toStack());
        helper.succeedWhen(() -> {
            List<DragonEggEntity> eggs = level.getEntities(IafEntities.DRAGON_EGG.get(), mother.getBoundingBox().inflate(5), egg -> true);
            helper.assertTrue(eggs.size() == 1 && eggs.getFirst().getEggType().getType() == mother.getShifterColor().getType()
                    && !mother.isInLove() && !father.isInLove() && mother.getAge() > 0 && father.getAge() > 0,
                    "Mating did not produce one egg of the correct species and start the breeding cooldown");
        });
    }

    private static ServerPlayer makeNetworklessPlayer(ServerLevel level) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "shifter-test"), false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        // Exercise server menus and item requests without logging a vanilla-only mock client into NeoForge.
        player.connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), player, cookie) {
            @Override
            public void send(@NotNull Packet<?> packet, PacketSendListener listener) {
            }
        };
        return player;
    }

    private static void prepareNavigationFloor(GameTestHelper helper) {
        for (int x = 0; x < 14; x++) {
            for (int z = 0; z < 7; z++) helper.setBlock(x, 1, z, Blocks.STONE);
        }
    }

    private static void useStaff(Player player, DragonShifterEntity shifter, boolean sneaking) {
        player.setShiftKeyDown(sneaking);
        player.setItemInHand(InteractionHand.MAIN_HAND, IafItems.DRAGON_STAFF.toStack());
        player.interactOn(shifter, InteractionHand.MAIN_HAND);
        player.setShiftKeyDown(false);
    }
}
