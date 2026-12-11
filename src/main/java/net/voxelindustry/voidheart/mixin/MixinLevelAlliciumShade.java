package net.voxelindustry.voidheart.mixin;

import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.content.allicium.AlliciumShade;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * Gives every level, on either side, the index of the allicium bundles loaded in it.
 */
@Mixin(Level.class)
public abstract class MixinLevelAlliciumShade implements AlliciumShade.Holder
{
    @Unique
    private final AlliciumShade.Sources voidheart$alliciumSources = new AlliciumShade.Sources();

    @Override
    public AlliciumShade.Sources voidheart$alliciumSources()
    {
        return voidheart$alliciumSources;
    }
}
