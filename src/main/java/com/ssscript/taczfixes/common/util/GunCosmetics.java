package com.ssscript.taczfixes.common.util;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Brightness is stored in half-percent steps to preserve existing items and packets. */
public record GunCosmetics(boolean outline, List<Integer> colors, int angle, boolean scrolling, int scrollSpeed,
                           int width, boolean particles, int particleType, int probability, int brightness,
                           int particleSpeed, boolean randomOrientation) {
    public static final int MAX_WIDTH = 12;
    public static final int MAX_COLORS = 6;
    public static final int MAX_SCROLL_SPEED = 200;
    public static final int MAX_PARTICLE_SPEED = 200;
    public static final GunCosmetics DEFAULT = new GunCosmetics(false, List.of(0x8EFF48, 0xFF72BA),
            90, false, 100, 4, false, 1, 20, 130, 100, false);
    private static final String KEY = "TaczFixesGunCosmetics";

    public GunCosmetics {
        if (colors.isEmpty() || colors.size() > MAX_COLORS) throw new IllegalArgumentException("Invalid color count");
        colors = List.copyOf(colors);
        angle = Mth.clamp(angle, 0, 90);
        scrollSpeed = Mth.clamp(scrollSpeed, 1, MAX_SCROLL_SPEED);
        width = Mth.clamp(width, 1, MAX_WIDTH);
        particleType = Mth.clamp(particleType, 0, 2);
        probability = Mth.clamp(probability, 0, 100);
        brightness = Mth.clamp(brightness, 0, 200);
        particleSpeed = Mth.clamp(particleSpeed, 0, MAX_PARTICLE_SPEED);
    }

    public boolean visible() {
        return outline && brightness > 0 || particles && probability > 0;
    }

    public static GunCosmetics get(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return DEFAULT;
        CompoundTag tag = ItemNbt.get(stack);
        if (tag == null || !tag.contains(KEY, 10)) return DEFAULT;
        CompoundTag data = tag.getCompound(KEY);
        int[] stored = data.getIntArray("colors");
        int gradient = data.getByte("gradient");
        List<Integer> colors = new ArrayList<>(MAX_COLORS);
        for (int i = 0; i < Math.min(stored.length, MAX_COLORS); i++) colors.add(stored[i] & 0xFFFFFF);
        if (colors.isEmpty()) {
            colors = legacyColors(data.getInt("start"), data.getInt("end"), gradient);
        }
        return new GunCosmetics(data.getBoolean("outline"), colors,
                data.contains("angle") ? data.getInt("angle") : legacyAngle(gradient),
                data.contains("scrolling") ? data.getBoolean("scrolling") : gradient >= 3,
                data.contains("scroll_speed") ? data.getInt("scroll_speed") : DEFAULT.scrollSpeed(),
                data.contains("width") ? data.getByte("width") : DEFAULT.width(), data.getBoolean("particles"),
                data.getByte("particle_type"), data.contains("probability") ? data.getByte("probability") : DEFAULT.probability(),
                data.contains("brightness") ? data.getInt("brightness") : DEFAULT.brightness(),
                data.contains("particle_speed") ? data.getInt("particle_speed") : DEFAULT.particleSpeed(),
                data.getBoolean("random_orientation"));
    }

    private static List<Integer> legacyColors(int start, int end, int gradient) {
        return gradient == 0 ? List.of(start & 0xFFFFFF) : List.of(start & 0xFFFFFF, end & 0xFFFFFF);
    }

    private static int legacyAngle(int gradient) {
        return gradient == 2 || gradient == 4 ? 0 : 90;
    }

    public void save(ItemStack stack) {
        CompoundTag data = new CompoundTag();
        data.putBoolean("outline", outline);
        data.putIntArray("colors", colors);
        data.putInt("angle", angle);
        data.putBoolean("scrolling", scrolling);
        data.putInt("scroll_speed", scrollSpeed);
        data.putBoolean("random_orientation", randomOrientation);
        data.putByte("width", (byte) width);
        data.putBoolean("particles", particles);
        data.putByte("particle_type", (byte) particleType);
        data.putByte("probability", (byte) probability);
        data.putInt("brightness", brightness);
        data.putInt("particle_speed", particleSpeed);
        ItemNbt.mutate(stack, tag -> tag.put(KEY, data));
    }

    public void encode(FriendlyByteBuf buf) {
        // Keep the original two-color prefix for clients with older settings.
        int gradient = colors.size() == 1 ? 0 : (angle >= 45 ? 1 : 2) + (scrolling ? 2 : 0);
        buf.writeBoolean(outline).writeInt(colors.get(0)).writeInt(colors.get(colors.size() - 1))
                .writeByte(gradient).writeByte(width)
                .writeBoolean(particles).writeByte(particleType).writeByte(probability).writeByte(brightness)
                .writeByte(particleSpeed).writeByte(angle).writeBoolean(scrolling).writeByte(scrollSpeed)
                .writeBoolean(randomOrientation).writeByte(colors.size());
        for (int i = 1; i < colors.size() - 1; i++) buf.writeInt(colors.get(i));
    }

    public static GunCosmetics decode(FriendlyByteBuf buf) {
        boolean outline = buf.readBoolean();
        int start = buf.readInt() & 0xFFFFFF;
        int end = buf.readInt() & 0xFFFFFF;
        int gradient = buf.readUnsignedByte();
        int width = buf.readUnsignedByte();
        boolean particles = buf.readBoolean();
        int type = buf.readUnsignedByte();
        int chance = buf.readUnsignedByte();
        int brightness = buf.isReadable() ? buf.readUnsignedByte() : DEFAULT.brightness();
        int speed = buf.isReadable() ? buf.readUnsignedByte() : DEFAULT.particleSpeed();
        if (!buf.isReadable()) {
            return new GunCosmetics(outline, legacyColors(start, end, gradient), legacyAngle(gradient),
                    gradient >= 3, DEFAULT.scrollSpeed(), width, particles, type, chance, brightness, speed, false);
        }
        int angle = buf.readUnsignedByte();
        boolean scrolling = buf.readBoolean();
        int scrollSpeed = buf.readUnsignedByte();
        boolean random = buf.readBoolean();
        int count = buf.readUnsignedByte();
        if (count < 1 || count > MAX_COLORS) throw new IllegalArgumentException("Invalid color count");
        List<Integer> colors = new ArrayList<>(count);
        colors.add(start);
        for (int i = 1; i < count - 1; i++) colors.add(buf.readInt() & 0xFFFFFF);
        if (count > 1) colors.add(end);
        return new GunCosmetics(outline, colors, angle, scrolling, scrollSpeed, width,
                particles, type, chance, brightness, speed, random);
    }
}
