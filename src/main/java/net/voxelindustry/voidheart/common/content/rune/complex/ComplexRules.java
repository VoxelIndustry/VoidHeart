package net.voxelindustry.voidheart.common.content.rune.complex;

import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneGrammar;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Whether a Graven Tablet's complex may be laid, apart from the world and the price: how many nodes the player's research lets a complex hold, every node
 * reading as a rune of a complex, all of them joined, each able to wake, and the whole within the strain its layer bears.
 */
public final class ComplexRules
{
    /** The research that lets a complex hold more nodes, each step with every research it needs and the nodes it allows. */
    public static final List<Step> SIZES = List.of(
            new Step(List.of(research("woven_runes")), 4),
            new Step(List.of(research("knotted_runes")), 8),
            // The widest slates teach a hand to hold wider complexes too
            new Step(List.of(research("knotted_runes"), research("supreme_glyphs")), 12));

    /** The most nodes a tablet ever holds, whatever is researched. */
    public static final int MOST_NODES = 12;

    public record Step(List<Identifier> research, int nodes)
    {
    }

    public enum Kind
    {
        EMPTY,
        TOO_MANY,
        UNREAD,
        LOOSE,
        UNWOKEN,
        STRANDED,
        HEAVY
    }

    /**
     * @param node the node at fault, or -1 when it is the whole complex
     */
    public record Flaw(Kind kind, int node)
    {
        public String key()
        {
            return kind.name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private ComplexRules()
    {
    }

    private static Identifier research(String path)
    {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }

    /**
     * How many nodes a complex may hold for someone who finished these researches: one, as a face rune is, until the first of {@link #SIZES}.
     */
    public static int largest(Predicate<Identifier> completed)
    {
        int largest = 1;
        for (var step : SIZES)
            if (step.research().stream().allMatch(completed))
                largest = Math.max(largest, step.nodes());
        return largest;
    }

    /**
     * The first reason the design can't be laid, or null when it can.
     *
     * @param largest  the most nodes the player may lay, from {@link #largest}
     * @param bearable the strain the player bears
     */
    public static @Nullable Flaw flaw(ComplexDesign design, int largest, int bearable)
    {
        if (design.isEmpty())
            return new Flaw(Kind.EMPTY, -1);
        if (design.size() > largest)
            return new Flaw(Kind.TOO_MANY, -1);
        for (int node = 0; node < design.size(); node++)
            if (!RuneGrammar.reads(design.nodes().get(node), RuneCarrier.COMPLEX_NODE))
                return new Flaw(Kind.UNREAD, node);
        if (!design.connected())
            return new Flaw(Kind.LOOSE, -1);
        // An answering rune wakes only if a chain of edges leads to it from one with a trigger of its own, never from a ring of answering runes alone, and a
        // Concord rune only once every rune upstream of it can act without it, since it waits to hear from them all
        var woken = new HashSet<Integer>();
        for (boolean grew = true; grew; )
        {
            grew = false;
            for (int node = 0; node < design.size(); node++)
            {
                var rune = design.nodes().get(node);
                var upstream = design.upstream(node);
                boolean wakes = !answering(rune) || (trigger(rune) == Glyph.CONCORD ? !upstream.isEmpty() && woken.containsAll(upstream)
                                                                                   : upstream.stream().anyMatch(woken::contains));
                if (wakes && woken.add(node))
                    grew = true;
            }
        }
        for (int node = 0; node < design.size(); node++)
        {
            var rune = design.nodes().get(node);
            if (answering(rune) && !woken.contains(node))
                return new Flaw(Kind.UNWOKEN, node);
            // A rune with a trigger of its own pays no mind to what reaches it, so only an edge out tells it where to carry; an answering one carries what
            // reaches it to its own place
            if (carries(rune) && !answering(rune) && design.downstream(node).isEmpty())
                return new Flaw(Kind.STRANDED, node);
        }
        if (design.weight() > bearable)
            return new Flaw(Kind.HEAVY, -1);
        return null;
    }

    /**
     * The trigger a node answers: its own trigger glyph, or Answer when it has none.
     */
    public static Glyph trigger(Rune rune)
    {
        return rune.single(GlyphRole.TRIGGER).orElse(Glyph.ANSWER);
    }

    /**
     * Whether a node wakes only when the runes upstream of it act.
     */
    public static boolean answering(Rune rune)
    {
        var trigger = trigger(rune);
        return trigger == Glyph.ANSWER || trigger == Glyph.CONCORD;
    }

    /**
     * Whether a node moves what it acts on from one place to another, Suffering or Void on blocks or items, which needs an edge to say where.
     */
    public static boolean carries(Rune rune)
    {
        var element = rune.single(GlyphRole.ELEMENT).orElse(null);
        return rune.single(GlyphRole.TARGET).isPresent() && (element == Glyph.SUFFERING || element == Glyph.VOID);
    }
}
