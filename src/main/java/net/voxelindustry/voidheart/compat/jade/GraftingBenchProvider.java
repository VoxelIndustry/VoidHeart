package net.voxelindustry.voidheart.compat.jade;

import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.glebe.GraftingBenchTile;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.StreamServerDataProvider;
import snownee.jade.api.config.IPluginConfig;

/**
 * Whether a Grafting Bench is grafting, waiting on parents, room or Offering, or off. How far a graft has got shows on its screen only.
 */
public class GraftingBenchProvider implements StreamServerDataProvider<BlockAccessor, Integer>
{
    private static final Identifier UID = Identifier.fromNamespaceAndPath(VoidHeart.MODID, "grafting_bench");

    @Override
    public Identifier getUid()
    {
        return UID;
    }

    @Override
    public Integer streamData(BlockAccessor accessor)
    {
        return accessor.getBlockEntity() instanceof GraftingBenchTile bench ? bench.data().get(GraftingBenchTile.DATA_STATE) : null;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, Integer> streamCodec()
    {
        return ByteBufCodecs.VAR_INT.cast();
    }

    public static class Client implements IBlockComponentProvider
    {
        private final GraftingBenchProvider provider;

        public Client(GraftingBenchProvider provider)
        {
            this.provider = provider;
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
        {
            provider.decodeFromData(accessor).ifPresent(state -> tooltip.add(switch (state)
            {
                case 1 -> Component.translatable("voidheart.jade.grafting_bench.grafting").withStyle(ChatFormatting.GOLD);
                case 2 -> Component.translatable("voidheart.jade.grafting_bench.waiting").withStyle(ChatFormatting.GRAY);
                default -> Component.translatable("voidheart.jade.grafting_bench.off").withStyle(ChatFormatting.GRAY);
            }));
        }

        @Override
        public Identifier getUid()
        {
            return provider.getUid();
        }
    }
}
