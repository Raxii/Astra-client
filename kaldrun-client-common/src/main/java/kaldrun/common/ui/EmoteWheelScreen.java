package kaldrun.common.ui;

import kaldrun.common.emote.Emote;
import kaldrun.common.emote.EmoteWheel;
import kaldrun.common.hud.HudCanvas;

import java.util.List;

/** Menú radial: se abre al mantener la tecla y reproduce el emote señalado al soltarla. */
public final class EmoteWheelScreen extends UiScreen {

    private static final int DEAD_ZONE = 22;

    private final EmoteWheel wheel;
    private final UiHost host;
    private int hovered = -1;

    public EmoteWheelScreen(EmoteWheel wheel, UiHost host) {
        this.wheel = wheel;
        this.host = host;
    }

    @Override
    public void render(HudCanvas g, int mouseX, int mouseY) {
        int cx = width / 2;
        int cy = height / 2;
        List<Emote> emotes = wheel.favourites();
        hovered = EmoteWheel.slotAt(mouseX - cx, mouseY - cy, DEAD_ZONE, emotes.size());
        int radiusX = Math.min(120, width / 2 - 50);
        int radiusY = Math.min(82, height / 2 - 20);
        for (int i = 0; i < emotes.size(); i++) {
            double angle = 2 * Math.PI * i / emotes.size();
            String name = host.get("kaldrun.emote." + emotes.get(i).id());
            boolean active = i == hovered;
            int w = Math.max(70, g.labelWidth(name, active) + 16);
            int x = cx + (int) Math.round(Math.sin(angle) * radiusX) - w / 2;
            int y = cy - (int) Math.round(Math.cos(angle) * radiusY) - 10;
            g.fill(x, y, w, 20, active ? Palette.ACCENT : Palette.BACKGROUND);
            g.label(name, x + (w - g.labelWidth(name, active)) / 2, y + 7, active ? Palette.ON_ACCENT : Palette.TEXT, active);
        }
        String center = host.get(emotes.isEmpty() ? "kaldrun.emotes.none" : "kaldrun.emotes.choose");
        int centerWidth = g.labelWidth(center, false);
        g.fill(cx - centerWidth / 2 - 8, cy - 10, centerWidth + 16, 20, Palette.BACKGROUND);
        g.label(center, cx - centerWidth / 2, cy - 3, Palette.TEXT, false);
    }

    /** Al soltar la tecla. */
    public void confirm() {
        host.close();
        if (hovered >= 0 && hovered < wheel.favourites().size()) {
            host.playEmote(wheel.favourites().get(hovered));
        }
    }

    @Override
    public void click(int x, int y, int button) {
        confirm();
    }
}
