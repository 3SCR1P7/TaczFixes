package com.ssscript.taczfixes.client.render;

import com.tacz.guns.client.model.bedrock.BedrockCube;
import com.tacz.guns.client.model.bedrock.BedrockCubeBox;
import com.tacz.guns.client.model.bedrock.BedrockCubePerFace;
import com.tacz.guns.client.model.bedrock.BedrockModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import org.joml.Intersectionf;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

/** A stable display area on the gun's side, measured in rest-pose model pixels. */
record FinishGeometry(float side, float height, float length, float scale, Mount mount) {
    record DripPoint(float x, float y, float z) {}
    record ForeEnd(float muzzleWidth, float guardWidth) {}
    record Stock(float start, float center, float radius, float width) {}
    record Magazine(float center, float slope, float width) {}
    record Mount(String receiver, float halfWidth, float rear, float muzzleY, float muzzleZ,
                 DripPoint forward, DripPoint aft, Stock stock, Magazine magazine, ForeEnd foreEnd) {
        Mount(String receiver, float halfWidth, float rear, float muzzleY, float muzzleZ) {
            this(receiver, halfWidth, rear, muzzleY, muzzleZ, null, null, null, null, null);
        }
    }

    private static final Map<BedrockModel, Optional<FinishGeometry>> CACHE = new WeakHashMap<>();
    private static final Map<BedrockModel, Map<String, Optional<FinishGeometry>>> ARMOR = new WeakHashMap<>();
    private static final Map<BedrockPart, Boolean> BODY_PARTS = new WeakHashMap<>();
    private static final int RESOLUTION = 4;

    static FinishGeometry find(BedrockModel model) {
        return CACHE.computeIfAbsent(model, key -> measure(key, false, null)).orElse(null);
    }

    static FinishGeometry armor(BedrockModel model, String stockNode) {
        if ("stock_default".equals(stockNode) && model.getNode("stock_default") == null
                && model.getNode("stock_pos") != null) stockNode = null;
        var fits = ARMOR.computeIfAbsent(model, key -> new HashMap<>());
        return fits.computeIfAbsent(stockNode, key -> measure(model, true, key)).orElse(null);
    }

    static void clear() {
        CACHE.clear();
        ARMOR.clear();
        BODY_PARTS.clear();
    }

    private static Optional<FinishGeometry> measure(BedrockModel model, boolean armor, String stockNode) {
        Silhouette silhouette = new Silhouette(armor);
        for (BedrockPart root : model.getShouldRender()) {
            if (!silhouette.collect(root, 0, false)) return Optional.empty();
        }
        return Optional.ofNullable(silhouette.locate(model, stockNode));
    }

    // Measure the selected stock separately so it cannot pull the receiver or wing hinges back.
    private static Silhouette measureStock(BedrockModel gun, String stockNode) {
        BedrockPart stock = stockNode == null ? null : gun.getNode(stockNode);
        if (stock == null) return null;
        Silhouette tail = new Silhouette(false);
        return tail.collect(stock, 0, true) && !tail.boxes.isEmpty() && tail.rasterize() ? tail : null;
    }

    // The actual draw can be an offhand copy or a LOD model with different part instances.
    static boolean canAnchor(BedrockPart part) {
        return BODY_PARTS.computeIfAbsent(part, node -> {
            for (BedrockPart current = node; current != null; current = current.getParent()) {
                if (auxiliary(current.name)) return false;
            }
            return true;
        });
    }

    private static boolean auxiliary(String name) {
        if (name == null) return false;
        String key = name.toLowerCase(Locale.ROOT);
        return switch (key) {
            case "lefthand", "righthand", "lefthand_pos", "righthand_pos", "left_hand", "right_hand",
                    "thirdperson_hand", "camera", "positioning", "muzzle_flash", "reticle", "shell",
                    "additional_magazine", "mag", "mag_standard", "mag_and_bullet", "mag_and_chain",
                    "grip", "grip_lower", "pistol_grip", "foregrip", "wood_stock", "stock_default" -> true;
            default -> key.startsWith("oem_stock") || key.startsWith("magazine") || key.startsWith("mag_extended")
                    || key.startsWith("bullet") || key.startsWith("text_show");
        };
    }

    private record Box(String part, Matrix4f inverse, Vector3f min, Vector3f max, Vector3f low, Vector3f high) {}

    private static final class Silhouette {
        private final List<Box> boxes = new ArrayList<>();
        private final boolean armor;
        private float triggerTop = Float.POSITIVE_INFINITY, guardRear = Float.NEGATIVE_INFINITY;
        private int remainingParts = 16384;
        private int front = Integer.MAX_VALUE, top = Integer.MAX_VALUE;
        private int rear = Integer.MIN_VALUE, bottom = Integer.MIN_VALUE;
        private int stride;
        private float[] left, right;

        Silhouette(boolean armor) {
            this.armor = armor;
        }

        boolean collect(BedrockPart part, int depth, boolean wholePart) {
            if (depth > 96 || --remainingParts < 0) return false;
            if (!wholePart && auxiliary(part.name) && !(armor && "wood_stock".equals(part.name))) return true;
            if (armor && "attachment_adapter".equals(part.name)) return true;
            // Visibility, offsets and scale may already reflect an active animation.
            if (!part.cubes.isEmpty()) {
                Matrix4f frame = new Matrix4f();
                if (!ChallengeCamoVertices.restPose(frame, part)) return false;
                frame.scale(1f / 16);
                Matrix4f inverse = frame.invertAffine(new Matrix4f());
                String name = part.name;
                if (name == null && part.getParent() != null) name = part.getParent().name;
                for (BedrockCube cube : part.cubes) {
                    if (boxes.size() >= 32768) return false;
                    if (cube instanceof BedrockCubeBox box) {
                        add(name, frame, inverse, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
                    } else if (cube instanceof BedrockCubePerFace box) {
                        add(name, frame, inverse, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
                    }
                }
            }
            for (BedrockPart child : part.children) {
                if (!collect(child, depth + 1, wholePart)) return false;
            }
            return true;
        }

        private void add(String name, Matrix4f frame, Matrix4f inverse, float x0, float y0, float z0,
                         float x1, float y1, float z1) {
            if (x1 <= x0 || y1 <= y0 || z1 <= z0) return;
            Vector3f low = new Vector3f(), high = new Vector3f();
            frame.transformAab(x0, y0, z0, x1, y1, z1, low, high);
            // Match the encodable model-coordinate range, including the path with stickers.
            if (!low.isFinite() || !high.isFinite() || low.x < -32 || high.x > 32
                    || low.y < -64 || high.y > 64 || low.z < -85 || high.z > 85) return;
            front = Math.min(front, floor(low.z));
            rear = Math.max(rear, ceil(high.z));
            top = Math.min(top, floor(low.y));
            bottom = Math.max(bottom, ceil(high.y));
            if (armor && name != null && name.startsWith("trigger")) {
                guardRear = Math.max(guardRear, high.z);
                if (!name.contains("guard")) triggerTop = Math.min(triggerTop, low.y);
            }
            boxes.add(new Box(name, inverse, new Vector3f(x0, y0, z0), new Vector3f(x1, y1, z1), low, high));
        }

        private static int floor(float value) {
            return (int) Math.floor(value * RESOLUTION);
        }

        private static int ceil(float value) {
            return (int) Math.ceil(value * RESOLUTION);
        }

        private static float pixel(int cell) {
            return (cell + 0.5f) / RESOLUTION;
        }

        // Intersect each lateral scanline with the oriented box. An inclined barrel or grip
        // must not fill the empty corners of its axis-aligned bounding box.
        private boolean rasterize() {
            stride = rear - front + 2;
            int size = stride * (bottom - top + 2);
            left = new float[size];
            right = new float[size];
            Arrays.fill(left, Float.POSITIVE_INFINITY);
            int budget = 2_000_000;
            Vector3f origin = new Vector3f(), ray = new Vector3f();
            Vector2f range = new Vector2f();
            for (Box box : boxes) {
                int start = floor(box.low.z), end = ceil(box.high.z);
                int first = floor(box.low.y), last = ceil(box.high.y);
                budget -= (end - start) * (last - first);
                if (budget < 0) return false;
                box.inverse.transformDirection(1, 0, 0, ray);
                for (int y = first; y < last; y++) {
                    for (int z = start; z < end; z++) {
                        box.inverse.transformPosition(-32, pixel(y), pixel(z), origin);
                        if (!Intersectionf.intersectRayAab(origin, ray, box.min, box.max, range)) continue;
                        int index = (y - top + 1) * stride + z - front + 1;
                        left[index] = Math.min(left[index], range.x);
                        right[index] = Math.max(right[index], range.y);
                    }
                }
            }
            return true;
        }

        FinishGeometry locate(BedrockModel model, String stockNode) {
            if (boxes.isEmpty() || rear - front < 2 * RESOLUTION) return null;
            if (!rasterize()) return null;
            int size = left.length;

            // A one-cell empty border makes both sweeps safe. The summed-area table
            // measures sustained horizontal coverage on both sides of each candidate.
            int[] area = new int[size];
            int[] edge = new int[size];
            long sumZ = 0, sumY = 0;
            for (int i = stride; i < size; i++) {
                area[i] = area[i - stride];
                if (i % stride != 0) area[i] += area[i - 1] - area[i - stride - 1];
                if (right[i] <= left[i]) continue;
                area[i]++;
                sumZ += i % stride;
                sumY += i / stride;
                edge[i] = 1 + Math.min(Math.min(edge[i - 1], edge[i - stride]),
                        Math.min(edge[i - stride - 1], edge[i - stride + 1]));
            }
            int count = area[size - 1];
            if (count < 16) return null;
            float centerZ = (float) sumZ / count, centerY = (float) sumY / count;
            float longest = 0;
            for (int row = 1; row <= bottom - top; row++) {
                int end = (row + 1) * stride - 1;
                longest = Math.max(longest, area[end] - area[end - stride]);
            }
            float best = 0;
            int winner = -1;
            int reach = Math.min(5 * RESOLUTION, Math.max(RESOLUTION, (rear - front) / 5));
            for (int i = size - stride - 1; i >= stride; i--) {
                if (edge[i] == 0) continue;
                edge[i] = Math.min(edge[i], 1 + Math.min(Math.min(edge[i + 1], edge[i + stride]),
                        Math.min(edge[i + stride - 1], edge[i + stride + 1])));
                int z = i % stride, y = i / stride;
                int above = Math.max(0, y - 2 * RESOLUTION - 1) * stride;
                int below = Math.min(bottom - top, y + 2 * RESOLUTION) * stride;
                int a = Math.max(0, z - reach - 1), b = Math.min(rear - front, z + reach);
                int covered = area[below + b] - area[above + b] - area[below + a] + area[above + a];
                float coverage = (float) covered / ((2 * reach + 1) * (4 * RESOLUTION + 1));
                float margin = Math.min(1, edge[i] / (2f * RESOLUTION));
                float thickness = Math.min(1, (right[i] - left[i]) / 2.5f);
                float distance = (Math.abs(z - centerZ) + 2 * Math.abs(y - centerY)) / reach;
                float span = (area[(y + 1) * stride - 1] - area[y * stride - 1]) / longest;
                float score = 0.32f * coverage + 0.26f * margin + 0.08f * thickness
                        + 0.16f / (1 + distance) + 0.18f * span;
                if (score > best) {
                    best = score;
                    winner = i;
                }
            }
            if (winner < 0) return null;
            float side = (left[winner] + right[winner]) * 0.5f - 32;
            float radius = (edge[winner] - 0.5f) / RESOLUTION;
            float scale = Math.max(0.55f, Math.min(1.35f, radius / 1.75f));
            float y = pixel(top + winner / stride - 1);
            float z = pixel(front + winner % stride - 1);
            if (armor) {
                // On bullpups the trigger can sit directly under the moving lower wing.
                y = Math.max(y - 1.65f * scale, Math.min(y, triggerTop - 1.65f * scale));
                // A side rail or bolt handle can bias the widest scanline away from the bore.
                BedrockPart muzzle = model.getNode("muzzle_flash");
                Matrix4f frame = new Matrix4f();
                if (muzzle != null && ChallengeCamoVertices.restPose(frame, muzzle)
                        && Math.abs(frame.m30() - side) < 1.5f * scale) side = frame.m30();
            }
            return new FinishGeometry(side, y, z, scale, mount(model, side, y, z, scale, stockNode));
        }

        // Measure once in the bind pose. The muzzle locator is often outside the rendered bone tree.
        private Mount mount(BedrockModel model, float x, float y, float z, float scale, String stockNode) {
            float muzzleY = 0, muzzleZ = (front / (float) RESOLUTION - z) / scale;
            BedrockPart muzzle = model.getNode("muzzle_flash");
            Matrix4f locator = new Matrix4f();
            if (muzzle != null && ChallengeCamoVertices.restPose(locator, muzzle)) {
                float dx = (locator.m30() - x) / scale;
                float dy = (locator.m31() - y) / scale;
                float dz = (locator.m32() - z) / scale;
                if (Math.abs(dx) < 3 && Math.abs(dy) < 5 && dz < -2 && dz > muzzleZ - 8) {
                    muzzleY = dy;
                    muzzleZ = dz;
                }
            }
            float width = 0, best = 0;
            String receiver = null;
            for (Box box : boxes) {
                if (armor && box.part != null && (box.part.endsWith("bolt") || box.part.equals("slide")
                        || box.part.equals("charging_handle"))) continue;
                float start = (box.low.z - z) / scale, end = (box.high.z - z) / scale;
                float topY = (box.low.y - y) / scale, bottomY = (box.high.y - y) / scale;
                float x0 = (box.low.x - x) / scale, x1 = (box.high.x - x) / scale;
                if (start > 2 || end < -6 || topY > 0.7f || bottomY < -0.7f) continue;
                if (x0 <= 0.5f && x1 >= -0.5f) width = Math.max(width, Math.max(-x0, x1));
                float overlap = Math.min(2, end) - Math.max(-2, start);
                float area = (Math.min(1, bottomY) - Math.max(-1, topY))
                        * (Math.min(1, x1) - Math.max(-1, x0));
                if (box.part != null && overlap > 0 && area * overlap > best) {
                    best = area * overlap;
                    receiver = box.part;
                }
            }
            if (armor) {
                // Muzzle flash locators often sit several pixels in front of short barrels.
                float nose = (front / (float) RESOLUTION - z) / scale;
                float end = (rear / (float) RESOLUTION - z) / scale;
                Silhouette tail = measureStock(model, stockNode);
                boolean mounted = tail != null && tail.rear >= rear - RESOLUTION;
                float heel = mounted ? Math.max(end, (tail.rear / (float) RESOLUTION - z) / scale) : end;
                float start = mounted ? (tail.front / (float) RESOLUTION - z) / scale : heel - (heel - nose) * .27f;
                if (mounted) start = Math.max(start, Math.min(end, start + 1.25f));
                start = Math.max(start, nose + (heel - nose) * .59f);
                // Keep the falling edge behind the guard, even on a short or folded stock.
                start = Math.max(start, (guardRear - z) / scale + 2.5f);
                boolean integral = tail == null && "stock_default".equals(stockNode) && model.getNode("stock_pos") == null
                        && rear - front >= 15 * RESOLUTION;
                // Some stock_default nodes only contain the pistol grip or an end cap.
                Stock profile;
                if ((mounted || integral) && heel - start >= Math.max(3.5f, 4 / scale)) {
                    profile = (mounted ? tail : this).stock(start, x, y, scale);
                } else {
                    heel = end;
                    profile = new Stock(end, 0, .9f, .8f);
                }
                // A wide handguard should not determine the width of the entire receiver.
                int span = Math.min(rear, ceil(z + start * scale)) - front;
                int guard = front + span / 4, body = front + span / 2;
                ForeEnd foreEnd = new ForeEnd(armorWidth(x, y, scale, front, guard, 0),
                        armorWidth(x, y, scale, guard, body, 0));
                float receiverWidth = armorWidth(x, y, scale, front + span * 3 / 5, front + span * 9 / 10, .25f);
                if (receiverWidth > 0 && width > 0) width = Math.min(width, receiverWidth);
                return new Mount(receiver, Math.max(0.68f, Math.min(2.8f, width)), heel, muzzleY, nose,
                        null, null, profile, magazine(model, y, z, scale), foreEnd);
            }
            float barrel = Math.max(muzzleZ, -16);
            return new Mount(receiver, Math.max(0.68f, Math.min(2.8f, width)), (rear / (float) RESOLUTION - z) / scale,
                    muzzleY, Math.min(-2.8f, muzzleZ),
                    underside(x, y, z, scale, 0.72f * barrel, 0.27f),
                    underside(x, y, z, scale, 0.40f * barrel, 0.73f), null, null, null);
        }

        // Only count the width shared by both sides of the bore. A bolt handle can stick out on one side.
        private float armorWidth(float x, float y, float scale, int first, int end, float meanWeight) {
            int low = Math.max(top, floor(y - 1.6f * scale));
            int high = Math.min(bottom, ceil(y + 1.6f * scale));
            float peak = 0, sum = 0;
            int samples = 0;
            for (int column = first; column < end; column++) {
                float radius = 0;
                for (int row = low; row < high; row++) {
                    int i = (row - top + 1) * stride + column - front + 1;
                    radius = Math.max(radius, Math.min(32 + x - left[i], right[i] - 32 - x));
                }
                if (radius <= 0) continue;
                peak = Math.max(peak, radius);
                sum += radius;
                samples++;
            }
            // Blend with the typical section so a single wide fitting cannot inflate the whole shell.
            return samples == 0 ? 0 : (peak + meanWeight * (sum / samples - peak)) / scale;
        }

        // Fit the luminous insert to the exposed magazine, independently of the receiver.
        // Two horizontal slices capture the rake even on a curved magazine.
        private Magazine magazine(BedrockModel model, float y, float z, float scale) {
            BedrockPart root = model.getNode("mag_standard");
            if (root == null || rear - front < 15 * RESOLUTION) return null;
            Silhouette mag = new Silhouette(false);
            if (!mag.collect(root, 0, true)) return null;
            float start = y + 2.65f * scale;
            float end = Math.min(y + 5.35f * scale, mag.bottom / (float) RESOLUTION - 0.25f * scale);
            if (end < start + 0.48f * scale) return null;
            Vector2f first = mag.sectionAt(start), last = mag.sectionAt(end);
            if (first == null || last == null) return null;
            float slope = (last.x - first.x) / (end - start);
            return new Magazine((first.x - z) / scale, slope, Math.min(first.y, last.y) / scale);
        }

        private Vector2f sectionAt(float y) {
            float min = Float.POSITIVE_INFINITY, max = Float.NEGATIVE_INFINITY;
            for (Box box : boxes) {
                if (y < box.low.y || y > box.high.y) continue;
                min = Math.min(min, box.low.z);
                max = Math.max(max, box.high.z);
            }
            return max > min ? new Vector2f((min + max) * 0.5f, max - min) : null;
        }

        private Stock stock(float start, float x, float y, float scale) {
            float high = Float.POSITIVE_INFINITY, low = Float.NEGATIVE_INFINITY, width = 0;
            int first = rear - Math.max(1, (rear - front) / 12);
            for (int row = top; row < bottom; row++) {
                float dy = (pixel(row) - y) / scale;
                if (dy < -2.5f || dy > 5.2f) continue;
                for (int column = first; column < rear; column++) {
                    int i = (row - top + 1) * stride + column - front + 1;
                    if (right[i] - left[i] < 0.45f * scale) continue;
                    high = Math.min(high, dy);
                    low = Math.max(low, dy);
                    width = Math.max(width, Math.max(right[i] - 32 - x, 32 + x - left[i]) / scale);
                }
            }
            if (width == 0) return new Stock(start, 0, 0.9f, 0.8f);
            return new Stock(start, (high + low) * 0.5f, (low - high) * 0.5f, Math.min(2.5f, width));
        }

        // Reuse the cached silhouette scan, including rotated cubes. Skip gaps and
        // deep protrusions where there is no exposed edge under the handguard.
        private DripPoint underside(float x, float y, float z, float scale, float distance, float across) {
            int column = floor(z + distance * scale);
            if (column < front || column >= rear) return null;
            for (int row = bottom - 1; row >= top; row--) {
                int index = (row - top + 1) * stride + column - front + 1;
                if (right[index] <= left[index]) continue;
                float edge = ((row + 1f) / RESOLUTION - y) / scale;
                if (edge < -1.5f || edge > 3.0f) return null;
                float side = left[index] + across * (right[index] - left[index]) - 32;
                return new DripPoint((side - x) / scale, edge, (pixel(column) - z) / scale);
            }
            return null;
        }
    }
}
