package com.ssscript.taczfixes.client.util;

import com.tacz.guns.client.model.BedrockAttachmentModel;
import com.tacz.guns.client.model.bedrock.BedrockCube;
import com.tacz.guns.client.model.bedrock.BedrockCubeBox;
import com.tacz.guns.client.model.bedrock.BedrockCubePerFace;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

/** Finds a solid, continuous handhold below the attachment rail in the model's rest pose. */
final class AutomaticGripLocator {
    private static final Map<BedrockAttachmentModel, Optional<Grip>> CACHE = new WeakHashMap<>();
    // Eight samples per model pixel. Each long stores one complete lateral (X) scanline.
    private static final int SCALE = 8;
    private static final int HEIGHT = 7 * SCALE;
    private static final int LENGTH = 14 * SCALE;
    private static final int RAIL = 3;
    private final long[] rows = new long[HEIGHT * LENGTH];
    private int remainingSamples = 500_000;
    private int remainingParts = 1024;
    private int bottom;
    private final List<Candidate> candidates = new ArrayList<>();
    private Candidate best;

    static Grip find(BedrockAttachmentModel model) {
        return CACHE.computeIfAbsent(model, AutomaticGripLocator::analyze).orElse(null);
    }

    private static Optional<Grip> analyze(BedrockAttachmentModel model) {
        AutomaticGripLocator grid = new AutomaticGripLocator();
        // Bedrock's model origin is 24 pixels above the attachment mount.
        Matrix4f origin = new Matrix4f().translation(32f, -24f * SCALE, LENGTH / 2f).scale(SCALE);
        for (BedrockPart root : model.getShouldRender()) {
            if (!grid.collect(root, origin, 0)) return Optional.empty();
        }
        return Optional.ofNullable(grid.locate());
    }

    private Grip locate() {
        if (bottom < SCALE || resemblesHousing()) return null;
        scan(true);
        // A shallow horizontal run on a tall assembly is often a bipod mount.
        if (bottom < HEIGHT) scan(false);
        if (best != null) return result(0f);
        scanFrames();
        return best == null ? findHorizontalGrip() : result(handStopReach(best.contact));
    }

    // The GRIP slot also accepts shields, folded bipods and laser housings.
    // Look for a broad plate, widely separated legs or a low, boxy silhouette.
    private boolean resemblesHousing() {
        int front = LENGTH;
        int back = -1;
        int occupied = 0;
        int wide = 0;
        int split = 0;
        for (int y = RAIL; y < bottom; y++) {
            for (int z = 0; z < LENGTH; z++) {
                long mask = rows[y * LENGTH + z];
                int filled = Long.bitCount(mask);
                if (filled < 2) continue;
                int width = 64 - Long.numberOfLeadingZeros(mask) - Long.numberOfTrailingZeros(mask);
                if (width > 4 * SCALE) wide++;
                if (width - filled >= SCALE) split++;
                front = Math.min(front, z);
                back = Math.max(back, z);
                occupied++;
            }
        }
        if (occupied == 0 || wide * 8 > occupied || split * 2 > occupied) return true;
        int length = back - front + 1;
        int height = bottom - RAIL;
        return height < 2 * SCALE && length > height * 1.5f && occupied > length * height * 0.65f;
    }

    private Grip result(float extraReach) {
        // Competing, well separated handles (e.g. bipod legs) make the choice ambiguous.
        float alternativeScore = 0f;
        for (Candidate candidate : candidates) {
            float dx = candidate.center.x - best.center.x;
            float dy = candidate.center.y - best.center.y;
            float dz = candidate.center.z - best.center.z;
            if (dx * dx + dy * dy + dz * dz > 4 * SCALE * SCALE) {
                alternativeScore = Math.max(alternativeScore, candidate.score);
            }
        }
        float ambiguity = Math.max(0f, 1f - (best.score - alternativeScore) / 0.12f);
        float confidence = best.confidence - 0.27f * ambiguity;
        if (confidence < 0.60f) return null;
        float blend = Math.min(1f, (confidence - 0.55f) / 0.35f);
        return armTip(best.contact, best.ramp, blend * blend * (3f - 2f * blend), extraReach);
    }

    // A tall, hollow rear stop supports the heel of the palm. The arm tip extends
    // forward along the flat pad between the stops, at the same height.
    private float handStopReach(Contact contact) {
        int start = (int) (contact.z + LENGTH / 2f);
        int rear = -1;
        for (int z = start; z >= 0; z--) {
            if (!supportsPalm(rows[(RAIL - 1) * LENGTH + z])) break;
            if (!supportsPalm(rows[(RAIL + 2) * LENGTH + z])) continue;
            int gap = rear - z - 1;
            if (rear >= 0 && gap >= 2 * SCALE) {
                if (gap > 6 * SCALE) break;
                return Math.min(1.5f, gap / (3f * SCALE));
            }
            if (start - z > SCALE) break;
            rear = z;
        }
        return 0f;
    }

    private static Grip armTip(Contact contact, boolean ramp, float weight, float extraReach) {
        // grip_hand marks the end of the arm. The palm bears on the model a little
        // behind it, especially when the hand lies along a shallow angled grip.
        float radius = contact.width / (2f * SCALE);
        float reach = ramp ? Math.min(1.25f, 0.65f + radius) : Math.min(0.75f, 0.25f + radius * 0.5f);
        return new Grip(contact.x / SCALE, contact.y / SCALE, contact.z / SCALE - reach - extraReach, radius, weight);
    }

    // A low-profile horizontal grip has two raised stops joined by a shallow,
    // continuous pad. A flat laser housing alone does not provide this shape.
    private Grip findHorizontalGrip() {
        if (bottom > 2 * SCALE) return null;
        int frontStop = -1;
        float bestScore = 0f;
        Contact support = null;
        for (int z = 0; z < LENGTH; z++) {
            long pad = rows[(RAIL - 1) * LENGTH + z];
            if (!supportsPalm(pad)) {
                frontStop = -1;
                continue;
            }
            if (!supportsPalm(rows[(RAIL + 2) * LENGTH + z])) continue;
            int gap = z - frontStop - 1;
            if (frontStop >= 0 && gap >= SCALE && gap <= 6 * SCALE) {
                int tip = frontStop + 1 + gap / 4;
                int y = RAIL;
                while (y < bottom && supportsPalm(rows[y * LENGTH + tip])) y++;
                long mask = rows[(y - 1) * LENGTH + tip];
                float score = gap - Math.abs((frontStop + z - LENGTH) * 0.5f);
                if (score > bestScore && y <= RAIL + 2) {
                    bestScore = score;
                    int low = Long.numberOfTrailingZeros(mask);
                    int high = 64 - Long.numberOfLeadingZeros(mask);
                    support = new Contact((low + high) * 0.5f - 32f, y, tip + 0.5f - LENGTH / 2f, high - low);
                }
            }
            frontStop = z;
        }
        return support == null ? null : armTip(support, false, 0.85f, 0f);
    }

    private static boolean supportsPalm(long mask) {
        int width = Long.bitCount(mask);
        return width >= 4 && width <= 16 && (mask & (3L << 31)) == (3L << 31)
                && width == 64 - Long.numberOfLeadingZeros(mask) - Long.numberOfTrailingZeros(mask);
    }

    private boolean collect(BedrockPart part, Matrix4f parent, int depth) {
        if (depth > 48 || --remainingParts < 0) return false;
        if (!part.visible) return true;
        // Rotated cubes are anonymous child parts and do not appear in the named bone index.
        Matrix4f frame = new Matrix4f(parent).translate(part.x, part.y, part.z)
                .rotateZYX(part.getInitRotZ(), part.getInitRotY(), part.getInitRotX())
                .scale(part.xScale, part.yScale, part.zScale);
        if (!frame.isFinite() || Math.abs(frame.determinant()) < 1.0e-6f) return true;
        Matrix4f inverse = new Matrix4f(frame).invert();
        for (BedrockCube cube : part.cubes) {
            if (--remainingSamples < 0) return false;
            if (cube instanceof BedrockCubeBox box) {
                fill(frame, inverse, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
            } else if (cube instanceof BedrockCubePerFace box) {
                fill(frame, inverse, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
            }
            if (remainingSamples < 0) return false;
        }
        for (BedrockPart child : part.children) {
            if (!collect(child, frame, depth + 1)) return false;
        }
        return true;
    }

    private void fill(Matrix4f frame, Matrix4f inverse, float x0, float y0, float z0, float x1, float y1, float z1) {
        if (x1 <= x0 || y1 <= y0 || z1 <= z0) return;
        Vector3f min = new Vector3f();
        Vector3f max = new Vector3f();
        frame.transformAab(x0, y0, z0, x1, y1, z1, min, max);
        int left = Math.max(0, (int) Math.floor(min.x));
        int right = Math.min(64, (int) Math.ceil(max.x));
        int top = Math.max(0, (int) Math.floor(min.y));
        int base = Math.min(HEIGHT, (int) Math.ceil(max.y));
        int front = Math.max(0, (int) Math.floor(min.z));
        int back = Math.min(LENGTH, (int) Math.ceil(max.z));
        if (right <= left || base <= top || back <= front) return;
        remainingSamples -= (right - left) * (base - top) * (back - front);
        if (remainingSamples < 0) return;
        // Test in cube space so a sloped grip does not fill its entire bounding box.
        Vector3f local = new Vector3f();
        for (int y = top; y < base; y++) {
            for (int z = front; z < back; z++) {
                int index = y * LENGTH + z;
                for (int x = left; x < right; x++) {
                    long bit = 1L << x;
                    if ((rows[index] & bit) != 0) continue;
                    inverse.transformPosition(local.set(x + 0.5f, y + 0.5f, z + 0.5f));
                    if (local.x >= x0 && local.x <= x1 && local.y >= y0 && local.y <= y1
                            && local.z >= z0 && local.z <= z1) {
                        rows[index] |= bit;
                        bottom = Math.max(bottom, y + 1);
                    }
                }
            }
        }
    }

    // Slice down the handle for vertical grips and along the rail for shallow angled grips.
    // Keep separate spans for open frames so the wrist cannot land in the cutout.
    private void scan(boolean vertical) {
        int count = vertical ? bottom : LENGTH;
        int limit = vertical ? LENGTH : bottom;
        List<Section> slices = new ArrayList<>();
        for (int i = vertical ? RAIL : 0; i < count; i++) {
            int start = -1;
            for (int j = vertical ? 0 : RAIL; j <= limit; j++) {
                long row = j == limit ? 0L : row(vertical, i, j);
                if (Long.bitCount(row) >= 3) {
                    if (start < 0) start = j;
                } else if (start >= 0) {
                    int depth = j - start;
                    int middle = start + depth / 2;
                    long center = row(vertical, i, middle);
                    int low = Long.numberOfTrailingZeros(center);
                    int high = 64 - Long.numberOfLeadingZeros(center);
                    int width = high - low;
                    // A shallow mounting plate can otherwise join two separate handholds.
                    if ((vertical || j > RAIL + 3) && depth <= 22 && width >= 4 && width <= 22
                            && Long.bitCount(center) >= width * 0.75f && low > 0 && high < 64) {
                        float x = (low + high) * 0.5f - 32f;
                        float y = vertical ? i + 0.5f : (start + j) * 0.5f;
                        float z = (vertical ? (start + j) * 0.5f : i + 0.5f) - LENGTH / 2f;
                        slices.add(new Section(i, x, y, z, width, depth));
                    }
                    start = -1;
                }
            }
        }
        scoreSections(slices, vertical, false);
    }

    // Hollow grips and hand stops can have two thin walls connected by a cap.
    // Track the outer profile for scoring, but require real material at the contact.
    private void scanFrames() {
        List<Section> slices = new ArrayList<>();
        for (int y = RAIL; y < bottom; y++) {
            int front = -1;
            int back = -1;
            long mask = 0L;
            int occupied = 0;
            for (int z = 0; z <= LENGTH; z++) {
                long line = z == LENGTH ? 0L : rows[y * LENGTH + z];
                // A distant projection (e.g. the opposite stop) is a separate profile.
                if (front >= 0 && (z == LENGTH || z - back > SCALE + 2)) {
                    addProfile(slices, y, front, back, mask, occupied);
                    front = -1;
                    mask = 0L;
                    occupied = 0;
                }
                if (Long.bitCount(line) < 3) continue;
                if (front < 0) front = z;
                back = z;
                mask |= line;
                occupied++;
            }
        }
        scoreSections(slices, true, true);
    }

    private static void addProfile(List<Section> slices, int y, int front, int back, long mask, int occupied) {
        int depth = back - front + 1;
        if (occupied < 2 || depth < 3 || occupied * 4 < depth) return;
        // Large sloping grips may have narrow grooves splitting an otherwise solid shaft.
        if (depth > 22 && (depth > 5 * SCALE || occupied < depth - 2)) return;
        int low = Long.numberOfTrailingZeros(mask);
        int high = 64 - Long.numberOfLeadingZeros(mask);
        int width = high - low;
        if (low == 0 || high == 64 || width < 4 || width > 22 || Long.bitCount(mask) * 2 < width) return;
        float x = (low + high) * 0.5f - 32f;
        float z = (front + back + 1 - LENGTH) * 0.5f;
        slices.add(new Section(y, x, y + 0.5f, z, width, depth));
    }

    private void scoreSections(List<Section> slices, boolean vertical, boolean frame) {
        for (int i = 0; i < slices.size(); i++) {
            Section center = slices.get(i);
            Section first = follow(slices, i, -1);
            Section last = follow(slices, i, 1);
            int extent = last.index - first.index + 1;
            int margin = Math.min(center.index - first.index, last.index - center.index);
            if (extent < (frame ? 6 : SCALE) || margin < 2 || center.depth < 4 || center.y < 5f
                    || Math.abs(center.z) > 4 * SCALE) continue;
            boolean flat = false;
            if (!vertical) {
                float rise = Math.abs(last.y - first.y);
                flat = rise < 1.5f && center.y < SCALE;
                if (flat && center.depth < 6) continue;
                if (rise < 4f && extent > 5 * SCALE) continue;
            }
            // Measure from the start of this connected handle, independently of end caps,
            // lights and other projections that may extend below the actual handhold.
            float along = center.index - first.index;
            float target = vertical ? Math.min(1.45f * SCALE, 0.31f * (extent - 1)) : 0.32f * (extent - 1);
            float error = Math.abs(along - target) / Math.min(2f * SCALE, extent);
            // Short hand stops provide support over a smaller span than a full shaft.
            float coverage = Math.min(1f, extent / (frame ? 12f : 19f));
            float support = Math.min(1f, margin / (frame ? 3f : 5f));
            int radius = Math.min(4, margin);
            Section before = follow(slices, i, -1, radius);
            Section after = follow(slices, i, 1, radius);
            // A cross brace between thin struts can briefly look as thick as a solid grip.
            if (before.depth + after.depth < 6) continue;
            float depth = (before.depth + center.depth + after.depth) / 3f;
            float thickness = Math.min(1f, Math.min(center.width, depth) / 7f);
            float deviation = Math.abs(before.width - center.width) + Math.abs(after.width - center.width)
                    + Math.abs(before.depth - center.depth) + Math.abs(after.depth - center.depth);
            float stability = 1f - Math.min(1f, deviation / 18f);
            float confidence = 0.32f * coverage + 0.18f * support + 0.25f * thickness + 0.25f * stability;
            float score = confidence - 0.55f * error - Math.abs(center.width - 10) * 0.008f;
            score -= Math.abs(center.z) * 0.003f + center.y * 0.005f;
            if (flat) score -= 0.15f;
            if (frame) confidence = Math.min(0.85f, confidence * 0.94f);
            if (confidence < 0.60f || score < 0.55f) continue;
            // Check clipped models before ranking, so an outlying leg cannot
            // displace a central handle or prevent a second pass over its profile.
            if (bottom == HEIGHT && (Math.abs(center.z) > 1.5f * SCALE || Math.abs(center.x) > SCALE
                    || confidence < 0.85f)) continue;
            // The stable section identifies the grip. The arm ends at the leading
            // edge of a shallow ramp, which can be well ahead of that section.
            Contact contact = findContact(vertical, center, frame);
            if (contact == null) continue;
            boolean ramp = !vertical && !flat && Math.abs(last.y - first.y) < extent * 0.8f;
            if (ramp) {
                Section front = follow(slices, i, -1, SCALE);
                if (Math.abs(front.y - center.y) <= 0.8f * (center.z - front.z)
                        && Math.abs(front.z) <= 4 * SCALE && Math.abs(front.x - center.x) <= 2.5f) {
                    Contact tip = findContact(false, front, false);
                    if (tip != null) contact = tip;
                }
            }
            Candidate candidate = new Candidate(center, contact, ramp, confidence, score);
            candidates.add(candidate);
            if (best == null || score > best.score) best = candidate;
        }
    }

    private Contact findContact(boolean vertical, Section section, boolean frame) {
        // Y grows down and positive Z points towards the stock. Sample the forward
        // face of a shaft or the upper face of a ramp, inset from its outer skin.
        float across = vertical ? section.z + LENGTH / 2f : section.y;
        int start = Math.round(across - section.depth * 0.5f);
        int inset = frame ? 0 : Math.round((section.depth - 1) * (vertical ? 0.20f : 0.32f));
        for (int j = start + inset; j <= start + section.depth / 2; j++) {
            long mask = row(vertical, section.index, j);
            int low = Long.numberOfTrailingZeros(mask);
            int high = 64 - Long.numberOfLeadingZeros(mask);
            int width = high - low;
            if (width < Math.max(4f, section.width * 0.6f) || width > 22) continue;
            if (Long.bitCount(mask) < width * (frame ? 0.5f : 0.75f)) continue;
            float x = (low + high) * 0.5f - 32f;
            if (Math.abs(x - section.x) > 2.5f) continue;
            float y = vertical ? section.y : j + 0.5f;
            float z = vertical ? j + 0.5f - LENGTH / 2f : section.z;
            return new Contact(x, y, z, width);
        }
        return null;
    }

    private long row(boolean vertical, int i, int j) {
        return rows[vertical ? i * LENGTH + j : j * LENGTH + i];
    }

    private static Section follow(List<Section> sections, int index, int step) {
        return follow(sections, index, step, LENGTH);
    }

    private static Section follow(List<Section> sections, int index, int step, int limit) {
        Section current = sections.get(index);
        for (int i = index + step; i >= 0 && i < sections.size(); i += step) {
            Section next = sections.get(i);
            int distance = Math.abs(next.index - current.index);
            if (distance > 1) break;
            if (distance == 1 && Math.abs(next.x - current.x) <= 2.5f
                    && Math.abs(next.y - current.y) <= 2.5f && Math.abs(next.z - current.z) <= 2.5f
                    && Math.abs(next.width - current.width) <= 5 && Math.abs(next.depth - current.depth) <= 6) {
                current = next;
                if (--limit == 0) break;
            }
        }
        return current;
    }

    private record Section(int index, float x, float y, float z, int width, int depth) {}

    private record Contact(float x, float y, float z, int width) {}

    private record Candidate(Section center, Contact contact, boolean ramp, float confidence, float score) {}

    record Grip(float x, float y, float z, float radius, float weight) {}
}
