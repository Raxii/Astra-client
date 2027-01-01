package kaldrun.launcher.skin;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Iterator;

/** Textura de skin de 64 × 64 con transparencia, en colores ARGB. */
public final class SkinImage {

    public static final int SIZE = 64;
    private static final int MAX_FILE = 1024 * 1024;

    private final int[] pixels;

    private SkinImage(int[] pixels) {
        this.pixels = pixels;
    }

    public SkinImage copy() {
        return new SkinImage(pixels.clone());
    }

    public int get(int x, int y) {
        return pixels[y * SIZE + x];
    }

    void set(int x, int y, int argb) {
        pixels[y * SIZE + x] = argb;
    }

    /** Admite también el formato de 64 × 32 anterior a Minecraft 1.8, que se convierte. */
    public static SkinImage read(Path file) throws IOException {
        if (Files.size(file) > MAX_FILE) {
            throw new IOException("El archivo es demasiado grande para ser una skin.");
        }
        return read(Files.readAllBytes(file));
    }

    public static SkinImage read(byte[] png) throws IOException {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(png))) {
            Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName("png");
            ImageReader reader = readers.next();
            reader.setInput(in);
            int width;
            int height;
            BufferedImage image;
            try {
                width = reader.getWidth(0);
                height = reader.getHeight(0);
                if (width != SIZE || height != SIZE && height != SIZE / 2) { // antes de reservar memoria para ella
                    throw new IOException("Una skin mide 64 × 64 píxeles y esta mide " + width + " × " + height + ".");
                }
                image = reader.read(0);
            } catch (javax.imageio.IIOException | RuntimeException e) {
                throw new IOException("El archivo no es un PNG válido.", e);
            } finally {
                reader.dispose();
            }
            SkinImage skin = new SkinImage(new int[SIZE * SIZE]);
            image.getRGB(0, 0, width, height, skin.pixels, 0, SIZE);
            if (height == SIZE / 2) {
                skin.convertLegacy();
            }
            return skin;
        }
    }

    public void write(Path file) throws IOException {
        Files.write(file, png());
    }

    public byte[] png() throws IOException {
        BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, SIZE, SIZE, pixels, 0, SIZE);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    /** El formato antiguo usaba el mismo brazo y la misma pierna en los dos lados. */
    private void convertLegacy() {
        mirrorLimb(0, 16, 16, 48);
        mirrorLimb(40, 16, 32, 48);
        boolean opaque = true;
        for (int y = 0; y < 16 && opaque; y++) {
            for (int x = 32; x < 64; x++) {
                opaque &= get(x, y) >>> 24 == 255;
            }
        }
        if (opaque) { // muchas skins antiguas rellenan el sombrero con un color, que Minecraft no dibuja
            for (int y = 0; y < 16; y++) {
                Arrays.fill(pixels, y * SIZE + 32, y * SIZE + 64, 0);
            }
        }
    }

    private void mirrorLimb(int u, int v, int toU, int toV) {
        int[][] faces = {{4, 0, 4, 4, 4}, {8, 0, 4, 4, 8}, {0, 4, 4, 12, 8}, {4, 4, 4, 12, 4}, {8, 4, 4, 12, 0}, {12, 4, 4, 12, 12}};
        for (int[] f : faces) { // x, y, ancho, alto y x de destino: los laterales se intercambian
            for (int y = 0; y < f[3]; y++) {
                for (int x = 0; x < f[2]; x++) {
                    set(toU + f[4] + f[2] - 1 - x, toV + f[1] + y, get(u + f[0] + x, v + f[1] + y));
                }
            }
        }
    }

    /** Punto de partida propio de AZKERON: un maniquí liso que se ve bien desde el principio. */
    public static SkinImage template(boolean slim) {
        SkinImage skin = new SkinImage(new int[SIZE * SIZE]);
        for (SkinModel.Box box : SkinModel.boxes(slim)) {
            if (box.outer()) {
                continue;
            }
            for (SkinModel.Face face : box.faces()) {
                for (int y = 0; y < face.height(); y++) {
                    for (int x = 0; x < face.width(); x++) {
                        int color = switch (box.part()) {
                            case HEAD -> y < 2 && face.side() != SkinModel.Side.BOTTOM || face.side() == SkinModel.Side.TOP
                                    || face.side() == SkinModel.Side.BACK && y < 6 ? 0xFF3A3350 : 0xFFC99B7C;
                            case BODY -> 0xFF5B4FB8;
                            case RIGHT_ARM, LEFT_ARM -> face.height() == 12 && y < 5 || face.side() == SkinModel.Side.TOP ? 0xFF5B4FB8 : 0xFFC99B7C;
                            case RIGHT_LEG, LEFT_LEG -> face.height() == 12 && y >= 10 || face.side() == SkinModel.Side.BOTTOM ? 0xFF24222E : 0xFF363B52;
                        };
                        skin.set(face.x() + x, face.y() + y, shade(color, (x * 7 + y * 3) % 4 == 0 ? 0.95 : 1));
                    }
                }
            }
        }
        for (int x : new int[] {9, 13}) {
            skin.set(x, 12, 0xFFF4F4F8);
            skin.set(x + 1, 12, 0xFF2B2840);
        }
        skin.set(13, 12, 0xFF2B2840);
        skin.set(14, 12, 0xFFF4F4F8);
        return skin;
    }

    private static int shade(int argb, double factor) {
        return 0xFF000000 | (int) ((argb >> 16 & 255) * factor) << 16 | (int) ((argb >> 8 & 255) * factor) << 8 | (int) ((argb & 255) * factor);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof SkinImage skin && Arrays.equals(pixels, skin.pixels);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(pixels);
    }
}
