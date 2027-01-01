package kaldrun.launcher.ui;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import kaldrun.launcher.skin.PlayerSkin;

import java.util.logging.Level;
import java.util.logging.Logger;

/** La skin que lleva en Minecraft la cuenta conectada. Se pide una vez por cuenta, al abrir la pantalla Skins. */
final class MinecraftSkin {

    private enum State { NONE, LOADING, READY, FAILED }

    private final MainWindow window;
    private State state = State.NONE;
    private String playerId;
    /** Nula si el jugador usa una predeterminada. */
    private PlayerSkin skin;

    MinecraftSkin(MainWindow window) {
        this.window = window;
    }

    Node view() {
        String name = window.services.accounts.playerName().orElse(null);
        if (name == null) {
            forget();
            return Ui.section("Tu skin", Ui.label("Conecta tu cuenta en Inicio para verla aquí.", "muted"));
        }
        String id = window.services.accounts.playerId().orElseThrow();
        if (state == State.NONE || !id.equals(playerId)) {
            load(id);
        }
        return Ui.section("Tu skin", switch (state) {
            case NONE, LOADING -> Ui.label("Cargando la skin de " + name + "…", "muted");
            case FAILED -> Ui.row(Ui.label("No se pudo cargar la skin de " + name + ".", "muted"), Ui.button("Reintentar", this::retry));
            case READY -> skin == null ? Ui.label(name + " usa una skin predeterminada de Minecraft.", "muted") : worn(name);
        });
    }

    private Node worn(String name) {
        StackPane picture = new StackPane(new ImageView(SkinView.flat(skin.image(), skin.slim(), 5)));
        picture.getStyleClass().add("skin-worn");
        VBox details = new VBox(Ui.S, Ui.label(name, "strong"), Ui.label(skin.slim() ? "Slim" : "Classic", "muted", "small"),
                Ui.button("Editar una copia", () -> window.attempt("No se pudo copiar la skin", () -> {
                    window.openStudio(window.skins.create("Skin de " + name, skin.slim(), "", skin.image()));
                    return null;
                })));
        details.setAlignment(Pos.CENTER_LEFT);
        return Ui.row(picture, details);
    }

    /** Muestra una skin sin pedirla a Minecraft. */
    void show(String id, PlayerSkin loaded) {
        playerId = id;
        skin = loaded;
        state = State.READY;
    }

    /** Para volver a pedirla: otra cuenta, u otra skin en la misma. */
    void forget() {
        playerId = null;
        skin = null;
        state = State.NONE;
    }

    private void retry() {
        forget();
        window.refresh(MainWindow.Page.SKINS);
    }

    private void load(String id) {
        forget();
        playerId = id;
        state = State.LOADING;
        window.run(() -> PlayerSkin.fetch(window.services.downloader, id), loaded -> {
            if (id.equals(playerId)) { // puede haber cambiado de cuenta mientras tanto
                show(id, loaded);
                refresh();
            }
        }, e -> {
            Logger.getLogger("kaldrun.ui").log(Level.WARNING, "No se pudo cargar la skin del jugador", e);
            if (id.equals(playerId)) {
                state = State.FAILED;
                refresh();
            }
        });
    }

    private void refresh() {
        if (!window.editingSkin()) {
            window.refresh(MainWindow.Page.SKINS);
        }
    }
}
