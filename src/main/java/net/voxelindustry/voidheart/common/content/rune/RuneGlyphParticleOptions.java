package net.voxelindustry.voidheart.common.content.rune;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * One character of the Kernacian script shown for a moment: lit on a staff's head, falling off a flying glyph, or laid flat where a cast lands and burning out.
 *
 * @param character the script character, 0 to 11
 * @param face      the direction it lies flat against, 0 to 5, or {@link #FACING_CAMERA} to turn toward whoever looks
 */
public record RuneGlyphParticleOptions(int character, int rgb, float size, int lifetime, int face) implements ParticleOptions
{
    public static final int FACING_CAMERA = 6;

    public static final MapCodec<RuneGlyphParticleOptions> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.intRange(0, RuneScript.CHARACTERS - 1).fieldOf("character").forGetter(RuneGlyphParticleOptions::character),
            Codec.INT.fieldOf("rgb").forGetter(RuneGlyphParticleOptions::rgb),
            Codec.FLOAT.fieldOf("size").forGetter(RuneGlyphParticleOptions::size),
            Codec.intRange(1, 200).fieldOf("lifetime").forGetter(RuneGlyphParticleOptions::lifetime),
            Codec.intRange(0, FACING_CAMERA).fieldOf("face").forGetter(RuneGlyphParticleOptions::face)
    ).apply(instance, RuneGlyphParticleOptions::new));

    public static final StreamCodec<ByteBuf, RuneGlyphParticleOptions> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RuneGlyphParticleOptions::character,
            ByteBufCodecs.INT, RuneGlyphParticleOptions::rgb,
            ByteBufCodecs.FLOAT, RuneGlyphParticleOptions::size,
            ByteBufCodecs.VAR_INT, RuneGlyphParticleOptions::lifetime,
            ByteBufCodecs.VAR_INT, RuneGlyphParticleOptions::face,
            RuneGlyphParticleOptions::new);

    @Override
    public ParticleType<?> getType()
    {
        return RuneContent.GLYPH_PARTICLE;
    }
}
