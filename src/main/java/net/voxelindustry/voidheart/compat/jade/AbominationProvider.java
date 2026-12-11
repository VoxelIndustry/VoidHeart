package net.voxelindustry.voidheart.compat.jade;

import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.NameAndId;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import org.jspecify.annotations.Nullable;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.StreamServerDataProvider;
import snownee.jade.api.config.IPluginConfig;

import java.util.Locale;
import java.util.UUID;

/**
 * Shows a creature's form and calling, its blood, who has it on loan, and where it keeps. Jade's own owner line names its maker.
 */
public class AbominationProvider implements StreamServerDataProvider<EntityAccessor, AbominationProvider.Data>
{
    private static final Identifier UID = Identifier.fromNamespaceAndPath(VoidHeart.MODID, "abomination");

    public enum Keeping
    {
        FOLLOWS,
        STAYS,
        CHIME,
        SPOT
    }

    @Override
    public Identifier getUid()
    {
        return UID;
    }

    @Override
    public Data streamData(EntityAccessor accessor)
    {
        if (!(accessor.getEntity() instanceof Abomination body))
            return null;
        var server = accessor.getLevel().getServer();
        Keeping keeping;
        if (body.keepsHome())
            keeping = body.chime() != null ? Keeping.CHIME : Keeping.SPOT;
        else
            keeping = body.isStaying() ? Keeping.STAYS : Keeping.FOLLOWS;
        return new Data(nameOf(server, body.borrowerId()), keeping);
    }

    private static String nameOf(@Nullable MinecraftServer server, @Nullable UUID id)
    {
        if (server == null || id == null)
            return "";
        var online = server.getPlayerList().getPlayer(id);
        if (online != null)
            return online.getScoreboardName();
        return server.services().nameToIdCache().get(id).map(NameAndId::name).orElse("");
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, Data> streamCodec()
    {
        return Data.STREAM_CODEC;
    }

    public record Data(String borrower, Keeping keeping)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Data> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Data::borrower,
                ByteBufCodecs.idMapper(index -> Keeping.values()[index], Keeping::ordinal), Data::keeping,
                Data::new);
    }

    public static class Client implements IEntityComponentProvider
    {
        private final AbominationProvider provider;

        public Client(AbominationProvider provider)
        {
            this.provider = provider;
        }

        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config)
        {
            if (!(accessor.getEntity() instanceof Abomination body))
                return;
            var design = body.design();
            tooltip.add(Component.translatable("voidheart.jade.abomination.kind",
                    Component.translatable("voidheart.abomination.form." + design.form().name().toLowerCase(Locale.ROOT)),
                    Component.translatable("voidheart.abomination.calling." + design.calling().name().toLowerCase(Locale.ROOT))).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable(design.blood() == BloodTier.MAKER ? "voidheart.jade.abomination.maker_blood" : "voidheart.blood." + design.blood().name().toLowerCase(Locale.ROOT))
                    .withStyle(design.blood() == BloodTier.MAKER ? ChatFormatting.RED : ChatFormatting.GOLD));
            provider.decodeFromData(accessor).ifPresent(data ->
            {
                if (!data.borrower().isEmpty())
                    tooltip.add(Component.translatable("voidheart.jade.abomination.borrower", data.borrower()).withStyle(ChatFormatting.GRAY));
                tooltip.add(Component.translatable("voidheart.jade.abomination." + data.keeping().name().toLowerCase(Locale.ROOT))
                        .withStyle(ChatFormatting.DARK_AQUA));
            });
        }

        @Override
        public Identifier getUid()
        {
            return provider.getUid();
        }
    }
}
