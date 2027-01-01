package kaldrun.devtools;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;

/**
 * Dos tramos iguales en todas las ejecuciones: girar sobre una isla con 60 criaturas y volar 300 bloques. Mide cada
 * cuadro. No usa ninguna clase de ASTRAL para poder medir también el juego sin él.
 */
final class Benchmark implements DevTools.Script {

    private static final int WARM_UP = 20 * 20;
    private static final int PHASE = 20 * 20;
    private static final double BLOCKS_PER_TICK = 0.75;

    private final boolean prepare;
    private final long[] frames = new long[600_000];
    private int count;
    private long lastFrame;
    private boolean measuring;
    private long worldMillis;
    private long cpuStart;
    private long wallStart;
    private long gcStart;
    private long heapMax;
    private int unfocusedTicks;
    private final StringBuilder json = new StringBuilder("{");

    Benchmark(boolean prepare) {
        this.prepare = prepare;
        HudRenderCallback.EVENT.register((graphics, ignored) -> {
            long now = System.nanoTime();
            if (measuring && lastFrame != 0 && count < frames.length) {
                frames[count++] = now - lastFrame;
            }
            lastFrame = now;
        });
    }

    @Override
    public boolean tick(Minecraft minecraft, int tick) throws Exception {
        LocalPlayer player = minecraft.player;
        if (tick == 0) {
            worldMillis = (System.nanoTime() - DevTools.worldRequested) / 1_000_000;
            if (prepare) {
                build(minecraft);
            }
        }
        player.getAbilities().flying = true;
        player.setDeltaMovement(0, 0, 0);
        if (prepare) {
            // Recorre el trayecto despacio para dejar generado todo lo que después se verá.
            fly(player, Math.max(0, tick - 200) * 0.5);
            return tick > 200 + 20 * 40;
        }
        if (!minecraft.isWindowActive()) {
            unfocusedTicks++;
        }
        if (tick % 20 == 0) {
            heapMax = Math.max(heapMax, used());
        }
        if (tick < WARM_UP + PHASE) {
            player.setPos(0.5, 126, 0.5);
            look(player, tick * 360f / PHASE, 25);
        } else {
            fly(player, (tick - WARM_UP - PHASE) * BLOCKS_PER_TICK);
        }
        if (tick == WARM_UP) {
            heapMax = 0;
            begin();
        } else if (tick == WARM_UP + PHASE) {
            end("island");
            begin();
        } else if (tick == WARM_UP + 2 * PHASE) {
            end("flight");
            System.gc();
            Thread.sleep(1500);
            System.gc();
            var os = (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
            json.append(String.format(Locale.ROOT, "\"startMs\":%d,\"worldMs\":%d,\"heapMaxMb\":%d,\"heapLiveMb\":%d,"
                            + "\"processMb\":%d,\"unfocusedTicks\":%d,\"width\":%d,\"height\":%d,\"gpu\":\"%s\"}",
                    DevTools.titleShown - ManagementFactory.getRuntimeMXBean().getStartTime(), worldMillis, heapMax >> 20,
                    used() >> 20, os.getCommittedVirtualMemorySize() >> 20, unfocusedTicks,
                    minecraft.getWindow().getWidth(), minecraft.getWindow().getHeight(),
                    org.lwjgl.opengl.GL11.glGetString(org.lwjgl.opengl.GL11.GL_RENDERER)));
            Files.writeString(Path.of(System.getProperty("kaldrun.dev.out")), json);
            return true;
        }
        return false;
    }

    private static void build(Minecraft minecraft) {
        DevTools.command(minecraft, "gamerule doDaylightCycle false", "gamerule doWeatherCycle false",
                "gamerule doMobSpawning false", "gamerule doTraderSpawning false", "gamerule randomTickSpeed 0",
                "time set 6000", "weather clear", "fill -20 120 -20 20 120 20 minecraft:white_wool",
                "fill -20 121 -20 -20 121 20 minecraft:chest", "fill 20 121 -20 20 121 20 minecraft:chest");
        String[] mobs = {"zombie", "skeleton", "villager"};
        for (int i = 0; i < 60; i++) {
            DevTools.command(minecraft, "summon minecraft:%s %d 121 %d {NoAI:1b,PersistenceRequired:1b,Invulnerable:1b}"
                    .formatted(mobs[i % 3], -14 + i % 10 * 3, -12 + i / 10 * 5));
        }
        for (String slot : new String[] {"head:iron_helmet", "chest:diamond_chestplate", "legs:iron_leggings", "feet:iron_boots"}) {
            String[] part = slot.split(":");
            DevTools.command(minecraft, "item replace entity @e[type=zombie] armor." + part[0] + " with " + part[1]);
        }
    }

    private static void fly(LocalPlayer player, double distance) {
        player.setPos(0.5 + distance, 130, 0.5);
        look(player, -90, 20);
    }

    private static void look(LocalPlayer player, float yaw, float pitch) {
        player.setYRot(yaw);
        player.setXRot(pitch);
    }

    private static long used() {
        return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
    }

    private static long cpu() {
        return ((com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean()).getProcessCpuTime();
    }

    private static long gc() {
        return ManagementFactory.getGarbageCollectorMXBeans().stream().mapToLong(GarbageCollectorMXBean::getCollectionTime).sum();
    }

    private void begin() {
        count = 0;
        lastFrame = 0;
        gcStart = gc();
        cpuStart = cpu();
        wallStart = System.nanoTime();
        measuring = true;
    }

    private void end(String phase) {
        measuring = false;
        long wall = System.nanoTime() - wallStart;
        long cpu = cpu() - cpuStart;
        long gc = gc() - gcStart;
        long[] sorted = Arrays.copyOf(frames, count);
        Arrays.sort(sorted);
        // 1 % low: media de FPS del 1 % de cuadros más lentos.
        int slow = Math.max(1, count / 100);
        double slowMean = Arrays.stream(sorted, count - slow, count).average().orElseThrow();
        double mean = Arrays.stream(sorted).average().orElseThrow();
        json.append(String.format(Locale.ROOT, "\"%s\":{\"frames\":%d,\"fps\":%.1f,\"low1\":%.1f,\"frameMs\":%.3f,"
                        + "\"p99Ms\":%.3f,\"worstMs\":%.2f,\"cpuCores\":%.2f,\"gcMs\":%d},", phase, count, 1e9 / mean,
                1e9 / slowMean, mean / 1e6, sorted[(int) (count * 0.99)] / 1e6, sorted[count - 1] / 1e6,
                (double) cpu / wall, gc));
    }
}
