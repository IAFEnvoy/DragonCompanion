package com.iafenvoy.iceandfire.companion.registry;

import com.iafenvoy.iceandfire.companion.DragonCompanion;
import com.iafenvoy.iceandfire.companion.entity.DragonShifterEntity;
import com.iafenvoy.iceandfire.companion.entity.FireDragonShifterEntity;
import com.iafenvoy.iceandfire.companion.entity.IceDragonShifterEntity;
import com.iafenvoy.iceandfire.companion.entity.LightningDragonShifterEntity;
import com.iafenvoy.iceandfire.entity.DragonBaseEntity;
import com.iafenvoy.iceandfire.registry.IafDragonTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Optional;

public final class DCEntities {
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, DragonCompanion.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<FireDragonShifterEntity>> FIRE = register("fire_dragon_shifter", FireDragonShifterEntity::new);
    public static final DeferredHolder<EntityType<?>, EntityType<IceDragonShifterEntity>> ICE = register("ice_dragon_shifter", IceDragonShifterEntity::new);
    public static final DeferredHolder<EntityType<?>, EntityType<LightningDragonShifterEntity>> LIGHTNING = register("lightning_dragon_shifter", LightningDragonShifterEntity::new);

    private DCEntities() {
    }

    private static <T extends DragonShifterEntity> DeferredHolder<EntityType<?>, EntityType<T>> register(String name, EntityType.EntityFactory<T> factory) {
        return TYPES.register(name, id -> EntityType.Builder.of(factory, MobCategory.CREATURE)
                .sized(1F / 3F, 1F).eyeHeight(0.9F).clientTrackingRange(10).build(id.toString()));
    }

    public static void register(IEventBus bus) {
        TYPES.register(bus);
        bus.addListener(DCEntities::registerAttributes);
    }

    private static void registerAttributes(EntityAttributeCreationEvent event) {
        AttributeSupplier attributes = DragonShifterEntity.createAttributes().build();
        event.put(FIRE.get(), attributes);
        event.put(ICE.get(), attributes);
        event.put(LIGHTNING.get(), attributes);
    }

    /**
     * Prepares an unspawned shifter with its own UUID. The caller controls the world transition.
     */
    public static Optional<DragonShifterEntity> prepareFromDragon(DragonBaseEntity dragon) {
        if (!(dragon.level() instanceof ServerLevel level)) return Optional.empty();
        EntityType<? extends DragonShifterEntity> type;
        if (dragon.dragonType == IafDragonTypes.FIRE) type = FIRE.get();
        else if (dragon.dragonType == IafDragonTypes.ICE) type = ICE.get();
        else if (dragon.dragonType == IafDragonTypes.LIGHTNING) type = LIGHTNING.get();
        else return Optional.empty();

        DragonShifterEntity shifter = type.create(level);
        if (shifter == null || !shifter.captureOriginalDragon(dragon)) return Optional.empty();
        shifter.moveTo(dragon.getX(), dragon.getY(), dragon.getZ(), dragon.getYRot(), dragon.getXRot());
        shifter.setCustomName(dragon.getCustomName());
        shifter.setCustomNameVisible(dragon.isCustomNameVisible());
        return Optional.of(shifter);
    }
}
