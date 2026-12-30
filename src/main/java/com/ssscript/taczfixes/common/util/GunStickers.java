package com.ssscript.taczfixes.common.util;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

/** The item carries the actual artwork. Only the importing client ever parses a PNG. */
public record GunStickers(List<Layer> layers) {
    public static final int SLOTS = 4;
    public static final int MAX_EDGE = 256;
    public static final int MAX_IMAGE_BYTES = 6800;
    public static final int MAX_BYTES = 28000;
    public static final float MIN_SIZE = 0.25f;
    public static final float MAX_SIZE = 16;
    public static final GunStickers EMPTY = new GunStickers(List.of());
    private static final String TAG = "TaczFixesStickers";
    private static final int VERSION = 1;

    public GunStickers {
        layers = List.copyOf(layers);
    }

    /** Center and axes in the assembled, unanimated gun's model pixels. */
    public record Surface(Vector3fc center, Vector3fc right, Vector3fc down, Vector3fc normal) {
        private boolean valid() {
            return center.isFinite() && center.lengthSquared() < 1024 * 1024
                    && unit(right) && unit(down) && unit(normal)
                    && Math.abs(right.dot(down)) < 0.002f && Math.abs(right.dot(normal)) < 0.002f
                    && Math.abs(down.dot(normal)) < 0.002f;
        }

        private static boolean unit(Vector3fc axis) {
            return Math.abs(axis.lengthSquared() - 1) < 0.002f;
        }
    }

    public record Layer(int slot, Art art, Surface surface, float size, int angle, int opacity, int glow) {}

    /** Bounded zlib stream of RGBA8 pixels. The dimensions are independent of the placement size. */
    public static final class Art {
        public final int width;
        public final int height;
        private final byte[] compressed;
        private final int hash;

        public Art(int width, int height, byte[] compressed) {
            if (width < 1 || height < 1 || width > MAX_EDGE || height > MAX_EDGE
                    || compressed.length == 0 || compressed.length > MAX_IMAGE_BYTES) {
                throw new IllegalArgumentException("Invalid sticker image");
            }
            this.width = width;
            this.height = height;
            this.compressed = compressed.clone();
            this.hash = Arrays.hashCode(compressed) * 31 + width * 257 + height;
        }

        public byte[] pixels() {
            Inflater inflater = new Inflater();
            try {
                inflater.setInput(compressed);
                byte[] rgba = new byte[width * height * 4];
                if (inflater.inflate(rgba) != rgba.length || !inflater.finished() || inflater.getRemaining() != 0) {
                    throw new IllegalArgumentException("Invalid sticker pixel count");
                }
                return rgba;
            } catch (DataFormatException malformed) {
                throw new IllegalArgumentException(malformed);
            } finally {
                inflater.end();
            }
        }

        @Override
        public boolean equals(Object other) {
            return other == this || other instanceof Art art && width == art.width && height == art.height
                    && Arrays.equals(compressed, art.compressed);
        }

        @Override
        public int hashCode() {
            return hash;
        }
    }

    public boolean glowing() {
        for (Layer layer : layers) if (layer.glow > 0 && layer.opacity > 0) return true;
        return false;
    }

    public static byte[] stored(ItemStack gun) {
        CompoundTag tag = ItemNbt.get(gun);
        return tag != null && tag.contains(TAG, Tag.TAG_BYTE_ARRAY) ? tag.getByteArray(TAG) : null;
    }

    public boolean keepsPositions(GunStickers previous) {
        for (Layer layer : layers) {
            for (Layer old : previous.layers) {
                if (layer.slot == old.slot && !layer.surface.equals(old.surface)) return false;
            }
        }
        return true;
    }

    public void save(ItemStack gun) {
        ItemNbt.mutate(gun, tag -> {
            if (layers.isEmpty()) tag.remove(TAG);
            else tag.putByteArray(TAG, encode());
        });
    }

    public byte[] encode() {
        if (layers.isEmpty()) return new byte[0];
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeByte(VERSION);
            out.writeByte(layers.size());
            for (Layer layer : layers) {
                out.writeByte(layer.slot);
                out.writeFloat(layer.size);
                out.writeShort(layer.angle);
                out.writeByte(layer.opacity);
                out.writeByte(layer.glow);
                writeVector(out, layer.surface.center);
                writeVector(out, layer.surface.right);
                writeVector(out, layer.surface.down);
                writeVector(out, layer.surface.normal);
                out.writeShort(layer.art.width);
                out.writeShort(layer.art.height);
                out.writeShort(layer.art.compressed.length);
                out.write(layer.art.compressed);
            }
        } catch (IOException impossible) {
            throw new IllegalStateException(impossible);
        }
        return bytes.toByteArray();
    }

    /** Empty clears the stickers. Invalid data must never clear an existing selection. */
    public static GunStickers decode(byte[] bytes) {
        if (bytes == null || bytes.length == 0) return EMPTY;
        if (bytes.length > MAX_BYTES) return null;
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes))) {
            if (in.readUnsignedByte() != VERSION) return null;
            int count = in.readUnsignedByte();
            if (count < 1 || count > SLOTS) return null;
            List<Layer> layers = new ArrayList<>(count);
            int previous = -1;
            for (int i = 0; i < count; i++) {
                int slot = in.readUnsignedByte();
                float size = in.readFloat();
                int angle = in.readUnsignedShort();
                int opacity = in.readUnsignedByte();
                int glow = in.readUnsignedByte();
                Surface surface = new Surface(readVector(in), readVector(in), readVector(in), readVector(in));
                if (slot <= previous || slot >= SLOTS || !(size >= MIN_SIZE && size <= MAX_SIZE)
                        || angle > 360 || opacity > 100 || glow > 100 || !surface.valid()) return null;
                int width = in.readUnsignedShort();
                int height = in.readUnsignedShort();
                int length = in.readUnsignedShort();
                if (length > MAX_IMAGE_BYTES || length > in.available()) return null;
                Art art = new Art(width, height, in.readNBytes(length));
                art.pixels();
                layers.add(new Layer(slot, art, surface, size, angle, opacity, glow));
                previous = slot;
            }
            return in.available() == 0 ? new GunStickers(layers) : null;
        } catch (IOException | IllegalArgumentException invalid) {
            return null;
        }
    }

    private static void writeVector(DataOutputStream out, Vector3fc v) throws IOException {
        out.writeFloat(v.x());
        out.writeFloat(v.y());
        out.writeFloat(v.z());
    }

    private static Vector3f readVector(DataInputStream in) throws IOException {
        return new Vector3f(in.readFloat(), in.readFloat(), in.readFloat());
    }
}
