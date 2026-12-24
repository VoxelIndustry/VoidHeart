package net.voxelindustry.voidheart.common.content.abomination.organ;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.voxelindustry.voidheart.common.content.abomination.AbominationRoster;
import net.voxelindustry.voidheart.common.content.abomination.RosterPlace;

import java.util.List;
import java.util.Set;

/** What the organ's screen is opened with: the console, the creatures its viewer keeps as their roster last saw them, and the places they may fill. */
public record OrganOpening(BlockPos pos, List<AbominationRoster.Kept> kept, Set<RosterPlace> open)
{
    public static final StreamCodec<RegistryFriendlyByteBuf, OrganOpening> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, OrganOpening::pos,
            AbominationRoster.Kept.STREAM_CODEC.apply(ByteBufCodecs.list()), OrganOpening::kept,
            ByteBufCodecs.fromCodec(RosterPlace.CODEC).<RegistryFriendlyByteBuf>cast().apply(ByteBufCodecs.list()).map(Set::copyOf, List::copyOf), OrganOpening::open,
            OrganOpening::new);
}
