package dev.xylonity.knightlib.client.humanoid;

import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/**
 * Humanoid model moved by {@link KnightLibHumanoidAnimations}
 */
@ApiStatus.Internal
public interface KnightLibAnimatedHumanoid {

    /**
     * From where vanilla renders what hangs from the torso to where the torso is now, or null if no animation moved it
     */
    @Nullable
    Matrix4f knightlib$torsoOffset();

}
