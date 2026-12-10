package net.voxelindustry.voidheart.compat.jade;

import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.chime.WindChimeTile;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.StreamServerDataProvider;
import snownee.jade.api.config.IPluginConfig;

/**
 * Shows how many guardians and labourers keep to a wind chime, and whether its guardians are fighting.
 */
public class WindChimeProvider implements StreamServerDataProvider<BlockAccessor, WindChimeProvider.Data>
{
    private static final Identifier UID = Identifier.fromNamespaceAndPath(VoidHeart.MODID, "wind_chime");

    /** How far around the chime its guardians are looked for: past the farthest they would chase from it. */
    private static final double SEARCH = 64;

    @Override
    public Identifier getUid()
    {
        return UID;
    }

    @Override
    public Data streamData(BlockAccessor accessor)
    {
        if (!(accessor.getBlockEntity() instanceof WindChimeTile chime))
            return null;
        var pos = chime.getBlockPos();
        var kept = accessor.getLevel().getEntitiesOfClass(Abomination.class, new AABB(pos).inflate(SEARCH),
                body -> body.isAlive() && body.keepsHome() && pos.equals(body.chime()));
        int guardians = (int) kept.stream().filter(Abomination::isGuardian).count();
        return new Data(guardians, kept.size() - guardians, chime.isAlarmed());
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, Data> streamCodec()
    {
        return Data.STREAM_CODEC;
    }

    public record Data(int guardians, int labourers, boolean alarmed)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Data> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Data::guardians,
                ByteBufCodecs.VAR_INT, Data::labourers,
                ByteBufCodecs.BOOL, Data::alarmed,
                Data::new);
    }

    public static class Client implements IBlockComponentProvider
    {
        private final WindChimeProvider provider;

        public Client(WindChimeProvider provider)
        {
            this.provider = provider;
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
        {
            provider.decodeFromData(accessor).ifPresent(data ->
            {
                if (data.guardians() == 0 && data.labourers() == 0)
                    tooltip.add(Component.translatable("voidheart.jade.chime.none").withStyle(ChatFormatting.GRAY));
                if (data.guardians() > 0)
                    tooltip.add(Component.translatable("voidheart.jade.chime.guardians", data.guardians()).withStyle(ChatFormatting.GRAY));
                if (data.labourers() > 0)
                    tooltip.add(Component.translatable("voidheart.jade.chime.labourers", data.labourers()).withStyle(ChatFormatting.GRAY));
                if (data.alarmed())
                    tooltip.add(Component.translatable("voidheart.jade.chime.alarmed").withStyle(ChatFormatting.GOLD));
            });
        }

        @Override
        public Identifier getUid()
        {
            return provider.getUid();
        }
    }
}
