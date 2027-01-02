package com.ssscript.taczfixes.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** A fitted half-shell, mirrored about the bore. The drawing runs from muzzle (0) to heel (44), Y down. */
final class BlackObsidianStarsMesh {
    private static final float JOINT = 32, HEEL = 44, RECEIVER_END = 35.31f;
    private static final int CHIP = LegendModel.CORE, LIGHT = LegendModel.CIRCUIT, PLATE = LegendModel.ARMOR;
    private static final int FRAME = 20, EDGE = 21, INNER = 22, BRASS = 23, LATTICE = 24, FIN = 25, WING = 26;
    private static final int WALL = 27, CABLE = 28, SOCKET = 29;
    private static final Map<FinishGeometry.Mount, BlackObsidianStarsMesh> CACHE = new WeakHashMap<>();
    private final Section body = new Section(), shroud = new Section(), vent = new Section();
    private final Section wing = new Section(), vane = new Section(), cheek = new Section();
    private final Section detail = new Section(), field = new Section();
    private final float pitch, stockPitch, height, muzzle, drop, buttRadius, buttWidth;
    private final float muzzleWidth, guardWidth, width, railWidth;
    private final List<Vector3f> ridge = new ArrayList<>();
    private final Matrix4f frame = new Matrix4f(), pose = new Matrix4f();
    private final Vector3f point = new Vector3f(), normal = new Vector3f();

    static float height(FinishGeometry.Mount mount) {
        return Mth.clamp(Mth.sqrt(bodyPitch(mount)) * .80f, .52f, 1.02f);
    }

    static float bodyPitch(FinishGeometry.Mount mount) {
        float joint = mount.stock().start();
        return (joint - mount.muzzleZ()) / (joint < mount.rear() ? JOINT : RECEIVER_END);
    }

    private float along(float z) {
        return z <= JOINT || stockPitch == 0 ? z * pitch : JOINT * pitch + (z - JOINT) * stockPitch;
    }

    // Keep the receiver's clearance and compress only the layers outside its surface.
    private static float shellOffset(float x) {
        return x - .63f * Math.max(0, x - .96f);
    }

    private float bodyWidth(float z) {
        float fore = Mth.lerp(LegendPose.smooth(4, 9, z), muzzleWidth, guardWidth);
        // Finish the taper before the wing hinge so both moving panels stay flat.
        return Mth.lerp(LegendPose.smooth(13, 16, z), fore, width);
    }

    private BlackObsidianStarsMesh(FinishGeometry.Mount mount) {
        pitch = bodyPitch(mount);
        stockPitch = (mount.rear() - mount.stock().start()) / (HEEL - JOINT);
        height = height(mount);
        width = Mth.clamp(mount.halfWidth(), .86f, 2.45f);
        guardWidth = Mth.clamp(mount.foreEnd().guardWidth(), .88f, width * 1.2f);
        muzzleWidth = Mth.clamp(mount.foreEnd().muzzleWidth(), .83f, guardWidth);
        railWidth = Math.min(.60f * width, .78f);
        muzzle = Mth.clamp(mount.muzzleY(), -1.65f, 1.65f);
        FinishGeometry.Stock stock = mount.stock();
        drop = Mth.clamp(stock.center(), -1.35f, 3.25f);
        buttRadius = Mth.clamp((stock.radius() + .16f) / 2.85f, height * .74f, height * 1.26f);
        buttWidth = Mth.clamp(stock.width(), .84f, 2.35f);
        foreEnd();
        receiver();
        wings();
        if (stockPitch > 0) stock();
    }

    static void raiseIronView(FinishGeometry fit, Matrix4f view) {
        FinishGeometry.Mount mount = fit.mount();
        BlackObsidianStarsMesh shell = CACHE.computeIfAbsent(mount, BlackObsidianStarsMesh::new);
        // TaCZ positions the sight relative to Y=24. FinishGeometry measures from Y=16.
        float unit = fit.scale() / 16;
        Matrix4f sight = shell.frame.set(view)
                .translate(fit.side() / 16, (fit.height() - 8) / 16, fit.length() / 16)
                .scale(unit).translate(0, 0, mount.muzzleZ());
        // Use the rest pose so recoil and the moving plates never drive the camera.
        float lift = 0;
        for (Vector3f vertex : shell.ridge) {
            sight.transformPosition(vertex, shell.point);
            if (shell.point.z < 0) lift = Math.max(lift, .34f * unit - shell.point.y);
        }
        // Bedrock Y points down. Raising the eye moves the gun down in the inverse view.
        view.m31(view.m31() + lift);
    }

    static void draw(VertexConsumer buffer, Matrix4f transform, FinishGeometry.Mount mount, int base,
                     float evolution, float fire, float impact, float reload, float inspect,
                     float clock, float distance, float lagX, float lagY) {
        if (mount == null || mount.stock() == null || distance > 42) return;
        BlackObsidianStarsMesh shell = CACHE.computeIfAbsent(mount, BlackObsidianStarsMesh::new);
        float spread = LegendPose.smooth(0, 5, evolution);
        float fan = 0.062f + 0.426f * spread + 0.10f * impact + 0.13f * inspect
                + 0.026f * Mth.sin(3 * clock) - 0.03f * reload;
        float lift = 0.024f + 0.067f * spread + 0.032f * impact + 0.016f * Mth.sin(3 * clock + 1);
        float recoil = 0.19f * fire + 0.13f * impact;
        for (int side = -1; side <= 1; side += 2) {
            Matrix4f frame = shell.frame.set(transform).translate(0, 0, mount.muzzleZ()).scale(side, 1, 1);
            Matrix4f pose = shell.pose;
            shell.body.emit(buffer, base, frame);
            if (distance < 15) shell.detail.emit(buffer, base, frame);
            float bob = 0.10f * Mth.sin(4 * clock + side * 0.36f) + 0.046f * Mth.sin(7 * clock) + recoil;
            pose.set(frame).translate(0.52f * bob + side * lagX * 0.85f, -bob + lagY, -0.6f * recoil)
                    .translate(0, 0, 7 * shell.pitch).rotateX(0.021f * Mth.sin(4 * clock + 1))
                    .translate(0, 0, -7 * shell.pitch);
            shell.shroud.emit(buffer, base, pose);
            pose.set(frame).translate(0.3f * bob - side * lagX * 0.33f,
                    bob + 0.09f * Mth.cos(4 * clock) - lagY * 0.44f, recoil);
            shell.vent.emit(buffer, base, pose);
            float pivot = 16.3f * shell.pitch;
            float hinge = shellOffset(1.96f) * shell.width;
            pose.set(frame).translate(hinge, 0, pivot).rotateY(fan + side * lagX * 0.15f).rotateX(lift - lagY * 0.12f)
                    .rotateZ(0.055f + fan * 0.32f).translate(-hinge, 0, -pivot);
            shell.wing.emit(buffer, base, pose);
            pose.set(frame).translate(hinge, 0, pivot).rotateY(fan * 0.69f)
                    .rotateX(-lift * 0.86f).rotateZ(-0.12f).translate(-hinge, 0, -pivot);
            shell.vane.emit(buffer, base, pose);
            if (distance < 15 && spread > 0) {
                pose.set(frame).translate(hinge, 0, pivot).rotateY(0.43f * fan).translate(-hinge, 0, -pivot);
                shell.field.emit(buffer, base, pose);
            }
            if (shell.stockPitch == 0) continue;
            float rise = 0.14f * Mth.sin(2 * clock + 0.6f) + 0.36f * spread + 0.16f * impact;
            float cheekPivot = shell.along(33);
            pose.set(frame).translate(side * lagX, -rise + lagY * 0.58f, cheekPivot).rotateY(0.065f + 0.19f * spread)
                    .rotateX(0.04f + 0.04f * spread).translate(0, 0, -cheekPivot);
            shell.cheek.emit(buffer, base, pose);
        }
    }

    private void foreEnd() {
        body.plate(FRAME, 0.78f, 0.78f, .09f, 0.9f,-.5f, 2,-1.07f, 10.1f,-1.07f, 11,.6f, 9.5f,1.08f, 1.5f,.8f);
        body.plate(PLATE, .74f, .36f, .06f, .18f,-.43f, 2.98f,-.51f, 2.02f,.63f, .47f,.49f);
        body.plate(LIGHT, .85f, .11f, 0, 2.4f,.42f, 4.65f,-.86f, 5,-.05f, 3,.78f);
        body.plate(LIGHT, .85f, .11f, 0, 4.65f,-.86f, 12.8f,-1.52f, 13.7f,-.78f, 5,-.05f);
        body.plate(FRAME, 1.08f, 1.08f, .11f, 9.5f,-1.48f, 15.6f,-1.62f, 18,-.9f, 17,1.9f, 10.9f,1.47f);
        shroud.plate(PLATE, .98f, .98f, .08f, .45f,-1.5f, 3.42f,-1.72f, 5.18f,-1.72f, 4.32f,-.63f, 1.5f,-.72f);
        shroud.plate(PLATE, 1.27f, .56f, .08f, 1.12f,.62f, 3.32f,-1.72f, 5.39f,-1.72f, 3.56f,.92f, 2.88f,1.44f, 1.37f,1.27f);
        shroud.plate(PLATE, 1.03f, 1.03f, .065f, 4.7f,-.99f, 5.42f,-1.75f, 11.6f,-1.75f, 10.52f,-1.15f, 7.7f,-.71f);
        shroud.plate(PLATE, 1.23f, .48f, .07f, 10.93f,-1.60f, 11.68f,-1.94f, 15.82f,-2.62f, 14.51f,-1.59f, 11.27f,-1.02f);
        body.plate(LIGHT, 1.22f, .24f, 0, 7.36f,.09f, 10.04f,-.88f, 15.32f,-1.53f, 16.98f,.15f, 12.29f,.22f);
        body.plate(LIGHT, 1.22f, .24f, 0, 16.98f,.15f, 16.3f,1.82f, 12.29f,.22f);
        body.plate(PLATE, 1.39f, .26f, .08f, 7.81f,0, 12.61f,-.86f, 14.28f,.36f, 13.52f,.87f, 9.7f,.63f);
        body.plate(PLATE, 1.46f, .31f, .08f, 11.28f,.82f, 14.24f,-1.11f, 15.27f,-1.33f, 16.37f,-.36f, 15.25f,1.60f, 12.74f,1.42f);
        body.plate(FRAME, 1.49f, .52f, .065f, 10.34f,1.04f, 14.97f,1.04f, 14.59f,1.62f, 11.21f,1.52f);
        body.plate(PLATE, 1.49f, .52f, .065f, 14.97f,1.04f, 17.73f,1.94f, 16.65f,2.38f, 14.59f,1.62f);
        body.plate(LIGHT, 1.52f, .1f, 0, 15.11f,1.18f, 16.36f,-.38f, 19.22f,-1.44f, 17.0f,1.6f);
        vent.plate(PLATE, 1.26f, .89f, .075f, 4.04f,2.35f, 4.64f,1.71f, 8.67f,1.27f, 9.51f,1.61f, 8.62f,2.06f);
        body.plate(FRAME, 1.22f, .51f, .095f, 3.22f,.91f, 4.68f,-.14f, 6.62f,-.03f, 10.2f,.77f, 10.16f,1.46f, 4.41f,1.43f);
        body.plate(FIN, 1.34f, .22f, .04f, 4.42f,.74f, 9.78f,.74f, 9.78f,1.38f, 4.42f,1.38f);
        detail.plate(BRASS, 1.54f, .20f, .05f, 3.12f,.7f, 3.43f,.27f, 4,.24f, 4,.72f);
        detail.plate(BRASS, 1.57f, .32f, .04f, 8.06f,-.05f, 8.83f,.02f, 8.99f,.56f, 8.29f,.47f);
        detail.plate(FRAME, 1.59f, .17f, .05f, 4.43f,.32f, 4.95f,-.13f, 6.65f,.06f, 7.27f,.64f, 4.69f,.64f);
        detail.line(CABLE, 1.67f, .37f, 3.78f,.44f, 4.94f,-.95f, 5.32f,-.99f, 7.3f,.03f, 8.38f,.19f);
        detail.line(BRASS, 1.62f, .12f, 3.51f,.48f, 4.7f,-1.03f, 5.22f,-1.18f);
        detail.plate(PLATE, 1.41f, .22f, .036f, 6.29f,.82f, 6.46f,.68f, 7.71f,.64f, 7.5f,1.44f, 6.28f,1.46f);
        detail.pin(1.68f, 4.94f, .34f);
        detail.pin(1.68f, 6.62f, .40f);
    }

    private void receiver() {
        body.plate(FRAME, 1.27f, 1.27f, .09f, 15.18f,-.68f, 17.26f,-1.85f, 29.42f,-1.85f, 31.32f,-1.12f, 31.6f,1.33f, 27.1f,1.84f, 16.95f,2.28f);
        body.plate(PLATE, 1.48f, .26f, .08f, 15.26f,-1.22f, 16.35f,-2.67f, 23.54f,-2.8f, 22.87f,-2.19f, 16.08f,-.52f);
        body.plate(FRAME, 1.17f, 1.17f, .1f, 16.44f,-2.53f, 17.05f,-3.21f, 23.1f,-3.22f, 23.86f,-2.93f, 23.2f,-2.59f);
        body.plate(FRAME, 1.38f, .31f, .035f, 17.05f,-2.55f, 23.1f,-2.64f, 22.68f,-2.39f, 18.42f,-1.79f);
        detail.plate(EDGE, 1.4f, .12f, 0, 18.04f,-2.3f, 22.26f,-2.56f, 18.64f,-1.86f);
        for (int i = 0; i < 9; i++) {
            float z = 17 + .53f * i;
            detail.plate(FRAME, 1.04f, 1.04f, .04f, z,-3.19f, z+.04f,-3.38f, z+.36f,-3.38f, z+.36f,-3.18f);
        }
        detail.pin(1.49f, 22.86f, -2.86f);
        detail.plate(BRASS, .82f, .12f, .026f, 21.98f,-3.18f, 22.38f,-3.62f, 22.5f,-3.64f, 22.39f,-3.16f);
        body.plate(PLATE, 1.16f, 1.16f, .08f, 22.89f,-1.92f, 24.44f,-2.22f, 28.9f,-2.12f, 30.61f,-1.59f, 28.85f,-1.23f, 22.96f,-1.30f);
        detail.plate(PLATE, .74f, .74f, .08f, 23.88f,-2.24f, 24.6f,-2.52f, 28.62f,-2.41f, 30.07f,-1.96f, 28.33f,-1.88f, 24.11f,-1.91f);
        body.plate(CHIP, 1.42f, .26f, .07f, 16.63f,.19f, 18.51f,-1.32f, 27.89f,-1.32f, 30.74f,-.64f, 30.16f,.69f, 26.97f,1.36f, 18.24f,1.56f);
        body.plate(FRAME, 1.53f, .27f, .04f, 16.81f,1.59f, 25.9f,1.18f, 22.41f,2.21f, 19.1f,2.26f);
        body.plate(FRAME, 1.53f, .27f, .04f, 25.9f,1.18f, 29.64f,.58f, 28.18f,1.55f, 22.41f,2.21f);
        body.plate(LIGHT, 1.55f, .10f, 0, 17.32f,1.74f, 24.51f,1.61f, 22.14f,2.08f, 19.8f,2.07f);
        body.plate(PLATE, 1.55f, .47f, .065f, 28.51f,-.58f, 30.47f,-.78f, 31.96f,-.35f, 31.33f,.98f, 28.93f,1.17f);
        body.line(LIGHT, 1.58f, .115f, 29.11f,-.62f, 29.46f,-.32f, 29.24f,-.08f, 29.57f,.19f, 29.36f,.43f, 29.70f,.71f, 29.49f,1.06f);
        body.plate(FRAME, 1.34f, 1.34f, .13f, 30.38f,-1.27f, 31.82f,-1.41f, 35.1f,-.34f, 35.31f,1.27f, 31.38f,1.41f);
        body.plate(PLATE, 1.63f, .39f, .065f, 30.23f,.58f, 31.71f,-2.01f, 32.03f,-2.03f, 32.24f,-.38f, 31.41f,.84f);
        detail.plate(BRASS, 1.74f, .15f, .04f, 31.49f,-.12f, 32.55f,-.12f, 32.73f,.11f, 31.62f,.34f);
        detail.line(FRAME, 1.74f, .14f, 32.18f,-.73f, 32.6f,-.47f, 33.25f,-.50f, 33.65f,-.13f);
        for (int i = 0; i < 4; i++) {
            float z = 19.51f + i * 1.31f;
            detail.plate(SOCKET, 1.52f, .18f, .054f, z,-1.57f, z+.71f,-1.57f, z+.64f,-1.03f, z+.38f,-.78f, z+.13f,-.84f);
            detail.plate(BRASS, 1.55f, .08f, .025f, z+.13f,-1.33f, z+.57f,-1.33f, z+.48f,-1.17f, z+.14f,-1.17f);
        }
        detail.plate(FRAME, 1.52f, .29f, .046f, 24.37f,-.42f, 25.05f,-.81f, 28.1f,-.82f, 28.51f,-.48f, 25.15f,-.32f);
        detail.plate(FRAME, 1.50f, .24f, .04f, 23.41f,.59f, 24.68f,.41f, 27.72f,.41f, 26.82f,1.08f, 23.52f,1.12f);
        detail.pin(1.59f, 25.52f, .72f);
        detail.pin(1.59f, 27.65f, -.61f);
        detail.line(BRASS, 1.48f, .078f, 28.55f,-.72f, 29.5f,-1.36f, 30.19f,-1.21f, 30.84f,-1.54f);
        detail.plate(FRAME, 1.60f, .39f, .074f, 30.12f,-1.16f, 30.85f,-1.86f, 31.32f,-1.75f, 31.13f,-.84f, 30.75f,-.72f);
        detail.pin(1.67f, 30.86f, -1.32f);
        detail.line(CABLE, 1.72f, .18f, 31.57f,.44f, 32.56f,.55f, 33.26f,.26f, 33.48f,-.27f);
        detail.plate(BRASS, 1.76f, .14f, .026f, 32.96f,.32f, 33.36f,-.34f, 33.6f,-.19f, 33.19f,.44f);
    }

    private void wings() {
        // The large upper wing and the shorter underwing overlap when folded.
        wing.plate(WING, 1.98f, .20f, .058f, 15.98f,1.01f, 18.19f,-.93f, 28.62f,-.87f, 25.6f,.06f, 18.51f,1.56f, 16.88f,1.61f);
        wing.plate(PLATE, 2.05f, .11f, .038f, 16.82f,1.21f, 19.97f,-.48f, 24.19f,-.53f, 22.52f,.23f, 17.52f,1.48f);
        wing.plate(FRAME, 2.09f, .08f, .018f, 17.42f,1.25f, 21.83f,.05f, 22.81f,.15f, 18.1f,1.28f);
        wing.plate(BRASS, 2.11f, .06f, 0, 21.73f,.09f, 22.56f,-.10f, 22.88f,.09f, 22.33f,.21f);
        vane.plate(WING, 1.71f, .15f, .044f, 16.46f,1.45f, 22.21f,.31f, 24.78f,1.12f, 20.82f,2.23f, 17.56f,1.93f);
        vane.plate(FRAME, 1.76f, .095f, .03f, 18.04f,1.82f, 22.48f,.78f, 23.65f,1.1f, 20.73f,1.98f);
        vane.plate(LIGHT, 1.80f, .052f, 0, 19.57f,1.74f, 22.68f,.94f, 22.21f,1.16f);
        // The three layers of light have parallax between the board and the two moving vanes.
        field.face(field.vertex(1.65f, 18,-1.53f), field.vertex(1.65f, 18,1.68f),
                field.vertex(1.65f, 29,1.68f), field.vertex(1.65f, 29,-1.53f), LATTICE);
        field.face(field.vertex(1.52f, 18,-1.66f), field.vertex(2.42f, 18,.02f),
                field.vertex(2.42f, 29,.02f), field.vertex(1.52f, 29,-1.66f), LATTICE);
        field.face(field.vertex(2.42f, 18,.02f), field.vertex(1.52f, 18,1.68f),
                field.vertex(1.52f, 29,1.68f), field.vertex(2.42f, 29,.02f), LATTICE);
    }

    private void stock() {
        body.plate(PLATE, 1.47f, .33f, .06f, 30.1f,1.02f, 32.2f,1.09f, 35.4f,1.84f, 34.1f,2.02f, 31.7f,1.57f);
        body.plate(FRAME, 1.55f, .12f, .03f, 31.25f,1.19f, 32.6f,1.24f, 35.12f,1.78f, 34.1f,1.77f);
        body.plate(FRAME, 1.18f, .85f, .075f, 32.4f,1.41f, 34.24f,-1.06f, 42.96f,-1.19f, 44,-.92f, 42.6f,4.52f, 40.1f,3.83f);
        body.plate(PLATE, 1.35f, .31f, .075f, 32.16f,1.21f, 34.27f,-1.27f, 36.68f,-1.24f, 37.02f,-.41f, 34.19f,1.52f);
        body.plate(LIGHT, 1.29f, .15f, 0, 33.79f,1.29f, 37.47f,-1.05f, 43.59f,-1.06f, 38.32f,2.39f);
        body.plate(PLATE, 1.44f, .19f, .055f, 36.33f,-.05f, 37.43f,-1.12f, 43.56f,-1.32f, 38.71f,.49f);
        body.plate(FRAME, 1.51f, .16f, .05f, 34.45f,1.46f, 36.17f,.08f, 38.26f,.26f, 36.64f,1.54f);
        body.plate(FRAME, 1.51f, .16f, .05f, 36.64f,1.54f, 38.26f,.26f, 43.7f,-1.31f, 40.08f,.50f);
        body.plate(PLATE, 1.41f, .21f, .065f, 35.94f,1.72f, 40.78f,.08f, 40.37f,2.22f, 38.79f,2.94f);
        body.plate(LIGHT, 1.39f, .16f, 0, 38.68f,3.01f, 40.66f,1.31f, 43.79f,-1.15f, 40.69f,3.09f);
        body.plate(PLATE, 1.53f, .35f, .075f, 39.15f,3.19f, 43.51f,-.73f, 42.13f,4.49f);
        body.plate(FRAME, 1.29f, 1.29f, .1f, 43.3f,-1.29f, 44.07f,-1.09f, 44.07f,4.39f, 42.09f,4.58f, 42.16f,2.54f);
        body.plate(PLATE, 1.46f, .22f, .05f, 43.43f,-.53f, 43.82f,-.97f, 43.69f,3.09f, 42.56f,2.55f);
        cheek.plate(PLATE, 1.09f, .36f, .065f, 32.78f,-1.94f, 33.97f,-2.62f, 41.07f,-3.12f, 43.98f,-2.37f, 37.19f,-1.56f);
        cheek.plate(FRAME, 1.16f, .15f, .04f, 33.17f,-2.01f, 34.35f,-2.31f, 42.41f,-2.65f, 44.11f,-2.32f, 37.21f,-1.45f);
    }

    private record Vertex(Vector3f position, float u, float v) {}
    private record Face(Vertex a, Vertex b, Vertex c, Vertex d, Vector3f normal, int material) {}

    /** Bake closed convex plates once. Each moving assembly shares a rigid transform. */
    private final class Section {
        private final List<Face> faces = new ArrayList<>();

        private Vertex vertex(float x, float z, float y) {
            float front = 1 - LegendPose.smooth(6, 18, z);
            float rear = stockPitch == 0 ? 0 : LegendPose.smooth(JOINT, 42, z);
            float center = muzzle * front + (drop - buttRadius * 1.62f) * rear;
            float dy = center + y * Mth.lerp(rear, height, buttRadius);
            // Taper the shoulders into the rail, keeping its base, teeth and fasteners on the same profile.
            float profile = Mth.lerp(LegendPose.smooth(1.4f, 3.15f, -y), bodyWidth(z), railWidth);
            float dx = shellOffset(x) * Mth.lerp(rear, profile, buttWidth);
            Vector3f position = new Vector3f(dx, dy, along(z));
            if (x == 0 && y < 0) ridge.add(position);
            return new Vertex(position, z, y);
        }

        void plate(int material, float x, float depth, float bevel, float... path) {
            int n = path.length / 2;
            Vertex[] front = new Vertex[n], shoulder = new Vertex[n], back = new Vertex[n];
            float area = 0;
            for (int i = 0; i < path.length; i += 2) {
                int next = (i + 2) % path.length;
                area += path[i] * path[next + 1] - path[next] * path[i + 1];
            }
            for (int i = 0; i < n; i++) {
                int j = (area < 0 ? i : n - i - 1) * 2;
                int prev = (j + path.length - 2) % path.length, next = (j + 2) % path.length;
                float z = path[j], y = path[j + 1];
                float az = path[prev] - z, ay = path[prev + 1] - y, bz = path[next] - z, by = path[next + 1] - y;
                float a = Mth.sqrt(az * az + ay * ay), b = Mth.sqrt(bz * bz + by * by);
                float inset = Math.min(bevel / Math.max(0.19f, Math.abs(az * by - ay * bz) / (a * b)),
                        .36f * Math.min(a, b));
                front[i] = vertex(x, z + inset * (az / a + bz / b), y + inset * (ay / a + by / b));
                shoulder[i] = vertex(x - bevel * .78f, z, y);
                back[i] = vertex(x - depth, z, y);
            }
            int lining = material == WING ? INNER : material == PLATE ? PLATE : FRAME;
            int wall = material == LIGHT || material == BRASS ? material : WALL;
            // Pair adjacent fan triangles into native quads. An odd tail repeats its last corner.
            for (int i = 1; i < n - 1; i += 2) {
                int last = Math.min(i + 2, n - 1);
                face(front[0], front[i], front[i + 1], front[last], material);
                if (depth < x) face(back[0], back[last], back[last - 1], back[i], lining);
            }
            for (int i = 0; i < n; i++) {
                int j = (i + 1) % n;
                if (bevel > 0) face(front[i], shoulder[i], shoulder[j], front[j], material == BRASS ? BRASS : EDGE);
                face(shoulder[i], back[i], back[j], shoulder[j], wall);
            }
        }

        void line(int material, float x, float thickness, float... path) {
            for (int i = 2; i < path.length; i += 2) {
                float z = path[i-2], y = path[i-1], end = path[i], bottom = path[i+1];
                float dz = end - z, dy = bottom - y;
                float scale = thickness * .5f / Mth.sqrt(dz * dz + dy * dy);
                float u = dz * scale, v = dy * scale;
                plate(material, x, thickness * .72f, material == LIGHT ? 0 : thickness * .28f,
                        z-v-u*.36f,y+u-v*.36f, z+v-u*.36f,y-u-v*.36f,
                        end+v+u*.36f,bottom-u+v*.36f, end-v+u*.36f,bottom+u+v*.36f);
            }
        }

        void pin(float x, float z, float y) {
            plate(BRASS, x, .15f, .035f, z-.15f,y, z-.07f,y-.13f, z+.07f,y-.13f,
                    z+.15f,y, z+.07f,y+.13f, z-.07f,y+.13f);
        }

        void face(Vertex a, Vertex b, Vertex c, Vertex d, int material) {
            Vector3f ab = new Vector3f(b.position).sub(a.position);
            Vector3f ac = new Vector3f(c.position).sub(a.position);
            Vector3f n = ab.cross(ac).normalize();
            if (n.isFinite()) faces.add(new Face(a, b, c, d, n, material));
        }

        void emit(VertexConsumer buffer, int base, Matrix4f matrix) {
            boolean mirror = matrix.determinant3x3() < 0;
            for (Face face : faces) {
                matrix.transformDirection(face.normal, normal).normalize();
                int overlay = LegendPose.overlay(base, face.material);
                put(buffer, matrix, face.a, overlay);
                put(buffer, matrix, mirror ? face.d : face.b, overlay);
                put(buffer, matrix, face.c, overlay);
                put(buffer, matrix, mirror ? face.b : face.d, overlay);
            }
        }

        private void put(VertexConsumer buffer, Matrix4f matrix, Vertex vertex, int overlay) {
            matrix.transformPosition(vertex.position, point);
            ChallengeCamoVertices.legendVertex(buffer, point, vertex.u, vertex.v, overlay,
                    1, vertex.u / 45, vertex.position.x * .16f, normal.x, normal.y, normal.z);
        }
    }
}
