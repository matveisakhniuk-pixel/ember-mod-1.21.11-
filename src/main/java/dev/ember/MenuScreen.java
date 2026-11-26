package dev.ember;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** Ember menu: category tabs, module cards on the left, settings on the right. Drawn with plain fills. */
public class MenuScreen extends Screen {
    private static final int W = 440, H = 262, LIST_W = 200, DET_W = 202, TOP = 56, CARD_H = 30, CARD_GAP = 4;
    private static final String[] TABS = {"HUD", "Visuals"};
    private static final String[] MODES = {"Rainbow", "Static"};

    private final List<Mod> mods = new ArrayList<>();
    private String tab = "HUD";
    private Mod selected;
    private int x0, y0;

    public MenuScreen() {
        super(Component.literal("Ember"));
        build();
        selected = mods.get(0);
    }

    // ---- Module definitions ----

    private void build() {
        Config c = Config.get();

        mods.add(new Mod("Info", "FPS, ping, CPS, XYZ", "HUD", () -> c.info, v -> c.info = v));
        mods.add(new Mod("Keystrokes", "WASD and mouse CPS", "HUD", () -> c.keys, v -> c.keys = v));
        mods.add(new Mod("Armor", "Armor and durability", "HUD", () -> c.armor, v -> c.armor = v));
        mods.add(new Mod("Effects", "Active potion effects", "HUD", () -> c.effects, v -> c.effects = v));

        Mod ch = new Mod("Crosshair", "Custom shape and color", "Visuals", () -> c.crosshair, v -> c.crosshair = v);
        ch.settings.add(new Slider("Size", 2, 16, "px", () -> c.chSize, v -> c.chSize = v));
        ch.settings.add(new Slider("Gap", 0, 10, "px", () -> c.chGap, v -> c.chGap = v));
        ch.settings.add(new Slider("Width", 1, 4, "px", () -> c.chWidth, v -> c.chWidth = v));
        ch.settings.add(new Swatch("Color", () -> c.chColor, v -> c.chColor = v));
        mods.add(ch);

        Mod zoom = new Mod("Zoom", "Hold C to zoom in", "Visuals", () -> c.zoom, v -> c.zoom = v);
        zoom.settings.add(new Slider("FOV", 10, 60, "deg", () -> c.zoomFov, v -> c.zoomFov = v));
        mods.add(zoom);

        Mod hat = new Mod("China hat", "Cone over your head", "Visuals", () -> c.hat, v -> c.hat = v);
        hat.settings.add(new Cycle("Mode", MODES, () -> c.hatMode, v -> c.hatMode = v));
        hat.settings.add(new Swatch("Color", () -> c.hatColor, v -> c.hatColor = v));
        hat.settings.add(new Slider("Size", 50, 150, "%", () -> c.hatSize, v -> c.hatSize = v));
        mods.add(hat);

        Mod trail = new Mod("Trail", "Colored line behind you", "Visuals", () -> c.trail, v -> c.trail = v);
        trail.settings.add(new Cycle("Mode", MODES, () -> c.trailMode, v -> c.trailMode = v));
        trail.settings.add(new Swatch("Color", () -> c.trailColor, v -> c.trailColor = v));
        trail.settings.add(new Slider("Length", 10, 100, "tk", () -> c.trailLength, v -> c.trailLength = v));
        trail.settings.add(new Slider("Width", 1, 6, "px", () -> c.trailWidth, v -> c.trailWidth = v));
        mods.add(trail);

        Mod jump = new Mod("Jump circles", "Ring under your feet", "Visuals", () -> c.jump, v -> c.jump = v);
        jump.settings.add(new Cycle("Mode", MODES, () -> c.jumpMode, v -> c.jumpMode = v));
        jump.settings.add(new Swatch("Color", () -> c.jumpColor, v -> c.jumpColor = v));
        jump.settings.add(new Slider("Radius", 1, 5, "bl", () -> c.jumpRadius, v -> c.jumpRadius = v));
        jump.settings.add(new Slider("Duration", 300, 1500, "ms", () -> c.jumpDur, v -> c.jumpDur = v));
        mods.add(jump);
    }

    private List<Mod> visible() {
        List<Mod> out = new ArrayList<>();
        for (Mod m : mods) if (m.cat.equals(tab)) out.add(m);
        return out;
    }

    private int tabW(String t) {
        return this.font.width(t) + 20;
    }

    // ---- Rendering ----

    @Override
    public void render(GuiGraphics c, int mx, int my, float delta) {
        Config cfg = Config.get();
        Font tr = this.font;

        c.fill(0, 0, width, height, 0x99000000);
        x0 = (width - W) / 2;
        y0 = (height - H) / 2;
        Theme.panel(c, x0, y0, W, H, cfg.glow);

        c.drawString(tr, "EMBER", x0 + 14, y0 + 12, Theme.ORANGE, true);
        c.drawString(tr, "1.21.11", x0 + 14 + tr.width("EMBER") + 6, y0 + 12, Theme.MUTED, false);
        String hint = "Esc to close";
        c.drawString(tr, hint, x0 + W - 14 - tr.width(hint), y0 + 12, Theme.MUTED, false);

        // Tabs
        int tx = x0 + 14;
        for (String t : TABS) {
            int tw = tabW(t);
            boolean active = t.equals(tab);
            if (active) {
                Theme.rrect(c, tx, y0 + 28, tw, 16, Theme.ORANGE);
            } else {
                Theme.rrect(c, tx, y0 + 28, tw, 16, Theme.alpha(Theme.ORANGE, 0x22));
                Theme.outline(c, tx, y0 + 28, tw, 16, Theme.alpha(Theme.ORANGE, 0x55));
            }
            c.drawString(tr, t, tx + 10, y0 + 32, active ? Theme.DARK : Theme.LIGHT, false);
            tx += tw + 6;
        }

        // Module cards
        List<Mod> list = visible();
        for (int i = 0; i < list.size(); i++) {
            drawCard(c, tr, list.get(i), x0 + 14, y0 + TOP + i * (CARD_H + CARD_GAP), cfg);
        }

        // Details
        int dx = x0 + 226, dy = y0 + TOP, dh = H - TOP - 14;
        Theme.rrect(c, dx, dy, DET_W, dh, Theme.alpha(0xFF000000, 0x40));
        Theme.outline(c, dx, dy, DET_W, dh, Theme.alpha(Theme.ORANGE, 0x55));
        c.drawString(tr, selected.name, dx + 10, dy + 10, Theme.TEXT, true);
        c.drawString(tr, selected.desc, dx + 10, dy + 22, Theme.MUTED, false);

        int sy = dy + 42;
        if (selected.settings.isEmpty()) {
            c.drawString(tr, "No extra settings", dx + 10, sy, Theme.MUTED, false);
        }
        for (Setting s : selected.settings) {
            s.x = dx + 10;
            s.y = sy;
            s.w = DET_W - 20;
            s.draw(c, tr);
            sy += s.h() + 8;
        }
    }

    private void drawCard(GuiGraphics c, Font tr, Mod m, int x, int y, Config cfg) {
        boolean on = m.on.getAsBoolean();
        boolean sel = m == selected;

        if (sel && cfg.glow) Theme.outline(c, x - 1, y - 1, LIST_W + 2, CARD_H + 2, Theme.alpha(Theme.ORANGE, 0x40));
        Theme.rrect(c, x, y, LIST_W, CARD_H, on ? Theme.alpha(Theme.ORANGE, 0x2A) : Theme.alpha(0xFFFFFFFF, 0x0C));
        Theme.outline(c, x, y, LIST_W, CARD_H, sel ? Theme.alpha(Theme.ORANGE, 0xE0) : Theme.alpha(Theme.ORANGE, 0x40));

        c.drawString(tr, m.name, x + 10, y + 6, Theme.TEXT, false);
        c.drawString(tr, m.desc, x + 10, y + 17, Theme.MUTED, false);

        int px = x + LIST_W - 34, py = y + 9;
        Theme.rrect(c, px, py, 24, 12, on ? Theme.ORANGE : 0x40FFFFFF);
        c.fill(on ? px + 14 : px + 2, py + 2, on ? px + 22 : px + 10, py + 10, on ? Theme.DARK : Theme.TEXT);
    }

    // ---- Input ----

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        int btn = event.button();

        int tx = x0 + 14;
        for (String t : TABS) {
            int tw = tabW(t);
            if (btn == 0 && mx >= tx && mx <= tx + tw && my >= y0 + 28 && my <= y0 + 44) {
                tab = t;
                List<Mod> v = visible();
                if (!v.contains(selected)) selected = v.get(0);
                return true;
            }
            tx += tw + 6;
        }

        List<Mod> list = visible();
        for (int i = 0; i < list.size(); i++) {
            int cx = x0 + 14, cy = y0 + TOP + i * (CARD_H + CARD_GAP);
            if (mx >= cx && mx <= cx + LIST_W && my >= cy && my <= cy + CARD_H) {
                Mod m = list.get(i);
                if (btn == 0 && mx >= cx + LIST_W - 38) {
                    m.toggle.accept(!m.on.getAsBoolean());
                } else {
                    selected = m;
                }
                return true;
            }
        }

        for (Setting s : selected.settings) {
            if (s.click(mx, my, btn)) return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        for (Setting s : selected.settings) s.drag(event.x());
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        for (Setting s : selected.settings) s.release();
        return super.mouseReleased(event);
    }

    @Override
    public void removed() {
        Config.save();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---- Model ----

    private static class Mod {
        final String name, desc, cat;
        final BooleanSupplier on;
        final Consumer<Boolean> toggle;
        final List<Setting> settings = new ArrayList<>();

        Mod(String name, String desc, String cat, BooleanSupplier on, Consumer<Boolean> toggle) {
            this.name = name;
            this.desc = desc;
            this.cat = cat;
            this.on = on;
            this.toggle = toggle;
        }
    }

    private abstract static class Setting {
        final String label;
        int x, y, w;

        Setting(String label) {
            this.label = label;
        }

        abstract int h();

        abstract void draw(GuiGraphics c, Font tr);

        boolean click(double mx, double my, int btn) {
            return false;
        }

        void drag(double mx) {}

        void release() {}

        boolean inside(double mx, double my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h();
        }
    }

    private static class Slider extends Setting {
        final int min, max;
        final String unit;
        final IntSupplier get;
        final IntConsumer set;
        boolean dragging;

        Slider(String label, int min, int max, String unit, IntSupplier get, IntConsumer set) {
            super(label);
            this.min = min;
            this.max = max;
            this.unit = unit;
            this.get = get;
            this.set = set;
        }

        @Override
        int h() {
            return 22;
        }

        @Override
        void draw(GuiGraphics c, Font tr) {
            int v = get.getAsInt();
            String val = v + " " + unit;
            c.drawString(tr, label, x, y, Theme.LIGHT, false);
            c.drawString(tr, val, x + w - tr.width(val), y, Theme.TEXT, false);

            int ty = y + 13;
            int px = x + Math.round((v - min) / (float) (max - min) * w);
            c.fill(x, ty, x + w, ty + 3, 0x33FFFFFF);
            c.fill(x, ty, px, ty + 3, Theme.ORANGE);
            c.fill(px - 2, ty - 3, px + 2, ty + 6, Theme.TEXT);
        }

        @Override
        boolean click(double mx, double my, int btn) {
            if (btn == 0 && inside(mx, my)) {
                dragging = true;
                apply(mx);
                return true;
            }
            return false;
        }

        @Override
        void drag(double mx) {
            if (dragging) apply(mx);
        }

        @Override
        void release() {
            dragging = false;
        }

        private void apply(double mx) {
            double f = Math.max(0, Math.min(1, (mx - x) / w));
            set.accept(min + (int) Math.round(f * (max - min)));
        }
    }

    private static class Cycle extends Setting {
        final String[] opts;
        final IntSupplier get;
        final IntConsumer set;
        int pillX, pillW;

        Cycle(String label, String[] opts, IntSupplier get, IntConsumer set) {
            super(label);
            this.opts = opts;
            this.get = get;
            this.set = set;
        }

        @Override
        int h() {
            return 16;
        }

        @Override
        void draw(GuiGraphics c, Font tr) {
            String s = opts[Math.floorMod(get.getAsInt(), opts.length)];
            pillW = tr.width(s) + 16;
            pillX = x + w - pillW;
            c.drawString(tr, label, x, y + 3, Theme.LIGHT, false);
            Theme.rrect(c, pillX, y, pillW, 14, Theme.alpha(Theme.ORANGE, 0x44));
            Theme.outline(c, pillX, y, pillW, 14, Theme.alpha(Theme.ORANGE, 0xA0));
            c.drawString(tr, s, pillX + 8, y + 3, Theme.TEXT, false);
        }

        @Override
        boolean click(double mx, double my, int btn) {
            if (mx >= pillX && mx <= pillX + pillW && my >= y && my <= y + 14 && (btn == 0 || btn == 1)) {
                int d = btn == 0 ? 1 : -1;
                set.accept(Math.floorMod(get.getAsInt() + d, opts.length));
                return true;
            }
            return false;
        }
    }

    private static class Swatch extends Setting {
        final IntSupplier get;
        final IntConsumer set;

        Swatch(String label, IntSupplier get, IntConsumer set) {
            super(label);
            this.get = get;
            this.set = set;
        }

        @Override
        int h() {
            return 16;
        }

        private int sx(int i) {
            return x + w - Theme.PALETTE.length * 16 + i * 16 + 4;
        }

        @Override
        void draw(GuiGraphics c, Font tr) {
            c.drawString(tr, label, x, y + 3, Theme.LIGHT, false);
            int sel = Math.floorMod(get.getAsInt(), Theme.PALETTE.length);
            for (int i = 0; i < Theme.PALETTE.length; i++) {
                int px = sx(i);
                if (i == sel) c.fill(px - 2, y - 1, px + 14, y + 15, Theme.TEXT);
                c.fill(px - 1, y, px + 13, y + 14, 0xFF000000);
                c.fill(px, y + 1, px + 12, y + 13, Theme.PALETTE[i]);
            }
        }

        @Override
        boolean click(double mx, double my, int btn) {
            if (btn != 0 || my < y || my > y + 14) return false;
            for (int i = 0; i < Theme.PALETTE.length; i++) {
                if (mx >= sx(i) && mx <= sx(i) + 12) {
                    set.accept(i);
                    return true;
                }
            }
            return false;
        }
    }
}
