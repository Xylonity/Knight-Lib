package dev.xylonity.knightlib.client.texture;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import org.jetbrains.annotations.Nullable;

import java.io.InputStream;
import java.util.BitSet;

/**
 * Pixels of a texture that aren't fully transparent
 */
public final class PaintedTexture {

    private final BitSet pixels = new BitSet();

    private final int width;
    private final int height;

    private PaintedTexture(int width, int height) {
        this.width = width;
        this.height = height;
    }

    /**
     * Returns null if the pixels can't be known from the texture file
     */
    @Nullable
    public static PaintedTexture read(ResourceLocation texture) {
        final Minecraft minecraft = Minecraft.getInstance();
        final ResourceLocation source = KnightLibAnimatedTextures.source(texture);
        final boolean animated = !source.equals(texture);
        final AbstractTexture loaded = minecraft.getTextureManager().getTexture(texture, null);
        if (!animated && loaded != null && loaded.getClass() != SimpleTexture.class) {
            return null;
        }

        final Resource resource = minecraft.getResourceManager().getResource(source).orElse(null);
        if (resource == null) {
            return null;
        }

        try (final InputStream stream = resource.open(); final NativeImage image = NativeImage.read(stream)) {
            final FrameSize frame = animated ? resource.metadata().getSection(AnimationMetadataSection.SERIALIZER).orElseThrow().calculateFrameSize(image.getWidth(), image.getHeight())
                    : new FrameSize(image.getWidth(), image.getHeight());
            if (image.getWidth() % frame.width() != 0 || image.getHeight() % frame.height() != 0) {
                return null;
            }

            // The frames of an animated texture are stacked so a pixel counts if any of them paints it
            final PaintedTexture painted = new PaintedTexture(frame.width(), frame.height());
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    if (image.getPixelRGBA(x, y) >>> 24 != 0) {
                        painted.pixels.set(y % frame.height() * frame.width() + x % frame.width());
                    }

                }

            }

            return painted;
        }
        catch (Exception exception) {
            return null;
        }

    }

    /**
     * Whether there is something painted inside an uv region
     */
    public boolean isPainted(float minU, float minV, float maxU, float maxV) {
        final int minX = (int) Math.floor(minU * width);
        final int minY = (int) Math.floor(minV * height);
        final int maxX = (int) Math.ceil(maxU * width);
        final int maxY = (int) Math.ceil(maxV * height);
        if (minX < 0 || minY < 0 || maxX > width || maxY > height || minX >= maxX || minY >= maxY) {
            return true;
        }

        for (int y = minY; y < maxY; y++) {
            final int next = pixels.nextSetBit(y * width + minX);
            if (next >= 0 && next < y * width + maxX) {
                return true;
            }

        }

        return false;
    }

}
