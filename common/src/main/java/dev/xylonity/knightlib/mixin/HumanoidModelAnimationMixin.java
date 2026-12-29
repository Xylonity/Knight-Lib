package dev.xylonity.knightlib.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.xylonity.knightlib.api.client.humanoid.KnightLibHumanoidAnimation;
import dev.xylonity.knightlib.client.humanoid.KnightLibAnimatedHumanoid;
import dev.xylonity.knightlib.client.humanoid.KnightLibHumanoidAnimations;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Map;

/**
 * Poses the model with every {@link KnightLibHumanoidAnimation} and undoes it before it's used again, cus vanilla doesn't set every value of
 * its parts each frame and all the entities of the same type share the same model
 */
@Mixin(value = HumanoidModel.class, priority = 500)
public abstract class HumanoidModelAnimationMixin<T extends LivingEntity> implements KnightLibAnimatedHumanoid {

    @Shadow @Final public ModelPart head;
    @Shadow @Final public ModelPart body;
    @Shadow @Final public ModelPart rightArm;
    @Shadow @Final public ModelPart leftArm;
    @Shadow @Final public ModelPart rightLeg;
    @Shadow @Final public ModelPart leftLeg;
    @Shadow public boolean crouching;

    @Unique
    private ModelPart[] knightlib$parts;
    @Unique
    private ModelPart[] knightlib$before;
    @Unique
    private boolean knightlib$moved;

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("HEAD"))
    private void knightlib$undoAnimations(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        if (!knightlib$moved) {
            return;
        }

        knightlib$moved = false;
        for (int i = 0; i < knightlib$parts.length; i++) {
            knightlib$parts[i].copyFrom(knightlib$before[i]);
        }

    }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void knightlib$animate(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        final List<KnightLibHumanoidAnimation> animations = KnightLibHumanoidAnimations.all();
        final float partialTick = ageInTicks - entity.tickCount;
        // The arms in first person have no partial tick
        if (animations.isEmpty() || partialTick < 0 || partialTick > 1) {
            return;
        }

        if (knightlib$parts == null) {
            knightlib$parts = new ModelPart[] { body, head, rightArm, leftArm, rightLeg, leftLeg };
            knightlib$before = new ModelPart[knightlib$parts.length];
            for (int i = 0; i < knightlib$before.length; i++) {
                knightlib$before[i] = new ModelPart(List.of(), Map.of());
            }

        }

        for (int i = 0; i < knightlib$parts.length; i++) {
            knightlib$before[i].copyFrom(knightlib$parts[i]);
        }

        for (final KnightLibHumanoidAnimation animation : animations) {
            animation.pose((HumanoidModel<?>) (Object) this, entity, partialTick);
        }

        for (int i = 0; i < knightlib$parts.length; i++) {
            knightlib$moved |= knightlib$differsFrom(knightlib$parts[i], knightlib$before[i]);
        }

    }

    @Override
    @Nullable
    public Matrix4f knightlib$torsoOffset() {
        if (!knightlib$moved || !knightlib$differsFrom(body, knightlib$before[0])) {
            return null;
        }

        final PoseStack offset = new PoseStack();
        body.translateAndRotate(offset);
        // Vanilla already moves them when crouching
        if (crouching) {
            offset.mulPose(Axis.XP.rotation(-0.5F));
            offset.translate(0, -3.2F / 16, 0);
        }

        return offset.last().pose();
    }

    @Unique
    private static boolean knightlib$differsFrom(ModelPart part, ModelPart other) {
        return part.x != other.x || part.y != other.y || part.z != other.z
                || part.xRot != other.xRot || part.yRot != other.yRot || part.zRot != other.zRot
                || part.xScale != other.xScale || part.yScale != other.yScale || part.zScale != other.zScale;
    }

}
