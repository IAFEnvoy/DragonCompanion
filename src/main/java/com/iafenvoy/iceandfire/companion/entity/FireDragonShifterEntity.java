package com.iafenvoy.iceandfire.companion.entity;

import com.iafenvoy.iceandfire.data.DragonColor;
import com.iafenvoy.iceandfire.registry.IafDragonColors;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

public final class FireDragonShifterEntity extends DragonShifterEntity {
    public FireDragonShifterEntity(EntityType<? extends FireDragonShifterEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected DragonColor defaultColor() {
        return IafDragonColors.RED;
    }
}
