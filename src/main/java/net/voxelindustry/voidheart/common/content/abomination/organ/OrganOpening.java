package net.voxelindustry.voidheart.common.content.abomination.organ;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.voxelindustry.voidheart.common.content.abomination.AbominationRoster;

import java.util.List;

/** What the organ's screen is opened with: the console, and the creatures its viewer keeps as their roster last saw them. */
public record OrganOpening(BlockPos pos, List<AbominationRoster.Kept> kept)
{
    public static final StreamCodec<RegistryFriendlyByteBuf, OrganOpening> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, OrganOpening::pos,
            AbominationRoster.Kept.STREAM_CODEC.apply(ByteBufCodecs.list()), OrganOpening::kept,
            OrganOpening::new);
}
