package com.iafenvoy.iceandfire.companion.registry;

import com.iafenvoy.iceandfire.companion.DragonCompanion;
import com.iafenvoy.iceandfire.companion.screen.DragonShifterMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class DCMenus {
    public static final DeferredRegister<MenuType<?>> REGISTRY = DeferredRegister.create(Registries.MENU, DragonCompanion.MOD_ID);
    public static final DeferredHolder<MenuType<?>, MenuType<DragonShifterMenu>> DRAGON_SHIFTER =
            REGISTRY.register("dragon_shifter", () -> IMenuTypeExtension.create(DragonShifterMenu::new));
}
