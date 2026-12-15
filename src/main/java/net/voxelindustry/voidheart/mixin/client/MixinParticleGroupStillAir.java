package net.voxelindustry.voidheart.mixin.client;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleGroup;
import net.voxelindustry.voidheart.client.render.energy.reactor.StillAirClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// In a failed reactor's still air, particles tick one tick in four, held still between, so smoke, drips and sparks hang
@Mixin(ParticleGroup.class)
public class MixinParticleGroupStillAir
{
    @WrapWithCondition(method = "tickParticle", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/Particle;tick()V"))
    private boolean voidheart$stillAir(Particle particle)
    {
        return StillAirClient.ticks(particle);
    }
}
