package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Where a particle is, and where it was a tick ago, so still air can hold it in place between the ticks it lets through.
 */
@Mixin(Particle.class)
public interface ParticleStillAirAccessor
{
    @Accessor("x")
    double voidheart$x();

    @Accessor("y")
    double voidheart$y();

    @Accessor("z")
    double voidheart$z();

    @Accessor("xo")
    void voidheart$setXo(double xo);

    @Accessor("yo")
    void voidheart$setYo(double yo);

    @Accessor("zo")
    void voidheart$setZo(double zo);
}
