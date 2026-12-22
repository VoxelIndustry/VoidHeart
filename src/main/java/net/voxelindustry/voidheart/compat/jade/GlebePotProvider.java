package net.voxelindustry.voidheart.compat.jade;

import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.GlebePot;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.StreamServerDataProvider;
import snownee.jade.api.config.IPluginConfig;

/** Shows how many strikes a potted plant has left, and whether it is rooting, fed or wilted. Jade's own owner line names who set it. */
public class GlebePotProvider implements StreamServerDataProvider<EntityAccessor, GlebePotProvider.Data>
{
    private static final Identifier UID = Identifier.fromNamespaceAndPath(VoidHeart.MODID, "glebe_pot");

    public enum Standing
    {
        ROOTING(ChatFormatting.GRAY), STANDING(ChatFormatting.GRAY), FED(ChatFormatting.GREEN), SPENT(ChatFormatting.DARK_GRAY), ASIDE(ChatFormatting.DARK_GRAY);

        private final ChatFormatting color;

        Standing(ChatFormatting color)
        {
            this.color = color;
        }

        static Standing of(GlebePot pot)
        {
            if (pot.displaced())
                return ASIDE;
            if (pot.cutting().spent())
                return SPENT;
            return pot.rooting() ? ROOTING : pot.isFed() ? FED : STANDING;
        }
    }

    public record Data(int strikes, Standing standing)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Data> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Data::strikes,
                ByteBufCodecs.idMapper(index -> Standing.values()[index], Standing::ordinal), Data::standing,
                Data::new);
    }

    @Override
    public Identifier getUid()
    {
        return UID;
    }

    @Override
    public Data streamData(EntityAccessor accessor)
    {
        return accessor.getEntity() instanceof GlebePot pot ? new Data(pot.cutting().strikes(), Standing.of(pot)) : null;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, Data> streamCodec()
    {
        return Data.STREAM_CODEC;
    }

    public static class Client implements IEntityComponentProvider
    {
        private final GlebePotProvider provider;

        public Client(GlebePotProvider provider)
        {
            this.provider = provider;
        }

        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config)
        {
            provider.decodeFromData(accessor).ifPresent(data ->
            {
                if (data.strikes() > 0)
                    tooltip.add(Component.translatable("voidheart.jade.glebe_pot.strikes", data.strikes(), GlebeBalance.POT_STRIKES).withStyle(ChatFormatting.GRAY));
                if (data.standing() != Standing.STANDING)
                    tooltip.add(Component.translatable("voidheart.jade.glebe_pot." + data.standing().name().toLowerCase(java.util.Locale.ROOT)).withStyle(data.standing().color));
            });
        }

        @Override
        public Identifier getUid()
        {
            return UID;
        }
    }
}
