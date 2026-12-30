package com.ssscript.taczfixes.client.util.recolor;

import com.ssscript.taczfixes.common.util.GunStickers;
import com.ssscript.taczfixes.common.util.GunStickers.Art;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.zip.DeflaterOutputStream;

final class StickerImages {
    private StickerImages() {}

    static Path choose() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            String title = Component.translatable("gui.taczfixes.recolor.sticker.import").getString();
            String file = TinyFileDialogs.tinyfd_openFileDialog(title, "",
                    stack.pointers(stack.UTF8("*.png")), "PNG", false);
            return file == null ? null : Path.of(file);
        }
    }

    static Art load(Path path) throws IOException {
        if (!path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png")
                || Files.size(path) > 32L * 1024 * 1024) throw new IOException("Invalid PNG file");
        try (InputStream input = Files.newInputStream(path)) {
            return read(input);
        }
    }

    static Art bundled(String name) throws IOException {
        var id = ResourceLocation.fromNamespaceAndPath("taczfixes", "textures/stickers/" + name + ".png");
        try (InputStream input = Minecraft.getInstance().getResourceManager().open(id)) {
            return read(input);
        }
    }

    private static Art read(InputStream input) throws IOException {
        var reader = ImageIO.getImageReadersByFormatName("png").next();
        try (var data = new MemoryCacheImageInputStream(input)) {
            reader.setInput(data, true, true);
            int width = reader.getWidth(0), height = reader.getHeight(0);
            if (width < 1 || height < 1 || width > 8192 || height > 8192 || (long) width * height > 16777216) {
                throw new IOException("Invalid PNG dimensions");
            }
            var param = reader.getDefaultReadParam();
            int sample = Math.max(1, Math.max(width, height) / (2 * GunStickers.MAX_EDGE));
            param.setSourceSubsampling(sample, sample, 0, 0);
            return compress(reader.read(0, param));
        } finally {
            reader.dispose();
        }
    }

    // Keep sharp, sparse artwork at full resolution. Only shrink when the actual compressed
    // pixel data exceeds a slot's share of the serverbound packet.
    private static Art compress(BufferedImage source) throws IOException {
        int longest = Math.max(source.getWidth(), source.getHeight());
        int edge = Math.min(GunStickers.MAX_EDGE, longest);
        while (edge > 0) {
            int width = Math.max(1, Math.round((float) source.getWidth() * edge / longest));
            int height = Math.max(1, Math.round((float) source.getHeight() * edge / longest));
            BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            var graphics = image.createGraphics();
            try {
                graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                graphics.drawImage(source, 0, 0, width, height, null);
            } finally {
                graphics.dispose();
            }
            byte[] rgba = new byte[width * height * 4];
            int offset = 0;
            boolean visible = false;
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int pixel = image.getRGB(x, y);
                    visible |= (pixel >>> 24) != 0;
                    rgba[offset++] = (byte) (pixel >>> 16);
                    rgba[offset++] = (byte) (pixel >>> 8);
                    rgba[offset++] = (byte) pixel;
                    rgba[offset++] = (byte) (pixel >>> 24);
                }
            }
            if (!visible) throw new IOException("Empty sticker");
            var bytes = new ByteArrayOutputStream();
            try (var zip = new DeflaterOutputStream(bytes)) {
                zip.write(rgba);
            }
            if (bytes.size() <= GunStickers.MAX_IMAGE_BYTES) return new Art(width, height, bytes.toByteArray());
            edge = (int) (edge * Math.min(0.9, Math.sqrt((double) GunStickers.MAX_IMAGE_BYTES / bytes.size())));
        }
        throw new IOException("Sticker could not be encoded");
    }
}
