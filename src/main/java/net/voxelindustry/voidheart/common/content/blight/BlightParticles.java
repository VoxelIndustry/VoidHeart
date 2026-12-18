package net.voxelindustry.voidheart.common.content.blight;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The warp blights' own particles, in the series' look: drops of black ink that fly and fall, and pale glints that flare and go out. Both take the
 * velocity they are sent with.
 */
public final class BlightParticles
{
    public static SimpleParticleType INK;
    public static SimpleParticleType GLINT;

    private BlightParticles()
    {
    }

    public static void register()
    {
        INK = particle("blight_ink");
        GLINT = particle("blight_glint");
    }

    private static SimpleParticleType particle(String name)
    {
        return Registry.register(BuiltInRegistries.PARTICLE_TYPE, Identifier.fromNamespaceAndPath(MODID, name), FabricParticleTypes.simple(false));
    }
}
