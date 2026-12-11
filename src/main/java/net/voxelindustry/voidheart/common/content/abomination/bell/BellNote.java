package net.voxelindustry.voidheart.common.content.abomination.bell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.UUID;

/**
 * The guardian or labourer a Tending Bell was rung at while sneaking, waiting to be bound to the next wind chime the bell rings at.
 *
 * @param body the creature's id
 * @param name what to call it in the bell's tooltip
 */
public record BellNote(UUID body, String name)
{
    public static final Codec<BellNote> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("body").forGetter(BellNote::body),
            Codec.STRING.fieldOf("name").forGetter(BellNote::name)
    ).apply(instance, BellNote::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, BellNote> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, BellNote::body,
            ByteBufCodecs.STRING_UTF8, BellNote::name,
            BellNote::new);
}
