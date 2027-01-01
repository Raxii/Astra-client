package kaldrun.launcher.profile;

/** Preferencias generales del launcher. Los valores que falten en el archivo toman el predeterminado. */
public record Settings(Theme theme, AfterLaunch afterLaunch, boolean compactNavigation) {

    public enum Theme { LIGHT, DARK, SYSTEM }

    /** Qué hace el launcher cuando aparece la ventana de Minecraft. */
    public enum AfterLaunch { CLOSE, MINIMIZE, KEEP_OPEN }

    public static final Settings DEFAULT = new Settings(null, null, false);

    public Settings {
        theme = theme == null ? Theme.SYSTEM : theme;
        afterLaunch = afterLaunch == null ? AfterLaunch.CLOSE : afterLaunch;
    }

    public Settings withTheme(Theme value) {
        return new Settings(value, afterLaunch, compactNavigation);
    }

    public Settings withAfterLaunch(AfterLaunch value) {
        return new Settings(theme, value, compactNavigation);
    }

    public Settings withCompactNavigation(boolean value) {
        return new Settings(theme, afterLaunch, value);
    }
}
