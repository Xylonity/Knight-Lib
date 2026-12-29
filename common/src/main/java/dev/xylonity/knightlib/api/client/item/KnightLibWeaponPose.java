package dev.xylonity.knightlib.api.client.item;

import net.minecraft.util.Mth;

/**
 * Pose of a weapon at some point of a swing. Each weapon decides what its own numbers mean (offsets, angles, etc) and
 * how to apply them, so this only has to know how to blend them
 *
 * <pre>{@code
 * private record Grip(
 *      float x,
 *      float y,
 *      float pitch
 * ) implements KnightLibWeaponPose<Grip> {
 *
 *     @Override
 *     public float[] values() {
 *         return new float[] { x, y, pitch };
 *     }
 *
 *     @Override
 *     public Grip of(float[] values) {
 *         return new Grip(values[0], values[1], values[2]);
 *     }
 *
 * }
 * }</pre>
 */
public interface KnightLibWeaponPose<T extends KnightLibWeaponPose<T>> {

    /**
     * Every number that blends
     */
    float[] values();

    /**
     * Another pose with these numbers in the same order as {@link #values()}
     */
    T of(float[] values);

    default T lerp(T to, float delta) {
        final float[] start = values();
        final float[] end = to.values();
        final float[] blended = new float[start.length];
        for (int i = 0; i < start.length; i++) {
            blended[i] = Mth.lerp(delta, start[i], end[i]);
        }

        return of(blended);
    }

}