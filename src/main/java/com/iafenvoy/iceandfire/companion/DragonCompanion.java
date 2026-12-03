package com.iafenvoy.iceandfire.companion;

import com.iafenvoy.iceandfire.companion.registry.DCEntities;
import com.iafenvoy.iceandfire.companion.registry.DCItems;
import com.iafenvoy.iceandfire.companion.registry.DCMenus;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

@Mod(DragonCompanion.MOD_ID)
public class DragonCompanion {
    public static final String MOD_ID = "dragon_companion";
    public static final Logger LOGGER = LogUtils.getLogger();

    public DragonCompanion(IEventBus bus) {
        DCEntities.REGISTRY.register(bus);
        DCItems.REGISTRY.register(bus);
        DCMenus.REGISTRY.register(bus);
    }
}
