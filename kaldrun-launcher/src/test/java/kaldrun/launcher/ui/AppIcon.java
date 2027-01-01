package kaldrun.launcher.ui;

import javafx.application.Platform;
import javafx.scene.image.Image;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Escribe el icono del programa en formato ICO: una lista de imágenes PNG de varios tamaños. */
final class AppIcon {

    private static final int[] SIZES = {16, 20, 24, 32, 40, 48, 64, 128, 256};

    private AppIcon() {
    }

    public static void main(String[] args) throws Exception {
        CompletableFuture<List<byte[]>> drawn = new CompletableFuture<>();
        Platform.startup(() -> {
            try {
                List<byte[]> images = new ArrayList<>();
                for (int size : SIZES) {
                    images.add(png(Logo.icon(size), size));
                }
                drawn.complete(images);
            } catch (Throwable t) {
                drawn.completeExceptionally(t);
            }
        });
        List<byte[]> images = drawn.get();
        Platform.exit();
        int offset = 6 + 16 * SIZES.length;
        ByteBuffer file = ByteBuffer.allocate(offset + images.stream().mapToInt(i -> i.length).sum()).order(ByteOrder.LITTLE_ENDIAN);
        file.putShort((short) 0).putShort((short) 1).putShort((short) SIZES.length);
        for (int i = 0; i < SIZES.length; i++) {
            file.put((byte) SIZES[i]).put((byte) SIZES[i]).putShort((short) 0).putShort((short) 1).putShort((short) 32); // 256 se escribe como 0
            file.putInt(images.get(i).length).putInt(offset);
            offset += images.get(i).length;
        }
        images.forEach(file::put);
        Files.write(Path.of(args[0]), file.array());
    }

    private static byte[] png(Image image, int size) throws IOException {
        BufferedImage copy = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                copy.setRGB(x, y, image.getPixelReader().getArgb(x, y));
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(copy, "png", out);
        return out.toByteArray();
    }
}
