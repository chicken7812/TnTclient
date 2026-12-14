package dev.tntclient.mixin;

import dev.tntclient.ModuleManager;
import dev.tntclient.modules.Visuals;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleType;
import net.minecraft.particle.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ParticleManager.class)
public class ParticleManagerMixin {
    @Inject(method = "addParticle(Lnet/minecraft/particle/ParticleEffect;DDDDDD)Lnet/minecraft/client/particle/Particle;",
            at = @At("HEAD"), cancellable = true)
    private void tnt$noSmoke(ParticleEffect effect, double x, double y, double z, double vx, double vy, double vz,
                             CallbackInfoReturnable<Particle> cir) {
        if (!ModuleManager.on(Visuals.LowFireNoSmoke.class)) return;
        ParticleType<?> t = effect.getType();
        if (t == ParticleTypes.EXPLOSION || t == ParticleTypes.EXPLOSION_EMITTER
                || t == ParticleTypes.LARGE_SMOKE || t == ParticleTypes.SMOKE) cir.setReturnValue(null);
    }
}
