package kaldrun.launcher;

import org.junit.jupiter.api.Test;
import kaldrun.launcher.data.AppPaths;

import static org.junit.jupiter.api.Assertions.assertFalse;

class BuildInfoTest {

    @Test
    void gradleExpandsEveryPlaceholder() {
        BuildInfo info = BuildInfo.load();
        assertFalse(info.toString().contains("${"), info.toString());
    }

    @Test
    void configuredProductFolderIsValid() {
        AppPaths.forCurrentUser(BuildInfo.load().productDir());
    }
}
