package com.iafenvoy.iceandfire.companion.entity;

import com.iafenvoy.iceandfire.companion.DragonCompanion;
import com.iafenvoy.iceandfire.companion.animation.DragonShifter.Posture;
import com.iafenvoy.iceandfire.companion.registry.DCEntities;
import com.iafenvoy.iceandfire.companion.registry.tag.DCItemTags;
import com.iafenvoy.iceandfire.entity.DragonBaseEntity;
import com.iafenvoy.iceandfire.entity.DragonPartEntity;
import com.mojang.serialization.Dynamic;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import javax.annotation.Nullable;
import java.util.UUID;

@EventBusSubscriber(modid = DragonCompanion.MOD_ID)
public final class DragonTransformation {
    private DragonTransformation() {
    }

    @SubscribeEvent
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        Entity target = event.getTarget();
        if (target instanceof DragonPartEntity part) target = part.getParent();
        Player player = event.getEntity();
        ItemStack stack = event.getItemStack();
        boolean toHumanoid = target instanceof DragonBaseEntity && stack.is(DCItemTags.SHAPESHIFT_ITEMS);
        boolean toDragon = target instanceof DragonShifterEntity && stack.is(DCItemTags.RESTORATION_ITEMS);
        if (player.isSpectator() || (!toHumanoid && !toDragon)) return;

        event.setCanceled(true);
        if (!(event.getLevel() instanceof ServerLevel level)) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
        InteractionResult result = toHumanoid
                ? transform(level, player, stack, (DragonBaseEntity) target)
                : restore(level, player, stack, (DragonShifterEntity) target);
        event.setCancellationResult(result);
    }

    private static InteractionResult transform(ServerLevel level, Player player, ItemStack stack, DragonBaseEntity dragon) {
        if (!dragon.isAlive() || dragon.isModelDead()) return fail(player, "unavailable");
        if (!dragon.isTame() || !player.getUUID().equals(dragon.getOwnerUUID())) return fail(player, "owner");
        if (dragon.isPassenger() || dragon.isVehicle()) return fail(player, "dismount");
        return DCEntities.prepareFromDragon(dragon)
                .map(shifter -> replace(level, player, stack, dragon, shifter))
                .orElseGet(() -> fail(player, "unavailable"));
    }

    private static InteractionResult restore(ServerLevel level, Player player, ItemStack stack, DragonShifterEntity shifter) {
        if (!shifter.isAlive()) return fail(player, "unavailable");
        CompoundTag snapshot = shifter.getOriginalDragonData().orElse(null);
        if (snapshot == null) return fail(player, "no_original");
        if (!player.getUUID().equals(shifter.getOwnerUUID())) return fail(player, "owner");
        if (shifter.isPassenger() || shifter.isVehicle()) return fail(player, "dismount");
        if (!snapshot.hasUUID("UUID") || isLoaded(level, snapshot.getUUID("UUID"))) return fail(player, "unavailable");

        DragonBaseEntity dragon = loadDragon(level, shifter, snapshot);
        if (dragon == null) return fail(player, "unavailable");
        prepareRestoredDragon(shifter, dragon);
        return replace(level, player, stack, shifter, dragon);
    }

    static void leaveCorpse(ServerLevel level, DragonShifterEntity shifter) {
        CompoundTag snapshot = shifter.getOriginalDragonData().orElse(null);
        DragonBaseEntity dragon;
        if (snapshot != null) {
            if (!snapshot.hasUUID("UUID") || isLoaded(level, snapshot.getUUID("UUID"))) return;
            dragon = loadDragon(level, shifter, snapshot);
            if (dragon == null) return;
        } else {
            dragon = shifter.getShifterColor().getType().createEntity(level);
            if (dragon == null) return;
            dragon.setVariant(shifter.getShifterColor().getName());
            dragon.setGender(shifter.isMale());
            dragon.setTame(shifter.isTame(), false);
            dragon.setOwnerUUID(shifter.getOwnerUUID());
            dragon.setAgeInDays(shifter.getDragonAgeInDays());
            dragon.setHunger(shifter.getDragonHunger());
            dragon.refreshDirtyAttributes();
            shifter.copyDragonInventory(dragon);
        }
        prepareRestoredDragon(shifter, dragon);
        dragon.setCrystalBound(false);
        copyPlacement(shifter, dragon);
        dragon.setInSittingPose(false);
        dragon.setHealth(0);
        dragon.setModelDead(true);
        // Ice and Fire removes corpses at ageDays / 5 harvests, even before the first harvest for newborns.
        dragon.setDeathStage(dragon.getAgeInDays() < 5 ? -1 : 0);
        if (level.addFreshEntity(dragon)) shifter.discard();
    }

    private static boolean isLoaded(ServerLevel level, UUID uuid) {
        for (ServerLevel dimension : level.getServer().getAllLevels()) {
            if (dimension.getEntity(uuid) != null) return true;
        }
        return false;
    }

    @Nullable
    static DragonBaseEntity loadDragon(ServerLevel level, DragonShifterEntity shifter, CompoundTag snapshot) {
        try {
            int currentVersion = SharedConstants.getCurrentVersion().getDataVersion().getVersion();
            int sourceVersion = NbtUtils.getDataVersion(snapshot, currentVersion);
            if (sourceVersion < currentVersion) {
                snapshot = (CompoundTag) level.getServer().getFixerUpper()
                        .update(References.ENTITY_TREE, new Dynamic<>(NbtOps.INSTANCE, snapshot), sourceVersion, currentVersion)
                        .getValue();
            }
            Entity restored = EntityType.create(snapshot, level).orElse(null);
            return restored instanceof DragonBaseEntity dragon && dragon.dragonType == shifter.getShifterColor().getType()
                    && dragon.isAlive() && !dragon.isModelDead() ? dragon : null;
        } catch (RuntimeException exception) {
            DragonCompanion.LOGGER.warn("Failed to read original dragon for shifter {}", shifter.getUUID(), exception);
            return null;
        }
    }

    private static void prepareRestoredDragon(DragonShifterEntity shifter, DragonBaseEntity dragon) {
        DragonShifterEntity.copyCombatAttributes(shifter, dragon);
        shifter.restoreForgeSpeed(dragon);
        dragon.setFlying(false);
        dragon.setHovering(false);
        dragon.setBreathingFire(false);
        dragon.setCommand(shifter.getDragonCommand());
        dragon.homePos = shifter.getHome();
        dragon.hasHomePosition = dragon.homePos != null;
        dragon.setInSittingPose(shifter.getShifterPosture() == Posture.SLEEPING);
        dragon.refreshDimensions();
    }

    private static void copyPlacement(LivingEntity source, LivingEntity replacement) {
        replacement.moveTo(source.getX(), source.getY(), source.getZ(), source.getYRot(), source.getXRot());
        replacement.setCustomName(source.getCustomName());
        replacement.setCustomNameVisible(source.isCustomNameVisible());
        replacement.setDeltaMovement(0, 0, 0);
    }

    private static InteractionResult replace(ServerLevel level, Player player, ItemStack stack,
                                             LivingEntity source, LivingEntity replacement) {
        copyPlacement(source, replacement);
        replacement.setHealth(replacement.getMaxHealth() * (source.getHealth() / source.getMaxHealth()));
        AABB bounds = replacement.getBoundingBox();
        if (!level.getWorldBorder().isWithinBounds(bounds) || !level.noCollision(source, bounds)) {
            return fail(player, "space");
        }
        // Keep both the item and the source if a mod cancels the replacement's spawn.
        if (!level.addFreshEntity(replacement)) return fail(player, "unavailable");
        source.discard();
        if (replacement instanceof DragonShifterEntity shifter) DragonShifterTravel.rememberPosition(shifter);
        stack.consume(1, player);
        return InteractionResult.CONSUME;
    }

    private static InteractionResult fail(Player player, String reason) {
        player.displayClientMessage(Component.translatable("message.dragon_companion.transformation." + reason), true);
        return InteractionResult.FAIL;
    }
}
