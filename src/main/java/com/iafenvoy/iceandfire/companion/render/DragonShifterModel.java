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
    private static final ResourceLocation MODEL_FEMALE = resource("geo/dragon_shifter_female.geo.json");
    private static final ResourceLocation FIRE_SKIN_FEMALE = resource("textures/entity/dragon_shifter/fire_dragon_female.png");
    private static final ResourceLocation ICE_SKIN_FEMALE = resource("textures/entity/dragon_shifter/ice_dragon_female.png");
    private static final ResourceLocation LIGHTNING_SKIN_FEMALE = resource("textures/entity/dragon_shifter/lightning_dragon_female.png");
    private static final ResourceLocation ANIMATIONS_FEMALE = resource("animations/dragon_shifter_female.animation.json");

    private static final ResourceLocation MODEL_MALE = resource("geo/dragon_shifter_male.geo.json");
    private static final ResourceLocation FIRE_SKIN_MALE = resource("textures/entity/dragon_shifter/fire_dragon_male.png");
    private static final ResourceLocation ICE_SKIN_MALE = resource("textures/entity/dragon_shifter/ice_dragon_male.png");
    private static final ResourceLocation LIGHTNING_SKIN_MALE = resource("textures/entity/dragon_shifter/lightning_dragon_male.png");
    private static final ResourceLocation ANIMATIONS_MALE = resource("animations/dragon_shifter_male.animation.json");

    public DragonShifterModel(EntityModelSet models) {
    }

    private static ResourceLocation resource(String path) {
        return ResourceLocation.fromNamespaceAndPath(DragonCompanion.MOD_ID, path);
    }

    @Override
    public ResourceLocation getModelResource(T entity) {
        return entity.isMale() ? MODEL_MALE : MODEL_FEMALE;
    }

    @Override
    public ResourceLocation getTextureResource(T entity) {
        DragonType type = entity.getShifterColor().getType();
        if (type == IafDragonTypes.ICE) return entity.isMale() ? ICE_SKIN_MALE : ICE_SKIN_FEMALE;
        if (type == IafDragonTypes.LIGHTNING) return entity.isMale() ? LIGHTNING_SKIN_MALE : LIGHTNING_SKIN_FEMALE;
        return entity.isMale() ? FIRE_SKIN_MALE : FIRE_SKIN_FEMALE;
    }

    @Override
    public ResourceLocation getAnimationResource(T entity) {
        return entity.isMale() ? ANIMATIONS_MALE : ANIMATIONS_FEMALE;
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
            head.setRotX(entity.isBreathing() ? pitch : 0F);
            return;
        }
        float yaw = Mth.clamp(view.netHeadYaw(), -60F, 60F) * Mth.DEG_TO_RAD;
        head.setRotX(head.getRotX() + pitch);
        head.setRotY(head.getRotY() + yaw);
    }
}
