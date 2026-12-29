package net.voxelindustry.voidheart.compat.jade;

import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.client.glebe.ClientHerbal;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.invasion.overgrowth.BudPosture;
import net.voxelindustry.voidheart.common.invasion.overgrowth.ChangelingGraft;
import net.voxelindustry.voidheart.common.invasion.overgrowth.DaughterFlower;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Dusted;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Espalier;
import net.voxelindustry.voidheart.common.invasion.overgrowth.GardenBud;
import net.voxelindustry.voidheart.common.invasion.overgrowth.OvergrowthStanding;
import net.voxelindustry.voidheart.common.invasion.overgrowth.RunnerStretch;
import net.voxelindustry.voidheart.common.invasion.overgrowth.SleeperPod;
import org.jspecify.annotations.Nullable;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.StreamServerDataProvider;
import snownee.jade.api.config.IPluginConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * What can be done about each thing of an overgrowth: the strain walking a creature and when a sickle cuts it off, the graft a Monstrance would take and how
 * far one on it has come, and what a bud, a pod, an Espalier, a daughter garden and a runner give way to.
 */
public class OvergrowthProvider implements StreamServerDataProvider<EntityAccessor, OvergrowthStanding>
{
    private static final Identifier UID = Identifier.fromNamespaceAndPath(VoidHeart.MODID, "overgrowth");
    private static final String     KEY = "voidheart.jade.overgrowth.";

    @Override
    public Identifier getUid()
    {
        return UID;
    }

    @Override
    public @Nullable OvergrowthStanding streamData(EntityAccessor accessor)
    {
        return accessor.getLevel() instanceof ServerLevel level ? OvergrowthStanding.of(level, accessor.getEntity()) : null;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, OvergrowthStanding> streamCodec()
    {
        return OvergrowthStanding.SENT.cast();
    }

    public static class Client implements IEntityComponentProvider
    {
        private final OvergrowthProvider provider;

        public Client(OvergrowthProvider provider)
        {
            this.provider = provider;
        }

        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config)
        {
            lines(accessor.getEntity(), provider.decodeFromData(accessor).orElse(null)).forEach(tooltip::add);
        }

        @Override
        public Identifier getUid()
        {
            return UID;
        }

        public static List<Component> lines(Entity looked, @Nullable OvergrowthStanding standing)
        {
            var lines = new ArrayList<Component>();
            if (standing != null)
                monstrance(standing, lines);
            var walked = looked.getAttached(ChangelingGraft.GRAFT);
            var dusted = looked.getAttached(Dusted.DUSTED);
            if (walked != null)
                changeling(walked, lines);
            else if (dusted != null)
                lines.add(switch (dusted.phase())
                {
                    case DROWSING, FOLLOWING, LYING -> told("dusted");
                    case WAKING, RISING -> told("waking");
                });
            switch (OvergrowthStanding.partOf(looked))
            {
                case GardenBud bud when bud.fallen(0) <= 0 ->
                {
                    if (bud.grown(0) >= BudPosture.GROWS - BudPosture.FACES)
                        lines.add(told("bud.opens", ChatFormatting.LIGHT_PURPLE));
                    lines.add(told("bud"));
                }
                case SleeperPod pod when pod.sleeper() != null && pod.phase() != SleeperPod.Phase.PARTING ->
                {
                    lines.add(Component.translatable(KEY + "pod." + pod.phase().name().toLowerCase(Locale.ROOT), pod.sleeper().getDisplayName()).withStyle(ChatFormatting.GRAY));
                    lines.add(told("pod.opens"));
                }
                case DaughterFlower flower when flower.withers(0) <= 0 -> lines.add(told("daughter"));
                case RunnerStretch stretch when stretch.tipped() -> lines.add(told("runner"));
                case Espalier tree -> lines.add(told("espalier"));
                case null, default ->
                {
                }
            }
            return lines;
        }

        private static void monstrance(OvergrowthStanding standing, List<Component> lines)
        {
            switch (standing.step())
            {
                case WHOLE ->
                {
                    lines.add(told("whole"));
                    lines.add(Component.translatable(KEY + "takes", shown(standing.founder(), Locus.HABIT), shown(standing.founder(), Locus.SPREAD),
                            shown(standing.founder(), Locus.FEED)).withStyle(ChatFormatting.GRAY));
                }
                case SHUT_IN -> lines.add(told("shut_in", ChatFormatting.RED));
                case WOUND -> lines.add(Component.translatable(KEY + "wound", standing.paid(), standing.cost()).withStyle(ChatFormatting.LIGHT_PURPLE));
                default -> lines.add(told(standing.step().name().toLowerCase(Locale.ROOT)));
            }
        }

        private static void changeling(ChangelingGraft walked, List<Component> lines)
        {
            if (!walked.holds())
            {
                lines.add(told("waking"));
                return;
            }
            lines.add(Component.translatable(KEY + "walked", shown(walked.strain(), Locus.HABIT), shown(walked.strain(), Locus.TEMPER)).withStyle(ChatFormatting.GRAY));
            if (walked.down())
                lines.add(told("down", ChatFormatting.GOLD));
        }

        /** By its name, or left unnamed as in the Herbal. */
        private static Component shown(Genome strain, Locus locus)
        {
            Allele gene = strain.expressed(locus);
            return Component.translatable(ClientHerbal.named(gene) ? gene.nameKey() : "voidheart.herbal.unnamed");
        }

        private static Component told(String key)
        {
            return told(key, ChatFormatting.GRAY);
        }

        private static Component told(String key, ChatFormatting colour)
        {
            return Component.translatable(KEY + key).withStyle(colour);
        }
    }
}
