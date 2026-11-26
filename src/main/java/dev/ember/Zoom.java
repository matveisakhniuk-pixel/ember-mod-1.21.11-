package dev.ember;

import net.minecraft.client.Minecraft;

/** Smooth zoom: scales the world FOV while the zoom key is held. */
public final class Zoom {
    private static double factor = 1.0;

    private Zoom() {}

    /** Called from GameRendererMixin. worldPass is false for the hand FOV, which we leave alone. */
    public static double apply(double fov, boolean worldPass) {
        if (!worldPass) return fov;

        Config cfg = Config.get();
        Minecraft mc = Minecraft.getInstance();
        double target = 1.0;
        if (cfg.zoom && EmberClient.zoomKey != null && EmberClient.zoomKey.isDown() && mc.screen == null) {
            target = Math.min(1.0, cfg.zoomFov / fov);
        }
        factor += (target - factor) * 0.2;
        return fov * factor;
    }
}
