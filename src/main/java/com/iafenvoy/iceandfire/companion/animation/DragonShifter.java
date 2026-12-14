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

    RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.dragon_shifter.idle");
    RawAnimation WALK = RawAnimation.begin().thenLoop("animation.dragon_shifter.walk");
    RawAnimation SLEEP = RawAnimation.begin().thenLoop("animation.dragon_shifter.sleep");
    RawAnimation SIT = RawAnimation.begin().thenLoop("animation.dragon_shifter.sit_idle");
    RawAnimation BREATHE_FACE = RawAnimation.begin().thenLoop("animation.dragon_shifter.breath_face");
    RawAnimation SEATED_BREATH_BODY = RawAnimation.begin().thenLoop("animation.dragon_shifter.sit_breath_body");
    RawAnimation SWING = RawAnimation.begin().thenPlay("animation.dragon_shifter.swing_hand");
    RawAnimation BLINK = RawAnimation.begin().thenLoop("animation.dragon_shifter.blink");

    /**
     * The entity supplies its current, client-visible posture.
     */
    Posture getShifterPosture();

    boolean isBreathing();

    default boolean isSwingingArm() {
        return false;
    }

    default DragonColor getShifterColor() {
        return IafDragonColors.RED;
    }

    default boolean isMale() {
        return true;
    }

    @Override
    default void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "posture", 12, state -> switch (this.getShifterPosture()) {
            case SLEEPING -> state.setAndContinue(SLEEP);
            case SITTING -> state.setAndContinue(this.isBreathing() ? SEATED_BREATH_BODY : SIT);
            case STANDING -> state.setAndContinue(state.isMoving() ? WALK : IDLE);
        }));
        controllers.add(new AnimationController<>(this, "attack", 2, state -> {
            if (this.getShifterPosture() == Posture.STANDING && this.isSwingingArm()) {
                return state.setAndContinue(SWING);
            }
            state.resetCurrentAnimation();
            return PlayState.STOP;
        }));
        controllers.add(new AnimationController<>(this, "blink", 0, state -> {
            if (this.getShifterPosture() == Posture.SLEEPING) {
                state.resetCurrentAnimation();
                return PlayState.STOP;
            }
            return state.setAndContinue(BLINK);
        }));
        controllers.add(new AnimationController<>(this, "breath_face", 0, state -> {
            if (this.isBreathing()) return state.setAndContinue(BREATHE_FACE);
            state.resetCurrentAnimation();
            return PlayState.STOP;
        }));
    }
}
