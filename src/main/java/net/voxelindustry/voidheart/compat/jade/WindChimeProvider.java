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
 * Shows how many guardians keep to a wind chime, and whether they are fighting.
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
        int guardians = accessor.getLevel().getEntitiesOfClass(Abomination.class, new AABB(pos).inflate(SEARCH),
                body -> body.isAlive() && body.isGuardian() && pos.equals(body.chime())).size();
        return new Data(guardians, chime.isAlarmed());
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, Data> streamCodec()
    {
        return Data.STREAM_CODEC;
    }

    public record Data(int guardians, boolean alarmed)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Data> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Data::guardians,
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
                if (data.guardians() == 0)
                    tooltip.add(Component.translatable("voidheart.jade.chime.none").withStyle(ChatFormatting.GRAY));
                else
                    tooltip.add(Component.translatable("voidheart.jade.chime.guardians", data.guardians()).withStyle(ChatFormatting.GRAY));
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
