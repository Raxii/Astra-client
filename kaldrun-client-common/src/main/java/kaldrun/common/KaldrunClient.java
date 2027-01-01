package kaldrun.common;

import kaldrun.common.config.ConfigFile;
import kaldrun.common.config.PresetStore;
import kaldrun.common.cosmetic.Wardrobe;
import kaldrun.common.emote.EmoteWheel;
import kaldrun.common.hud.ClickCounter;
import kaldrun.common.hud.CrosshairModule;
import kaldrun.common.hud.FrameStats;
import kaldrun.common.hud.GameView;
import kaldrun.common.hud.GameView.Supply;
import kaldrun.common.hud.HudCanvas;
import kaldrun.common.hud.HudElement;
import kaldrun.common.hud.HudPosition;
import kaldrun.common.hud.Texts;
import kaldrun.common.hud.element.ArmorElement;
import kaldrun.common.hud.element.CoordinatesElement;
import kaldrun.common.hud.element.CpsElement;
import kaldrun.common.hud.element.DirectionElement;
import kaldrun.common.hud.element.EffectsElement;
import kaldrun.common.hud.element.FpsElement;
import kaldrun.common.hud.element.GameTimerElement;
import kaldrun.common.hud.element.KeystrokesElement;
import kaldrun.common.hud.element.PerformanceElement;
import kaldrun.common.hud.element.PingElement;
import kaldrun.common.hud.element.SprintElement;
import kaldrun.common.hud.element.StatusElement;
import kaldrun.common.hud.element.SuppliesElement;
import kaldrun.common.module.ClientModule;
import kaldrun.common.module.ClientModule.Category;
import kaldrun.common.module.ModuleRegistry;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/** Todo el estado del cliente, independiente de la versión de Minecraft. */
public final class KaldrunClient {

    /** Menos tiempo no representa una partida. */
    private static final int MIN_SESSION_SECONDS = 30;

    public final ClickCounter leftClicks = new ClickCounter();
    public final ClickCounter rightClicks = new ClickCounter();
    public final CrosshairModule crosshair = new CrosshairModule();
    public final EffectsElement effects = new EffectsElement();
    public final SprintElement sprint = new SprintElement();
    public final GameTimerElement timer = new GameTimerElement();
    public final FrameStats frames = new FrameStats();
    public final ModuleRegistry modules = new ModuleRegistry();
    public final PresetStore presets;
    public final Wardrobe wardrobe;
    public final EmoteWheel emotes;
    private final Path lastSession;

    /** @param directory carpeta de configuración, dentro del perfil de juego */
    public KaldrunClient(Path directory) throws IOException {
        for (ClientModule module : List.of(new FpsElement(), new PingElement(), new CoordinatesElement(),
                new DirectionElement(), new ArmorElement(), effects,
                new CpsElement(leftClicks, rightClicks), new KeystrokesElement(leftClicks, rightClicks),
                crosshair, sprint, new PerformanceElement(),
                new SuppliesElement("resources", Category.BEDWARS, new HudPosition(2, 1, -4, 0),
                        Supply.IRON, Supply.GOLD, Supply.DIAMOND, Supply.EMERALD),
                timer, new StatusElement(),
                new SuppliesElement("supplies", Category.SKYWARS, new HudPosition(2, 1, -4, 0),
                        Supply.BLOCKS, Supply.ARROWS, Supply.GOLDEN_APPLES, Supply.ENDER_PEARLS, Supply.TNT))) {
            modules.register(module);
        }
        presets = new PresetStore(directory, modules);
        wardrobe = new Wardrobe(directory.resolve("wardrobe.json"));
        emotes = new EmoteWheel(directory.resolve("emotes.json"));
        lastSession = directory.resolve("last-session.json");
    }

    /** Al salir de un mundo: guarda lo medido para la pantalla Rendimiento del launcher y empieza de cero. */
    public void endSession() throws IOException {
        if (frames.seconds() >= MIN_SESSION_SECONDS) {
            ConfigFile.write(lastSession, frames.toJson());
        }
        frames.reset();
    }

    public void render(HudCanvas canvas, GameView game, Texts texts, int width, int height, boolean visible) {
        frames.frame(game.now());
        for (ClientModule module : modules.all()) {
            if (module.isEnabled() && module instanceof HudElement element) {
                element.update(game);
                if (visible) {
                    element.render(canvas, game, texts, width, height);
                }
            }
        }
    }
}
