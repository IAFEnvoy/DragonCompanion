package com.iafenvoy.iceandfire.companion.animation;

import com.iafenvoy.iceandfire.data.DragonColor;
import com.iafenvoy.iceandfire.registry.IafDragonColors;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.animation.PlayState;

public interface DragonShifter extends GeoEntity {
    enum Posture {
        STANDING, SLEEPING, SITTING
    }

    RawAnimation TAIL_SWAY = RawAnimation.begin().thenLoop("animation.dragon_shifter.tail_sway");
    RawAnimation SLEEP = RawAnimation.begin().thenLoop("animation.dragon_shifter.sleep");
    RawAnimation SIT = RawAnimation.begin().thenLoop("animation.dragon_shifter.sit_idle");
    RawAnimation BREATHE_FACE = RawAnimation.begin().thenLoop("animation.dragon_shifter.breath_face");
    RawAnimation SEATED_BREATH_BODY = RawAnimation.begin().thenLoop("animation.dragon_shifter.sit_breath_body");

    /**
     * The entity supplies its current, client-visible posture.
     */
    Posture getShifterPosture();

    boolean isBreathing();

    default DragonColor getShifterColor() {
        return IafDragonColors.RED;
    }

    default boolean isMale() {
        return true;
    }

    @Override
    default void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "posture", 4, state -> switch (this.getShifterPosture()) {
            case SLEEPING -> state.setAndContinue(SLEEP);
            case SITTING -> state.setAndContinue(this.isBreathing() ? SEATED_BREATH_BODY : SIT);
            case STANDING -> state.setAndContinue(TAIL_SWAY);
        }));
        controllers.add(new AnimationController<>(this, "breath_face", 0, state -> {
            if (this.isBreathing()) return state.setAndContinue(BREATHE_FACE);
            state.resetCurrentAnimation();
            return PlayState.STOP;
        }));
    }
}
