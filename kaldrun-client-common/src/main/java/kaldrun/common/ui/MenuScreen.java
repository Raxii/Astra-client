package kaldrun.common.ui;

import kaldrun.common.KaldrunClient;
import kaldrun.common.config.PresetStore;
import kaldrun.common.cosmetic.Cosmetic;
import kaldrun.common.cosmetic.Wardrobe;
import kaldrun.common.emote.Emote;
import kaldrun.common.hud.FrameStats;
import kaldrun.common.hud.HudCanvas;
import kaldrun.common.module.ClientModule;
import kaldrun.common.module.ClientModule.Category;
import kaldrun.common.setting.Colors;
import kaldrun.common.setting.BooleanSetting;
import kaldrun.common.setting.ChoiceSetting;
import kaldrun.common.setting.ColorSetting;
import kaldrun.common.setting.IntSetting;
import kaldrun.common.setting.Setting;
import kaldrun.common.video.VideoPreset;
import kaldrun.common.video.VideoSettings;
import kaldrun.common.video.VideoSettings.Option;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Menú de AZKERON dentro del juego: módulos, configuraciones, cosméticos y emotes. */
public final class MenuScreen extends UiScreen {

    public enum Tab { MODULES, PRESETS, COSMETICS, EMOTES, GRAPHICS, PERFORMANCE }

    private static final int SIDE = 106;
    private static final int LIST = 122;
    private static final int ROW = 17;
    private static final int PAD = 10;
    private static final int ENTER = 257;
    private static final int BACKSPACE = 259;

    private final KaldrunClient client;
    private final UiHost host;
    private final Hits hits = new Hits();
    private Tab tab;
    private ClientModule selected;
    private ColorSetting openColor;
    /** Se conserva aparte: con saturación 0 el color ya no recuerda su tono. */
    private float[] editing;
    private int listScroll;
    private int detailScroll;
    private int listOverflow;
    private int detailOverflow;
    private String presetName = "";
    private String message = "";
    private float yaw = 20;
    private int lastDragX;
    private Option pendingOption;
    private int pendingValue;
    private boolean turning;
    private int left;
    private int top;
    private int panelWidth;
    private int panelHeight;

    public MenuScreen(KaldrunClient client, UiHost host, Tab tab) {
        this.client = client;
        this.host = host;
        this.tab = tab;
        this.selected = client.modules.all().iterator().next();
    }

    @Override
    public void render(HudCanvas g, int mouseX, int mouseY) {
        hits.clear();
        panelWidth = Math.min(width - 12, 480);
        panelHeight = Math.min(height - 12, 270);
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
        g.fill(0, 0, width, height, Palette.SCRIM);
        g.fill(left, top, panelWidth, panelHeight, Palette.BACKGROUND);
        g.side(left, top, SIDE, panelHeight);
        g.fill(left + SIDE, top, 1, panelHeight, Palette.BORDER);
        g.icon(HudCanvas.Icon.LOGO, left + PAD - 1, top + PAD - 3, 14, 0xFFFFFFFF);
        g.label("AZKERON", left + PAD + 18, top + PAD, Palette.TEXT, true);

        int y = top + 30;
        for (Tab t : Tab.values()) {
            sideItem(g, HudCanvas.Icon.valueOf(t.name()), t("tab." + lower(t)), y, t == tab, mouseX, mouseY, () -> show(t));
            y += ROW + 2;
        }
        sideItem(g, HudCanvas.Icon.EDIT, t("edit_hud"), top + panelHeight - PAD - ROW, false, mouseX, mouseY,
                () -> host.open(new HudEditorScreen(client, host)));
        switch (tab) {
            case MODULES -> modules(g, mouseX, mouseY);
            case PRESETS -> presets(g, mouseX, mouseY);
            case COSMETICS -> cosmetics(g, mouseX, mouseY);
            case EMOTES -> emotes(g, mouseX, mouseY);
            case GRAPHICS -> graphics(g, mouseX, mouseY);
            case PERFORMANCE -> performance(g);
        }
    }

    private void show(Tab next) {
        tab = next;
        listScroll = 0;
        detailScroll = 0;
        message = "";
    }

    private void sideItem(HudCanvas g, HudCanvas.Icon icon, String name, int y, boolean active, int mouseX, int mouseY, Runnable action) {
        int x = left + 5;
        int w = SIDE - 10;
        if (active) {
            g.fill(x, y, w, ROW, Palette.ACCENT_SOFT);
            g.fill(x, y, 2, ROW, Palette.ACCENT);
        } else if (inside(mouseX, mouseY, x, y, w, ROW)) {
            g.fill(x, y, w, ROW, Palette.HOVER);
        }
        g.icon(icon, x + 5, y + 3, 11, active ? Palette.ACCENT : Palette.MUTED);
        g.label(fit(g, name, w - 22, active), x + 20, y + 5, active ? Palette.TEXT : Palette.MUTED, active);
        hits.button(x, y, w, ROW, action);
    }

    // --- Módulos

    private void modules(HudCanvas g, int mouseX, int mouseY) {
        int x = left + SIDE + 1;
        int bottom = top + panelHeight;
        g.fill(x + LIST, top, 1, panelHeight, Palette.BORDER);
        g.clip(x, top, LIST, panelHeight);
        hits.clip(top, bottom);
        int y = top + PAD - listScroll;
        int start = y;
        for (Category category : Category.values()) {
            g.label(t("category." + lower(category)), x + PAD, y + 3, Palette.MUTED, false);
            y += 14;
            for (ClientModule module : client.modules.all()) {
                if (module.category() != category) {
                    continue;
                }
                boolean active = module == selected;
                if (active || inside(mouseX, mouseY, x + 4, y, LIST - 8, ROW)) {
                    g.fill(x + 4, y, LIST - 8, ROW, active ? Palette.ACCENT_SOFT : Palette.HOVER);
                }
                g.label(fit(g, t("module." + module.id()), LIST - 46, false), x + PAD, y + 5,
                        module.isEnabled() ? Palette.TEXT : Palette.MUTED, false);
                hits.button(x + 4, y, LIST - 8, ROW, () -> select(module));
                toggle(g, x + LIST - 30, y + 4, module.isEnabled());
                hits.button(x + LIST - 34, y, 30, ROW, () -> module.setEnabled(!module.isEnabled()));
                y += ROW;
            }
            y += 6;
        }
        g.unclip();
        hits.unclip();
        listOverflow = Math.max(0, y - start + PAD - panelHeight);
        scrollbar(g, x + LIST - 2, top, panelHeight, listScroll, listOverflow);
        settings(g, x + LIST + 1, mouseX, mouseY);
    }

    private void select(ClientModule module) {
        selected = module;
        openColor = null;
        detailScroll = 0;
    }

    private void settings(HudCanvas g, int x, int mouseX, int mouseY) {
        int w = left + panelWidth - x;
        g.clip(x, top, w, panelHeight);
        hits.clip(top, top + panelHeight);
        int inner = x + PAD;
        int innerWidth = w - PAD * 2;
        int y = top + PAD - detailScroll;
        int start = y;
        g.label(fit(g, t("module." + selected.id()), innerWidth, true), inner, y, Palette.TEXT, true);
        y += 13;
        y = paragraph(g, t("module." + selected.id() + ".description"), inner, y, innerWidth, Palette.MUTED) + 6;
        for (Setting<?> setting : selected.settings()) {
            g.fill(inner, y, innerWidth, 1, Palette.BORDER);
            y = setting(g, setting, inner, y + 1, innerWidth, mouseX, mouseY);
        }
        g.fill(inner, y, innerWidth, 1, Palette.BORDER);
        y = button(g, t("restore"), inner, y + 8, mouseX, mouseY, false, () -> {
            selected.reset();
            openColor = null;
        }) + PAD;
        g.unclip();
        hits.unclip();
        detailOverflow = Math.max(0, y - start - panelHeight + PAD);
        scrollbar(g, left + panelWidth - 2, top, panelHeight, detailScroll, detailOverflow);
    }

    private int setting(HudCanvas g, Setting<?> setting, int x, int y, int w, int mouseX, int mouseY) {
        String name = t("setting." + setting.id());
        if (setting instanceof IntSetting number) {
            int track = Math.min(90, w / 2);
            int tx = x + w - track;
            String value = number.get() + number.unit;
            g.label(fit(g, name, w - track - 42, false), x, y + 6, Palette.TEXT, false);
            g.label(value, tx - 6 - g.labelWidth(value, false), y + 6, Palette.MUTED, false);
            slider(g, tx, y + 7, track, (number.get() - number.min) / (float) (number.max - number.min), Palette.ACCENT);
            hits.slider(tx, y, track, 20, p -> number.set(Math.round(number.min + p * (number.max - number.min))));
            return y + 20;
        }
        if (setting instanceof BooleanSetting flag) {
            g.label(fit(g, name, w - 30, false), x, y + 6, Palette.TEXT, false);
            toggle(g, x + w - 20, y + 5, flag.get());
            hits.button(x, y, w, 20, () -> flag.set(!flag.get()));
            return y + 20;
        }
        if (setting instanceof ChoiceSetting choice) {
            String value = t("choice." + choice.get());
            int vw = g.labelWidth(value, false) + 12;
            g.label(fit(g, name, w - vw - 6, false), x, y + 6, Palette.TEXT, false);
            g.fill(x + w - vw, y + 3, vw, 14, inside(mouseX, mouseY, x, y, w, 20) ? Palette.THUMB : Palette.SURFACE);
            g.label(value, x + w - vw + 6, y + 6, Palette.TEXT, false);
            hits.button(x, y, w, 20, b -> choice.cycle(b == 1 ? -1 : 1));
            return y + 20;
        }
        ColorSetting color = (ColorSetting) setting;
        g.label(fit(g, name, w - 34, false), x, y + 6, Palette.TEXT, false);
        g.fill(x + w - 25, y + 4, 25, 12, Palette.MUTED);
        checker(g, x + w - 24, y + 5, 23, 10);
        g.fill(x + w - 24, y + 5, 23, 10, color.get());
        hits.button(x, y, w, 20, () -> {
            openColor = openColor == color ? null : color;
            editing = Colors.hsba(color.get());
        });
        y += 20;
        if (openColor == color) {
            String[] names = {"hue", "saturation", "brightness", "opacity"};
            for (int i = 0; i < 4; i++) {
                int channel = i;
                int tx = x + 70;
                int track = w - 70;
                g.label(t("color." + names[i]), x + 6, y + 3, Palette.MUTED, false);
                for (int p = 0; p < track; p += 3) {
                    float[] c = editing.clone();
                    c[i] = p / (float) track;
                    if (i == 0) {
                        c[1] = 1;
                        c[2] = 1;
                    }
                    g.fill(tx + p, y + 5, Math.min(3, track - p), 4, Colors.argb(c[0], c[1], c[2], i == 3 ? c[3] : 1));
                }
                g.fill(tx + Math.round(editing[i] * (track - 3)), y + 2, 3, 10, Palette.TEXT);
                hits.slider(tx, y, track, 14, p -> {
                    // El tono 1 es el mismo que el 0 y haría saltar el control al otro extremo.
                    editing[channel] = channel == 0 ? Math.min(p, 0.999f) : p;
                    color.set(Colors.argb(editing[0], editing[1], editing[2], editing[3]));
                });
                y += 14;
            }
            y += 4;
        }
        return y;
    }

    // --- Configuraciones

    private void presets(HudCanvas g, int mouseX, int mouseY) {
        int x = left + SIDE + 1 + PAD;
        int w = panelWidth - SIDE - 1 - PAD * 2;
        int y = heading(g, "presets", x, w);
        int listBottom = top + panelHeight - 78;
        g.clip(x, y, w, listBottom - y);
        hits.clip(y, listBottom);
        int rowY = y - listScroll;
        List<String> names = client.presets.names();
        for (String name : names) {
            boolean active = name.equals(client.presets.active());
            if (active || inside(mouseX, mouseY, x, rowY, w, ROW)) {
                g.fill(x, rowY, w, ROW, active ? Palette.ACCENT_SOFT : Palette.HOVER);
            }
            g.label(fit(g, presetName(name), w - 90, active), x + 6, rowY + 5, Palette.TEXT, active);
            hits.button(x, rowY, w, ROW, () -> attempt(() -> client.presets.select(name), ""));
            String action = active ? t("in_use") : PresetStore.isBuiltIn(name) ? "" : t("delete");
            int aw = g.labelWidth(action, false);
            g.label(action, x + w - 6 - aw, rowY + 5, active ? Palette.ACCENT : Palette.DANGER, false);
            if (!active && !PresetStore.isBuiltIn(name)) {
                hits.button(x + w - 12 - aw, rowY, aw + 12, ROW, () -> attempt(() -> client.presets.delete(name), "deleted"));
            }
            rowY += ROW;
        }
        g.unclip();
        hits.unclip();
        listOverflow = Math.max(0, names.size() * ROW - (listBottom - y));
        scrollbar(g, x + w + 4, y, listBottom - y, listScroll, listOverflow);

        y = listBottom + 8;
        g.fill(x, y, w, 1, Palette.BORDER);
        y += 7;
        int field = Math.min(150, w - 90);
        g.fill(x, y, field, 16, Palette.THUMB);
        g.fill(x + 1, y + 1, field - 2, 14, Palette.SURFACE);
        boolean empty = presetName.isEmpty();
        g.label(empty ? t("preset.name") : presetName + "_", x + 5, y + 5, empty ? Palette.MUTED : Palette.TEXT, false);
        buttonAt(g, t("preset.copy"), x + field + 6, y, mouseX, mouseY, true, this::createPreset);
        y += 22;
        int next = buttonAt(g, t("preset.export"), x, y, mouseX, mouseY, false, () -> {
            host.setClipboard(client.presets.exportText());
            message = t("preset.exported");
        });
        next = buttonAt(g, t("preset.import"), next + 6, y, mouseX, mouseY, false,
                () -> attempt(() -> client.presets.importText(host.clipboard()), "preset.imported"));
        buttonAt(g, t("restore"), next + 6, y, mouseX, mouseY, false, () -> {
            client.presets.restore();
            message = t("preset.restored");
        });
        g.label(fit(g, message, w, false), x, y + 22, Palette.MUTED, false);
    }

    private void createPreset() {
        attempt(() -> client.presets.create(presetName.strip()), "preset.created");
        if (client.presets.active().equals(presetName.strip())) {
            presetName = "";
        }
    }

    private String presetName(String name) {
        return PresetStore.isBuiltIn(name) ? t("preset." + name) : name;
    }

    // --- Cosméticos

    private void cosmetics(HudCanvas g, int mouseX, int mouseY) {
        int x = left + SIDE + 1 + PAD;
        int w = panelWidth - SIDE - 1 - PAD * 2;
        int preview = Math.min(130, w * 2 / 5);
        int list = w - preview - PAD;
        int y = heading(g, "cosmetics", x, list);
        int viewTop = y;
        int viewHeight = top + panelHeight - PAD - y;
        g.clip(x, y, list, viewHeight);
        hits.clip(y, y + viewHeight);
        y -= listScroll;
        int start = y;
        Wardrobe wardrobe = client.wardrobe;
        for (Cosmetic.Slot slot : Cosmetic.Slot.values()) {
            g.label(t("slot." + lower(slot)), x, y + 2, Palette.MUTED, false);
            y += 13;
            for (Cosmetic cosmetic : Cosmetic.ALL) {
                if (cosmetic.slot() == slot) {
                    checkRow(g, t("cosmetic." + cosmetic.id()), x, y, list, wardrobe.wears(cosmetic), mouseX, mouseY,
                            () -> wardrobe.toggle(cosmetic));
                    y += ROW;
                }
            }
            y += 5;
        }
        g.label(t("trail"), x, y + 2, Palette.MUTED, false);
        y += 13;
        for (String trail : Wardrobe.TRAILS) {
            checkRow(g, t("trail." + trail), x, y, list, wardrobe.trail().equals(trail), mouseX, mouseY,
                    () -> wardrobe.setTrail(trail));
            y += ROW;
        }
        g.unclip();
        hits.unclip();
        listOverflow = Math.max(0, y - start - viewHeight);
        scrollbar(g, x + list + 3, viewTop, viewHeight, listScroll, listOverflow);

        int px = x + list + PAD;
        int py = top + PAD;
        int ph = panelHeight - PAD * 2 - 14;
        g.fill(px, py, preview, ph, Palette.SURFACE);
        host.player(g, px, py, preview, ph, yaw);
        String hint = fit(g, t(host.inWorld() ? "turn" : "turn_world"), preview, false);
        g.label(hint, px + (preview - g.labelWidth(hint, false)) / 2, py + ph + 5, Palette.MUTED, false);
    }

    // --- Emotes

    private void emotes(HudCanvas g, int mouseX, int mouseY) {
        int x = left + SIDE + 1 + PAD;
        int w = panelWidth - SIDE - 1 - PAD * 2;
        int y = heading(g, "emotes", x, w);
        int viewTop = y;
        int viewHeight = top + panelHeight - PAD - y;
        g.clip(x, y, w, viewHeight);
        hits.clip(y, y + viewHeight);
        y -= listScroll;
        int start = y;
        for (Emote.Category category : Emote.Category.values()) {
            g.label(t("emotes." + lower(category)), x, y + 2, Palette.MUTED, false);
            y += 13;
            for (Emote emote : Emote.ALL) {
                if (emote.category() != category) {
                    continue;
                }
                checkRow(g, t("emote." + emote.id()), x, y, w, client.emotes.favourites().contains(emote), mouseX, mouseY,
                        () -> message = client.emotes.toggle(emote) ? "" : t("emotes.full"));
                if (!host.inWorld()) {
                    y += ROW;
                    continue;
                }
                int pw = g.labelWidth(t("play"), false);
                g.label(t("play"), x + w - 8 - pw, y + 5, Palette.ACCENT, false);
                hits.button(x + w - 14 - pw, y, pw + 14, ROW, () -> {
                    host.close();
                    host.playEmote(emote);
                });
                y += ROW;
            }
            y += 5;
        }
        g.unclip();
        hits.unclip();
        listOverflow = Math.max(0, y - start - viewHeight);
        scrollbar(g, x + w + 4, viewTop, viewHeight, listScroll, listOverflow);
    }

    // --- Gráficos

    private void graphics(HudCanvas g, int mouseX, int mouseY) {
        int x = left + SIDE + 1 + PAD;
        int w = panelWidth - SIDE - 1 - PAD * 2;
        int y = heading(g, "graphics", x, w);
        VideoSettings video = host.video();
        boolean low = host.lowEnd();
        int next = x;
        for (VideoPreset preset : VideoPreset.values()) {
            next = buttonAt(g, t("graphics." + preset.id()), next, y, mouseX, mouseY, preset.matches(video, low),
                    () -> preset.apply(video, low)) + 5;
        }
        y += 22;
        int viewTop = y;
        int viewHeight = top + panelHeight - PAD - y;
        g.clip(x, y, w, viewHeight);
        hits.clip(y, y + viewHeight);
        y -= listScroll;
        int start = y;
        for (Option option : Option.values()) {
            int value = option == pendingOption ? pendingValue : video.get(option);
            g.label(t("graphics." + option.id), x, y + 6, Palette.TEXT, false);
            if (option.max == 1) {
                toggle(g, x + w - 22, y + 5, value == 1);
                hits.button(x, y, w, 20, () -> change(video, option, 1 - video.get(option)));
            } else if (option.max == 2) {
                String shown = t("graphics." + option.id + "." + value);
                int vw = g.labelWidth(shown, false) + 12;
                g.fill(x + w - 2 - vw, y + 3, vw, 14, inside(mouseX, mouseY, x, y, w, 20) ? Palette.THUMB : Palette.SURFACE);
                g.label(shown, x + w + 4 - vw, y + 6, Palette.TEXT, false);
                hits.button(x, y, w, 20, b -> change(video, option, Math.floorMod(video.get(option) + (b == 1 ? -1 : 1), 3)));
            } else {
                int track = Math.min(110, w / 2);
                int tx = x + w - 2 - track;
                String shown = option == Option.MAX_FPS && value >= option.max ? t("graphics.unlimited")
                        : value + (option == Option.ENTITY_DISTANCE ? " %" : "");
                g.label(shown, tx - 6 - g.labelWidth(shown, false), y + 6, Palette.MUTED, false);
                slider(g, tx, y + 7, track, (value - option.min) / (float) (option.max - option.min), Palette.ACCENT);
                hits.slider(tx, y, track, 20, p -> {
                    pendingOption = option; // se aplica al soltar: cada cambio vuelve a cargar el mundo
                    pendingValue = option.round(p);
                });
            }
            y += 20;
            g.fill(x, y - 1, w - 2, 1, Palette.BORDER);
        }
        g.unclip();
        hits.unclip();
        listOverflow = Math.max(0, y - start - viewHeight);
        scrollbar(g, x + w + 4, viewTop, viewHeight, listScroll, listOverflow);
    }

    private static void change(VideoSettings video, Option option, int value) {
        video.set(option, value);
        video.apply();
    }

    // --- Rendimiento

    private void performance(HudCanvas g) {
        int x = left + SIDE + 1 + PAD;
        int w = panelWidth - SIDE - 1 - PAD * 2;
        int y = heading(g, "performance", x, w);
        int viewTop = y;
        int viewHeight = top + panelHeight - PAD - y;
        g.clip(x, y, w, viewHeight);
        y -= listScroll;
        int start = y;
        FrameStats frames = client.frames;
        y = value(g, t("stats.now"), host.game().fps() + " FPS", x, y, w);
        if (frames.seconds() > 0) {
            y = value(g, t("stats.average"), frames.average() + " FPS", x, y, w);
            y = value(g, t("stats.minimum"), frames.minimum() == 0 ? "–" : frames.minimum() + " FPS", x, y, w);
            y = value(g, t("stats.low"), frames.onePercentLow() + " FPS", x, y, w);
            y = value(g, t("stats.frame_time"), String.format(Locale.ROOT, "%.1f ms", frames.frameTime()), x, y, w);
        }
        for (Map.Entry<String, String> entry : host.system().entrySet()) {
            y = value(g, entry.getKey(), entry.getValue(), x, y, w);
        }
        y += 6;
        List<String> mods = host.mods();
        g.label(t("stats.mods") + " (" + mods.size() + ")", x, y + 2, Palette.MUTED, false);
        y += 14;
        for (String mod : mods) {
            g.label(fit(g, mod, w, false), x, y + 2, Palette.TEXT, false);
            y += 12;
        }
        g.unclip();
        listOverflow = Math.max(0, y - start - viewHeight);
        scrollbar(g, x + w + 4, viewTop, viewHeight, listScroll, listOverflow);
    }

    private int value(HudCanvas g, String name, String value, int x, int y, int w) {
        String shown = fit(g, value, w * 2 / 3, false);
        g.label(name, x, y + 4, Palette.MUTED, false);
        g.label(shown, x + w - g.labelWidth(shown, false), y + 4, Palette.TEXT, false);
        g.fill(x, y + 15, w, 1, Palette.BORDER);
        return y + 16;
    }

    // --- Piezas

    private int heading(HudCanvas g, String id, int x, int w) {
        g.label(t("tab." + id), x, top + PAD, Palette.TEXT, true);
        String text = tab == Tab.EMOTES && !message.isEmpty() ? message : t(id + ".description");
        return paragraph(g, text, x, top + PAD + 13, w, Palette.MUTED) + 6;
    }

    private void checkRow(HudCanvas g, String name, int x, int y, int w, boolean checked, int mouseX, int mouseY, Runnable action) {
        if (checked || inside(mouseX, mouseY, x, y, w, ROW)) {
            g.fill(x, y, w, ROW, checked ? Palette.ACCENT_SOFT : Palette.HOVER);
        }
        g.fill(x + 5, y + 4, 9, 9, checked ? Palette.ACCENT : Palette.MUTED);
        g.fill(x + 6, y + 5, 7, 7, checked ? Palette.ACCENT : Palette.SURFACE);
        g.label(fit(g, name, w - 60, false), x + 20, y + 5, Palette.TEXT, false);
        hits.button(x, y, w, ROW, action);
    }

    private static void toggle(HudCanvas g, int x, int y, boolean on) {
        g.fill(x, y, 20, 9, on ? Palette.ACCENT : Palette.THUMB);
        g.fill(on ? x + 11 : x + 1, y + 1, 8, 7, on ? Palette.ON_ACCENT : Palette.MUTED);
    }

    private static void slider(HudCanvas g, int x, int y, int w, float value, int color) {
        g.fill(x, y + 2, w, 2, Palette.THUMB);
        g.fill(x, y + 2, Math.round(w * value), 2, color);
        g.fill(x + Math.round((w - 4) * value), y - 1, 4, 8, Palette.TEXT);
    }

    /** Cuadrícula que deja ver la opacidad de un color. */
    private static void checker(HudCanvas g, int x, int y, int w, int h) {
        g.fill(x, y, w, h, 0xFFFFFFFF);
        for (int i = 0; i * 5 < w; i++) {
            g.fill(x + i * 5, y + (i % 2) * 5, Math.min(5, w - i * 5), 5, 0xFF9A9A9A);
        }
    }

    private static void scrollbar(HudCanvas g, int x, int y, int h, int scroll, int overflow) {
        if (overflow > 0) {
            int bar = Math.max(12, h * h / (h + overflow));
            g.fill(x, y + (h - bar) * Math.min(scroll, overflow) / overflow, 2, bar, Palette.THUMB);
        }
    }

    /** @return borde inferior */
    private int button(HudCanvas g, String name, int x, int y, int mouseX, int mouseY, boolean primary, Runnable action) {
        buttonAt(g, name, x, y, mouseX, mouseY, primary, action);
        return y + 16;
    }

    /** @return borde derecho */
    private int buttonAt(HudCanvas g, String name, int x, int y, int mouseX, int mouseY, boolean primary, Runnable action) {
        int w = g.labelWidth(name, primary) + 14;
        boolean hover = inside(mouseX, mouseY, x, y, w, 16);
        g.fill(x, y, w, 16, primary ? Palette.ACCENT : hover ? Palette.THUMB : Palette.HOVER);
        g.label(name, x + 7, y + 5, primary ? Palette.ON_ACCENT : Palette.TEXT, primary);
        hits.button(x, y, w, 16, action);
        return x + w;
    }

    /** @return posición vertical tras la última línea */
    private static int paragraph(HudCanvas g, String text, int x, int y, int w, int color) {
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (line.length() > 0 && g.labelWidth(line + " " + word, false) > w) {
                g.label(line.toString(), x, y, color, false);
                y += 10;
                line.setLength(0);
            }
            line.append(line.length() == 0 ? "" : " ").append(word);
        }
        g.label(line.toString(), x, y, color, false);
        return y + 10;
    }

    private static String fit(HudCanvas g, String text, int w, boolean strong) {
        if (g.labelWidth(text, strong) <= w) {
            return text;
        }
        int end = text.length();
        while (end > 0 && g.labelWidth(text.substring(0, end) + "…", strong) > w) {
            end--;
        }
        return text.substring(0, end) + "…";
    }

    static boolean inside(int px, int py, int x, int y, int w, int h) {
        return px >= x && py >= y && px < x + w && py < y + h;
    }

    private String t(String key) {
        return host.get("kaldrun." + key);
    }

    private static String lower(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    private interface Change {
        void run() throws Exception;
    }

    private void attempt(Change change, String done) {
        try {
            change.run();
            message = done.isEmpty() ? "" : t(done);
        } catch (IllegalArgumentException e) {
            message = t("preset.invalid");
        } catch (Exception e) {
            host.warn("No se pudo guardar la configuración", e);
            message = t("save_failed");
        }
    }

    // --- Entrada

    @Override
    public void click(int x, int y, int button) {
        if (!hits.click(x, y, button) && tab == Tab.COSMETICS && inside(x, y, left, top, panelWidth, panelHeight)) {
            turning = true;
            lastDragX = x;
        }
    }

    @Override
    public void drag(int x, int y) {
        hits.drag(x);
        if (turning) {
            yaw += (x - lastDragX) * 1.5f;
            lastDragX = x;
        }
    }

    @Override
    public void release() {
        hits.release();
        turning = false;
        if (pendingOption != null) {
            change(host.video(), pendingOption, pendingValue);
            pendingOption = null;
        }
    }

    @Override
    public void scroll(int x, int y, double amount) {
        int step = (int) Math.round(-amount * ROW);
        if (tab == Tab.MODULES && x > left + SIDE + LIST) {
            detailScroll = Math.max(0, Math.min(detailOverflow, detailScroll + step));
        } else {
            listScroll = Math.max(0, Math.min(listOverflow, listScroll + step));
        }
    }

    @Override
    public boolean key(int key) {
        if (tab == Tab.PRESETS && key == BACKSPACE && !presetName.isEmpty()) {
            presetName = presetName.substring(0, presetName.length() - 1);
            return true;
        }
        if (tab == Tab.PRESETS && key == ENTER && !presetName.isEmpty()) {
            createPreset();
            return true;
        }
        return false;
    }

    @Override
    public void type(char character) {
        if (tab == Tab.PRESETS && (presetName + character).length() <= 32 && !Character.isISOControl(character)) {
            presetName += character;
        }
    }

    @Override
    public void closed() {
        attempt(() -> {
            client.presets.save();
            client.wardrobe.save();
            client.emotes.save();
        }, "");
    }
}
