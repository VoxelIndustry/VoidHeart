package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.ChatFormatting;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A rune put into words for tooltips, with no numbers: "Fiery, as a bolt, searing".
 */
public final class RuneText
{
    /**
     * What a temper takes in return, in tooltips and on the card: a muted amber, apart from the screens' rose for what is lacking and teal for what can act.
     */
    public static final int COST_COLOR = 0xD9955F;

    private static final GlyphRole[] ORDER = {GlyphRole.ELEMENT, GlyphRole.FORM, GlyphRole.TEMPER, GlyphRole.TARGET, GlyphRole.TRIGGER};

    private RuneText()
    {
    }

    public static Component name(Glyph glyph)
    {
        return Component.translatable(glyph.translationKey());
    }

    public static Component phrase(Glyph glyph)
    {
        return Component.translatable(glyph.translationKey() + ".phrase");
    }

    public static Component describe(Rune rune)
    {
        var parts = new ArrayList<Component>();
        for (var role : ORDER)
            rune.of(role).stream().map(Rune.Placement::glyph).sorted(Comparator.naturalOrder()).forEach(glyph -> parts.add(phrase(glyph)));
        MutableComponent line = Component.empty();
        for (int i = 0; i < parts.size(); i++)
        {
            if (i > 0)
                line.append(", ");
            line.append(parts.get(i));
        }
        return line;
    }

    /**
     * A glyph as the Graving Table names it: what it is, its part in a rune, what it does, how heavy it is and what it is graved with, all in words.
     *
     * @param knows which glyphs the reader knows: an element says what it does to blocks and to items only to one who can grave Block or Item beside it
     */
    public static List<Component> glyphTooltip(Glyph glyph, Predicate<Glyph> knows)
    {
        var lines = new ArrayList<Component>();
        lines.add(name(glyph));
        lines.add(Component.translatable(MODID + ".rune.role." + glyph.role().name().toLowerCase(Locale.ROOT)).withStyle(ChatFormatting.DARK_GRAY));
        var does = does(glyph);
        if (does.isEmpty())
            lines.add(phrase(glyph).copy().withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        else
            lines.addAll(does);
        lines.addAll(doesToWorld(glyph, knows));
        int weight = glyph.weight();
        String heft = weight == 0 ? "none" : weight <= 5 ? "light" : weight <= 10 ? "heavy" : "grave";
        lines.add(Component.translatable(MODID + ".rune.weight." + heft).withStyle(ChatFormatting.GRAY));
        var cost = RuneBalance.cost(glyph);
        Component price = switch (cost.payment())
        {
            case ESSENCE -> Component.translatable(MODID + ".rune.price.essence", name(glyph));
            case INK -> Component.translatable(MODID + ".rune.price.ink");
            case SHARD -> Component.translatable(MODID + ".rune.price.shard", Component.translatable(glyph.habit().translationKey()));
            case CORRUPTION -> Component.translatable(MODID + ".rune.price.corruption");
        };
        lines.add(price.copy().withStyle(cost.payment() == RuneBalance.Payment.CORRUPTION ? ChatFormatting.DARK_RED : ChatFormatting.GRAY));
        if (glyph.counterpart() != null)
            lines.add(Component.translatable(MODID + ".rune.profane", name(glyph.counterpart())).withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
        return lines;
    }

    /**
     * What a glyph does, in words: a temper as what it gives and, when it has one, what it costs, any other in one line. Empty for a glyph with no such line,
     * as a form or an addon's trigger, whose phrase says it.
     */
    public static List<Component> does(Glyph glyph)
    {
        String key = glyph.translationKey();
        return switch (glyph.role())
        {
            case ELEMENT -> List.of(Component.translatable(key + ".does").withStyle(ChatFormatting.WHITE));
            case TRIGGER, TARGET -> Language.getInstance().has(key + ".does")
                                    ? List.of(Component.translatable(key + ".does").withStyle(ChatFormatting.WHITE)) : List.of();
            case TEMPER ->
            {
                var lines = new ArrayList<Component>();
                lines.add(Component.translatable(key + ".gives").withStyle(ChatFormatting.DARK_AQUA));
                if (hasCost(glyph))
                    lines.add(Component.translatable(key + ".costs").withColor(COST_COLOR));
                yield lines;
            }
            default -> List.of();
        };
    }

    /** What an element does to blocks and to items, a line for each target known. Empty for the other roles, and for an addon's element, which does nothing there. */
    public static List<Component> doesToWorld(Glyph glyph, Predicate<Glyph> knows)
    {
        if (glyph.role() != GlyphRole.ELEMENT || glyph.kind() == null)
            return List.of();
        return Glyph.of(GlyphRole.TARGET).stream().filter(knows).map(target -> (Component) targetEffect(target, glyph).withStyle(ChatFormatting.GRAY)).toList();
    }

    /** What an element does to the Block or Item a rune names. */
    private static MutableComponent targetEffect(Glyph target, Glyph element)
    {
        return Component.translatable(MODID + ".foretell.target." + target.getSerializedName() + "." + element.ley().getSerializedName());
    }

    /** Whether a temper takes something in return for what it gives, beyond its weight. */
    public static boolean hasCost(Glyph temper)
    {
        return temper != Glyph.WRUNG && temper != Glyph.CLEAR && temper != Glyph.VERDANT;
    }

    /**
     * The strain the local player bears, for tooltips, or 0 when it isn't known yet. Set by the client, which hears it with the research snapshot.
     */
    public static IntSupplier bearable = () -> 0;

    /**
     * How a rune's weight reads, in words: against what its holder bears when that is known, otherwise by how heavy it is alone.
     *
     * @return the last part of a {@code voidheart.rune.heft.} or {@code voidheart.rune.weight.} key, the former starting with "bear_"
     */
    public static String heft(int weight, int bearable)
    {
        if (weight <= 0)
            return "none";
        if (bearable > 0)
        {
            if (weight > bearable)
                return "bear_beyond";
            return weight * RuneBalance.HEFT_ON_YOU_DIVISOR >= bearable * RuneBalance.HEFT_ON_YOU_SHARE ? "bear_on_you" : "bear_easily";
        }
        return weight <= RuneBalance.HEFT_LIGHT ? "light" : weight <= RuneBalance.HEFT_HEAVY ? "heavy" : "grave";
    }

    private static Component heftLine(Rune rune)
    {
        var word = heft(rune.weight(), bearable.getAsInt());
        var key = word.startsWith("bear_") ? MODID + ".rune.heft." + word.substring(5) : MODID + ".rune.weight." + word;
        return Component.translatable(key).withStyle(word.equals("bear_beyond") ? ChatFormatting.DARK_RED : ChatFormatting.GRAY);
    }

    /**
     * The tooltip lines of a slate or what carries one: what the rune says, or that it says nothing yet, and how it weighs on whoever holds it.
     */
    public static void tooltip(Rune rune, RuneCarrier carrier, Consumer<Component> tooltip)
    {
        if (rune.isEmpty())
        {
            tooltip.accept(Component.translatable(MODID + ".rune.blank").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        tooltip.accept(describe(rune).copy().withStyle(ChatFormatting.GRAY));
        tooltip.accept(heftLine(rune));
        if (RuneBalance.corruption(rune) > 0)
            tooltip.accept(Component.translatable(MODID + ".rune.corrupts").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
        if (!RuneGrammar.reads(rune, carrier))
            tooltip.accept(Component.translatable(MODID + ".rune.unread").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }

    /** Whose star a staff answers to, if it was linked to one. */
    public static void starLine(ItemStack staff, Consumer<Component> tooltip)
    {
        var link = staff.get(VoidHeartDataComponents.STAR_LINK);
        if (link != null)
            tooltip.accept(Component.translatable(MODID + ".rune.star", link.name()).withStyle(ChatFormatting.GOLD));
    }
}
