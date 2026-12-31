package dev.xylonity.knightlib.api.client.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Remembers where each hand of each entity was so a swing that starts before the last one is over goes on from there
 * instead of tping. First and third person need one each
 */
public final class KnightLibWeaponTracks<T extends KnightLibWeaponPose<T>> {

    private final Map<LivingEntity, List<Track<T>>> tracks = new WeakHashMap<>();

    private final T rest;

    /**
     * @param restPose pose till the first swing
     */
    public KnightLibWeaponTracks(T restPose) {
        this.rest = restPose;
    }

    public Track<T> get(LivingEntity entity, InteractionHand hand) {
        return tracks.computeIfAbsent(entity, key -> List.of(new Track<>(rest), new Track<>(rest))).get(hand.ordinal());
    }

    public static final class Track<T extends KnightLibWeaponPose<T>> {

        private float progress = 1;

        private T from;
        private T pose;

        private Track(T restPose) {
            this.from = restPose;
            this.pose = restPose;
        }

        /**
         * Call this each frame before {@link #from()}
         *
         * Returns whether another swing has started since the last call
         */
        public boolean update(float progress) {
            final boolean started = progress < this.progress;
            this.progress = progress;
            if (started) {
                from = pose;
            }

            return started;
        }

        /**
         * Where it was when the swing started
         */
        public T from() {
            return from;
        }

        /**
         * Where it is in this frame
         */
        public T moveTo(T pose) {
            this.pose = pose;
            return pose;
        }

    }

}
