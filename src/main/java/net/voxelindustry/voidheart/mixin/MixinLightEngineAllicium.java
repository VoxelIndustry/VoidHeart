package net.voxelindustry.voidheart.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.lighting.BlockLightEngine;
import net.minecraft.world.level.lighting.LightEngine;
import net.voxelindustry.voidheart.common.content.allicium.AlliciumShade;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Takes the dark of nearby allicium bundles off block light where it is read, and the dark of a failed allicium reactor's scar off sky light too. Every read goes through here, the server's spawning, the client's chunk
 * meshing and the lighting of entities alike, while the engine's own propagation reads its storage directly and never sees it. Where no bundle is
 * loaded it costs one empty check.
 */
@Mixin(LightEngine.class)
public abstract class MixinLightEngineAllicium
{
    @Shadow
    @Final
    protected LightChunkGetter chunkSource;

    @Unique
    private AlliciumShade.@Nullable Sources voidheart$sources;

    @Unique
    private boolean voidheart$resolved;

    @Unique
    private boolean voidheart$sky;

    @Inject(method = "getLightValue(Lnet/minecraft/core/BlockPos;)I", at = @At("RETURN"), cancellable = true)
    private void voidheart$shadeAllicium(BlockPos pos, CallbackInfoReturnable<Integer> cir)
    {
        if (!voidheart$resolved)
        {
            // A level not yet set is looked for again on the next read
            var level = chunkSource.getLevel();
            if (level != null)
            {
                voidheart$resolved = true;
                voidheart$sky = !((Object) this instanceof BlockLightEngine);
                if (level instanceof AlliciumShade.Holder holder)
                    voidheart$sources = holder.voidheart$alliciumSources();
            }
        }
        var sources = voidheart$sources;
        if (sources == null || sources.isEmpty() || voidheart$sky && !sources.darkensSky())
            return;
        var light = cir.getReturnValueI();
        var shaded = AlliciumShade.shaded(sources, pos.getX(), pos.getY(), pos.getZ(), light, voidheart$sky);
        if (shaded != light)
            cir.setReturnValue(shaded);
    }
}
