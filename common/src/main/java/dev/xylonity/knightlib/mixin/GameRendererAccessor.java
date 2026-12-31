package dev.xylonity.knightlib.mixin;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(GameRenderer.class)
public interface GameRendererAccessor {

    @Invoker("loadEffect")
    void loadEffectAccessor(ResourceLocation location);

    @Accessor("fov")
    void setFovAccessor(float fov);

    @Accessor("oldFov")
    void setOldFovAccessor(float oldFov);

}
