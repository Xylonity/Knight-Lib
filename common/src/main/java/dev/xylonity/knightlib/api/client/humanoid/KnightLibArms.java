package dev.xylonity.knightlib.api.client.humanoid;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/// Puts arms where a weapon needs them, both in first and third person
public final class KnightLibArms {

    /// Third person, points an arm at somewhere in the model
    public static void aim(ModelPart arm, Vector3f target, float weight) {
        final Vector3f direction = new Vector3f(target).sub(arm.x, arm.y, arm.z);
        if (direction.lengthSquared() < 1.0E-6F) {
            return;
        }

        direction.normalize();
        arm.xRot = Mth.lerp(weight, arm.xRot, (float) -Math.acos(Mth.clamp(direction.y, -1, 1)));
        arm.yRot = Mth.lerp(weight, arm.yRot, (float) Mth.atan2(-direction.x, -direction.z));
        arm.zRot = Mth.lerp(weight, arm.zRot, 0);
    }

    /// Third person, where the hand of that arm is
    public static Vector3f handPosition(HumanoidModel<?> model, HumanoidArm arm) {
        final boolean right = arm == HumanoidArm.RIGHT;
        final PoseStack local = new PoseStack();
        (right ? model.rightArm : model.leftArm).translateAndRotate(local);
        return local.last().pose().transformPosition(new Vector3f((right ? -1 : 1) / 16F, 10 / 16F, 0));
    }

    /// First person, renders an arm of the player with its hand there, coming from its side of the screen and stretching a bit if it's too far
    public static void renderFirstPerson(PoseStack poseStack, MultiBufferSource buffers, int packedLight, AbstractClientPlayer player, HumanoidArm arm, Vector3f hand, float shift) {
        renderFirstPerson(poseStack, buffers, packedLight, player, arm, hand, new Vector3f((arm == HumanoidArm.RIGHT ? 0.45F : -0.45F) + shift, -0.95F, -0.1F), 1.3F);
    }

    /// First person, renders an arm of the player with its hand there, coming from that shoulder and stretching up to that much if it's too far
    public static void renderFirstPerson(PoseStack poseStack, MultiBufferSource buffers, int packedLight, AbstractClientPlayer player, HumanoidArm arm, Vector3f hand, Vector3f shoulder, float maxStretch) {
        if (player.isInvisible() || !(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) {
            return;
        }

        final float side = arm == HumanoidArm.RIGHT ? 1 : -1;
        final Vector3f along = new Vector3f(hand).sub(shoulder).normalize();
        final Vector3f across = new Vector3f(1, 0, 0).fma(-along.x, along).normalize();
        // Up to the bottom of the screen
        final float reach = (hand.y + 0.15F - 0.7F * hand.z) / (along.y - 0.7F * along.z);

        poseStack.pushPose();

        poseStack.translate(hand.x, hand.y, hand.z);
        poseStack.mulPose(new Matrix3f(across, along, new Vector3f(across).cross(along)).getNormalizedRotation(new Quaternionf()));
        poseStack.scale(1, Mth.clamp(reach / 0.625F, 1, maxStretch), 1);

        // Undoes where the model has its arm
        poseStack.translate(side * (player.getSkin().model() == PlayerSkin.Model.SLIM ? 0.5F : 1) / 16, -0.5F, 0);
        poseStack.mulPose(Axis.ZP.rotation(-side * 0.1F));
        poseStack.translate(side * 5 / 16, -2 / 16F, 0);
        if (arm == HumanoidArm.RIGHT) {
            renderer.renderRightHand(poseStack, buffers, packedLight, player);
        }
        else {
            renderer.renderLeftHand(poseStack, buffers, packedLight, player);
        }

        poseStack.popPose();
    }

}