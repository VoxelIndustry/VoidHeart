package net.voxelindustry.voidheart.client.glebe;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.voxelindustry.voidheart.client.ResearchUnlocks;
import net.voxelindustry.voidheart.client.screen.HerbalScreen;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeStudies;
import net.voxelindustry.voidheart.common.content.glebe.Harmony;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Herbal;
import net.voxelindustry.voidheart.common.content.glebe.herbal.HerbalItem;
import net.voxelindustry.voidheart.common.content.glebe.herbal.HerbalPayloads;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Lookalikes;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The client's copy of its player's {@link Herbal} and of each covenant mate's, kept up as the server writes in them, read as one, and what they and their
 * covenant call each strain.
 */
public final class ClientHerbal
{
    private static Herbal own = new Herbal();
    private static final Map<UUID, Herbal> mates = new LinkedHashMap<>();
    private static Map<UUID, String> mateNames = Map.of();
    private static Herbal together = own;
    private static int togetherAt = -1;
    /** Read by the integrated server's thread too, as it asks a scion's name. */
    private static volatile Map<Genome, String> names = Map.of();
    private static int revision;
    private static Lookalikes lookalikes = Lookalikes.NONE;
    private static int lookalikesAt = -1;
    private static final Map<Locus, List<Allele>> genes = new EnumMap<>(Locus.class);
    private static int genesAt = -1;

    private ClientHerbal()
    {
    }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(HerbalPayloads.Written.TYPE, (written, context) ->
        {
            own.read(written.page());
            revision++;
        });
        ClientPlayNetworking.registerGlobalReceiver(HerbalPayloads.Mates.TYPE, (sent, context) ->
        {
            mateNames = sent.names();
            mates.keySet().retainAll(mateNames.keySet());
            revision++;
        });
        ClientPlayNetworking.registerGlobalReceiver(HerbalPayloads.MateWritten.TYPE, (written, context) ->
        {
            mates.computeIfAbsent(written.mate(), any -> new Herbal()).read(written.page());
            revision++;
        });
        ClientPlayNetworking.registerGlobalReceiver(HerbalPayloads.Names.TYPE, (sent, context) ->
        {
            names = Map.copyOf(sent.names());
            revision++;
        });
        ScionItem.strainNames = strain -> names.get(strain);
        ScionItem.harmonyLines = ClientHerbal::harmonyLines;
        HerbalItem.open = () -> Minecraft.getInstance().gui.setScreen(new HerbalScreen(null));
    }

    public static void clear()
    {
        own = new Herbal();
        mates.clear();
        mateNames = Map.of();
        names = Map.of();
        revision++;
        HerbalScreen.close();
    }

    /** The player's Herbal and their mates', read as one. */
    public static Herbal get()
    {
        if (togetherAt != revision)
        {
            together = mates.isEmpty() ? own : Herbal.together(own, mates.values());
            togetherAt = revision;
        }
        return together;
    }

    /** The mate who grew a strain the player never did, or null for one of the player's own or nobody's. */
    public static @Nullable Component grower(Genome strain)
    {
        return own.grown().containsKey(strain) ? null : mateWith(herbal -> herbal.grown().containsKey(strain));
    }

    /** The mate who met a gene the player never did, or null for one the player met or nobody has. */
    public static @Nullable Component meeter(Allele gene)
    {
        return own.met().containsKey(gene) ? null : mateWith(herbal -> herbal.met().containsKey(gene));
    }

    private static @Nullable Component mateWith(Predicate<Herbal> written)
    {
        for (var mate : mates.entrySet())
        {
            if (!written.test(mate.getValue()))
                continue;
            // The server may never have learned the name of one long gone
            var name = mateNames.getOrDefault(mate.getKey(), "");
            return name.isBlank() ? Component.translatable(MODID + ".herbal.a_mate") : Component.literal(name);
        }
        return null;
    }

    /** Counts what the server has written since the game started, so a screen knows to lay itself out again. */
    public static int revision()
    {
        return revision;
    }

    /** What tells apart the strains grown that read the same, worked out again once something was written. */
    public static Lookalikes lookalikes()
    {
        if (lookalikesAt != revision)
        {
            // The player's own first, so a mate's strain never changes the number of one of theirs
            var grown = new LinkedHashSet<>(own.grown().keySet());
            mates.values().forEach(mate -> grown.addAll(mate.grown().keySet()));
            lookalikes = Lookalikes.of(grown);
            lookalikesAt = revision;
        }
        return lookalikes;
    }

    /** The genes of a locus the Herbal has a place for, worked out again once something was written. */
    public static List<Allele> genes(Locus locus)
    {
        if (genesAt != revision)
        {
            genes.clear();
            genesAt = revision;
        }
        return genes.computeIfAbsent(locus, any -> get().genes(locus));
    }

    /** Whether a gene goes by a name yet: one breeding never gives has none until a strain is seen to bear it, but for Barren, which its mutagen names. */
    public static boolean named(Allele gene)
    {
        return gene.bred || gene == Allele.BARREN || get().met().containsKey(gene);
    }

    public static @Nullable String nameOf(Genome strain)
    {
        return names.get(strain);
    }

    /** What a scion tells of the harmonies its strain's genes make: each one found, and that there is another where there is. */
    private static List<Component> harmonyLines(Genome strain)
    {
        var lines = new ArrayList<Component>();
        if (!seesHidden())
            return lines;
        boolean unfound = false;
        for (var chord : Harmony.of(strain))
        {
            if (get().found().contains(chord))
                lines.add(Component.translatable(MODID + ".scion.harmony", Component.translatable(chord.harmony().nameKey()), Component.translatable(chord.lineKey()))
                        .withStyle(ChatFormatting.GOLD));
            else
                unfound = true;
        }
        if (unfound)
            lines.add(Component.translatable(MODID + ".scion.harmony.unfound").withStyle(ChatFormatting.DARK_GRAY));
        return lines;
    }

    public static boolean seesHidden()
    {
        return ResearchUnlocks.knows(GlebeContent.HIDDEN_SEED);
    }

    public static boolean knowsBowers()
    {
        return ResearchUnlocks.knows(GlebeStudies.THE_BOWER);
    }

    public static void rename(Genome strain, String name)
    {
        ClientPlayNetworking.send(new HerbalPayloads.Rename(strain, name));
    }
}
