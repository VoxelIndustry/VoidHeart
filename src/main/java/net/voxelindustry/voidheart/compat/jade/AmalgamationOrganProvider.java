package net.voxelindustry.voidheart.compat.jade;

import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganTile;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganLayout;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.StreamServerDataProvider;
import snownee.jade.api.config.IPluginConfig;

/**
 * Shows how many ranks of pipes stand behind an Amalgamation Organ, whether its font stands before it, and whether a hymn plays or holds.
 */
public class AmalgamationOrganProvider implements StreamServerDataProvider<BlockAccessor, AmalgamationOrganProvider.Data>
{
    private static final Identifier UID = Identifier.fromNamespaceAndPath(VoidHeart.MODID, "amalgamation_organ");

    @Override
    public Identifier getUid()
    {
        return UID;
    }

    @Override
    public Data streamData(BlockAccessor accessor)
    {
        if (!(accessor.getBlockEntity() instanceof AmalgamationOrganTile organ))
            return null;
        organ.survey();
        return new Data(organ.ranks(), organ.hasFont(), organ.isPlaying() ? organ.isHolding() ? 2 : 1 : 0);
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, Data> streamCodec()
    {
        return Data.STREAM_CODEC;
    }

    /**
     * @param state 0 silent, 1 playing, 2 holding
     */
    public record Data(int ranks, boolean font, int state)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Data> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Data::ranks,
                ByteBufCodecs.BOOL, Data::font,
                ByteBufCodecs.VAR_INT, Data::state,
                Data::new);
    }

    public static class Client implements IBlockComponentProvider
    {
        private final AmalgamationOrganProvider provider;

        public Client(AmalgamationOrganProvider provider)
        {
            this.provider = provider;
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
        {
            provider.decodeFromData(accessor).ifPresent(data ->
            {
                tooltip.add(Component.translatable("voidheart.jade.organ.ranks", data.ranks(), OrganLayout.MAX_RANKS)
                        .withStyle(data.ranks() > 0 ? ChatFormatting.GRAY : ChatFormatting.RED));
                if (!data.font())
                    tooltip.add(Component.translatable("voidheart.jade.organ.no_font").withStyle(ChatFormatting.RED));
                if (data.state() == 1)
                    tooltip.add(Component.translatable("voidheart.jade.organ.playing").withStyle(ChatFormatting.GOLD));
                else if (data.state() == 2)
                    tooltip.add(Component.translatable("voidheart.jade.organ.holding").withStyle(ChatFormatting.RED));
            });
        }

        @Override
        public Identifier getUid()
        {
            return UID;
        }
    }
}
