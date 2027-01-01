package kaldrun.launcher.ui;

import javafx.scene.Node;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.SVGPath;

/** Iconografía propia: trazo uniforme de 1,5 sobre una retícula de 20 x 20. */
enum Icon {

    HOME("M3.5 9 L10 3.5 L16.5 9 V16.5 H12 V12 H8 V16.5 H3.5 Z"),
    VERSIONS("M10 3 L17 6.8 L10 10.6 L3 6.8 Z M3 10.2 L10 14 L17 10.2 M3 13.6 L10 17.4 L17 13.6"),
    PROFILES("M3.5 5 H10 M14 5 H16.5 M3.5 10 H6 M10 10 H16.5 M3.5 15 H11 M15 15 H16.5 "
            + "M12 3.2 V6.8 M8 8.2 V11.8 M13 13.2 V16.8"),
    HUB("M3.5 3.5 H8.7 V8.7 H3.5 Z M11.3 3.5 H16.5 V8.7 H11.3 Z M3.5 11.3 H8.7 V16.5 H3.5 Z M13.9 11.2 V16.6 M11.2 13.9 H16.6"),
    PERFORMANCE("M3.4 14.8 A7.2 7.2 0 1 1 16.6 14.8 M10 12 L13.6 7.6 M10 12 A0.6 0.6 0 1 0 10 12.1"),
    SKINS("M7.2 3.2 H12.8 V8 H7.2 Z M6.4 8 H13.6 V13 H6.4 Z M8 13 V17 M12 13 V17 M4.6 8.4 V12 M15.4 8.4 V12"),
    COSMETICS("M10 3 L11.7 8.3 L17 10 L11.7 11.7 L10 17 L8.3 11.7 L3 10 L8.3 8.3 Z M15.6 3.4 V6 M14.3 4.7 H16.9"),
    PENCIL("M4 16 L4.8 12.6 L13.4 4 L16 6.6 L7.4 15.2 Z M11.6 5.8 L14.2 8.4"),
    ERASER("M8.2 16 L3.8 11.6 L11.4 4 L16.4 9 L9.4 16 Z M7.6 7.8 L12.6 12.8 M8.2 16 H16"),
    FILL("M9 3.4 L15.6 10 L9.6 16 L3.8 10.2 L9 5 M3.8 10.2 H15.4 M16.6 12.6 L17.4 14.6 A0.9 0.9 0 1 1 15.8 14.6 Z"),
    PICKER("M11 6 L14 9 M12 7 L5 14 L4 16.4 L6.4 15.4 L13.4 8.4 M12.2 5.4 L13.8 3.8 A1.6 1.6 0 0 1 16.2 6.2 L14.6 7.8"),
    SETTINGS("M10 2.8 L16.2 6.4 V13.6 L10 17.2 L3.8 13.6 V6.4 Z M10 7.4 A2.6 2.6 0 1 0 10 12.6 A2.6 2.6 0 1 0 10 7.4 Z"),
    SUN("M10 6.8 A3.2 3.2 0 1 0 10 13.2 A3.2 3.2 0 1 0 10 6.8 Z M10 2.6 V4 M10 16 V17.4 M2.6 10 H4 M16 10 H17.4 "
            + "M4.8 4.8 L5.8 5.8 M14.2 14.2 L15.2 15.2 M15.2 4.8 L14.2 5.8 M5.8 14.2 L4.8 15.2"),
    MOON("M16.6 11.8 A7 7 0 1 1 8.2 3.4 A5.6 5.6 0 0 0 16.6 11.8 Z"),
    SYSTEM("M3 4 H17 V13.2 H3 Z M7 16.6 H13 M10 13.2 V16.6"),
    COLLAPSE("M12 5 L7 10 L12 15"),
    EXPAND("M8 5 L13 10 L8 15");

    private final String path;

    Icon(String path) {
        this.path = path;
    }

    Node node() {
        SVGPath shape = new SVGPath();
        shape.setContent(path);
        shape.getStyleClass().add("icon-shape");
        StackPane icon = new StackPane(shape);
        icon.getStyleClass().add("icon");
        return icon;
    }
}
