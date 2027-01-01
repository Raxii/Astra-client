package kaldrun.launcher.performance;

import com.sun.jna.platform.win32.Advapi32Util;
import com.sun.jna.platform.win32.Win32Exception;
import com.sun.jna.platform.win32.WinReg;
import com.sun.management.OperatingSystemMXBean;

import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Características del equipo, leídas del registro y del sistema sin iniciar ningún programa. Lo que Windows no informa
 * queda vacío: nunca se estima.
 *
 * @param threads  procesadores lógicos
 * @param memoryMb memoria física
 * @param freeMb   memoria libre en este momento
 */
public record Hardware(String system, String processor, int threads, int memoryMb, int freeMb, List<Gpu> gpus) {

    private static final Logger LOG = Logger.getLogger("kaldrun.performance");
    private static final String DISPLAY =
            "SYSTEM\\CurrentControlSet\\Control\\Class\\{4d36e968-e325-11ce-bfc1-08002be10318}";

    /** @param memoryMb memoria propia, o 0 si no se conoce */
    public record Gpu(String name, int memoryMb, String driver, String driverDate) {

        /** Las integradas comparten la memoria del equipo y reservan muy poca. */
        boolean weak() {
            return memoryMb > 0 && memoryMb < 2048;
        }
    }

    public enum Tier { LOW, MEDIUM, HIGH }

    public static Hardware detect() {
        var os = (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        String processor = text("HARDWARE\\DESCRIPTION\\System\\CentralProcessor\\0", "ProcessorNameString");
        return new Hardware(System.getProperty("os.name"), processor == null ? "" : processor.strip(),
                Runtime.getRuntime().availableProcessors(), (int) (os.getTotalMemorySize() >> 20),
                (int) (os.getFreeMemorySize() >> 20), graphics());
    }

    private static List<Gpu> graphics() {
        List<Gpu> gpus = new ArrayList<>();
        try {
            for (String key : Advapi32Util.registryGetKeys(WinReg.HKEY_LOCAL_MACHINE, DISPLAY)) {
                String path = DISPLAY + "\\" + key;
                if (!key.matches("\\d{4}")) {
                    continue;
                }
                String name = text(path, "DriverDesc");
                // Sin modelo de controlador WDDM es una pantalla virtual o un resto de otra gráfica.
                if (name == null || text(path, "HardwareInformation.AdapterString") == null && memory(path) == 0) {
                    continue;
                }
                gpus.add(new Gpu(name, memory(path), orEmpty(text(path, "DriverVersion")), orEmpty(text(path, "DriverDate"))));
            }
        } catch (Win32Exception e) {
            LOG.log(Level.INFO, "No se pueden leer las gráficas", e);
        }
        return List.copyOf(gpus);
    }

    private static int memory(String path) {
        try {
            if (Advapi32Util.registryValueExists(WinReg.HKEY_LOCAL_MACHINE, path, "HardwareInformation.qwMemorySize")) {
                return (int) (Advapi32Util.registryGetLongValue(WinReg.HKEY_LOCAL_MACHINE, path,
                        "HardwareInformation.qwMemorySize") >> 20);
            }
        } catch (RuntimeException e) {
            LOG.log(Level.FINE, "Memoria gráfica desconocida", e);
        }
        return 0;
    }

    private static String text(String path, String value) {
        try {
            return Advapi32Util.registryValueExists(WinReg.HKEY_LOCAL_MACHINE, path, value)
                    ? Advapi32Util.registryGetStringValue(WinReg.HKEY_LOCAL_MACHINE, path, value) : null;
        } catch (RuntimeException e) { // permiso denegado o un valor de otro tipo
            return null;
        }
    }

    private static String orEmpty(String value) {
        return value == null ? "" : value;
    }

    /** Lo decide el componente más limitado. */
    public Tier tier() {
        boolean weakGraphics = !gpus.isEmpty() && gpus.stream().allMatch(Gpu::weak);
        if (memoryMb <= 8_500 || threads <= 4 || weakGraphics) {
            return Tier.LOW;
        }
        return memoryMb <= 17_000 || threads <= 8 || gpus.stream().allMatch(g -> g.memoryMb() < 6_000) ? Tier.MEDIUM : Tier.HIGH;
    }

    /**
     * Memoria máxima recomendada para el juego. Siempre deja sitio a Windows: si el equipo empieza a usar el disco como
     * memoria, el juego va a tirones por mucha que tenga asignada.
     *
     * @param modern desde Minecraft 1.13, que necesita bastante más
     */
    public int recommendedMemory(boolean modern) {
        int wanted = modern ? memoryMb <= 4_500 ? 1536 : memoryMb <= 6_500 ? 2048 : memoryMb <= 8_500 ? 2560
                : memoryMb <= 13_000 ? 3072 : 4096
                : memoryMb <= 4_500 ? 1024 : memoryMb <= 8_500 ? 1536 : 2048;
        return Math.max(1024, Math.min(wanted, memoryMb / 2 / 512 * 512));
    }
}
