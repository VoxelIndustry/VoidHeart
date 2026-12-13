package net.voxelindustry.voidheart.common.content.crystal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Where a memoriam bundle grew: its cradle's level and block. Every memoriam a cradle grows keeps it, whatever its habit, so a Reverse Field Fold can
 * reach back there. Unlike a Deep memoriam's recording it keeps nothing of the land, so it costs nothing to keep.
 */
public record CrystalPlace(ResourceKey<Level> dimension, BlockPos center)
{
    public static final Codec<CrystalPlace> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(CrystalPlace::dimension),
            BlockPos.CODEC.fieldOf("center").forGetter(CrystalPlace::center)
    ).apply(instance, CrystalPlace::new));
}
