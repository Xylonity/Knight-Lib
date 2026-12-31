package dev.xylonity.knightlib.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.xylonity.knightlib.api.client.humanoid.KnightLibHumanoidAnimation;
import dev.xylonity.knightlib.client.humanoid.KnightLibAnimatedHumanoid;
import dev.xylonity.knightlib.client.humanoid.KnightLibHumanoidAnimations;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.client.renderer.entity.layers.ElytraLayer;
import net.minecraft.client.renderer.entity.layers.ParrotOnShoulderLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Moves the whole body for {@link KnightLibHumanoidAnimation}
 */
@Mixin(value = LivingEntityRenderer.class, priority = 500)
public abstract class LivingEntityRendererAnimationMixin {

    @Unique
    private static final String KNIGHTLIB$RENDER = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V";
    @Unique
    private static final String KNIGHTLIB$SETUP_ROTATIONS = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;setupRotations(Lnet/minecraft/world/entity/LivingEntity;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V";
    @Unique
    private static final String KNIGHTLIB$RENDER_LAYER = "Lnet/minecraft/client/renderer/entity/layers/RenderLayer;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/Entity;FFFFFF)V";

    @Shadow
    protected EntityModel<?> model;

    @Unique
    private RenderLayer<?, ?> knightlib$layer;

    @Inject(method = KNIGHTLIB$RENDER, at = @At(value = "INVOKE", target = KNIGHTLIB$SETUP_ROTATIONS), require = 0)
    private void knightlib$turnBody(LivingEntity entity, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {
        // In bed it faces the pillow
        if (!(model instanceof HumanoidModel<?>) || entity.hasPose(Pose.SLEEPING)) {
            return;
        }

        float yaw = 0;
        for (final KnightLibHumanoidAnimation animation : KnightLibHumanoidAnimations.all()) {
            yaw += animation.bodyYaw(entity, partialTicks);
        }

        if (yaw != 0) {
            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
        }

    }

    @Inject(method = KNIGHTLIB$RENDER, at = @At(value = "INVOKE", target = KNIGHTLIB$SETUP_ROTATIONS, shift = At.Shift.AFTER), require = 0)
    private void knightlib$transformBody(LivingEntity entity, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {
        if (!(model instanceof HumanoidModel<?>)) {
            return;
        }

        for (final KnightLibHumanoidAnimation animation : KnightLibHumanoidAnimations.all()) {
            animation.transformBody(poseStack, entity, partialTicks);
        }

    }

    @ModifyVariable(method = KNIGHTLIB$RENDER, at = @At("STORE"), require = 0)
    private RenderLayer<?, ?> knightlib$nextLayer(RenderLayer<?, ?> layer) {
        knightlib$layer = layer;
        return layer;
    }

    ///Vanilla leaves what hangs from the torso where it was when the torso moves
    @ModifyArg(method = KNIGHTLIB$RENDER, at = @At(value = "INVOKE", target = KNIGHTLIB$RENDER_LAYER), require = 0)
    private PoseStack knightlib$followTorso(PoseStack poseStack) {
        final boolean hangs = knightlib$layer instanceof CapeLayer || knightlib$layer instanceof ElytraLayer<?, ?> || knightlib$layer instanceof ParrotOnShoulderLayer<?>;
        if (!hangs || !(model instanceof KnightLibAnimatedHumanoid animated)) {
            return poseStack;
        }

        final Matrix4f offset = animated.knightlib$torsoOffset();
        if (offset == null) {
            return poseStack;
        }

        // Another stack so there is nothing to pop if some other mod skips the layer
        final PoseStack moved = new PoseStack();
        moved.last().pose().set(poseStack.last().pose()).mul(offset);
        moved.last().normal().set(poseStack.last().normal()).mul(new Matrix3f(offset));
        return moved;
    }

}
