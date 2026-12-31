package dev.xylonity.knightlib.api.event.impl.client;

import dev.xylonity.knightlib.api.client.humanoid.KnightLibHumanoidAnimation;
import dev.xylonity.knightlib.api.event.KnightLibEvent;
import dev.xylonity.knightlib.client.humanoid.KnightLibHumanoidAnimations;

/**
 * Fired once during client setup to register the animations of players and other humanoids. They run in the order they are
 * registered
 */
public final class HumanoidAnimationRegistrationEvent extends KnightLibEvent {

    public void register(final KnightLibHumanoidAnimation animation) {
        KnightLibHumanoidAnimations.register(animation);
    }

    @Override
    public boolean isSticky() {
        return true;
    }

}