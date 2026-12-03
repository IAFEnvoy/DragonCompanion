package com.iafenvoy.iceandfire.companion.render;

import com.iafenvoy.iceandfire.companion.DragonCompanion;
import com.iafenvoy.iceandfire.companion.animation.DragonShifter;
import com.iafenvoy.iceandfire.data.DragonColor;
import com.iafenvoy.iceandfire.data.DragonType;
import com.iafenvoy.iceandfire.registry.IafDragonTypes;
import net.minecraft.Util;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.animation.AnimationProcessor;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;
import software.bernie.geckolib.util.RenderUtil;

import java.util.function.BiFunction;

public class DragonShifterModel<T extends LivingEntity & DragonShifter> extends GeoModel<T> {
    private static final ResourceLocation MODEL = resource("geo/dragon_shifter.geo.json");
    private static final BiFunction<DragonColor, Boolean, ResourceLocation> SKINS = Util.memoize((color, male) -> resource("textures/entity/dragon_shifter/" + color.getName() + (male ? "_male.png" : "_female.png")));
    private static final ResourceLocation ANIMATIONS = resource("animations/dragon_shifter.animation.json");
    private final ModelPart playerRoot;
    private final PlayerModel<T> player;

    public DragonShifterModel(EntityModelSet models) {
        this.playerRoot = models.bakeLayer(ModelLayers.PLAYER);
        this.player = new PlayerModel<>(this.playerRoot, false);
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
        return SKINS.apply(entity.getShifterColor(), entity.isMale());
    }

    @Override
    public ResourceLocation getAnimationResource(T entity) {
        return ANIMATIONS;
    }

    @Override
    public void setCustomAnimations(T entity, long instanceId, AnimationState<T> state) {
        DragonType type = entity.getShifterColor().getType();
        AnimationProcessor<T> bones = this.getAnimationProcessor();
        bones.getBone("fire_horns").setHidden(type != IafDragonTypes.FIRE);
        bones.getBone("ice_horns").setHidden(type != IafDragonTypes.ICE);
        bones.getBone("lightning_horns").setHidden(type != IafDragonTypes.LIGHTNING);

        DragonShifter.Posture posture = entity.getShifterPosture();
        if (posture == DragonShifter.Posture.SLEEPING) return;
        EntityModelData view = state.getData(DataTickets.ENTITY_MODEL_DATA);
        if (posture == DragonShifter.Posture.SITTING) {
            if (entity.isBreathing()) {
                GeoBone head = bones.getBone("head");
                head.setRotX(head.getRotX() + Mth.clamp(view.headPitch(), -50F, 50F) * Mth.DEG_TO_RAD);
            }
            return;
        }
        float partial = state.getPartialTick();
        float stride = state.getLimbSwing();
        float speed = state.getLimbSwingAmount();
        this.playerRoot.getAllParts().forEach(ModelPart::resetPose);
        this.player.riding = view.isSitting();
        this.player.young = view.isChild();
        this.player.crouching = entity.isCrouching();
        this.player.attackTime = entity.getAttackAnim(partial);
        this.player.rightArmPose = HumanoidModel.ArmPose.EMPTY;
        this.player.leftArmPose = HumanoidModel.ArmPose.EMPTY;
        this.player.prepareMobModel(entity, stride, speed, partial);
        this.player.setupAnim(entity, stride, speed, entity.tickCount + partial, -view.netHeadYaw(), -view.headPitch());

        this.copyPart("head", this.player.head);
        this.copyPart("body", this.player.body);
        this.copyPart("right_arm", this.player.rightArm);
        this.copyPart("left_arm", this.player.leftArm);
        this.copyPart("right_leg", this.player.rightLeg);
        this.copyPart("left_leg", this.player.leftLeg);
    }

    private void copyPart(String name, ModelPart part) {
        GeoBone bone = this.getAnimationProcessor().getBone(name);
        PartPose rest = part.getInitialPose();
        RenderUtil.matchModelPartRot(part, bone);
        RenderUtil.matchModelPartScale(part, bone);
        bone.updatePosition(part.x - rest.x, rest.y - part.y, part.z - rest.z);
    }
}
