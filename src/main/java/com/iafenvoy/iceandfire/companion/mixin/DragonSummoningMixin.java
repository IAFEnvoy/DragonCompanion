package com.iafenvoy.iceandfire.companion.mixin;

import com.iafenvoy.iceandfire.companion.entity.DragonShifterEntity;
import com.iafenvoy.iceandfire.companion.entity.DragonShifterTravel;
import com.iafenvoy.iceandfire.world.DragonSummoning;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

@Mixin(DragonSummoning.class)
public abstract class DragonSummoningMixin {
    @Redirect(method = {"request", "tick"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;getEntity(Ljava/util/UUID;)Lnet/minecraft/world/entity/Entity;"))
    private static Entity dragoncompanion$findShifter(ServerLevel level, UUID id) {
        return DragonShifterTravel.find(level, id);
    }

    @Inject(method = "summon", at = @At("HEAD"), cancellable = true)
    private static void dragoncompanion$summonShifter(ServerPlayer player, InteractionHand hand, ItemStack crystal,
                                                      Entity entity, ServerLevel destination, BlockPos target, float yaw,
                                                      CallbackInfoReturnable<Boolean> callback) {
        if (entity instanceof DragonShifterEntity shifter)
            callback.setReturnValue(DragonShifterTravel.summon(shifter, player, hand, crystal, destination, target, yaw));
    }
}
