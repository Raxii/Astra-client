package kaldrun.fabric;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.SharedConstants;
import org.lwjgl.opengl.GL11;
import kaldrun.common.emote.Emote;
import kaldrun.common.hud.GameView;
import kaldrun.common.hud.HudCanvas;
import kaldrun.common.ui.UiHost;
import kaldrun.common.ui.UiScreen;
import kaldrun.common.video.VideoSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import org.joml.Quaternionf;

import java.lang.management.ManagementFactory;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Servicios de Minecraft para las pantallas comunes. */
public final class MinecraftHost implements UiHost {

    private static final float PLAYER_HEIGHT = 2.9f; // con sitio para los cosméticos de la cabeza

    private final KaldrunClientMod mod;
    private final LiveGameView game = new LiveGameView();
    private final VideoSettings video = new GameVideoSettings();
    private GameView sample;
    private List<String> mods;
    private long cpuChecked = System.nanoTime() - 2_000_000_000L;
    private double cpuLoad;

    MinecraftHost(KaldrunClientMod mod) {
        this.mod = mod;
    }

    @Override
    public String get(String key, Object... arguments) {
        return I18n.get(key, arguments);
    }

    @Override
    public void open(UiScreen screen) {
        Screen current = Minecraft.getInstance().screen;
        // De un menú de ASTRAL a otro se conserva desde dónde se entró.
        Screen previous = current instanceof GameScreen kaldrun ? kaldrun.previous() : current;
        Minecraft.getInstance().setScreen(new GameScreen(screen, mod, previous));
    }

    @Override
    public void close() {
        Minecraft.getInstance().setScreen(null);
    }

    @Override
    public GameView game() {
        return game;
    }

    @Override
    public GameView sample() {
        if (sample == null) {
            sample = new SampleGameView();
        }
        return sample;
    }

    @Override
    public VideoSettings video() {
        return video;
    }

    /** El mismo límite de memoria y procesador que usa el launcher, que además conoce la gráfica. */
    @Override
    public boolean lowEnd() {
        return Runtime.getRuntime().availableProcessors() <= 4
                || ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean os
                && os.getTotalMemorySize() >> 20 <= 8_500;
    }

    @Override
    public boolean inWorld() {
        return Minecraft.getInstance().level != null;
    }

    @Override
    public Map<String, String> system() {
        Runtime runtime = Runtime.getRuntime();
        Map<String, String> values = new LinkedHashMap<>();
        values.put(get("kaldrun.stats.memory"), ((runtime.totalMemory() - runtime.freeMemory()) >> 20) + " / "
                + (runtime.maxMemory() >> 20) + " MB");
        double cpu = cpuLoad();
        if (cpu >= 0) {
            values.put(get("kaldrun.stats.cpu"), Math.round(cpu * 100) + " %");
        }
        long minutes = ManagementFactory.getRuntimeMXBean().getUptime() / 60_000;
        values.put(get("kaldrun.stats.uptime"), minutes + " min");
        values.put(get("kaldrun.stats.gpu"), String.valueOf(GL11.glGetString(GL11.GL_RENDERER)));
        values.put("Java", System.getProperty("java.version"));
        values.put("Minecraft", SharedConstants.getCurrentVersion().getName());
        return values;
    }

    /** Negativo si Java no lo ofrece. Se consulta una vez por segundo, sólo con la pantalla abierta. */
    private double cpuLoad() {
        long now = System.nanoTime();
        if (now - cpuChecked > 1_000_000_000L) {
            cpuChecked = now;
            cpuLoad = ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean os
                    ? os.getProcessCpuLoad() : -1;
        }
        return cpuLoad;
    }

    @Override
    public List<String> mods() {
        if (mods == null) {
            mods = FabricLoader.getInstance().getAllMods().stream().filter(m -> m.getContainingMod().isEmpty())
                    .map(ModContainer::getMetadata)
                    .filter(m -> !m.getType().equals("builtin") && !m.getId().equals("fabricloader"))
                    .map(m -> m.getName() + " " + m.getVersion().getFriendlyString()).sorted(String.CASE_INSENSITIVE_ORDER)
                    .toList();
        }
        return mods;
    }

    @Override
    public String clipboard() {
        return Minecraft.getInstance().keyboardHandler.getClipboard();
    }

    @Override
    public void setClipboard(String text) {
        Minecraft.getInstance().keyboardHandler.setClipboard(text);
    }

    @Override
    public void player(HudCanvas canvas, int x, int y, int width, int height, float yaw) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        float body = player.yBodyRot;
        float bodyOld = player.yBodyRotO;
        float yRot = player.getYRot();
        float xRot = player.getXRot();
        float xRotOld = player.xRotO;
        float head = player.yHeadRot;
        float headOld = player.yHeadRotO;
        float facing = 180 + yaw;
        player.yBodyRot = facing;
        player.yBodyRotO = facing;
        player.setYRot(facing);
        player.setXRot(0);
        player.xRotO = 0;
        player.yHeadRot = facing;
        player.yHeadRotO = facing;
        float scale = Math.min(height / PLAYER_HEIGHT, width / 1.9f);
        try {
            VersionCompat.renderEntity(((GuiCanvas) canvas).graphics, x + width / 2, y + height - Math.round(scale * 0.35f),
                    Math.round(scale), new Quaternionf().rotateZ((float) Math.PI).rotateX(-0.12f), player);
        } finally {
            player.yBodyRot = body;
            player.yBodyRotO = bodyOld;
            player.setYRot(yRot);
            player.setXRot(xRot);
            player.xRotO = xRotOld;
            player.yHeadRot = head;
            player.yHeadRotO = headOld;
        }
    }

    @Override
    public void playEmote(Emote emote) {
        mod.startEmote(emote);
    }

    @Override
    public void warn(String message, Exception cause) {
        KaldrunClientMod.LOGGER.warn(message, cause);
    }
}
