package kaldrun.launcher;

import kaldrun.launcher.account.Accounts;
import kaldrun.launcher.content.ContentLibrary;
import kaldrun.launcher.content.DownloadQueue;
import kaldrun.launcher.content.Modrinth;
import kaldrun.launcher.data.AppPaths;
import kaldrun.launcher.data.JsonFiles;
import kaldrun.launcher.game.ClientMod;
import kaldrun.launcher.game.GameInstaller;
import kaldrun.launcher.game.GameLauncher;
import kaldrun.launcher.game.VersionCatalog;
import kaldrun.launcher.net.Downloader;
import kaldrun.launcher.game.GameVersion;
import kaldrun.launcher.performance.Graphics;
import kaldrun.launcher.performance.Hardware;
import kaldrun.launcher.performance.PerformanceEngine;
import kaldrun.launcher.profile.GameOptions;
import kaldrun.launcher.profile.Profile;
import kaldrun.launcher.profile.ProfileStore;
import kaldrun.launcher.profile.Settings;

import kaldrun.launcher.skin.SkinStore;

import java.io.IOException;
import java.net.http.HttpClient;
import java.nio.file.Path;
import java.time.Duration;

/** Componentes del launcher, compartidos por todas las pantallas. */
public final class Services {

    public final BuildInfo info;
    public final AppPaths paths;
    public final Accounts accounts;
    public final ProfileStore profiles;
    public final VersionCatalog catalog;
    public final GameInstaller installer;
    public final GameLauncher launcher;
    public final Downloader downloader;
    public final Modrinth modrinth;
    public final PerformanceEngine performance;
    public final ContentLibrary content;
    public final DownloadQueue downloads;
    public final SkinStore skins;
    private Settings settings;

    public Services(BuildInfo info, AppPaths paths) throws IOException {
        this.info = info;
        this.paths = paths;
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15))
                .followRedirects(HttpClient.Redirect.NORMAL).build(); // nunca de HTTPS a HTTP
        accounts = new Accounts(http, paths.config().resolve("account.dat"));
        downloader = new Downloader(http);
        Hardware hardware = Hardware.detect();
        profiles = new ProfileStore(paths, hardware.recommendedMemory(true), hardware.recommendedMemory(false));
        catalog = new VersionCatalog(paths, downloader);
        installer = new GameInstaller(paths, downloader, ClientMod.locate(), info.fabricLoader());
        launcher = new GameLauncher(paths, info.launcherVersion());
        modrinth = new Modrinth(downloader);
        performance = new PerformanceEngine(paths, downloader, modrinth, info.fabricLoader(), installer::ownMods, launcher::isRunning);
        content = new ContentLibrary(paths, modrinth, profiles, performance, launcher::isRunning);
        downloads = new DownloadQueue(paths, downloader);
        skins = new SkinStore(paths);
        settings = JsonFiles.read(settingsFile(), Settings.class).orElse(Settings.DEFAULT);
    }

    public Settings settings() {
        return settings;
    }

    public void save(Settings changed) throws IOException {
        JsonFiles.write(settingsFile(), changed);
        settings = changed;
    }

    /** Escribe en el perfil los gráficos de un ajuste predefinido, adaptados a este equipo. */
    public void applyGraphics(Profile profile, GameVersion version, Graphics.Preset preset) throws IOException {
        GameOptions options = new GameOptions(paths.profile(profile.id()));
        preset.graphics(Hardware.detect().tier()).write(options, version);
        options.save();
    }

    private Path settingsFile() {
        return paths.config().resolve("settings.json");
    }
}
