package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A rune put into words for tooltips, with no numbers: "Fiery, as a bolt, searing".
 */
public final class RuneText
{
    private static final GlyphRole[] ORDER = {GlyphRole.ELEMENT, GlyphRole.FORM, GlyphRole.TEMPER, GlyphRole.TARGET, GlyphRole.TRIGGER};

    private RuneText()
    {
    }

    public static Component name(Glyph glyph)
    {
        return Component.translatable(MODID + ".glyph." + glyph.getSerializedName());
    }

    public static Component phrase(Glyph glyph)
    {
        return Component.translatable(MODID + ".glyph." + glyph.getSerializedName() + ".phrase");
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
     * The tooltip lines of a slate or what carries one: what the rune says, or that it says nothing yet.
     */
    public static void tooltip(Rune rune, RuneCarrier carrier, Consumer<Component> tooltip)
    {
        if (rune.isEmpty())
        {
            tooltip.accept(Component.translatable(MODID + ".rune.blank").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        tooltip.accept(describe(rune).copy().withStyle(ChatFormatting.GRAY));
        if (!RuneGrammar.reads(rune, carrier))
            tooltip.accept(Component.translatable(MODID + ".rune.unread").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
