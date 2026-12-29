package dev.xylonity.knightlib.api.client.humanoid;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.xylonity.knightlib.api.event.impl.client.HumanoidAnimationRegistrationEvent;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;

/**
 * Moves the body of players and any other humanoid from code. Register it in {@link HumanoidAnimationRegistrationEvent}
 *
 * <pre>{@code
 * event.register((model, entity, partialTick) -> {
 *      if (entity.getVehicle() instanceof HalfLifeCopiumEntity) {
 *          model.body.xRot = 0.6f;
 *      }
 *
 *  }
 *
 *);
 * }</pre>
 *
 * note: Called every frame of every humanoid, so it must leave early if there's nothing to do
 */
@FunctionalInterface
public interface KnightLibHumanoidAnimation {

    /**
     * Poses the model on top of vanilla's pose, so anything linked to it (armor, parrots, etc.) follows its mutations.
     * Entities share their model, so KnightLib undoes every change made here before the next one uses it. Not called
     * for the arms in first person
     */
    void pose(HumanoidModel<?> model, LivingEntity entity, float partialTick);

    /**
     * Degrees to turn the whole body by, on top of where vanilla faces it
     */
    default float bodyYaw(LivingEntity entity, float partialTick) {
        return 0;
    }

    /**
     * Moves the whole body with the pose at its feet.
     * Everything pushed here has to be popped too
     */
    default void transformBody(PoseStack poseStack, LivingEntity entity, float partialTick) {
        ;;
    }

}
