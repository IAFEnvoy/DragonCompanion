package com.iafenvoy.iceandfire.companion.entity;

import com.iafenvoy.iceandfire.companion.DragonCompanion;
import com.iafenvoy.iceandfire.item.SummoningCrystalItem;
import com.iafenvoy.iceandfire.item.component.DragonHornComponent;
import com.iafenvoy.iceandfire.registry.IafDataComponents;
import com.iafenvoy.iceandfire.world.DragonPosWorldData;
import com.iafenvoy.iceandfire.world.DragonSummoning;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@EventBusSubscriber(modid = DragonCompanion.MOD_ID)
public final class DragonShifterTravel {
    private static final Map<ServerLevel, Map<UUID, DragonShifterEntity>> BOUND_SHIFTERS = new HashMap<>();

    private DragonShifterTravel() {
    }

    static InteractionResult capture(DragonShifterEntity shifter, ItemStack stack) {
        if (stack.has(IafDataComponents.DRAGON_HORN.get())) return InteractionResult.PASS;
        if (!(shifter.level() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        if (shifter.isPassenger() || shifter.isVehicle()) return InteractionResult.FAIL;
        CompoundTag data = new CompoundTag();
        if (!shifter.save(data)) return InteractionResult.FAIL;
        data.putInt("AgeTicks", shifter.getDragonAgeInDays() * 24000);
        data.putBoolean("Gender", shifter.isMale());
        stack.set(IafDataComponents.DRAGON_HORN.get(), new DragonHornComponent(
                BuiltInRegistries.ENTITY_TYPE.getKey(shifter.getType()), shifter.getUUID(), data));
        level.playSound(null, shifter.blockPosition(), SoundEvents.ZOMBIE_VILLAGER_CONVERTED, shifter.getSoundSource(), 3, 0.75F);
        shifter.discard();
        return InteractionResult.CONSUME;
    }

    @Nullable
    public static InteractionResult release(UseOnContext context) {
        ItemStack stack = context.getItemInHand();
        DragonHornComponent horn = stack.get(IafDataComponents.DRAGON_HORN.get());
        if (horn == null || !DragonCompanion.MOD_ID.equals(horn.entityType().getNamespace())) return null;
        if (context.getClickedFace() != Direction.UP) return InteractionResult.PASS;
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        Entity loaded = EntityType.create(horn.entityData().copy(), level).orElse(null);
        if (!(loaded instanceof DragonShifterEntity shifter) || !shifter.isAlive()
                || !Objects.equals(horn.entityUuid(), shifter.getUUID())
                || !horn.entityType().equals(BuiltInRegistries.ENTITY_TYPE.getKey(shifter.getType()))) return InteractionResult.FAIL;
        for (ServerLevel dimension : level.getServer().getAllLevels()) {
            if (dimension.getEntity(shifter.getUUID()) != null || find(dimension, shifter.getCrystalId()) != null)
                return InteractionResult.FAIL;
        }
        Vec3 target = Vec3.atBottomCenterOf(context.getClickedPos().above());
        shifter.moveTo(target.x, target.y, target.z, 180 + context.getHorizontalDirection().toYRot(), 0);
        shifter.setDeltaMovement(Vec3.ZERO);
        if (!canPlace(shifter, level, target) || !level.addFreshEntity(shifter)) return InteractionResult.FAIL;
        stack.remove(IafDataComponents.DRAGON_HORN.get());
        return InteractionResult.CONSUME;
    }

    static InteractionResult bind(DragonShifterEntity shifter, ItemStack stack) {
        if (SummoningCrystalItem.hasDragon(stack)) return InteractionResult.PASS;
        if (!(shifter.level() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        shifter.setCrystalBound(true);
        track(level, shifter);
        CompoundTag data = new CompoundTag();
        CompoundTag dragon = new CompoundTag();
        dragon.putUUID("DragonUUID", shifter.getCrystalId());
        if (shifter.hasCustomName()) dragon.putString("CustomName", shifter.getCustomName().getString());
        data.put("Dragon", dragon);
        stack.set(IafDataComponents.CRYSTAL_DRAGON_DATA.get(), data);
        shifter.playSound(SoundEvents.BOTTLE_FILL_DRAGONBREATH, 1, 1);
        return InteractionResult.CONSUME;
    }

    public static boolean summon(DragonShifterEntity shifter, ServerPlayer player, InteractionHand hand, ItemStack crystal,
                                 ServerLevel destination, BlockPos target, float yaw) {
        UUID id = shifter.getCrystalId();
        Vec3 pos = Vec3.atBottomCenterOf(target);
        if (!shifter.isAlive() || !shifter.isCrystalBound() || !shifter.isTame()
                || !player.getUUID().equals(shifter.getOwnerUUID()) || !id.equals(DragonSummoning.boundDragon(crystal))
                || !crystal.is(shifter.getShifterColor().getType().getCrystalItem())
                || shifter.isPassenger() || shifter.isVehicle() || !canPlace(shifter, destination, pos)) return false;

        DragonShifterEntity summoned = shifter;
        if (shifter.level() == destination) {
            shifter.teleportTo(pos.x, pos.y, pos.z);
            shifter.setYRot(yaw);
        } else {
            if (!CommonHooks.onTravelToDimension(shifter, destination.dimension())
                    || !(shifter.getType().create(destination) instanceof DragonShifterEntity replacement)) return false;
            replacement.restoreFrom(shifter);
            replacement.moveTo(pos.x, pos.y, pos.z, yaw, 0);
            if (!destination.addFreshEntity(replacement)) return false;
            shifter.remove(Entity.RemovalReason.CHANGED_DIMENSION);
            shifter.dropLeash(true, false);
            summoned = replacement;
        }
        summoned.setCrystalBound(false);
        summoned.setDeltaMovement(Vec3.ZERO);
        untrack(destination, summoned);
        for (ServerLevel level : player.server.getAllLevels()) DragonPosWorldData.get(level).removeDragon(id);
        crystal.remove(IafDataComponents.CRYSTAL_DRAGON_DATA.get());
        player.playSound(SoundEvents.ENDERMAN_TELEPORT, 1, 1);
        player.playSound(SoundEvents.GLASS_BREAK, 1, 1);
        player.swing(hand, true);
        player.displayClientMessage(Component.translatable("message.iceandfire.dragonTeleport"), true);
        return true;
    }

    private static boolean canPlace(DragonShifterEntity shifter, ServerLevel level, Vec3 pos) {
        AABB bounds = shifter.getDimensions(shifter.getPose()).makeBoundingBox(pos);
        return !level.isOutsideBuildHeight(BlockPos.containing(pos))
                && level.getWorldBorder().isWithinBounds(bounds) && level.noCollision(shifter, bounds);
    }

    @Nullable
    public static Entity find(ServerLevel level, UUID id) {
        Entity entity = level.getEntity(id);
        if (entity != null) return entity;
        Map<UUID, DragonShifterEntity> shifters = BOUND_SHIFTERS.get(level);
        DragonShifterEntity shifter = shifters == null ? null : shifters.get(id);
        return shifter != null && level.getEntity(shifter.getUUID()) == shifter ? shifter : null;
    }

    static void rememberPosition(DragonShifterEntity shifter) {
        if (shifter.isAlive() && shifter.isCrystalBound() && shifter.level() instanceof ServerLevel level)
            DragonPosWorldData.get(level).addDragon(shifter.getCrystalId(), shifter.blockPosition());
    }

    private static void track(ServerLevel level, DragonShifterEntity shifter) {
        BOUND_SHIFTERS.computeIfAbsent(level, key -> new HashMap<>()).put(shifter.getCrystalId(), shifter);
        rememberPosition(shifter);
    }

    private static void untrack(ServerLevel level, DragonShifterEntity shifter) {
        UUID id = shifter.getCrystalId();
        Map<UUID, DragonShifterEntity> shifters = BOUND_SHIFTERS.get(level);
        if (shifters == null || !shifters.remove(id, shifter)) return;
        Entity current = level.getEntity(id);
        // Transforming back spawns the dragon before it removes the shifter.
        if (current == null || current == shifter) DragonPosWorldData.get(level).removeDragon(id);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void joined(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof DragonShifterEntity shifter
                && shifter.isAlive() && shifter.isCrystalBound()) track(level, shifter);
    }

    @SubscribeEvent
    public static void left(EntityLeaveLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof DragonShifterEntity shifter)
                || !shifter.isCrystalBound()) return;
        untrack(level, shifter);
        if (shifter.getRemovalReason() == Entity.RemovalReason.UNLOADED_TO_CHUNK) {
            DragonPosWorldData.get(level).addDragon(shifter.getCrystalId(), shifter.blockPosition());
        }
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        BOUND_SHIFTERS.keySet().removeIf(level -> level.getServer() == event.getServer());
    }
}
