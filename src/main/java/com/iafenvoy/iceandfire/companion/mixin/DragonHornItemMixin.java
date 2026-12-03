package com.iafenvoy.iceandfire.companion.mixin;

import com.iafenvoy.iceandfire.companion.entity.DragonShifterTravel;
import com.iafenvoy.iceandfire.item.DragonHornItem;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DragonHornItem.class)
public abstract class DragonHornItemMixin {
    @Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
    private void dragoncompanion$releaseShifter(UseOnContext context, CallbackInfoReturnable<InteractionResult> callback) {
        InteractionResult result = DragonShifterTravel.release(context);
        if (result != null) callback.setReturnValue(result);
    }
}
