package com.ssscript.taczfixes.client.util;

import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;

public final class RangefinderWindProjection {
    private static double x = Double.NaN;

    private RangefinderWindProjection() {
    }

    public static void clear() {
        x = Double.NaN;
    }

    public static boolean set(double lateralSlope, float fov) {
        if (!(fov > 0.0F && fov < 180.0F)) return false;
        var window = Minecraft.getInstance().getWindow();
        double aspect = (double) Math.max(1, window.getWidth()) / Math.max(1, window.getHeight());
        x = lateralSlope / (Math.tan(Math.toRadians(fov) * 0.5) * aspect);
        return isActive();
    }

    public static boolean isActive() {
        return Double.isFinite(x);
    }

    /** Translate the original marker horizontally in clip space, preserving TaCZ's calibrated Y and depth. */
    public static Matrix4f offset(Matrix4f projection, Matrix4f pose, float y) {
        if (!isActive() || Math.abs(x) < 1.0E-6) return pose;
        Matrix4f clip = new Matrix4f(projection).mul(pose);
        double w = clip.m33() + y * clip.m13();
        double center = clip.m30() + y * clip.m10();
        if (!(w > 0.0) || !(Math.abs(center / w + x) < 1.0)) return pose;
        Matrix4f shifted = new Matrix4f().translation((float) x, 0.0F, 0.0F).mul(clip);
        Matrix4f shiftedPose = new Matrix4f(projection).invert().mul(shifted);
        return shiftedPose.isFinite() ? shiftedPose : pose;
    }
}
