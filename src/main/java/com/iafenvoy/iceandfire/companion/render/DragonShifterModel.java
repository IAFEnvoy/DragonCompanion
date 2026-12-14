package com.iafenvoy.iceandfire.companion.render;

import com.iafenvoy.iceandfire.companion.DragonCompanion;
import com.iafenvoy.iceandfire.companion.animation.DragonShifter;
import com.iafenvoy.iceandfire.data.DragonType;
import com.iafenvoy.iceandfire.registry.IafDragonTypes;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;

public class DragonShifterModel<T extends LivingEntity & DragonShifter> extends GeoModel<T> {
    private static final ResourceLocation MODEL = resource("geo/dragon_shifter.geo.json");
    private static final ResourceLocation FIRE_SKIN = resource("textures/entity/dragon_shifter/fire_dragon_girl.png");
    private static final ResourceLocation ICE_SKIN = resource("textures/entity/dragon_shifter/ice_dragon_girl.png");
    private static final ResourceLocation LIGHTNING_SKIN = resource("textures/entity/dragon_shifter/lightning_dragon_girl.png");
    private static final ResourceLocation ANIMATIONS = resource("animations/dragon_shifter.animation.json");

    public DragonShifterModel(EntityModelSet models) {
    }

    private static ResourceLocation resource(String path) {
        return ResourceLocation.fromNamespaceAndPath(DragonCompanion.MOD_ID, path);
    }

    @Override
    public ResourceLocation getModelResource(T entity) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(T entity) {
        DragonType type = entity.getShifterColor().getType();
        if (type == IafDragonTypes.ICE) return ICE_SKIN;
        if (type == IafDragonTypes.LIGHTNING) return LIGHTNING_SKIN;
        return FIRE_SKIN;
    }

    @Override
    public ResourceLocation getAnimationResource(T entity) {
        return ANIMATIONS;
    }

    @Override
    public void setCustomAnimations(T entity, long instanceId, AnimationState<T> state) {
        DragonShifter.Posture posture = entity.getShifterPosture();
        if (posture == DragonShifter.Posture.SLEEPING) return;

        EntityModelData view = state.getData(DataTickets.ENTITY_MODEL_DATA);
        if (view == null) return;

        GeoBone head = this.getAnimationProcessor().getBone("Head");
        if (head == null) return;

        float pitch = Mth.clamp(view.headPitch(), -50F, 50F) * Mth.DEG_TO_RAD;
        if (posture == DragonShifter.Posture.SITTING) {
            if (entity.isBreathing()) {
                head.setRotX(head.getRotX() + pitch);
            }
            return;
        }
        float yaw = Mth.clamp(view.netHeadYaw(), -60F, 60F) * Mth.DEG_TO_RAD;
        head.setRotX(head.getRotX() + pitch);
        head.setRotY(head.getRotY() + yaw);
    }
}
