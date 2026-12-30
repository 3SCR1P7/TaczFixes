package com.ssscript.taczfixes.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ssscript.taczfixes.client.util.GunRecolorGuiState;
import com.ssscript.taczfixes.client.util.GunRecolorManager;
import com.ssscript.taczfixes.client.util.IrisShaderCompat;
import com.ssscript.taczfixes.common.util.GunStickers.Surface;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.model.bedrock.BedrockCube;
import com.tacz.guns.client.model.bedrock.BedrockCubeBox;
import com.tacz.guns.client.model.bedrock.BedrockCubePerFace;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.model.pipeline.VertexConsumerWrapper;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.Map;
import java.util.WeakHashMap;

/** Sample the visible refit geometry for a pending hover or click. */
public final class StickerPicker {
    private static final Map<BedrockCube, Bounds> BOUNDS = new WeakHashMap<>();
    private static StickerPicker pending;
    private final Vector4f horizontal = new Vector4f();
    private final Vector4f vertical = new Vector4f();
    private float mouseX, mouseY;
    private float nearest = 1;
    private Surface hit;
    private ItemStack item;
    private ResourceLocation texture;
    private final Matrix4f clip = new Matrix4f();
    private final Matrix4f rest = new Matrix4f();
    private final PoseStack.Pose identity = new PoseStack().last();
    private Faces faces;

    private StickerPicker() {}

    public static void request(double x, double y) {
        // Several mouse events can arrive before a single gun draw.
        if (pending == null || pending.faces != null) pending = new StickerPicker();
        var window = Minecraft.getInstance().getWindow();
        pending.mouseX = (float) (2 * x / window.getGuiScaledWidth() - 1);
        pending.mouseY = (float) (1 - 2 * y / window.getGuiScaledHeight());
    }

    public static boolean active() {
        return pending != null;
    }

    public static Surface finish() {
        StickerPicker pick = pending;
        pending = null;
        return pick == null ? null : pick.hit;
    }

    public static void capture(BedrockPart part, PoseStack pose, ItemDisplayContext context, VertexConsumer consumer) {
        if (pending == null || context == null || !context.firstPerson() || part.cubes.isEmpty()
                || !PbrRenderer.canCaptureGunPart() || IrisShaderCompat.isShadowPass()) return;
        ItemStack current = GunRecolorManager.currentRenderItem();
        if (current == null || current.isEmpty()
                || GunRecolorGuiState.stickerPreview(GunRecolorManager.currentGun()) == null) return;
        pending.test(part, pose, current, consumer);
    }

    private void test(BedrockPart part, PoseStack pose, ItemStack current, VertexConsumer consumer) {
        if (faces == null) faces = new Faces(consumer);
        if (item != current) {
            item = current;
            texture = GunRecolorManager.originalTexture(current);
        }
        clip.set(RenderSystem.getProjectionMatrix()).mul(RenderSystem.getModelViewMatrix()).mul(pose.last().pose());
        // The cursor ray is the intersection of these two planes in the cube's local frame.
        horizontal.set(clip.m00() - mouseX * clip.m03(), clip.m10() - mouseX * clip.m13(),
                clip.m20() - mouseX * clip.m23(), clip.m30() - mouseX * clip.m33());
        vertical.set(clip.m01() - mouseY * clip.m03(), clip.m11() - mouseY * clip.m13(),
                clip.m21() - mouseY * clip.m23(), clip.m31() - mouseY * clip.m33());
        boolean prepared = false;
        for (BedrockCube cube : part.cubes) {
            Bounds bounds = BOUNDS.get(cube);
            if (bounds != null && (!bounds.intersects(horizontal) || !bounds.intersects(vertical))) continue;
            if (!prepared) {
                if (!ChallengeCamoVertices.restPose(rest, part)) return;
                prepared = true;
            }
            // TaCZ's public min/max omit inflation. Measure actual vertices once for static cubes.
            boolean measure = bounds == null && (cube.getClass() == BedrockCubeBox.class
                    || cube.getClass() == BedrockCubePerFace.class);
            faces.measuring = measure ? new Bounds() : null;
            faces.corner = 0;
            cube.compile(identity, faces, 0, 0, 1, 1, 1, 1);
            if (measure) BOUNDS.put(cube, faces.measuring);
        }
    }

    private static final class Bounds {
        private final Vector3f min = new Vector3f(Float.POSITIVE_INFINITY);
        private final Vector3f max = new Vector3f(Float.NEGATIVE_INFINITY);

        boolean intersects(Vector4f plane) {
            float x = plane.x * (min.x + max.x);
            float y = plane.y * (min.y + max.y);
            float z = plane.z * (min.z + max.z);
            float extent = Math.abs(plane.x) * (max.x - min.x) + Math.abs(plane.y) * (max.y - min.y)
                    + Math.abs(plane.z) * (max.z - min.z);
            return Math.abs(x + y + z + 2 * plane.w) <= extent + 1e-5f;
        }
    }

    private static final class Corner {
        final Vector3f local = new Vector3f();
        float x, y, z, w, u, v;
    }

    private final class Faces extends VertexConsumerWrapper {
        private final Corner[] quad = {new Corner(), new Corner(), new Corner(), new Corner()};
        private Bounds measuring;
        private int corner;

        Faces(VertexConsumer unused) {
            super(unused);
        }

        @Override
        public void vertex(float x, float y, float z, float red, float green, float blue, float alpha,
                           float u, float v, int overlay, int light, float nx, float ny, float nz) {
            Corner p = quad[corner++];
            p.local.set(x, y, z);
            if (measuring != null) {
                measuring.min.min(p.local);
                measuring.max.max(p.local);
            }
            p.u = u;
            p.v = v;
            p.w = clip.m03() * x + clip.m13() * y + clip.m23() * z + clip.m33();
            p.x = horizontal.dot(x, y, z, 1);
            p.y = vertical.dot(x, y, z, 1);
            p.z = clip.m02() * x + clip.m12() * y + clip.m22() * z + clip.m32();
            if (corner == 4) {
                triangle(quad[0], quad[1], quad[2], nx, ny, nz);
                triangle(quad[0], quad[2], quad[3], nx, ny, nz);
                corner = 0;
            }
        }
    }

    private void triangle(Corner a, Corner b, Corner c, float nx, float ny, float nz) {
        // Homogeneous edge tests also handle a quad that intersects the near plane while zoomed in.
        float wa = b.x * c.y - b.y * c.x;
        float wb = c.x * a.y - c.y * a.x;
        float wc = a.x * b.y - a.y * b.x;
        float sum = wa + wb + wc;
        if (sum == 0 || wa * sum < 0 || wb * sum < 0 || wc * sum < 0) return;
        wa /= sum;
        wb /= sum;
        wc /= sum;
        float w = wa * a.w + wb * b.w + wc * c.w;
        float depth = (wa * a.z + wb * b.z + wc * c.z) / w;
        if (!(w > 0 && depth >= -1 && depth < nearest)) return;
        float u = wa * a.u + wb * b.u + wc * c.u;
        float v = wa * a.v + wb * b.v + wc * c.v;
        if (!GunRecolorManager.visibleTexel(texture, u, v)) return;
        nearest = depth;
        hit = null;
        // A mounted optic occludes the gun but is not a surface of the gun itself.
        if (!(item.getItem() instanceof IGun)) return;

        Vector3f point = new Vector3f(a.local).mul(wa).fma(wb, b.local).fma(wc, c.local);
        Vector3f normal = new Vector3f(nx, ny, nz).normalize();
        // A tangent along a constant screen Y, oriented towards increasing screen X.
        Vector3f dx = new Vector3f(horizontal.x, horizontal.y, horizontal.z);
        Vector3f dy = new Vector3f(vertical.x, vertical.y, vertical.z);
        Vector3f right = dy.cross(normal, new Vector3f()).normalize();
        if (right.dot(dx) < 0) right.negate();
        Vector3f down = normal.cross(right, new Vector3f());
        if (down.dot(dy) > 0) down.negate();
        if (!right.isFinite() || !down.isFinite()) return;
        hit = new Surface(rest.transformPosition(point), rest.transformDirection(right).normalize(),
                rest.transformDirection(down).normalize(), rest.transformDirection(normal).normalize());
    }
}
