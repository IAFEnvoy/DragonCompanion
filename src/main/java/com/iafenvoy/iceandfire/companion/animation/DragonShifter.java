package com.iafenvoy.iceandfire.companion.animation;

import com.iafenvoy.iceandfire.data.DragonColor;
import com.iafenvoy.iceandfire.registry.IafDragonColors;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

public interface DragonShifter extends GeoEntity {
    enum Posture {STANDING, SLEEPING, SITTING, SEATED_BREATH}

    RawAnimation TAIL_SWAY = RawAnimation.begin().thenLoop("animation.dragon_shifter.tail_sway");
    RawAnimation SLEEP = RawAnimation.begin().thenLoop("animation.dragon_shifter.sleep");
    RawAnimation SIT = RawAnimation.begin().thenLoop("animation.dragon_shifter.sit_idle");
    RawAnimation BREATHE = RawAnimation.begin().thenPlay("animation.dragon_shifter.sit_breath")
            .thenLoop("animation.dragon_shifter.sit_idle");

    /**
     * The entity supplies its current, client-visible posture.
     */
    Posture getShifterPosture();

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
            case SITTING -> state.setAndContinue(SIT);
            case SEATED_BREATH -> state.setAndContinue(BREATHE);
            case STANDING -> state.setAndContinue(TAIL_SWAY);
        }));
    }
}
