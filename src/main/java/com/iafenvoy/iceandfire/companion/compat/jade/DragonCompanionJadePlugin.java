package com.iafenvoy.iceandfire.companion.compat.jade;

import com.iafenvoy.iceandfire.companion.entity.DragonShifterEntity;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

@WailaPlugin
public final class DragonCompanionJadePlugin implements IWailaPlugin {
    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerEntityDataProvider(DragonShifterProvider.INSTANCE, DragonShifterEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerEntityComponent(DragonShifterProvider.INSTANCE, DragonShifterEntity.class);
    }
}
