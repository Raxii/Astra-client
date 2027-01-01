package kaldrun.launcher.ui;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import javafx.scene.Node;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import kaldrun.launcher.data.JsonFiles;
import kaldrun.launcher.game.GameVersion;
import kaldrun.launcher.profile.Profile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Armario y menú de emotes del perfil activo. Escribe los mismos archivos que el menú del juego, y los datos de cada
 * cosmético vienen del propio cliente.
 */
final class CosmeticsPage {

    private static final List<String> COSMETICS = List.of("orbital_halo", "constellation_crown", "star_antennae", "crystal_wings",
            "comet_thruster", "ringed_companion");
    private static final String[] SLOTS = {"head", "back", "companion"};
    private static final String[] TRAILS = {"none", "stars", "amethyst", "snow", "notes"};
    private static final int WHEEL = 8;

    private final MainWindow window;
    private final Profile profile;
    private final Path wardrobeFile;
    private final Path emotesFile;
    private final JsonObject texts = resource("client-texts.json").getAsJsonObject();

    CosmeticsPage(MainWindow window) {
        this.window = window;
        this.profile = window.services.profiles.selected();
        Path folder = window.services.paths.profile(profile.id()).resolve("config").resolve("kaldrun");
        this.wardrobeFile = folder.resolve("wardrobe.json");
        this.emotesFile = folder.resolve("emotes.json");
    }

    private static JsonElement resource(String name) {
        try (InputStream in = CosmeticsPage.class.getResourceAsStream(name)) {
            return JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException("Falta " + name, e);
        }
    }

    private String text(String key) {
        return texts.get("kaldrun." + key).getAsString();
    }

    Region view() {
        boolean supported = window.services.catalog.find(profile.minecraftVersion()).filter(GameVersion::kaldrun).isPresent();
        VBox content = new VBox();
        if (!supported) {
            content.getChildren().add(Ui.row(Ui.label("El perfil «" + profile.name() + "» usa Minecraft " + profile.minecraftVersion()
                    + ", que todavía no incluye el cliente AZKERON.", "muted"), Ui.button("Elegir otro perfil", () -> window.show(MainWindow.Page.PROFILES))));
        } else {
            window.attempt("No se pudo leer el armario", () -> {
                JsonObject wardrobe = JsonFiles.read(wardrobeFile, JsonObject.class).orElseGet(JsonObject::new);
                for (String slot : SLOTS) {
                    content.getChildren().add(Ui.section(text("slot." + slot), slot(slot, wardrobe)));
                }
                String trail = wardrobe.has("trail") ? wardrobe.get("trail").getAsString() : "none";
                content.getChildren().add(Ui.section("Estela", Ui.segmented(TRAILS, trail, t -> text("trail." + t), null, t -> {
                    wardrobe.addProperty("trail", t);
                    save(wardrobeFile, wardrobe);
                })));
                content.getChildren().add(emotes());
                return null;
            });
        }
        return Ui.page("Cosméticos", "Son originales de AZKERON y gratuitos. Por ahora sólo los ves tú: compartirlos con otros "
                + "jugadores necesita un servidor propio.", content);
    }

    private Node slot(String slot, JsonObject wardrobe) {
        FlowPane tiles = new FlowPane(Ui.M, Ui.M);
        String worn = wardrobe.has(slot) ? wardrobe.get(slot).getAsString() : "";
        for (String id : COSMETICS) {
            JsonObject data = resource("cosmetics/" + id + "/cosmetic.json").getAsJsonObject();
            if (!data.get("slot").getAsString().equals(slot)) {
                continue;
            }
            ImageView picture = new ImageView(new Image(CosmeticsPage.class.getResourceAsStream("cosmetics/" + id + "/preview.png"), 300, 300, true, true));
            picture.setFitWidth(150);
            picture.setFitHeight(150);
            var description = Ui.paragraph(data.get("description").getAsString(), "muted", "small");
            VBox card = new VBox(Ui.XS, picture, Ui.label(data.get("name").getAsString(), "strong"), description);
            card.setMinSize(164, 228); // un botón no calcula bien el alto de un texto de varias líneas
            card.setMaxSize(164, 228);
            ToggleButton tile = new ToggleButton(null, card);
            tile.getStyleClass().add("cosmetic");
            tile.setAccessibleText(data.get("name").getAsString());
            tile.setSelected(id.equals(worn));
            tile.setOnAction(e -> {
                if (tile.isSelected()) {
                    wardrobe.addProperty(slot, id);
                } else {
                    wardrobe.remove(slot);
                }
                save(wardrobeFile, wardrobe);
                window.show(MainWindow.Page.COSMETICS);
            });
            tiles.getChildren().add(tile);
        }
        return tiles;
    }

    private Node emotes() throws IOException {
        List<String> all = new ArrayList<>();
        resource("emotes.json").getAsJsonArray().forEach(e -> all.add(e.getAsJsonObject().get("id").getAsString()));
        List<String> chosen = new ArrayList<>();
        JsonObject json = JsonFiles.read(emotesFile, JsonObject.class).orElseGet(JsonObject::new);
        if (json.get("favourites") instanceof JsonArray favourites) {
            favourites.forEach(f -> chosen.add(f.getAsString()));
        } else {
            chosen.addAll(all.subList(0, WHEEL));
        }
        FlowPane chips = new FlowPane(Ui.S, Ui.S);
        var count = Ui.label("", "muted", "small");
        Runnable refresh = () -> count.setText(chosen.size() + " de " + WHEEL + " en el menú radial. En el juego, mantén pulsada la tecla B para abrirlo.");
        for (String id : all) {
            ToggleButton chip = new ToggleButton(text("emote." + id));
            chip.getStyleClass().add("chip");
            chip.setSelected(chosen.contains(id));
            chip.setOnAction(e -> {
                if (!chosen.remove(id)) {
                    if (chosen.size() >= WHEEL) {
                        chip.setSelected(false);
                        window.hubNotice("El menú ya tiene " + WHEEL + " emotes: quita uno antes");
                        return;
                    }
                    chosen.add(id);
                }
                JsonObject next = new JsonObject();
                next.addProperty("format", 1);
                JsonArray ids = new JsonArray();
                chosen.forEach(ids::add);
                next.add("favourites", ids);
                save(emotesFile, next);
                refresh.run();
            });
            chips.getChildren().add(chip);
        }
        refresh.run();
        return Ui.section("Emotes", chips, count);
    }

    private void save(Path file, JsonObject json) {
        window.attempt("No se pudo guardar", () -> {
            if (window.services.launcher.isRunning()) {
                throw new IOException("Minecraft está abierto. Cámbialo desde su menú de AZKERON.");
            }
            json.addProperty("format", 1);
            JsonFiles.write(file, json);
            return null;
        });
    }
}
