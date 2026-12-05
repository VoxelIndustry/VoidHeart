package net.voxelindustry.voidheart.mixin;

import net.minecraft.world.entity.ExperienceOrb;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * How many orbs of one value a merged orb stands for, so whatever drinks it whole counts them all.
 */
@Mixin(ExperienceOrb.class)
public interface ExperienceOrbAccessor
{
    @Accessor("count")
    int voidheart$count();
}
