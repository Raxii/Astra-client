package kaldrun.launcher.skin;

import kaldrun.launcher.data.AppPaths;
import kaldrun.launcher.skin.SkinEditor.Tool;
import kaldrun.launcher.skin.SkinStore.Design;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkinTest {

    @TempDir
    Path folder;

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void modelUsesEachPixelOnce(boolean slim) {
        int used = 0;
        boolean[] seen = new boolean[64 * 64];
        for (SkinModel.Box box : SkinModel.boxes(slim)) {
            for (SkinModel.Face face : box.faces()) {
                for (int y = face.y(); y < face.y() + face.height(); y++) {
                    for (int x = face.x(); x < face.x() + face.width(); x++) {
                        assertFalse(seen[y * 64 + x], box + " " + x + "," + y);
                        seen[y * 64 + x] = true;
                        used++;
                    }
                }
            }
        }
        // Superficie de las seis cajas, dos veces: cabeza, cuerpo, brazos y piernas.
        int arm = slim ? 3 : 4;
        assertEquals(2 * (6 * 64 + 2 * (8 * 12 + 8 * 4 + 4 * 12) + 2 * 2 * (arm * 12 + arm * 4 + 4 * 12) + 2 * 2 * (48 + 16 + 48)), used);
    }

    @Test
    void exportedFileIsIdentical() throws IOException {
        SkinImage skin = SkinImage.template(false);
        Path file = folder.resolve("a.png");
        skin.write(file);
        assertEquals(skin, SkinImage.read(file));
        BufferedImage image = ImageIO.read(file.toFile());
        assertEquals(64, image.getWidth());
        assertEquals(64, image.getHeight());
    }

    @Test
    void convertsOldFormatAndRejectsOthers() throws IOException {
        BufferedImage old = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB);
        old.setRGB(4, 20, 0xFFFF0000); // esquina superior izquierda del frente de la pierna derecha
        ImageIO.write(old, "png", folder.resolve("old.png").toFile());
        // En la izquierda queda reflejada: esquina superior derecha de su frente.
        assertEquals(0xFFFF0000, SkinImage.read(folder.resolve("old.png")).get(23, 52));

        ImageIO.write(new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB), "png", folder.resolve("big.png").toFile());
        assertThrows(IOException.class, () -> SkinImage.read(folder.resolve("big.png")));
        Files.writeString(folder.resolve("text.png"), "hola");
        assertThrows(IOException.class, () -> SkinImage.read(folder.resolve("text.png")));
    }

    @Test
    void toolsUndoAndLayers() {
        SkinEditor editor = new SkinEditor(SkinImage.template(false), false);
        SkinImage original = editor.image().copy();
        editor.setColor(0x123456);
        editor.setBrush(3);
        editor.begin();
        editor.apply(8, 8); // esquina del frente de la cabeza: no debe pasar a la cara vecina
        editor.end();
        assertEquals(0xFF123456, editor.image().get(9, 9));
        assertEquals(original.get(7, 8), editor.image().get(7, 8));
        assertEquals(original.get(8, 7), editor.image().get(8, 7));

        editor.setTool(Tool.ERASER);
        editor.begin();
        editor.apply(10, 10);
        editor.end();
        assertEquals(255, editor.image().get(10, 10) >>> 24, "la capa interior no admite transparencia");

        editor.setTool(Tool.FILL);
        editor.begin();
        editor.apply(40, 8); // frente del sombrero, vacío
        editor.end();
        assertEquals(0xFF123456, editor.image().get(47, 15));
        assertEquals(0, editor.image().get(48, 15), "el cubo no sale de la cara");

        editor.undo();
        editor.undo();
        assertEquals(original, editor.image());
        assertFalse(editor.canUndo());
        editor.redo();
        assertEquals(0xFF123456, editor.image().get(9, 9));

        editor.setTool(Tool.PICKER);
        editor.apply(20, 20);
        assertEquals(editor.image().get(20, 20), editor.color());
        assertNull(editor.spot(0, 0));
        assertNotNull(editor.spot(54, 20));
        editor.setSlim(true);
        assertNull(editor.spot(54, 20), "el brazo Slim es más estrecho");
    }

    @Test
    void libraryKeepsHistoryAndSurvivesRestart() throws IOException {
        AppPaths paths = AppPaths.forCurrentUser("s" + UUID.randomUUID().toString().substring(0, 8));
        paths.createRoot();
        SkinStore store = new SkinStore(paths);
        Design design = store.create("Azul", false, "PvP", SkinImage.template(false));
        SkinEditor editor = new SkinEditor(store.image(design), false);
        editor.begin();
        editor.apply(10, 10);
        editor.end();
        design = store.save(design, editor.image(), false);
        assertEquals(1, store.versions(design).size());
        assertEquals(SkinImage.template(false), SkinImage.read(store.versions(design).getFirst()));
        store.save(design, editor.image(), false);
        assertEquals(1, store.versions(design).size(), "sin cambios no hay versión nueva");
        Design copy = store.duplicate(design);
        store.replace(copy.with("Copia", "", true));

        SkinStore reopened = new SkinStore(paths);
        assertEquals(2, reopened.all().size());
        assertTrue(reopened.find(copy.id()).favourite());
        assertEquals(editor.image(), reopened.image(reopened.find(design.id())));
        reopened.delete(reopened.find(design.id()));
        assertEquals(1, reopened.all().size());
        assertTrue(Files.notExists(paths.root().resolve("skins").resolve("history").resolve(design.id())));
        assertThrows(IllegalArgumentException.class, () -> new Design("../x", "a", false, false, "", ""));
    }

    private static String profile(String textures) {
        return "{\"properties\":[{\"name\":\"textures\",\"value\":\""
                + java.util.Base64.getEncoder().encodeToString(("{\"textures\":{" + textures + "}}").getBytes()) + "\"}]}";
    }

    @Test
    void readsWhereThePlayerSkinIs() throws Exception {
        assertEquals(new PlayerSkin.Source("https://textures.minecraft.net/texture/ab12", false),
                PlayerSkin.source(profile("\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/ab12\"}")));
        assertTrue(PlayerSkin.source(profile("\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/ab12\","
                + "\"metadata\":{\"model\":\"slim\"}}")).slim());
        assertEquals(null, PlayerSkin.source(profile("")), "skin predeterminada");
        assertThrows(IOException.class, () -> PlayerSkin.source(profile("\"SKIN\":{\"url\":\"http://otro.example/texture/ab12\"}")));
        assertThrows(IOException.class, () -> PlayerSkin.source("{}"));
    }
}
