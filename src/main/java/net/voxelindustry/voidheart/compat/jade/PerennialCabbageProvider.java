package net.voxelindustry.voidheart.compat.jade;

import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.abomination.perennial.PerennialCabbageBlock;
import net.voxelindustry.voidheart.common.content.abomination.perennial.PerennialCabbageTile;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.StreamServerDataProvider;
import snownee.jade.api.config.IPluginConfig;

/** Shows whom a Perennial Cabbage grows back, how far along in words, and whether it waits unfed or heaves for room. */
public class PerennialCabbageProvider implements StreamServerDataProvider<BlockAccessor, PerennialCabbageProvider.Data>
{
    private static final Identifier UID = Identifier.fromNamespaceAndPath(VoidHeart.MODID, "perennial_cabbage");

    @Override
    public Identifier getUid()
    {
        return UID;
    }

    @Override
    public Data streamData(BlockAccessor accessor)
    {
        if (!(accessor.getBlockEntity() instanceof PerennialCabbageTile cabbage) || cabbage.seed() == null)
            return null;
        var seed = cabbage.seed();
        return new Data(seed.name().orElse(""), seed.size().getSerializedName(), seed.form().translationKey(), cabbage.fed());
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, Data> streamCodec()
    {
        return Data.STREAM_CODEC;
    }

    public record Data(String name, String size, String form, boolean fed)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Data> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Data::name,
                ByteBufCodecs.STRING_UTF8, Data::size,
                ByteBufCodecs.STRING_UTF8, Data::form,
                ByteBufCodecs.BOOL, Data::fed,
                Data::new);
    }

    public static class Client implements IBlockComponentProvider
    {
        private final PerennialCabbageProvider provider;

        public Client(PerennialCabbageProvider provider)
        {
            this.provider = provider;
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
        {
            var state = accessor.getBlockState();
            provider.decodeFromData(accessor).ifPresent(data ->
            {
                var who = data.name().isEmpty() ? Component.translatable("voidheart.perennial.seed_of",
                        Component.translatable("voidheart.abomination.size." + data.size()), Component.translatable(data.form())) : Component.literal(data.name());
                tooltip.add(Component.translatable("voidheart.jade.perennial.grows", who).withStyle(ChatFormatting.GRAY));
                if (state.getValue(PerennialCabbageBlock.HEAVING))
                    tooltip.add(Component.translatable("voidheart.jade.perennial.heaving").withStyle(ChatFormatting.GOLD));
                else
                {
                    tooltip.add(Component.translatable("voidheart.jade.perennial.stage." + state.getValue(PerennialCabbageBlock.STAGE)).withStyle(ChatFormatting.GREEN));
                    if (!data.fed())
                        tooltip.add(Component.translatable(state.getValue(PerennialCabbageBlock.FLESH) ? "voidheart.jade.perennial.unfed_flesh"
                                : "voidheart.jade.perennial.unfed_earth").withStyle(ChatFormatting.RED));
                }
            });
        }

        @Override
        public Identifier getUid()
        {
            return provider.getUid();
        }
    }
}
