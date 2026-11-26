package dev.ember;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayDeque;
import java.util.Collection;

public final class HudRenderer {
    private static final ArrayDeque<Long> LMB = new ArrayDeque<>();
    private static final ArrayDeque<Long> RMB = new ArrayDeque<>();
    private static boolean lastL, lastR;

    private HudRenderer() {}

    /** Registered as a HudElement before the chat layer. */
    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.options.hideGui) return;

        Config cfg = Config.get();
        pollClicks(mc);

        Font font = mc.font;
        int w = g.guiWidth();
        int h = g.guiHeight();

        if (cfg.info) {
            g.drawString(font, "EMBER", 8, 6, Theme.ORANGE, true);
            info(g, font, mc, p, cfg, 6, 18);
        }

        int rightY = 6;
        if (cfg.effects) rightY += effects(g, font, p, cfg, w, rightY) + 6;
        if (cfg.armor) armor(g, font, p, cfg, w, rightY);
        if (cfg.keys) keys(g, font, mc, cfg, 6, h);

        if (cfg.crosshair && mc.screen == null && mc.options.getCameraType().isFirstPerson()) {
            crosshair(g, cfg, w, h);
        }
    }

    // ---- CPS (uses the attack/use key state, so it follows rebinds) ----

    private static void pollClicks(Minecraft mc) {
        boolean l = mc.options.keyAttack.isDown();
        boolean r = mc.options.keyUse.isDown();
        long now = System.currentTimeMillis();
        if (mc.screen == null) {
            if (l && !lastL) LMB.addLast(now);
            if (r && !lastR) RMB.addLast(now);
        }
        lastL = l;
        lastR = r;
        while (!LMB.isEmpty() && now - LMB.peekFirst() > 1000) LMB.pollFirst();
        while (!RMB.isEmpty() && now - RMB.peekFirst() > 1000) RMB.pollFirst();
    }

    // ---- Panels ----

    private static void row(GuiGraphics g, Font font, int x, int y, int w, String label, String value) {
        g.drawString(font, label, x, y, Theme.LIGHT, false);
        g.drawString(font, value, x + w - font.width(value), y, Theme.TEXT, false);
    }

    private static void info(GuiGraphics g, Font font, Minecraft mc, LocalPlayer p, Config cfg, int x, int y) {
        int w = 136;
        int h = 19 + 4 * 11 + 4;
        Theme.panel(g, x, y, w, h, cfg.glow);
        Theme.title(g, font, "Info", x + 8, y + 6);

        PlayerInfo entry = mc.getConnection() != null ? mc.getConnection().getPlayerInfo(p.getUUID()) : null;
        String ping = entry != null && entry.getLatency() > 0 ? entry.getLatency() + " ms" : "-";

        int ry = y + 19;
        row(g, font, x + 8, ry, w - 16, "FPS", String.valueOf(mc.getFps()));
        row(g, font, x + 8, ry + 11, w - 16, "Ping", ping);
        row(g, font, x + 8, ry + 22, w - 16, "CPS", LMB.size() + " | " + RMB.size());
        row(g, font, x + 8, ry + 33, w - 16, "XYZ", p.getBlockX() + " / " + p.getBlockY() + " / " + p.getBlockZ());
    }

    /** Returns the panel height so the next panel can be placed below it. */
    private static int effects(GuiGraphics g, Font font, LocalPlayer p, Config cfg, int screenW, int y) {
        Collection<MobEffectInstance> list = p.getActiveEffects();
        int rows = Math.max(1, list.size());
        int w = 140;
        int h = 19 + rows * 11 + 4;
        int x = screenW - w - 6;
        Theme.panel(g, x, y, w, h, cfg.glow);
        Theme.title(g, font, "Effects", x + 8, y + 6);

        int ry = y + 19;
        if (list.isEmpty()) {
            g.drawString(font, "None", x + 8, ry, Theme.MUTED, false);
        }
        for (MobEffectInstance e : list) {
            String name = e.getEffect().value().getDisplayName().getString();
            if (e.getAmplifier() > 0) name += " " + (e.getAmplifier() + 1);
            String time = e.isInfiniteDuration() ? "inf"
                    : String.format("%d:%02d", e.getDuration() / 1200, (e.getDuration() / 20) % 60);
            g.drawString(font, name, x + 8, ry, Theme.TEXT, false);
            g.drawString(font, time, x + w - 8 - font.width(time), ry, Theme.LIGHT, false);
            ry += 11;
        }
        return h;
    }

    private static void armor(GuiGraphics g, Font font, LocalPlayer p, Config cfg, int screenW, int y) {
        int w = 92;
        int h = 19 + 4 * 20 + 2;
        int x = screenW - w - 6;
        Theme.panel(g, x, y, w, h, cfg.glow);
        Theme.title(g, font, "Armor", x + 8, y + 6);

        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        int ry = y + 19;
        for (EquipmentSlot slot : slots) {
            ItemStack st = p.getItemBySlot(slot);
            if (st.isEmpty()) {
                g.fill(x + 13, ry + 7, x + 19, ry + 9, Theme.alpha(Theme.MUTED, 0x80));
            } else {
                g.renderItem(st, x + 8, ry);
                if (st.isDamageableItem()) {
                    float f = 1f - st.getDamageValue() / (float) st.getMaxDamage();
                    int bx = x + 30, by = ry + 6, bw = 52;
                    g.fill(bx, by, bx + bw, by + 4, 0x33FFFFFF);
                    g.fill(bx, by, bx + Math.round(bw * f), by + 4, f < 0.25f ? 0xFFFF4D3D : Theme.ORANGE);
                }
            }
            ry += 20;
        }
    }

    private static void keys(GuiGraphics g, Font font, Minecraft mc, Config cfg, int x, int screenH) {
        int k = 22, gap = 3;
        int y0 = screenH - 6 - (3 * k + 2 * gap);
        key(g, font, "W", x + k + gap, y0, k, k, mc.options.keyUp.isDown(), cfg);
        key(g, font, "A", x, y0 + k + gap, k, k, mc.options.keyLeft.isDown(), cfg);
        key(g, font, "S", x + k + gap, y0 + k + gap, k, k, mc.options.keyDown.isDown(), cfg);
        key(g, font, "D", x + 2 * (k + gap), y0 + k + gap, k, k, mc.options.keyRight.isDown(), cfg);
        int half = (3 * k + 2 * gap - 4) / 2;
        key(g, font, "L " + LMB.size(), x, y0 + 2 * (k + gap), half, k, lastL, cfg);
        key(g, font, "R " + RMB.size(), x + half + 4, y0 + 2 * (k + gap), half, k, lastR, cfg);
    }

    private static void key(GuiGraphics g, Font font, String s, int x, int y, int w, int h, boolean on, Config cfg) {
        if (on) {
            if (cfg.glow) Theme.outline(g, x - 1, y - 1, w + 2, h + 2, Theme.alpha(Theme.ORANGE, 0x50));
            Theme.rrect(g, x, y, w, h, Theme.ORANGE);
        } else {
            Theme.rrect(g, x, y, w, h, Theme.GLASS);
            Theme.outline(g, x, y, w, h, Theme.alpha(Theme.ORANGE, 0x70));
        }
        g.drawString(font, s, x + (w - font.width(s)) / 2, y + (h - 8) / 2, on ? Theme.DARK : Theme.LIGHT, false);
    }

    private static void crosshair(GuiGraphics g, Config cfg, int w, int h) {
        int cx = w / 2, cy = h / 2;
        int s = cfg.chSize, gap = cfg.chGap, t = cfg.chWidth;
        int col = Config.pal(cfg.chColor);
        int a = -t / 2;
        g.fill(cx - gap - s, cy + a, cx - gap, cy + a + t, col);
        g.fill(cx + gap, cy + a, cx + gap + s, cy + a + t, col);
        g.fill(cx + a, cy - gap - s, cx + a + t, cy - gap, col);
        g.fill(cx + a, cy + gap, cx + a + t, cy + gap + s, col);
    }
}
