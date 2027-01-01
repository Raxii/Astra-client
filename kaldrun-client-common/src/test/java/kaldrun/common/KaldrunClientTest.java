package kaldrun.common;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import kaldrun.common.config.PresetStore;
import kaldrun.common.cosmetic.Cosmetic;
import kaldrun.common.cosmetic.CosmeticModel;
import kaldrun.common.cosmetic.Wardrobe;
import kaldrun.common.emote.Emote;
import kaldrun.common.emote.EmoteWheel;
import kaldrun.common.hud.ClickCounter;
import kaldrun.common.hud.FrameStats;
import kaldrun.common.hud.HudElement;
import kaldrun.common.hud.HudPosition;
import kaldrun.common.module.ClientModule;
import kaldrun.common.setting.ChoiceSetting;
import kaldrun.common.setting.Setting;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KaldrunClientTest {

    @TempDir
    Path directory;

    private HudElement fps(KaldrunClient client) {
        return (HudElement) client.modules.find("fps").orElseThrow();
    }

    @Test
    void presetsKeepTheirOwnValuesAfterRestarting() throws IOException {
        KaldrunClient client = new KaldrunClient(directory);
        fps(client).scale.set(150);
        fps(client).moveTo(new HudPosition(2, 2, -10, -20));
        client.presets.select("bedwars");
        assertEquals(100, fps(client).scale.get());
        assertTrue(client.modules.find("resources").orElseThrow().isEnabled());
        client.presets.create("Torneo 1");

        KaldrunClient restarted = new KaldrunClient(directory);
        assertEquals("Torneo 1", restarted.presets.active());
        restarted.presets.delete("Torneo 1");
        assertEquals("general", restarted.presets.active());
        assertEquals(150, fps(restarted).scale.get());
        assertEquals(new HudPosition(2, 2, -10, -20), fps(restarted).position());
        assertFalse(restarted.presets.names().contains("Torneo 1"));
    }

    @Test
    void presetNamesCannotLeaveTheFolder() throws IOException {
        PresetStore presets = new KaldrunClient(directory).presets;
        for (String name : List.of("../x", "a/b", "a\\b", "", " a", "con", "NUL", "general", "GENERAL", "a.b", "x".repeat(33))) {
            assertThrows(IllegalArgumentException.class, () -> presets.create(name), name);
        }
        assertThrows(IllegalArgumentException.class, () -> presets.delete("general"));
    }

    @Test
    void importsWhatItExportsAndRejectsAnythingElse() throws IOException {
        KaldrunClient client = new KaldrunClient(directory);
        fps(client).scale.set(200);
        String text = client.presets.exportText();
        client.presets.restore();
        assertEquals(100, fps(client).scale.get());
        client.presets.importText(text);
        assertEquals(200, fps(client).scale.get());
        for (String invalid : List.of("", "hola", "[]", "{}", "{\"format\":99,\"modules\":{}}", "{\"format\":1}", "x".repeat(70_000))) {
            assertThrows(IllegalArgumentException.class, () -> client.presets.importText(invalid));
        }
        // Un valor imposible se ajusta o se descarta sin afectar al resto.
        client.presets.importText("{\"format\":1,\"modules\":{\"fps\":{\"enabled\":true,\"scale\":99999},\"ping\":{\"scale\":\"x\"}}}");
        assertTrue(fps(client).scale.get() <= 250);
    }

    @Test
    void aDamagedFileDoesNotPreventStarting() throws IOException {
        Files.createDirectories(directory.resolve("presets"));
        for (String file : List.of("client.json", "wardrobe.json", "emotes.json", "presets/general.json")) {
            Files.writeString(directory.resolve(file), "{\"format\": ");
        }
        KaldrunClient client = new KaldrunClient(directory);
        assertEquals("general", client.presets.active());
        assertTrue(client.wardrobe.worn().isEmpty());
    }

    @Test
    void positionsSurviveAnotherWindowSize() {
        HudPosition corner = HudPosition.at(590, 330, 46, 26, 640, 360);
        assertEquals(new HudPosition(2, 2, -4, -4), corner);
        assertEquals(960 - 46 - 4, corner.x(46, 960));
        assertEquals(0, new HudPosition(0, 0, -500, 0).x(40, 640));
        assertEquals(600, new HudPosition(0, 0, 5000, 0).x(40, 640));
    }

    @Test
    void clicksCountOnlyTheLastSecond() {
        ClickCounter clicks = new ClickCounter();
        for (int i = 0; i < 10; i++) {
            clicks.click(i * 100_000_000L);
        }
        assertEquals(10, clicks.count(950_000_000L));
        assertEquals(5, clicks.count(1_450_000_000L));
        assertEquals(0, clicks.count(5_000_000_000L));
    }

    @Test
    void frameStatsAreExactOnAKnownSequence() {
        FrameStats stats = new FrameStats();
        long now = 1;
        for (; now < 5_000_000_001L; now += 10_000_000) {
            stats.frame(now);
        }
        assertEquals(0, stats.seconds());
        // 10 s a 10 ms con un fotograma de cada cien de 40 ms.
        for (int i = 1; i <= 1000; i++) {
            now += i % 100 == 0 ? 30_000_000 : 0;
            stats.frame(now);
            now += 10_000_000;
        }
        assertEquals(97, stats.average(), 1);
        assertEquals(25, stats.onePercentLow());
        assertEquals(97, stats.minimum(), 1);
        stats.reset();
        assertEquals(0, stats.average());
        assertEquals(0, stats.onePercentLow());
    }

    @Test
    void everyCosmeticHasAValidModel() throws IOException {
        assertEquals(6, Cosmetic.ALL.size());
        for (Cosmetic cosmetic : Cosmetic.ALL) {
            CosmeticModel model = cosmetic.model();
            assertTrue(model.triangles() > 0 && model.triangles() <= CosmeticModel.MAX_TRIANGLES, cosmetic.id());
            assertNotNull(cosmetic.metadata());
        }
        assertThrows(RuntimeException.class, () -> CosmeticModel.parse(new byte[] {1, 2, 3}));
    }

    @Test
    void onlyOneCosmeticPerSlot() throws IOException {
        Wardrobe wardrobe = new Wardrobe(directory.resolve("wardrobe.json"));
        List<Cosmetic> heads = Cosmetic.ALL.stream().filter(c -> c.slot() == Cosmetic.Slot.HEAD).toList();
        wardrobe.toggle(heads.get(0));
        wardrobe.toggle(heads.get(1));
        wardrobe.setTrail("stars");
        wardrobe.save();
        Wardrobe reopened = new Wardrobe(directory.resolve("wardrobe.json"));
        assertEquals(List.of(heads.get(1)), List.copyOf(reopened.worn()));
        assertEquals("stars", reopened.trail());
    }

    @Test
    void emotesEndAndTheWheelHasEightSlots() throws IOException {
        EmoteWheel wheel = new EmoteWheel(directory.resolve("emotes.json"));
        assertEquals(EmoteWheel.SLOTS, wheel.favourites().size());
        Emote extra = Emote.ALL.stream().filter(e -> !wheel.favourites().contains(e)).findFirst().orElseThrow();
        assertFalse(wheel.toggle(extra));
        for (Emote emote : Emote.ALL) {
            wheel.play(emote, 0);
            assertNotNull(wheel.playing(500_000_000L), emote.id());
            // Los bailes se repiten hasta que el jugador se mueve.
            assertEquals(emote.isFinished(60), wheel.playing(60_000_000_000L) == null, emote.id());
        }
        assertEquals(-1, EmoteWheel.slotAt(3, 3, 22, 8));
        assertEquals(0, EmoteWheel.slotAt(0, -50, 22, 8));
        assertEquals(2, EmoteWheel.slotAt(50, 0, 22, 8));
        assertEquals(6, EmoteWheel.slotAt(-50, 0, 22, 8));
    }

    @Test
    void everyVisibleNameIsTranslated() throws IOException {
        TreeSet<String> keys = new TreeSet<>();
        for (ClientModule module : new KaldrunClient(directory).modules.all()) {
            keys.add("kaldrun.module." + module.id());
            keys.add("kaldrun.module." + module.id() + ".description");
            keys.add("kaldrun.category." + module.category().name().toLowerCase(Locale.ROOT));
            for (Setting<?> setting : module.settings()) {
                keys.add("kaldrun.setting." + setting.id());
                if (setting instanceof ChoiceSetting choice) {
                    choice.choices.forEach(c -> keys.add("kaldrun.choice." + c));
                }
            }
        }
        Cosmetic.ALL.forEach(c -> keys.add("kaldrun.cosmetic." + c.id()));
        Emote.ALL.forEach(e -> keys.add("kaldrun.emote." + e.id()));
        Path lang = Path.of("../kaldrun-fabric-shared/src/main/resources/assets/kaldrun/lang");
        JsonObject spanish = JsonParser.parseString(Files.readString(lang.resolve("es_es.json"))).getAsJsonObject();
        spanish.entrySet().forEach(e -> assertFalse(e.getValue().getAsString().replaceAll("%%|%s", "").contains("%"),
                "Minecraft muestra un error si hay un % suelto: " + e.getKey()));
        JsonObject english = JsonParser.parseString(Files.readString(lang.resolve("en_us.json"))).getAsJsonObject();
        assertEquals(spanish.keySet(), english.keySet());
        keys.removeAll(spanish.keySet());
        assertEquals(new TreeSet<String>(), keys);
    }
}
