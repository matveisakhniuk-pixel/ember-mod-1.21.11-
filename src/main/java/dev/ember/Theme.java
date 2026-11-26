package dev.ember;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.awt.Color;

/** Orange neon glass look, drawn with plain fills (no custom shaders). */
public final class Theme {
    public static final int ORANGE = 0xFFFF8A1F;
    public static final int LIGHT = 0xFFFFB066;
    public static final int TEXT = 0xFFFFF1E3;
    public static final int MUTED = 0xFFB88A63;
    public static final int DARK = 0xFF1F0E03;
    public static final int GLASS = 0xB8180C06;
    public static final int[] PALETTE = {0xFFFF8A1F, 0xFFFFE14D, 0xFF5CF0A8, 0xFF4DC8FF, 0xFFFFFFFF};

    private Theme() {}

    public static int alpha(int argb, int a) {
        return (Math.max(0, Math.min(255, a)) << 24) | (argb & 0xFFFFFF);
    }

    public static int rainbow(float hue) {
        return Color.HSBtoRGB(hue - (float) Math.floor(hue), 0.85f, 1f);
    }

    /** Filled rectangle with 2px rounded corners, no overlapping pixels (safe for translucent colors). */
    public static void rrect(GuiGraphics c, int x, int y, int w, int h, int col) {
        c.fill(x + 2, y, x + w - 2, y + 1, col);
        c.fill(x + 1, y + 1, x + w - 1, y + 2, col);
        c.fill(x, y + 2, x + w, y + h - 2, col);
        c.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, col);
        c.fill(x + 2, y + h - 1, x + w - 2, y + h, col);
    }

    public static void outline(GuiGraphics c, int x, int y, int w, int h, int col) {
        c.fill(x + 2, y, x + w - 2, y + 1, col);
        c.fill(x + 2, y + h - 1, x + w - 2, y + h, col);
        c.fill(x, y + 2, x + 1, y + h - 2, col);
        c.fill(x + w - 1, y + 2, x + w, y + h - 2, col);
        c.fill(x + 1, y + 1, x + 2, y + 2, col);
        c.fill(x + w - 2, y + 1, x + w - 1, y + 2, col);
        c.fill(x + 1, y + h - 2, x + 2, y + h - 1, col);
        c.fill(x + w - 2, y + h - 2, x + w - 1, y + h - 1, col);
    }

    public static void panel(GuiGraphics c, int x, int y, int w, int h, boolean glow) {
        if (glow) {
            outline(c, x - 2, y - 2, w + 4, h + 4, alpha(ORANGE, 0x18));
            outline(c, x - 1, y - 1, w + 2, h + 2, alpha(ORANGE, 0x40));
        }
        rrect(c, x, y, w, h, GLASS);
        outline(c, x, y, w, h, alpha(ORANGE, 0xB0));
    }

    public static void title(GuiGraphics c, Font tr, String s, int x, int y) {
        c.fill(x, y + 2, x + 4, y + 6, ORANGE);
        c.drawString(tr, s, x + 8, y, LIGHT, false);
    }
}
