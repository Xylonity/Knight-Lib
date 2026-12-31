package dev.xylonity.knightlib.api.client.item;

import net.minecraft.util.Mth;

import java.util.List;

/**
 * Smooth path through the poses of a swing. Unlike {@link KnightLibWeaponMotion} it doesn't slow down at each pose and
 * it keeps the speed the weapon already had, so heavy hits lerp properly. That also means every swing needs its own
 *
 * <pre>{@code
 * private static final List<KnightLibWeaponCurve.Key<Grip>> SLASH = List.of(
 *         new KnightLibWeaponCurve.Key<>(0.3F, WIND_UP),
 *         new KnightLibWeaponCurve.Key<>(0.5F, HIT),
 *         new KnightLibWeaponCurve.Key<>(1, REST)
 * );
 *
 * /// From a weapon at rest
 * new KnightLibWeaponCurve<>(SLASH, true, REST, REST, 1);
 * /// From the middle of another swing
 * new KnightLibWeaponCurve<>(SLASH, true, last.at(time - 0.01F), last.at(time), 0.01F);
 * }</pre>
 */
public final class KnightLibWeaponCurve<T extends KnightLibWeaponPose<T>> {

    private final T from;

    // One more than the keys
    private final float[] times;
    
    private final float[][] values;
    private final float[][] speeds;

    /**
     * @param keys poses it goes through, staying in the last one
     * @param wide whether it may go a bit past the poses to keep the turns round instead of never passing any of them
     * @param poseBefore pose a moment before it starts, which gives the speed it comes with
     * @param poseFrom pose it starts from
     * @param elapsed time between before and from in the same unit as the keys
     */
    public KnightLibWeaponCurve(List<Key<T>> keys, boolean wide, T poseBefore, T poseFrom, float elapsed) {
        final int last = keys.size();
        this.from = poseFrom;
        this.times = new float[last + 1];
        this.values = new float[last + 1][];
        this.values[0] = poseFrom.values();
        for (int i = 1; i <= last; i++) {
            times[i] = keys.get(i - 1).time();
            values[i] = keys.get(i - 1).pose().values();
            if (times[i] <= times[i - 1]) {
                throw new IllegalArgumentException("[KnightLib] The poses of a weapon curve must be in order and after its start");
            }

        }

        final int parts = values[0].length;
        this.speeds = new float[last + 1][parts];
        final float[] old = poseBefore.values();
        for (int part = 0; part < parts; part++) {
            speeds[0][part] = elapsed > 0 ? (values[0][part] - old[part]) / elapsed : 0;
        }

        // Each speed depends on the next one which is left here till it's known
        final float[] carry = new float[last + 1];
        for (int i = 1; i < last; i++) {
            final T pose = keys.get(i - 1).pose();
            if (pose.equals(keys.get(i).pose()) || i > 1 && pose.equals(keys.get(i - 2).pose())) {
                continue;
            }

            final float in = 1 / (times[i] - times[i - 1]);
            final float out = 1 / (times[i + 1] - times[i]);
            final float scale = 1 / (2 * (in + out) - in * carry[i - 1]);
            carry[i] = wide ? out * scale : 0;
            for (int part = 0; part < parts; part++) {
                final float to = (values[i][part] - values[i - 1][part]) * in;
                final float next = (values[i + 1][part] - values[i][part]) * out;
                if (wide) {
                    speeds[i][part] = (3 * (to * in + next * out) - in * speeds[i - 1][part]) * scale;
                }
                else if (to * next > 0) {
                    speeds[i][part] = 2 * to * next / (to + next);
                }

            }

        }

        for (int i = last - 1; i > 0; i--) {
            for (int part = 0; part < parts; part++) {
                speeds[i][part] -= carry[i] * speeds[i + 1][part];
            }

        }

    }

    public T at(float time) {
        int next = 1;
        while (next < times.length - 1 && times[next] < time) {
            next++;
        }

        final float length = times[next] - times[next - 1];
        final float step = Mth.clamp((time - times[next - 1]) / length, 0, 1);
        final float ease = step * step * (3 - 2 * step);
        final float[] blended = new float[values[0].length];
        for (int part = 0; part < blended.length; part++) {
            blended[part] = Mth.lerp(ease, values[next - 1][part], values[next][part]) + length * step * (1 - step) * (speeds[next - 1][part] * (1 - step) - speeds[next][part] * step);
        }

        return from.of(blended);
    }

    public record Key<T extends KnightLibWeaponPose<T>>(
            float time,
            T pose
    ) {

    }

}
