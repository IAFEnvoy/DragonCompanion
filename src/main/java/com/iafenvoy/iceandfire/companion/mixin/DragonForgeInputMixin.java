package com.iafenvoy.iceandfire.companion.mixin;

import com.iafenvoy.iceandfire.companion.entity.DragonShifterBreathGoal;
import com.iafenvoy.iceandfire.item.block.entity.DragonForgeInputBlockEntity;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DragonForgeInputBlockEntity.class)
public abstract class DragonForgeInputMixin {
    @Inject(method = "lureDragons", at = @At("TAIL"))
    private void dragoncompanion$lureShifters(CallbackInfo callback) {
        DragonForgeInputBlockEntity input = (DragonForgeInputBlockEntity) (Object) this;
        if (input.getLevel() instanceof ServerLevel level) DragonShifterBreathGoal.offerForge(input, level);
    }
}
