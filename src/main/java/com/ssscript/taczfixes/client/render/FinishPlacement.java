package com.ssscript.taczfixes.client.render;

import com.ssscript.taczfixes.client.util.camo.DynamicCamo;
import com.ssscript.taczfixes.common.util.GunArchive;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

/** Maps the authored focal point of a finish to the measured receiver in model space. */
record FinishPlacement(float side, float height, float length, float scale, float focusZ, float focusY) {
    static final FinishPlacement NONE = new FinishPlacement(0, 0, 0, 1, -3.8f, -1.35f);
    // A shallow angle keeps both side faces near the focus while carrying paint over the top.
    static final float SKEW_Z = 0.18f;
    static final float SKEW_Y = 0.15f;

    static FinishPlacement resolve(ItemStack item, DynamicCamo.Entry entry) {
        if (entry.projection() != DynamicCamo.Projection.REWARD || !(item.getItem() instanceof IGun)) return NONE;
        var challenge = GunArchive.camoRequirement(entry.id().toString());
        if (challenge == null) return NONE;
        // These coordinates belong to the artwork. Repeating patterns have no focal point.
        return switch (challenge) {
            case MARKSMAN -> place(item, -1.5f, -0.15f);
            case TIMELESS -> place(item, -1.5f, 0);
            case WAGER -> place(item, -1.76f, -0.56f);
            case LAST_ROUND -> place(item, -2, -0.34f);
            case FOCUS -> place(item, -1.4f, 0);
            case JUDGMENT_DAY -> place(item, -1.7f, -0.15f);
            case ONE_HIT -> place(item, 0, -0.16f);
            case WITHER_HUNTER, STARGAZER -> place(item, 0, 0);
            case RIFT_SHOT -> place(item, -5.85f, -0.94f);
            case ENCORE -> place(item, -4.4f, -1.22f);
            case POLAR_OPPOSITES -> place(item, -5.45f, -1.43f);
            case TWILIGHT_OF_KINGS -> place(item, -4.15f, -1.26f);
            case LEGEND, BEAT_THE_FUSE, BANK_ARTIST, VOID_WALK, LAST_STAND -> place(item, -3.8f, -1.35f);
            default -> NONE;
        };
    }

    private static FinishPlacement place(ItemStack item, float focusZ, float focusY) {
        var display = TimelessAPI.getGunDisplay(item).orElse(null);
        if (display == null || display.getGunModel() == null) return NONE;
        FinishGeometry body = FinishGeometry.find(display.getGunModel());
        if (body == null) return NONE;
        float scale = body.scale();
        return new FinishPlacement(body.side(), body.height() - focusY * scale,
                body.length() - focusZ * scale, scale, focusZ, focusY);
    }

    void applyTo(Matrix4f anchor) {
        anchor.translate(side, height, length).scale(scale);
    }
}
