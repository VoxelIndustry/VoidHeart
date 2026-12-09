package net.voxelindustry.voidheart.common.content.repair;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.voxelindustry.voidheart.VoidHeart;
import org.joml.Vector3fc;

/**
 * Offering a Mending Altar spends, streaming along a bezier curve through two inner control points.
 */
public record OfferingStreamParticleEffect(Vector3fc firstPointBezier, Vector3fc secondPointBezier) implements ParticleOptions
{
    public static final MapCodec<OfferingStreamParticleEffect> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ExtraCodecs.VECTOR3F.fieldOf("first_point").forGetter(OfferingStreamParticleEffect::firstPointBezier),
            ExtraCodecs.VECTOR3F.fieldOf("second_point").forGetter(OfferingStreamParticleEffect::secondPointBezier)
    ).apply(instance, OfferingStreamParticleEffect::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, OfferingStreamParticleEffect> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VECTOR3F, OfferingStreamParticleEffect::firstPointBezier,
            ByteBufCodecs.VECTOR3F, OfferingStreamParticleEffect::secondPointBezier,
            OfferingStreamParticleEffect::new);

    @Override
    public ParticleType<?> getType()
    {
        return VoidHeart.MENDING_OFFERING_PARTICLE;
    }
}
