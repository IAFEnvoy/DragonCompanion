package com.iafenvoy.iceandfire.companion.registry;

import com.iafenvoy.iceandfire.companion.entity.DragonShifterEntity;
import com.iafenvoy.iceandfire.companion.render.DragonShifterModel;
import com.iafenvoy.iceandfire.companion.screen.DragonShifterScreen;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

@EventBusSubscriber(Dist.CLIENT)
public final class DCRenderers {
    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(DCMenus.DRAGON_SHIFTER.get(), DragonShifterScreen::new);
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(DCEntities.FIRE.get(), DCRenderers::create);
        event.registerEntityRenderer(DCEntities.ICE.get(), DCRenderers::create);
        event.registerEntityRenderer(DCEntities.LIGHTNING.get(), DCRenderers::create);
    }

    private static <T extends DragonShifterEntity> GeoEntityRenderer<T> create(EntityRendererProvider.Context context) {
        // dragon_girl is ~38.6 model units tall vs 32 previously; 0.42F keeps in-world height consistent.
        return new GeoEntityRenderer<T>(context, new DragonShifterModel<>(context.getModelSet())).withScale(0.42F);
    }
}
