package dev.ember.mixin;

import dev.ember.Zoom;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    /**
     * Zoom. The return type is declared as Number so the same code works whether getFov returns float or double.
     * If this injection does not match in your build, only zoom stops working (require = 0).
     */
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true, require = 0)
    private void ember$zoom(Camera camera, float partialTicks, boolean useFovSetting, CallbackInfoReturnable<Number> cir) {
        Number n = cir.getReturnValue();
        if (n == null) return;
        double out = Zoom.apply(n.doubleValue(), useFovSetting);
        cir.setReturnValue(n instanceof Float ? (Number) (float) out : (Number) out);
    }
}
