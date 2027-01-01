package kaldrun.devtools;

import kaldrun.common.cosmetic.Cosmetic;
import kaldrun.common.emote.Emote;
import kaldrun.common.ui.EmoteWheelScreen;
import kaldrun.common.ui.HudEditorScreen;
import kaldrun.common.ui.MenuScreen;
import kaldrun.fabric.KaldrunClientMod;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Recorre el HUD, los menús, los cosméticos y los emotes y guarda una captura de cada uno. */
final class Shots implements DevTools.Script {

    private record Step(int ticks, Runnable action, String shot) {
    }

    private final List<Step> steps = new ArrayList<>();
    private int next;
    private int due = 60;
    private String pending;

    private void plan(Minecraft mc) {
        KaldrunClientMod mod = KaldrunClientMod.get();
        then(130, () -> DevTools.command(mc, "gamerule doDaylightCycle false", "time set 5000", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "gamerule announceAdvancements false",
                "gamemode survival @a", "give @a iron_ingot 32", "give @a gold_ingot 12", "give @a diamond 4", "give @a emerald 2",
                "give @a white_wool 64", "give @a golden_apple 3", "give @a ender_pearl 2", "give @a arrow 24", "give @a bow",
                "item replace entity @a armor.head with iron_helmet", "item replace entity @a armor.chest with diamond_chestplate",
                "item replace entity @a armor.legs with iron_leggings", "item replace entity @a armor.feet with iron_boots",
                "item replace entity @a hotbar.0 with diamond_sword", "item replace entity @a inventory.0 with iron_ingot 32", "effect give @a speed 90 1", "effect give @a regeneration 30",
                "effect give @a weakness 45", "kill @e[type=!player]"), null);
        for (String preset : List.of("general", "bedwars", "skywars", "practice")) {
            then(30, () -> select(mod, preset), "hud_" + preset);
        }
        then(3, () -> List.of(mc.options.keyUp, mc.options.keyLeft, mc.options.keyJump).forEach(k -> k.setDown(true)), "hud_keys");
        then(5, () -> List.of(mc.options.keyUp, mc.options.keyLeft, mc.options.keyJump).forEach(k -> k.setDown(false)), null);
        // Ratón y teclado por el mismo camino que una pulsación real.
        then(3, () -> {
            for (int i = 0; i < 5; i++) {
                DevTools.mouse(mc, i < 3 ? GLFW.GLFW_MOUSE_BUTTON_LEFT : GLFW.GLFW_MOUSE_BUTTON_RIGHT);
            }
        }, "input_cps");
        then(5, () -> mod.host.open(new MenuScreen(mod.client, mod.host, MenuScreen.Tab.MODULES)), null);
        then(5, () -> {
            DevTools.cursor(mc, 577, 155); // interruptor de FPS
            DevTools.mouse(mc, GLFW.GLFW_MOUSE_BUTTON_LEFT);
        }, "input_switch_off");
        then(5, () -> DevTools.mouse(mc, GLFW.GLFW_MOUSE_BUTTON_LEFT), null);
        then(5, () -> DevTools.key(mc, GLFW.GLFW_KEY_ESCAPE, true), null);
        then(5, () -> DevTools.key(mc, GLFW.GLFW_KEY_ESCAPE, false), null);
        then(5, () -> DevTools.key(mc, GLFW.GLFW_KEY_B, true), null);
        then(5, () -> DevTools.cursor(mc, 640, 197), "input_wheel"); // «Saludar»
        then(24, () -> DevTools.key(mc, GLFW.GLFW_KEY_B, false), "input_emote");
        then(5, mod.client.emotes::stop, null);
        then(10, () -> mod.host.open(new HudEditorScreen(mod.client, mod.host)), "editor");
        for (MenuScreen.Tab tab : MenuScreen.Tab.values()) {
            then(10, () -> mod.host.open(new MenuScreen(mod.client, mod.host, tab)), "menu_" + tab.name().toLowerCase(java.util.Locale.ROOT));
        }
        then(10, () -> mc.setScreen(new net.minecraft.client.gui.screens.PauseScreen(true)), "pause");
        then(10, () -> mod.host.open(new EmoteWheelScreen(mod.client.emotes, mod.host)), "wheel");
        then(10, mod.host::close, null);
        then(5, () -> {
            mc.options.hideGui = true;
            mc.player.setXRot(5);
            DevTools.command(mc, "item replace entity @a armor.head with air", "item replace entity @a armor.chest with air",
                    "item replace entity @a armor.legs with air", "item replace entity @a armor.feet with air");
        }, null);
        for (Cosmetic cosmetic : Cosmetic.ALL) {
            then(5, () -> wear(mod, cosmetic), null);
            then(8, () -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK), "cosmetic_" + cosmetic.id() + "_back");
            then(8, () -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT), "cosmetic_" + cosmetic.id() + "_front");
        }
        then(5, () -> List.copyOf(mod.client.wardrobe.worn()).forEach(mod.client.wardrobe::toggle), null);
        for (Emote emote : Emote.ALL) {
            then(24, () -> mod.host.playEmote(emote), "emote_" + emote.id());
            then(3, () -> mod.client.emotes.stop(), null);
        }
    }

    private void then(int wait, Runnable action, String shot) {
        steps.add(new Step(wait, action, shot));
    }

    private static void select(KaldrunClientMod mod, String preset) {
        try {
            mod.client.presets.select(preset);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static void wear(KaldrunClientMod mod, Cosmetic cosmetic) {
        List.copyOf(mod.client.wardrobe.worn()).forEach(mod.client.wardrobe::toggle);
        mod.client.wardrobe.toggle(cosmetic);
    }

    static void save(Minecraft minecraft, String name) throws IOException {
        Path out = Path.of(System.getProperty("kaldrun.dev.out"));
        Files.createDirectories(out);
        DevCompat.screenshot(minecraft, out.resolve(name + ".png"));
    }

    @Override
    public boolean tick(Minecraft minecraft, int tick) throws IOException {
        if (tick == 0) {
            plan(minecraft);
        }
        if (tick < due) {
            return false;
        }
        if (pending != null) {
            save(minecraft, pending);
            pending = null;
        }
        if (next == steps.size()) {
            return true;
        }
        Step step = steps.get(next++);
        step.action().run();
        pending = step.shot();
        due = tick + step.ticks();
        return false;
    }
}
