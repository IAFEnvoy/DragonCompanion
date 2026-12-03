package com.iafenvoy.iceandfire.companion.registry;

import com.iafenvoy.iceandfire.companion.DragonCompanion;
import com.iafenvoy.iceandfire.registry.IafCreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@EventBusSubscriber
public final class DCItems {
    public static final DeferredRegister.Items REGISTRY = DeferredRegister.createItems(DragonCompanion.MOD_ID);
    public static final DeferredItem<Item> SHAPESHIFT_MEAL = REGISTRY.registerSimpleItem("shapeshift_meal");
    public static final DeferredItem<Item> RESTORATION_MEAL = REGISTRY.registerSimpleItem("restoration_meal");

    @SubscribeEvent
    public static void addCreativeItems(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == IafCreativeModeTabs.ITEMS.getKey()) {
            event.accept(SHAPESHIFT_MEAL);
            event.accept(RESTORATION_MEAL);
        }
    }
}
