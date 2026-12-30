package com.ssscript.taczfixes.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.ssscript.taczfixes.client.util.GunRecolorGuiState;
import com.ssscript.taczfixes.common.util.GunStickers;
import com.ssscript.taczfixes.common.util.GunStickers.Art;
import com.ssscript.taczfixes.common.util.GunStickers.Layer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;

/** Per-image texture cache, independent of placement, rotation, opacity and gun animation. */
public final class StickerRenderer {
    private static final Map<byte[], GunStickers> DECODED = new WeakHashMap<>();
    private static final Map<Art, ResourceLocation> TEXTURES = new LinkedHashMap<>(32, 0.75f, true);
    private static final String[] SAMPLERS = {"Decal0", "Decal1", "Decal2", "Decal3"};
    private static final String[] TRANSFORMS = {"DecalFrame0", "DecalFrame1", "DecalFrame2", "DecalFrame3"};
    private static int nextTexture;
    private static int boundCount;

    private StickerRenderer() {}

    public static GunStickers get(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return GunStickers.EMPTY;
        GunStickers preview = GunRecolorGuiState.stickerPreview(stack);
        if (preview != null) return preview;
        byte[] bytes = GunStickers.stored(stack);
        if (bytes == null) return GunStickers.EMPTY;
        return DECODED.computeIfAbsent(bytes, data -> {
            GunStickers result = GunStickers.decode(data);
            return result == null ? GunStickers.EMPTY : result;
        });
    }

    public static ResourceLocation texture(Art art) {
        ResourceLocation cached = TEXTURES.get(art);
        if (cached != null) return cached;
        var manager = Minecraft.getInstance().getTextureManager();
        if (TEXTURES.size() >= 64) {
            var oldest = TEXTURES.values().iterator();
            manager.release(oldest.next());
            oldest.remove();
        }
        byte[] pixels = art.pixels();
        NativeImage image = new NativeImage(art.width, art.height, false);
        int offset = 0;
        for (int y = 0; y < art.height; y++) {
            for (int x = 0; x < art.width; x++) {
                int red = pixels[offset++] & 255;
                int green = pixels[offset++] & 255;
                int blue = pixels[offset++] & 255;
                int alpha = pixels[offset++] & 255;
                image.setPixelRGBA(x, y, alpha << 24 | blue << 16 | green << 8 | red);
            }
        }
        var texture = new DynamicTexture(image);
        texture.setFilter(true, false);
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("taczfixes", "sticker/" + nextTexture++);
        manager.register(id, texture);
        TEXTURES.put(art, id);
        return id;
    }

    static void release() {
        var manager = Minecraft.getInstance().getTextureManager();
        TEXTURES.values().forEach(manager::release);
        TEXTURES.clear();
        DECODED.clear();
        boundCount = 0;
    }

    static void bind(ShaderInstance shader, GunStickers stickers) {
        int count = stickers.layers().size();
        if (count != boundCount) {
            shader.safeGetUniform("DecalCount").set(count);
            for (int i = count; i < boundCount; i++) shader.setSampler(SAMPLERS[i], null);
            boundCount = count;
        }
        if (count == 0) return;
        var manager = Minecraft.getInstance().getTextureManager();
        int index = 0;
        for (Layer layer : stickers.layers()) {
            shader.setSampler(SAMPLERS[index], manager.getTexture(texture(layer.art())).getId());
            shader.safeGetUniform(TRANSFORMS[index]).set(frame(layer));
            index++;
        }
    }

    private static Matrix4f frame(Layer layer) {
        var surface = layer.surface();
        float radians = (float) Math.toRadians(layer.angle());
        float cos = (float) Math.cos(radians), sin = (float) Math.sin(radians);
        Vector3f right = new Vector3f(surface.right()).mul(cos).fma(sin, surface.down());
        Vector3f down = new Vector3f(surface.down()).mul(cos).fma(-sin, surface.right());
        float scale = Math.max(layer.art().width, layer.art().height) / layer.size();
        right.mul(scale / layer.art().width);
        down.mul(scale / layer.art().height);
        float halfWidth = layer.art().width / (2 * scale);
        float halfHeight = layer.art().height / (2 * scale);
        float radius = (float) Math.sqrt(halfWidth * halfWidth + halfHeight * halfHeight);
        return new Matrix4f()
                .setColumn(0, new Vector4f(surface.center(), layer.opacity() * 0.01f))
                .setColumn(1, new Vector4f(right, layer.glow() * 0.01f))
                .setColumn(2, new Vector4f(down, radius))
                .setColumn(3, new Vector4f(surface.normal(), 0));
    }
}
