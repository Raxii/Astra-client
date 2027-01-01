package kaldrun.launcher.ui;

import javafx.scene.image.ImageView;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.shape.Rectangle;
import kaldrun.launcher.net.Downloader;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Semaphore;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Imágenes de Modrinth reducidas al tamaño en que se muestran. Sólo se guardan en memoria y con un límite. JavaFX no
 * entiende WebP, el formato de casi todas, así que se leen con ImageIO.
 */
final class RemoteImages {

    private static final Logger LOG = Logger.getLogger("kaldrun.ui");
    private static final int MAX_BYTES = 6 * 1024 * 1024;
    private static final long MAX_PIXELS = 40_000_000;
    private static final int CACHED = 150;

    private final Downloader downloader;
    private final Semaphore slots = new Semaphore(6);
    private final Map<String, WritableImage> cache = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, WritableImage> eldest) {
            return size() > CACHED;
        }
    };

    RemoteImages(Downloader downloader) {
        this.downloader = downloader;
    }

    /** Hueco del tamaño indicado que se rellena cuando llega la imagen. Si no llega, queda vacío. */
    ImageView view(MainWindow window, String url, double width, double height) {
        ImageView view = new ImageView();
        view.setFitWidth(width);
        view.setFitHeight(height);
        view.setPreserveRatio(true);
        Rectangle clip = new Rectangle(width, height);
        clip.setArcWidth(8);
        clip.setArcHeight(8);
        view.setClip(clip);
        if (url == null || url.isBlank()) {
            return view;
        }
        String key = url + "@" + (int) width;
        WritableImage known = cache.get(key);
        if (known != null) {
            view.setImage(known);
        } else {
            window.run(() -> load(url, width * 1.5, height * 1.5), image -> {
                cache.put(key, image);
                view.setImage(image);
            }, e -> LOG.log(Level.FINE, "Sin imagen: " + url, e));
        }
        return view;
    }

    private WritableImage load(String url, double width, double height) throws IOException, InterruptedException {
        slots.acquire();
        try {
            return decode(downloader.bytes(url, MAX_BYTES), width, height);
        } finally {
            slots.release();
        }
    }

    static WritableImage decode(byte[] content, double width, double height) throws IOException {
        BufferedImage source;
        try (var in = ImageIO.createImageInputStream(new ByteArrayInputStream(content))) {
            var readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                throw new IOException("Formato de imagen desconocido");
            }
            var reader = readers.next();
            try {
                reader.setInput(in, true, true);
                if ((long) reader.getWidth(0) * reader.getHeight(0) > MAX_PIXELS) {
                    throw new IOException("Imagen demasiado grande");
                }
                source = reader.read(0);
            } catch (RuntimeException e) {
                throw new IOException("Imagen dañada", e);
            } finally {
                reader.dispose();
            }
        }
        double scale = Math.min(1, Math.min(width / source.getWidth(), height / source.getHeight()));
        int w = Math.max(1, (int) Math.round(source.getWidth() * scale));
        int h = Math.max(1, (int) Math.round(source.getHeight() * scale));
        BufferedImage small = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = small.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        graphics.drawImage(source, 0, 0, w, h, null);
        graphics.dispose();
        WritableImage image = new WritableImage(w, h);
        image.getPixelWriter().setPixels(0, 0, w, h, PixelFormat.getIntArgbInstance(), small.getRGB(0, 0, w, h, null, 0, w), 0, w);
        return image;
    }
}
