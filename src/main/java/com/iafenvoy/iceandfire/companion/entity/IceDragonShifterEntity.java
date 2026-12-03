package com.iafenvoy.iceandfire.companion.entity;

import com.iafenvoy.iceandfire.data.DragonColor;
import com.iafenvoy.iceandfire.registry.IafDragonColors;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

public final class IceDragonShifterEntity extends DragonShifterEntity {
    public IceDragonShifterEntity(EntityType<? extends IceDragonShifterEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected DragonColor defaultColor() {
        return IafDragonColors.BLUE;
    }
}
