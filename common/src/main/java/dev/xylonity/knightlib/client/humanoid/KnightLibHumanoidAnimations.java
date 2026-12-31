package dev.xylonity.knightlib.client.humanoid;

import dev.xylonity.knightlib.api.client.humanoid.KnightLibHumanoidAnimation;
import org.jetbrains.annotations.ApiStatus;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Every registered {@link KnightLibHumanoidAnimation}
 */
@ApiStatus.Internal
public final class KnightLibHumanoidAnimations {

    private static final List<KnightLibHumanoidAnimation> ANIMATIONS = new CopyOnWriteArrayList<>();

    public static void register(KnightLibHumanoidAnimation animation) {
        ANIMATIONS.add(Objects.requireNonNull(animation, "animation"));
    }

    public static List<KnightLibHumanoidAnimation> all() {
        return ANIMATIONS;
    }

}