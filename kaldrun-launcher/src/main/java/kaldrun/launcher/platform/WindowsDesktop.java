package kaldrun.launcher.platform;

import com.sun.jna.Native;
import com.sun.jna.NativeLibrary;
import com.sun.jna.platform.win32.Advapi32Util;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.Win32Exception;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinReg;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.win32.W32APIOptions;

import java.util.ArrayList;
import java.util.List;

/** Consultas a Windows que Java y JavaFX 21 no ofrecen. Sólo lee; no modifica la configuración del sistema. */
public final class WindowsDesktop {

    private static final String PERSONALIZE = "Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize";
    private static final int SPI_GETCLIENTAREAANIMATION = 0x1042;
    private static final int DWMWA_USE_IMMERSIVE_DARK_MODE = 20;

    private interface SystemParameters extends StdCallLibrary {
        SystemParameters INSTANCE = Native.load("user32", SystemParameters.class, W32APIOptions.DEFAULT_OPTIONS);

        boolean SystemParametersInfo(int action, int parameter, IntByReference value, int update);
    }

    private WindowsDesktop() {
    }

    /** Tema de aplicaciones elegido en Configuración, Personalización, Colores. */
    public static boolean usesDarkTheme() {
        try {
            return Advapi32Util.registryGetIntValue(WinReg.HKEY_CURRENT_USER, PERSONALIZE, "AppsUseLightTheme") == 0;
        } catch (Win32Exception e) {
            return false; // Windows usa el tema claro si el valor no existe
        }
    }

    /** Falso si el usuario desactivó los efectos de animación en Accesibilidad. */
    public static boolean animationsEnabled() {
        IntByReference enabled = new IntByReference(1);
        SystemParameters.INSTANCE.SystemParametersInfo(SPI_GETCLIENTAREAANIMATION, 0, enabled, 0);
        return enabled.getValue() != 0;
    }

    public static boolean hasVisibleWindow(long pid) {
        return !visibleWindows(pid).isEmpty();
    }

    /** Ajusta la barra de título nativa de nuestras ventanas al tema del launcher. */
    public static void setDarkTitleBars(boolean dark) {
        for (HWND window : visibleWindows(ProcessHandle.current().pid())) {
            NativeLibrary.getInstance("dwmapi").getFunction("DwmSetWindowAttribute").invokeInt(new Object[] {
                    window, DWMWA_USE_IMMERSIVE_DARK_MODE, new IntByReference(dark ? 1 : 0), Integer.BYTES});
        }
    }

    /** Ventana visible de este programa con ese título exacto, o nulo. */
    public static HWND ownWindow(String title) {
        return visibleWindows(ProcessHandle.current().pid()).stream().filter(window -> {
            char[] text = new char[256];
            User32.INSTANCE.GetWindowText(window, text, text.length);
            return Native.toString(text).equals(title);
        }).findFirst().orElse(null);
    }

    private static List<HWND> visibleWindows(long pid) {
        List<HWND> found = new ArrayList<>();
        User32.INSTANCE.EnumWindows((window, data) -> {
            IntByReference owner = new IntByReference();
            User32.INSTANCE.GetWindowThreadProcessId(window, owner);
            if (owner.getValue() == pid && User32.INSTANCE.IsWindowVisible(window)) {
                found.add(window);
            }
            return true;
        }, null);
        return found;
    }
}
