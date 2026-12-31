package dev.xylonity.knightlib.api.client.item;

import dev.xylonity.knightlib.api.util.KnightLibEasings;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Immutable swing of a weapon made of poses over time, each one with the easing used to get there. The time can be in
 * any unit (ticks, the progress of the swing...) as long as it always is the same one
 *
 * <pre>{@code
 * private static final KnightLibWeaponMotion<Grip> SLASH = KnightLibWeaponMotion.begin(2, EASE_OUT_QUAD, WIND_UP)
 *         .thenThrough(4, EASE_IN_QUAD, OVER_THE_HEAD, HIT)
 *         .thenRest(10, EASE_IN_OUT_QUAD);
 * }</pre>
 *
 * The pose it starts from and the resting one aren't part of the swing, they are given to
 * {@link #at(float, KnightLibWeaponPose, KnightLibWeaponPose)}.
 *
 * See {@link KnightLibWeaponTracks} to start each swing from wherever the last one was
 */
public record KnightLibWeaponMotion<T extends KnightLibWeaponPose<T>>(
        List<Key<T>> keys
) {

    public KnightLibWeaponMotion {
        keys = List.copyOf(keys);
        for (int i = 0; i < keys.size(); i++) {
            if (keys.get(i).time() <= (i == 0 ? 0 : keys.get(i - 1).time())) {
                throw new IllegalArgumentException("[KnightLib] The poses of a weapon motion must be in order and after its start");
            }
            if (keys.get(i).pose() == null && (i == 0 || i < keys.size() - 1)) {
                throw new IllegalArgumentException("[KnightLib] A weapon motion can only go back to its resting pose at the end");
            }

        }

    }

    /**
     * Starts a motion with the first pose it goes to
     */
    public static <T extends KnightLibWeaponPose<T>> KnightLibWeaponMotion<T> begin(float time, KnightLibEasings easing, T pose) {
        return new KnightLibWeaponMotion<>(List.of(new Key<>(time, easing, null, pose)));
    }

    public KnightLibWeaponMotion<T> then(float time, KnightLibEasings easing, T pose) {
        return append(new Key<>(time, easing, null, pose));
    }

    /**
     * Bends towards another pose on the way
     */
    public KnightLibWeaponMotion<T> thenThrough(float time, KnightLibEasings easing, T through, T pose) {
        return append(new Key<>(time, easing, through, pose));
    }

    /**
     * Goes back to the resting pose, which has to be the last step
     */
    public KnightLibWeaponMotion<T> thenRest(float time, KnightLibEasings easing) {
        return append(new Key<>(time, easing, null, null));
    }

    private KnightLibWeaponMotion<T> append(Key<T> key) {
        final List<Key<T>> appended = new ArrayList<>(keys);
        appended.add(key);
        return new KnightLibWeaponMotion<>(appended);
    }

    /**
     * Pose at that time
     */
    public T at(float time) {
        return at(time, keys.get(0).pose(), null);
    }

    /**
     * @param from where it was when this motion started
     * @param rest where it goes at the end, can change while the motion plays. The last pose holds if it's null
     */
    public T at(float time, T from, @Nullable T rest) {
        int next = 0;
        while (next < keys.size() - 1 && time >= keys.get(next).time()) {
            next++;
        }

        final Key<T> to = keys.get(next);
        final T lastPose = next == 0 ? from : keys.get(next - 1).pose();
        final T pose = to.pose() != null ? to.pose() : rest != null ? rest : lastPose;
        final float delta = to.easing().apply(progress(next, time));
        return to.through() == null ? lastPose.lerp(pose, delta) : lastPose.lerp(to.through(), delta).lerp(to.through().lerp(pose, delta), delta);
    }

    /**
     * How much of the motion there is
     */
    public float weight(float time) {
        final int last = keys.size() - 1;
        if (keys.get(last).pose() == null && time >= keys.get(last - 1).time()) {
            return 1 - keys.get(last).easing().apply(progress(last, time));
        }

        return keys.get(0).easing().apply(progress(0, time));
    }

    private float progress(int key, float time) {
        return Mth.clamp(Mth.inverseLerp(time, key == 0 ? 0 : keys.get(key - 1).time(), keys.get(key).time()), 0, 1);
    }

    public record Key<T extends KnightLibWeaponPose<T>>(
            float time,
            KnightLibEasings easing,
            @Nullable T through,
            @Nullable T pose
    ) {

    }

}
