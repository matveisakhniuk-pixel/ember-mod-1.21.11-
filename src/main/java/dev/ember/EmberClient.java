package dev.ember;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public class EmberClient implements ClientModInitializer {
    public static KeyMapping menuKey;
    public static KeyMapping zoomKey;

    @Override
    public void onInitializeClient() {
        Config.load();

        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("ember", "main"));
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.ember.menu", InputConstants.Type.KEYSYM, InputConstants.KEY_RSHIFT, category));
        zoomKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.ember.zoom", InputConstants.Type.KEYSYM, InputConstants.KEY_C, category));

        // Our HUD goes right before the chat layer.
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath("ember", "hud"), HudRenderer::render);

        // Hide the vanilla crosshair while the custom one is on.
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> (graphics, delta) -> {
            if (!Config.get().crosshair) original.render(graphics, delta);
        });

        WorldRenderEvents.BEFORE_TRANSLUCENT.register(WorldFx::render);

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            WorldFx.tick(mc);
            while (menuKey.consumeClick()) {
                if (mc.screen == null) mc.setScreen(new MenuScreen());
            }
        });
    }
}
