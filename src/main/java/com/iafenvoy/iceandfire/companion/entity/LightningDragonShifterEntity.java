package com.iafenvoy.iceandfire.companion.entity;

import com.iafenvoy.iceandfire.data.DragonColor;
import com.iafenvoy.iceandfire.registry.IafDragonColors;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

public final class LightningDragonShifterEntity extends DragonShifterEntity {
    public LightningDragonShifterEntity(EntityType<? extends LightningDragonShifterEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected DragonColor defaultColor() {
        return IafDragonColors.ELECTRIC;
    }
}
