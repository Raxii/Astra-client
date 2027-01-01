import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

/**
 * Recorta y reduce las imágenes de branding/ideas para la pantalla Inicio. Funde sus bordes con el color del
 * fondo para que no se note dónde terminan. Argumentos: carpeta de origen y carpeta de salida.
 */
public class PrepareImages {

    private static final int STAGE = 0x101115;
    private static final int CARD = 0x17191F;

    public static void main(String[] args) throws IOException {
        File in = new File(args[0]);
        File out = new File(args[1]);
        // Recortes en fracciones del ancho y del alto: x, y, ancho, alto.
        save(fade(crop(new File(in, "2. Imagen de Inicio.jpeg"), 0, 0, 1, 1, 1920), STAGE, 0.25, 0, 0.09), new File(out, "home.jpg"));
        save(fade(crop(new File(in, "BedWars.jpeg"), 0.20, 0.13, 0.60, 0.74, 480), CARD, 0.08, 0.08, 0.06), new File(out, "mode-bedwars.jpg"));
        save(fade(crop(new File(in, "SkyWars.jpeg"), 0.20, 0.14, 0.60, 0.74, 480), CARD, 0.08, 0.08, 0.06), new File(out, "mode-skywars.jpg"));
        save(fade(crop(new File(in, "Practice.jpeg"), 0.20, 0.155, 0.60, 0.74, 480), CARD, 0.08, 0.08, 0.06), new File(out, "mode-practice.jpg"));
    }

    private static BufferedImage crop(File file, double x, double y, double w, double h, int width) throws IOException {
        BufferedImage source = ImageIO.read(file);
        BufferedImage part = source.getSubimage((int) (x * source.getWidth()), (int) (y * source.getHeight()),
                (int) (w * source.getWidth()), (int) (h * source.getHeight()));
        // Reducir de mitad en mitad conserva el detalle.
        while (part.getWidth() / 2 >= width) {
            part = resize(part, part.getWidth() / 2, part.getHeight() / 2);
        }
        return resize(part, width, (int) Math.round(part.getHeight() * (double) width / part.getWidth()));
    }

    private static BufferedImage resize(BufferedImage image, int width, int height) {
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = result.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(image, 0, 0, width, height, null);
        g.dispose();
        return result;
    }

    /** Anchura del fundido a la izquierda, a la derecha, y arriba y abajo, en fracciones. Cero lo desactiva. */
    private static BufferedImage fade(BufferedImage image, int background, double left, double right, double ends) {
        int w = image.getWidth();
        int h = image.getHeight();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                double amount = Math.min(x / (left * w), Math.min(y, h - 1 - y) / (ends * h));
                if (right > 0) {
                    amount = Math.min(amount, (w - 1 - x) / (right * w));
                }
                if (amount < 1) {
                    image.setRGB(x, y, mix(background, image.getRGB(x, y), amount * amount * (3 - 2 * amount)));
                }
            }
        }
        return image;
    }

    private static int mix(int from, int to, double amount) {
        int result = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = from >> shift & 255;
            int b = to >> shift & 255;
            result |= (int) Math.round(a + (b - a) * amount) << shift;
        }
        return result;
    }

    private static void save(BufferedImage image, File file) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        ImageWriteParam quality = writer.getDefaultWriteParam();
        quality.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        quality.setCompressionQuality(0.92f);
        file.delete();
        try (var out = ImageIO.createImageOutputStream(file)) {
            writer.setOutput(out);
            writer.write(null, new IIOImage(image, null, null), quality);
        }
        writer.dispose();
        System.out.println(file.getName() + " " + image.getWidth() + "x" + image.getHeight() + " " + file.length() / 1024 + " KB");
    }
}
