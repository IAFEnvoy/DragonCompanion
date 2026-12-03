package com.iafenvoy.iceandfire.companion.registry.tag;

import com.iafenvoy.iceandfire.companion.DragonCompanion;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

public final class DCItemTags {
    public static final TagKey<Item> SHAPESHIFT_ITEMS = create("shapeshift_items");
    public static final TagKey<Item> RESTORATION_ITEMS = create("restoration_items");

    private static TagKey<Item> create(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(DragonCompanion.MOD_ID, path));
    }
}
