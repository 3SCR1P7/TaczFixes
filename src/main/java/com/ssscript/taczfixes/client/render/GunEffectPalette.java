package com.ssscript.taczfixes.client.render;

import com.ssscript.taczfixes.common.util.GunCosmetics;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** The unblended depth attachment has one free byte per pixel. Zero means no gun effect. */
final class GunEffectPalette {
    private static final ResourceLocation ALPHABET = ResourceLocation.withDefaultNamespace("textures/font/ascii_sga.png");
    private static final GunCosmetics[] styles = new GunCosmetics[256];
    private static DynamicTexture texture;
    private static int count, uploadedCount;
    private static boolean changed, particles, letters;
    private static float time;
    private static long frameMillis;

    private GunEffectPalette() {}

    static void beginFrame() {
        count = 0;
        particles = false;
        letters = false;
        // A 300 s period covers integral cycles for every whole-percent scroll speed.
        frameMillis = Util.getMillis();
        time = (frameMillis % 300000L) / 1000f;
    }

    static long frameMillis() {
        return frameMillis;
    }

    static int idFor(GunCosmetics style) {
        if (!style.visible()) return 0;
        for (int id = 1; id <= count; id++) {
            if (style.equals(styles[id])) return id;
        }
        if (count + 1 == styles.length) return 0;
        int id = ++count;
        changed |= !style.equals(styles[id]);
        styles[id] = style;
        particles |= style.particles() && style.probability() > 0;
        letters |= style.particles() && style.probability() > 0 && style.particleType() == 0;
        return id;
    }

    /** Returns true when the previous blurred frame belongs to a different set of styles. */
    static boolean prepare() {
        if (!changed && count == uploadedCount) return false;
        if (count > 0) {
            if (texture == null) texture = new DynamicTexture(styles.length, GunCosmetics.MAX_COLORS + 2, true);
            var pixels = texture.getPixels();
            for (int id = 1; id <= count; id++) {
                GunCosmetics style = styles[id];
                int count = style.colors().size();
                for (int i = 0; i < count; i++) {
                    pixels.setPixelRGBA(id, i, abgr(style.colors().get(i), style.brightness()));
                }
                int width = style.outline() && style.brightness() > 0 ? style.width() : 0;
                int chance = style.particles() ? style.probability() : 0;
                int scroll = style.scrolling() ? style.scrollSpeed() : 0;
                pixels.setPixelRGBA(id, GunCosmetics.MAX_COLORS,
                        width | count << 8 | style.particleType() << 16 | chance << 24);
                pixels.setPixelRGBA(id, GunCosmetics.MAX_COLORS + 1, style.angle() | scroll << 8
                        | style.particleSpeed() << 16 | (style.randomOrientation() ? 1 << 24 : 0));
            }
            texture.upload();
        }
        uploadedCount = count;
        changed = false;
        return true;
    }

    private static int abgr(int rgb, int alpha) {
        return alpha << 24 | (rgb & 255) << 16 | (rgb & 0xFF00) | (rgb >>> 16);
    }

    static boolean hasStyles() {
        return count > 0;
    }

    static boolean hasParticles() {
        return particles && texture != null;
    }

    static void bindParticleUpdate(ShaderInstance shader) {
        shader.setSampler("CosmeticPalette", texture.getId());
        shader.safeGetUniform("CosmeticTime").set(time);
    }

    static void bindParticles(ShaderInstance shader) {
        shader.setSampler("CosmeticPalette", texture.getId());
        shader.setSampler("CosmeticLetters", letters
                ? Minecraft.getInstance().getTextureManager().getTexture(ALPHABET).getId() : 0);
        shader.safeGetUniform("CosmeticTime").set(time);
    }

    static void bind(ShaderInstance shader, boolean scene, int particleTexture) {
        boolean active = scene && count > 0 && texture != null;
        shader.setSampler("CosmeticPalette", active ? texture.getId() : 0);
        shader.setSampler("ParticleLayer", particleTexture);
        shader.safeGetUniform("HasCosmetics").set(active ? 1 : 0);
        shader.safeGetUniform("CosmeticTime").set(time);
        shader.safeGetUniform("CosmeticParticles").set(active && particleTexture != 0 ? 1 : 0);
    }

    static void release() {
        if (texture != null) texture.close();
        texture = null;
        uploadedCount = 0;
    }
}
