package com.iafenvoy.iceandfire.companion.registry;

import com.iafenvoy.iceandfire.companion.DragonCompanion;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class DCItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(DragonCompanion.MOD_ID);
    public static final DeferredItem<Item> SHAPESHIFT_MEAL = ITEMS.registerSimpleItem("shapeshift_meal");
    public static final DeferredItem<Item> RESTORATION_MEAL = ITEMS.registerSimpleItem("restoration_meal");
    public static final TagKey<Item> SHAPESHIFT_ITEMS = tag("shapeshift_items");
    public static final TagKey<Item> RESTORATION_ITEMS = tag("restoration_items");

    private DCItems() {
    }

    private static TagKey<Item> tag(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(DragonCompanion.MOD_ID, path));
    }

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
        bus.addListener(DCItems::addCreativeItems);
    }

    private static void addCreativeItems(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            event.accept(SHAPESHIFT_MEAL);
            event.accept(RESTORATION_MEAL);
        }
    }
}
