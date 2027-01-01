package kaldrun.fabric;

import com.mojang.blaze3d.platform.InputConstants;
import kaldrun.common.KaldrunClient;
import kaldrun.common.ui.EmoteWheelScreen;
import kaldrun.common.ui.MenuScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.UncheckedIOException;

/** Punto de entrada del mod: une el cliente común con los eventos de Minecraft. */
public final class KaldrunClientMod implements ClientModInitializer {

    static final Logger LOGGER = LoggerFactory.getLogger("kaldrun");
    private static final String KEYS = "key.categories.kaldrun";

    private static KaldrunClientMod instance;

    public final KaldrunClient client;
    public final MinecraftHost host;
    final KeyMapping emoteKey = key("emotes", GLFW.GLFW_KEY_B);
    private final KeyMapping menuKey = key("menu", GLFW.GLFW_KEY_RIGHT_SHIFT);
    private final KeyMapping timerKey = key("timer", GLFW.GLFW_KEY_J);
    private boolean sprintToggled;
    private CameraType cameraBeforeEmote;
    private boolean inWorld;

    public KaldrunClientMod() {
        try {
            client = new KaldrunClient(FabricLoader.getInstance().getConfigDir().resolve("kaldrun"));
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer la configuración de ASTRAL", e);
        }
        host = new MinecraftHost(this);
    }

    /** Nulo hasta que Fabric inicia el mod. */
    public static KaldrunClientMod get() {
        return instance;
    }

    private static KeyMapping key(String id, int code) {
        return KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.kaldrun." + id, InputConstants.Type.KEYSYM, code, KEYS));
    }

    @Override
    public void onInitializeClient() {
        instance = this;
        // El segundo parámetro cambia de tipo entre versiones y no hace falta.
        HudRenderCallback.EVENT.register((graphics, ignored) -> renderHud(graphics));
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(minecraft -> endSession());
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof PlayerRenderer players) {
                helper.register(new CosmeticLayer(players, this));
            }
        });
        MenuButton.register(this);
        LOGGER.info("Cliente iniciado con {} módulos", client.modules.all().size());
    }

    private void endSession() {
        try {
            client.endSession();
        } catch (IOException e) {
            LOGGER.warn("No se pudo guardar el resumen de rendimiento", e);
        }
    }

    private void renderHud(GuiGraphics graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            return;
        }
        boolean editing = minecraft.screen instanceof GameScreen screen && screen.hidesHud();
        boolean visible = !minecraft.options.hideGui && !VersionCompat.isDebugVisible(minecraft) && !editing;
        GuiCanvas canvas = new GuiCanvas(graphics, minecraft.font);
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        client.render(canvas, host.game(), host, width, height, visible);
        if (visible && replacesCrosshair() && minecraft.options.getCameraType().isFirstPerson()) {
            client.crosshair.render(canvas, width / 2, height / 2, minecraft.player.getAttackStrengthScale(0));
        }
    }

    /** También lo consulta el mixin que oculta la mira original. */
    public boolean replacesCrosshair() {
        Minecraft minecraft = Minecraft.getInstance();
        return client.crosshair.isEnabled() && minecraft.player != null && !minecraft.player.isSpectator()
                && !VersionCompat.isDebugVisible(minecraft);
    }

    private void tick(Minecraft minecraft) {
        LocalPlayer player = minecraft.player;
        if (client.sprint.isEnabled() != sprintToggled) {
            sprintToggled = client.sprint.isEnabled();
            minecraft.options.toggleSprint().set(sprintToggled);
            if (!sprintToggled) {
                minecraft.options.keySprint.setDown(false);
            }
        }
        if (player == null) {
            client.emotes.stop();
            cameraBeforeEmote = null;
            if (inWorld) {
                inWorld = false;
                endSession();
            }
            return;
        }
        inWorld = true;
        while (menuKey.consumeClick()) {
            host.open(new MenuScreen(client, host, MenuScreen.Tab.MODULES));
        }
        while (timerKey.consumeClick()) {
            client.timer.toggle(System.nanoTime());
        }
        if (minecraft.screen == null && emoteKey.isDown()) {
            host.open(new EmoteWheelScreen(client.emotes, host));
        }
        tickEmote(minecraft, player);
        CosmeticLayer.tickTrail(client.wardrobe.trail(), player);
    }

    void startEmote(kaldrun.common.emote.Emote emote) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || !canEmote(minecraft.player)) {
            return;
        }
        if (cameraBeforeEmote == null) {
            cameraBeforeEmote = minecraft.options.getCameraType();
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }
        client.emotes.play(emote, System.nanoTime());
    }

    /** Se interrumpe al moverse, atacar o recibir daño: nunca estorba en una pelea. */
    private void tickEmote(Minecraft minecraft, LocalPlayer player) {
        if (client.emotes.playing(System.nanoTime()) != null) {
            boolean acting = player.xxa != 0 || player.zza != 0 || minecraft.options.keyJump.isDown()
                    || minecraft.options.keyAttack.isDown() || minecraft.options.keyUse.isDown();
            if (!acting && canEmote(player)) {
                return;
            }
            client.emotes.stop();
        }
        if (cameraBeforeEmote != null) {
            minecraft.options.setCameraType(cameraBeforeEmote);
            cameraBeforeEmote = null;
        }
    }

    private static boolean canEmote(LocalPlayer player) {
        return player.onGround() && !player.isPassenger() && !player.isCrouching() && !player.isVisuallySwimming()
                && !player.isSleeping() && !player.isSpectator() && player.hurtTime == 0;
    }
}
