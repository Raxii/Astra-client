package kaldrun.devtools;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.world.level.levelgen.WorldOptions;
import org.lwjgl.glfw.GLFW;

/**
 * Automatiza el juego para obtener capturas y mediciones. Sólo lo carga la tarea {@code gameCheck}: no forma parte
 * del producto. {@code kaldrun.dev} elige el guion.
 */
public final class DevTools implements ClientModInitializer {

    /** Guion que avanza una vez por tick, ya dentro del mundo. */
    interface Script {
        /** @param tick ticks desde que el mundo es visible. @return cierto al terminar */
        boolean tick(Minecraft minecraft, int tick) throws Exception;
    }

    static long worldRequested;
    static long titleShown;
    private boolean opened;
    private int ticks;
    private int titleTicks;
    private Script script;

    @Override
    public void onInitializeClient() {
        String mode = System.getProperty("kaldrun.dev");
        script = switch (mode) {
            case "shots" -> new Shots();
            case "prepare" -> new Benchmark(true);
            case "bench" -> new Benchmark(false);
            default -> throw new IllegalArgumentException("kaldrun.dev=" + mode);
        };
        ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
            try {
                tick(minecraft, mode);
            } catch (Exception e) {
                e.printStackTrace();
                Runtime.getRuntime().halt(3);
            }
        });
    }

    private void tick(Minecraft minecraft, String mode) throws Exception {
        if (!opened) {
            if (minecraft.getOverlay() != null || minecraft.screen == null) {
                return;
            }
            if (mode.equals("shots")) {
                titleTicks++;
                if (titleTicks < 60) {
                    return;
                }
                Shots.save(minecraft, "title");
            }
            opened = true;
            titleShown = System.currentTimeMillis();
            worldRequested = System.nanoTime();
            if (mode.equals("bench")) {
                DevCompat.open(minecraft, "bench");
            } else {
                create(minecraft, mode.equals("prepare"));
            }
            return;
        }
        if (minecraft.player == null || minecraft.level == null || ticks == 0 && minecraft.screen != null) {
            return;
        }
        if (script.tick(minecraft, ticks++)) {
            System.out.println("DEVTOOLS FIN");
            DevCompat.leave(minecraft, new TitleScreen());
            minecraft.stop();
            ticks = Integer.MIN_VALUE;
        }
    }

    private static void create(Minecraft minecraft, boolean benchmark) {
        DevCompat.create(minecraft, benchmark ? "bench" : "shots", !benchmark, new WorldOptions(20240613L, true, false));
    }

    static void command(Minecraft minecraft, String... commands) {
        IntegratedServer server = minecraft.getSingleplayerServer();
        server.execute(() -> {
            for (String command : commands) {
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), DevCompat.command(command));
            }
        });
    }

    static void mouse(Minecraft minecraft, int button) {
        long window = DevCompat.window(minecraft);
        var callback = GLFW.glfwSetMouseButtonCallback(window, null);
        GLFW.glfwSetMouseButtonCallback(window, callback);
        callback.invoke(window, button, GLFW.GLFW_PRESS, 0);
        callback.invoke(window, button, GLFW.GLFW_RELEASE, 0);
    }

    static void cursor(Minecraft minecraft, double x, double y) {
        long window = DevCompat.window(minecraft);
        var callback = GLFW.glfwSetCursorPosCallback(window, null);
        GLFW.glfwSetCursorPosCallback(window, callback);
        callback.invoke(window, x, y);
        callback.invoke(window, x, y); // el juego ignora el primer movimiento tras abrir una pantalla
    }

    static void key(Minecraft minecraft, int key, boolean down) {
        long window = DevCompat.window(minecraft);
        var callback = GLFW.glfwSetKeyCallback(window, null);
        GLFW.glfwSetKeyCallback(window, callback);
        callback.invoke(window, key, GLFW.glfwGetKeyScancode(key), down ? GLFW.GLFW_PRESS : GLFW.GLFW_RELEASE, 0);
    }
}
