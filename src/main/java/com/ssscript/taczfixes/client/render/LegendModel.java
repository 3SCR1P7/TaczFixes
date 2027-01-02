package com.ssscript.taczfixes.client.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import com.ssscript.taczfixes.client.util.camo.ReactiveFinish;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceProvider;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Bedrock per-face cubes, baked in receiver space. Only the bone palettes change at draw time. */
final class LegendModel {
    private static final Map<ReactiveFinish, LegendModel> MODELS = new EnumMap<>(ReactiveFinish.class);
    private static final String[] SIDES = {"east", "west", "up", "down", "south", "north"};
    // Top left, bottom left, bottom right, top right in Blockbench's UV orientation.
    private static final int[][] CORNERS = {
            {7, 5, 1, 3}, {2, 0, 4, 6}, {2, 6, 7, 3}, {4, 0, 1, 5}, {6, 4, 5, 7}, {3, 1, 0, 2}
    };
    static final int HULL = 0, WINDOW = 2, THRUSTER = 5, GATE = 6,
            DECK = 7, SPARK = 9, TRAIL = 10, PORTAL = 11, FIGHTER = 12,
            BLUEPRINT = 13, NOZZLE = 14, CONTRAIL = 15, LANDING_LIGHTS = 16,
            CORE = 17, CIRCUIT = 18, ARMOR = 19;
    private final DynamicTexture atlas;
    private final Bone[] bones;
    private final Bone fighter;
    private final int base;
    private final Vector3f[] corners = new Vector3f[8];
    private final float[] gate = new float[8];
    private final Matrix4f transform = new Matrix4f();

    static void reload(ResourceProvider resources) {
        MODELS.values().forEach(model -> model.atlas.close());
        MODELS.clear();
        load(resources, ReactiveFinish.DAWN_FLEET, "dawn_fleet");
    }

    private static void load(ResourceProvider resources, ReactiveFinish finish, String name) {
        String stem = "models/legend/" + name;
        try (NativeImage color = NativeImage.read(resources.open(resource(stem + ".png")));
             NativeImage light = NativeImage.read(resources.open(resource(stem + "_emission.png")))) {
            JsonObject jet = finish == ReactiveFinish.DAWN_FLEET ? geometry(resources, "dawn_fighter") : null;
            MODELS.put(finish, new LegendModel(finish, geometry(resources, name), jet, color, light));
        } catch (IOException | RuntimeException ex) {
            LogUtils.getLogger().warn("Could not load legend model {}", name, ex);
        }
    }

    private static JsonObject geometry(ResourceProvider resources, String name) throws IOException {
        try (var reader = resources.openAsReader(resource("models/legend/" + name + ".geo.json"))) {
            return JsonParser.parseReader(reader).getAsJsonObject()
                    .getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
        }
    }

    private static ResourceLocation resource(String name) {
        return ResourceLocation.fromNamespaceAndPath("taczfixes", name);
    }

    static LegendModel get(ReactiveFinish finish) {
        return MODELS.get(finish);
    }

    int atlasId() {
        return atlas.getId();
    }

    // The integer part selects the aircraft. The fractional part carries U alongside it
    // so the kill pass can use the same baked faces and atlas as the gun's patrol.
    void emitStrikeWing(KillEffectGeometry.Vertex vertex) {
        for (int plane = 1; plane <= 3; plane++) {
            for (Cube cube : fighter.cubes) {
                for (Face face : cube.faces) {
                    for (int i = 0; i < 4; i++) {
                        Vector3f p = cube.points[face.order[i]];
                        float u = i < 2 ? face.u : face.endU;
                        float v = i == 0 || i == 3 ? face.v : face.endV;
                        vertex.put(p.x, -p.y, p.z, -plane - 0.5f * u, v);
                    }
                }
            }
        }
    }

    private LegendModel(ReactiveFinish finish, JsonObject geometry, JsonObject jet, NativeImage color, NativeImage light) {
        base = 1024 + finish.ordinal() * 32;
        for (int i = 0; i < corners.length; i++) corners[i] = new Vector3f();
        JsonObject description = geometry.getAsJsonObject("description");
        float width = description.get("texture_width").getAsFloat();
        float height = description.get("texture_height").getAsFloat();
        Map<String, Bone> parents = new HashMap<>();
        List<Bone> parts = new ArrayList<>();
        for (var element : geometry.getAsJsonArray("bones")) {
            JsonObject node = element.getAsJsonObject();
            String name = node.get("name").getAsString();
            JsonElement parentElement = node.get("parent");
            Bone parent = parentElement == null || parentElement.isJsonNull()
                    ? null
                    : parents.get(parentElement.getAsString());
            if (parent == null && parentElement != null && !parentElement.isJsonNull()) {
                throw new IllegalArgumentException("Missing parent for " + name);
            }
            Bone bone = new Bone(name, parent, vector(node, "pivot").mul(1, -1, 1));
            if (node.has("cubes")) {
                for (var cube : node.getAsJsonArray("cubes")) {
                    bone.cubes.add(bake(cube.getAsJsonObject(), bone, width, height));
                }
            }
            parents.put(name, bone);
            parts.add(bone);
        }
        bones = parts.toArray(Bone[]::new);
        // The independent aircraft mesh shares the carrier's UV atlas and is baked only once.
        fighter = jet == null ? null : new Bone("fighter", null, new Vector3f());
        if (fighter != null) {
            for (var part : jet.getAsJsonArray("bones")) {
                for (var cube : part.getAsJsonObject().getAsJsonArray("cubes")) {
                    fighter.cubes.add(bake(cube.getAsJsonObject(), fighter, width, height));
                }
            }
        }
        int w = color.getWidth(), h = color.getHeight();
        if (w != light.getWidth() || h != light.getHeight()) throw new IllegalArgumentException("Unequal atlas sizes");
        // One texture unit, with an extruded border around every tile in both maps.
        NativeImage combined = new NativeImage(w, h * 2, false);
        color.copyRect(combined, 0, 0, 0, 0, w, h, false, false);
        light.copyRect(combined, 0, 0, 0, h, w, h, false, false);
        atlas = new DynamicTexture(combined);
        atlas.setFilter(true, false);
    }

    private static Vector3f vector(JsonObject object, String key) {
        JsonArray values = object.getAsJsonArray(key);
        return new Vector3f(values.get(0).getAsFloat(), values.get(1).getAsFloat(), values.get(2).getAsFloat());
    }

    private Cube bake(JsonObject cube, Bone bone, float width, float height) {
        Vector3f origin = vector(cube, "origin");
        Vector3f size = vector(cube, "size");
        Vector3f pivot = vector(cube, "pivot").mul(1, -1, 1);
        Vector3f rotation = vector(cube, "rotation").mul(Mth.DEG_TO_RAD);
        Matrix4f rest = new Matrix4f().translation(pivot).rotateZYX(rotation.z, rotation.y, rotation.x)
                .translate(-pivot.x, -pivot.y, -pivot.z);
        Vector3f[] points = new Vector3f[8];
        for (int i = 0; i < points.length; i++) {
            // Bedrock -> TaCZ has Y down. The authored face table is in editor space, with X reversed too.
            float x = origin.x + ((i & 1) == 0 ? size.x : 0);
            float y = -origin.y - ((i & 2) != 0 ? size.y : 0);
            float z = origin.z + ((i & 4) != 0 ? size.z : 0);
            points[i] = rest.transformPosition(x, y, z, new Vector3f());
        }
        JsonObject uv = cube.getAsJsonObject("uv");
        List<Face> faces = new ArrayList<>(6);
        for (int i = 0; i < SIDES.length; i++) {
            if (!uv.has(SIDES[i])) continue;
            JsonObject tile = uv.getAsJsonObject(SIDES[i]);
            JsonArray start = tile.getAsJsonArray("uv"), span = tile.getAsJsonArray("uv_size");
            float u = start.get(0).getAsFloat() / width, v = start.get(1).getAsFloat() / height;
            float endU = u + span.get(0).getAsFloat() / width, endV = v + span.get(1).getAsFloat() / height;
            int material = bone.material;
            // Only the front of the display uses procedural UVs.
            if (bone.name.equals("observatory") && i == 4 && size.z < 0.3f) material = WINDOW;
            int overlay = overlay(material);
            if (material == WINDOW) {
                faces.add(new Face(CORNERS[i], -1, -1, 1, 1, overlay));
            } else if (i == 2 || i == 3) {
                faces.add(new Face(CORNERS[i], endU, endV, u, v, overlay));
            } else {
                faces.add(new Face(CORNERS[i], u, v, endU, endV, overlay));
            }
        }
        return new Cube(points, faces.toArray(Face[]::new), size.lengthSquared());
    }

    private int overlay(int material) {
        return ((base + material) << 20) | 0x000A0000;
    }

    static final class Bone {
        final String name;
        final Bone parent;
        final Vector3f pivot;
        final Matrix4f pose = new Matrix4f();
        final List<Cube> cubes = new ArrayList<>();
        final int material;
        float power;
        boolean visible;

        Bone(String name, Bone parent, Vector3f pivot) {
            this.name = name;
            this.parent = parent;
            this.pivot = pivot;
            if (name.equals("fighter")) material = FIGHTER;
            else if (name.endsWith("_drive") || name.contains("engine_pod")) material = THRUSTER;
            else if (name.startsWith("gate_quadrant_")) material = GATE;
            else if (name.endsWith("catapult") || name.equals("flight_deck")) material = DECK;
            else material = HULL;
        }
    }

    private record Cube(Vector3f[] points, Face[] faces, float sizeSquared) {}
    private record Face(int[] order, float u, float v, float endU, float endV, int overlay) {}

    static void bind(ShaderInstance shader, ReactiveFinish.Motion motion, FinishGeometry.Mount mount,
                     float retract, double tick) {
        LegendModel model = get(motion.finish());
        // Laser geometry never carries an ornament. Reuse its slot on gun geometry, including pack replay.
        if (model != null) shader.setSampler("LaserScopeMask", model.atlas.getId());
        if (motion.finish() == ReactiveFinish.BLACK_OBSIDIAN_STARS) {
            FinishGeometry.Magazine mag = mount == null ? null : mount.magazine();
            if (mount == null || mount.stock() == null) {
                shader.safeGetUniform("LegendMount").set(-22f, 1f, 1f, 0f);
            } else {
                shader.safeGetUniform("LegendMount").set(mount.muzzleZ(), 1 / BlackObsidianStarsMesh.bodyPitch(mount),
                        BlackObsidianStarsMesh.height(mount), mag == null ? 0 : mag.center());
            }
            shader.safeGetUniform("FinishDynamics").set(mag == null ? 0 : mag.width(), mag == null ? 0 : mag.slope());
            return;
        }
        LegendPose.Fit fit = LegendPose.fit(mount);
        shader.safeGetUniform("LegendMount").set(fit.width(), fit.height(), fit.length(), fit.offset());
        float draw = DawnFleet.deployment(DawnFleet.elapsed(motion, tick));
        shader.safeGetUniform("FinishDynamics").set(draw, retract);
    }

    static void drawArmor(VertexConsumer buffer, Matrix4f anchor, Matrix4f view, FinishGeometry.Mount mount,
                          ReactiveFinish.Motion motion, double tick, boolean hand) {
        if (mount == null) return;
        Matrix4f frame = new Matrix4f(view).mulAffine(anchor);
        float distance = frame.getTranslation(new Vector3f()).length();
        if (!frame.isFinite() || distance > 42) return;
        Vector3f lag = new Vector3f();
        if (motion.model() != null) {
            Vector3f delta = motion.model().follow(frame, tick, hand);
            float scale = frame.transformDirection(1, 0, 0, lag).length();
            frame.invertAffine().transformDirection(delta, lag).mul(scale);
            if (!lag.isFinite()) lag.zero();
            float draw = motion.model().draw(tick);
            lag.y += 0.18f * Mth.sin(draw * Mth.TWO_PI) * (1 - draw);
        }
        float clock = (float) (tick % 1200) * Mth.TWO_PI / 200;
        BlackObsidianStarsMesh.draw(buffer, anchor, mount, 1024 + motion.finish().ordinal() * 32,
                motion.evolution(tick), motion.fireSignal(tick), envelope(motion.killPhase(tick), 0.06f, 0.21f),
                envelope(motion.reloadPhase(tick), 0.22f, 0.62f), envelope(motion.inspectPhase(tick), 0.28f, 0.66f),
                clock, distance, lag.x, lag.y);
    }

    void draw(VertexConsumer buffer, Matrix4f anchor, Matrix4f view, FinishGeometry.Mount mount,
              ReactiveFinish.Motion motion, double tick, float retract, boolean hand, Matrix4f fleetStage) {
        if (fighter != null && fleetStage == null && !DawnFleet.active(motion, tick)) return;
        Matrix4f frame = new Matrix4f(view).mulAffine(anchor);
        float distance = frame.getTranslation(new Vector3f()).length();
        if (!frame.isFinite() || !hand && distance > 42) return;
        float minimumSize = hand ? 0 : Math.max(0, distance - 6) * 0.055f;
        LegendPose.Fit fit = LegendPose.fit(mount);
        Matrix4f model;
        if (fighter != null) {
            model = fleetStage == null ? null : view.invertAffine(new Matrix4f()).mulAffine(fleetStage);
            if (model != null && !model.isFinite()) return;
            if (minimumSize < 0.5f) drawFighters(buffer, anchor, view, fit, model, motion, tick, hand, retract);
            if (model == null) return;
        } else {
            model = new Matrix4f(anchor).translate(0, fit.offset(), 0)
                    .scale(fit.width(), fit.height(), fit.length()).scale(0.48f);
        }
        LegendPose animation = new LegendPose(motion, tick);
        boolean mirrored = model.determinant3x3() < 0;
        for (Bone bone : bones) {
            animation.apply(bone);
            if (!bone.visible) continue;
            transform.set(model).mulAffine(bone.pose);
            emit(buffer, bone, model, animation, mirrored, minimumSize);
            if (minimumSize < 0.5f) animation.effects(buffer, bone, transform, view, base);
        }
    }

    private static float envelope(float phase, float peak, float release) {
        return LegendPose.smooth(0, peak, phase) * (1 - LegendPose.smooth(release, 1, phase));
    }

    private void drawFighters(VertexConsumer buffer, Matrix4f anchor, Matrix4f view, LegendPose.Fit fit, Matrix4f stage,
                              ReactiveFinish.Motion motion, double tick, boolean hand, float retract) {
        DawnFleet squadron = motion.model() == null ? new DawnFleet() : motion.model().fleet();
        Matrix4f orbit = new Matrix4f(anchor).translate(0, fit.offset(), -8.6f * fit.length()).scale(fit.width());
        squadron.update(motion, tick, orbit, stage, view);
        for (int i = 0; i < DawnFleet.COUNT; i++) {
            fighter.power = squadron.pose(i, orbit, stage, transform, hand) * (1 - retract);
            if (fighter.power <= 0) continue;
            emit(buffer, fighter, transform, null, transform.determinant3x3() < 0, 0);
            squadron.effects(buffer, base, i, orbit, stage, transform, fighter.power);
        }
    }

    private void emit(VertexConsumer buffer, Bone bone, Matrix4f model, LegendPose animation,
                      boolean mirrored, float minimumSize) {
        for (Cube cube : bone.cubes) {
            if (cube.sizeSquared < minimumSize * minimumSize) continue;
            for (int i = 0; i < 8; i++) {
                Vector3f point = bone.pose.transformPosition(cube.points[i], corners[i]);
                // Fighters use the two free vertex channels for a continuous, model-space blueprint grid.
                gate[i] = bone == fighter ? Mth.clamp(0.5f + point.x / 4, 0, 1) : animation.gateDistance(point);
                model.transformPosition(point);
            }
            for (Face face : cube.faces) {
                for (int i = 0; i < 4; i++) {
                    int index = mirrored ? (4 - i) & 3 : i;
                    float u = index < 2 ? face.u : face.endU;
                    float v = index == 0 || index == 3 ? face.v : face.endV;
                    int corner = face.order[index];
                    float along = Mth.clamp(0.5f + cube.points[corner].z / (bone == fighter ? 4.2f : 48), 0, 1);
                    ChallengeCamoVertices.legendVertex(buffer, corners[corner], u, v, face.overlay,
                            bone.power, along, gate[corner]);
                }
            }
        }
    }
}
