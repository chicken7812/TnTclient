package dev.tntclient.mixin;

import dev.tntclient.ModuleManager;
import dev.tntclient.modules.Visuals;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void tnt$zoom(Camera camera, float tickProgress, boolean changingFov, CallbackInfoReturnable<Float> cir) {
        if (ModuleManager.on(Visuals.SmoothZoom.class)) cir.setReturnValue(cir.getReturnValue() * Visuals.SmoothZoom.factor(tickProgress));
    }
}
