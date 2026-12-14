package dev.tntclient.mixin;

import dev.tntclient.modules.Visuals;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityMixin {
    @Inject(method = "changeLookDirection", at = @At("HEAD"), cancellable = true)
    private void tnt$freelook(double dx, double dy, CallbackInfo ci) {
        if (Visuals.Freelook.live() && (Object) this == MinecraftClient.getInstance().player) {
            Visuals.Freelook.yaw += (float) dx * 0.15f;
            Visuals.Freelook.pitch = MathHelper.clamp(Visuals.Freelook.pitch + (float) dy * 0.15f, -90f, 90f);
            ci.cancel();
        }
    }
}
