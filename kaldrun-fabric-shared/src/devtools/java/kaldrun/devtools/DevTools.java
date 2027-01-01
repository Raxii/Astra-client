package kaldrun.devtools;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.world.level.levelgen.WorldOptions;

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
            if (DevAccess.loading(minecraft)) {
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
        if (minecraft.player == null || minecraft.level == null || ticks == 0 && DevAccess.screen(minecraft) != null) {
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
}
