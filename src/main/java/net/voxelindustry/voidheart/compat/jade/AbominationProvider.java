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
import net.voxelindustry.voidheart.common.content.abomination.CombatStance;
import net.voxelindustry.voidheart.common.content.abomination.graven.GravenHide;
import net.voxelindustry.voidheart.common.content.rune.RuneText;
import net.voxelindustry.voidheart.common.content.rune.mark.BodyMarks;
import org.jspecify.annotations.Nullable;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.StreamServerDataProvider;
import snownee.jade.api.config.IPluginConfig;

import java.util.Locale;
import java.util.UUID;

/**
 * Shows a creature's form and calling, its blood, who has it on loan, where it keeps, how it fights and the Graven Marks in its hide. Jade's own owner line names its maker.
 */
public class AbominationProvider implements StreamServerDataProvider<EntityAccessor, AbominationProvider.Data>
{
    private static final Identifier UID = Identifier.fromNamespaceAndPath(VoidHeart.MODID, "abomination");

    public enum Keeping
    {
        FOLLOWS,
        STAYS,
        WANDERS,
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
            keeping = switch (body.movement())
            {
                case FOLLOW -> Keeping.FOLLOWS;
                case STAY -> Keeping.STAYS;
                case WANDER -> Keeping.WANDERS;
            };
        return new Data(nameOf(server, body.borrowerId()), keeping, body.combat(), new BodyMarks(GravenHide.marks(body)),
                server != null && net.voxelindustry.voidheart.common.content.abomination.AbominationRoster.get(server).hasSeed(body.getUUID()));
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

    public record Data(String borrower, Keeping keeping, CombatStance combat, BodyMarks graven, boolean seeded)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Data> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Data::borrower,
                ByteBufCodecs.idMapper(index -> Keeping.values()[index], Keeping::ordinal), Data::keeping,
                ByteBufCodecs.idMapper(index -> CombatStance.values()[index], CombatStance::ordinal), Data::combat,
                BodyMarks.STREAM_CODEC, Data::graven,
                ByteBufCodecs.BOOL, Data::seeded,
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
                    Component.translatable(design.form().translationKey()),
                    Component.translatable("voidheart.abomination.calling." + design.calling().name().toLowerCase(Locale.ROOT))).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable(design.blood() == BloodTier.MAKER ? "voidheart.jade.abomination.maker_blood" : "voidheart.blood." + design.blood().name().toLowerCase(Locale.ROOT))
                    .withStyle(design.blood() == BloodTier.MAKER ? ChatFormatting.RED : ChatFormatting.GOLD));
            var graft = design.graft();
            if (graft != null)
            {
                tooltip.add(Component.translatable("voidheart.jade.abomination.graft", allele(graft, net.voxelindustry.voidheart.common.content.glebe.Locus.HABIT),
                        allele(graft, net.voxelindustry.voidheart.common.content.glebe.Locus.FEED), allele(graft, net.voxelindustry.voidheart.common.content.glebe.Locus.TEMPER),
                        allele(graft, net.voxelindustry.voidheart.common.content.glebe.Locus.YIELD)).withStyle(ChatFormatting.GREEN));
                if (!body.graftFed())
                    tooltip.add(Component.translatable("voidheart.jade.abomination.graft_unfed").withStyle(ChatFormatting.RED));
                else if (body.graftRipe())
                    tooltip.add(Component.translatable("voidheart.jade.abomination.graft_ripe").withStyle(ChatFormatting.GOLD));
            }
            provider.decodeFromData(accessor).ifPresent(data ->
            {
                if (!data.borrower().isEmpty())
                    tooltip.add(Component.translatable("voidheart.jade.abomination.borrower", data.borrower()).withStyle(ChatFormatting.GRAY));
                tooltip.add(Component.translatable("voidheart.jade.abomination." + data.keeping().name().toLowerCase(Locale.ROOT))
                        .withStyle(ChatFormatting.DARK_AQUA));
                tooltip.add(Component.translatable("voidheart.abomination.combat." + data.combat().getSerializedName()).withStyle(ChatFormatting.DARK_AQUA));
                for (var mark : data.graven().marks())
                    tooltip.add(Component.translatable("voidheart.jade.abomination.graven", RuneText.describe(mark)).withStyle(ChatFormatting.DARK_PURPLE));
                if (data.seeded())
                    tooltip.add(Component.translatable("voidheart.jade.abomination.seeded").withStyle(ChatFormatting.GREEN));
            });
        }

        private static Component allele(net.voxelindustry.voidheart.common.content.glebe.Genome graft, net.voxelindustry.voidheart.common.content.glebe.Locus locus)
        {
            return Component.translatable("voidheart.glebe.allele." + graft.expressed(locus).name().toLowerCase(Locale.ROOT));
        }

        @Override
        public Identifier getUid()
        {
            return provider.getUid();
        }
    }
}
