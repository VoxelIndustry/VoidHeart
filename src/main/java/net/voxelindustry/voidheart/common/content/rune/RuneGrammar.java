package net.voxelindustry.voidheart.common.content.rune;

import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

/**
 * Whether a slate reads as a rune on a carrier: one element, one form, at most one target, a trigger the carrier offers unless it has a default, each temper at most
 * once and touching the element or the form it tempers, and every glyph inside a slate the carrier can take.
 */
public final class RuneGrammar
{
    public enum Flaw
    {
        NO_ELEMENT,
        SECOND_ELEMENT,
        NO_FORM,
        SECOND_FORM,
        NO_TRIGGER,
        SECOND_TRIGGER,
        FOREIGN_TRIGGER,
        SECOND_TARGET,
        REPEATED_TEMPER,
        LOOSE_TEMPER,
        SLATE_TOO_LARGE,
        OUTSIDE_SLATE,
        OVERLAPPING
    }

    private RuneGrammar()
    {
    }

    public static boolean reads(Rune rune, RuneCarrier carrier)
    {
        return flaws(rune, carrier).isEmpty();
    }

    public static Set<Flaw> flaws(Rune rune, RuneCarrier carrier)
    {
        var flaws = EnumSet.noneOf(Flaw.class);

        if (!rune.slate().fitsWithin(carrier.largest()))
            flaws.add(Flaw.SLATE_TOO_LARGE);
        checkLayout(rune, flaws);

        var elements = rune.of(GlyphRole.ELEMENT);
        if (elements.isEmpty())
            flaws.add(Flaw.NO_ELEMENT);
        else if (elements.size() > 1)
            flaws.add(Flaw.SECOND_ELEMENT);

        var forms = rune.of(GlyphRole.FORM);
        if (forms.isEmpty())
            flaws.add(Flaw.NO_FORM);
        else if (forms.size() > 1)
            flaws.add(Flaw.SECOND_FORM);

        var triggers = rune.of(GlyphRole.TRIGGER);
        if (triggers.isEmpty() && carrier.defaultTrigger() == null)
            flaws.add(Flaw.NO_TRIGGER);
        else if (triggers.size() > 1)
            flaws.add(Flaw.SECOND_TRIGGER);
        if (triggers.stream().anyMatch(trigger -> !carrier.triggers().contains(trigger.glyph())))
            flaws.add(Flaw.FOREIGN_TRIGGER);

        if (rune.of(GlyphRole.TARGET).size() > 1)
            flaws.add(Flaw.SECOND_TARGET);

        var seen = new java.util.TreeSet<Glyph>();
        var tempered = new HashSet<Placement>(elements);
        tempered.addAll(forms);
        for (var temper : rune.of(GlyphRole.TEMPER))
        {
            if (!seen.add(temper.glyph()))
                flaws.add(Flaw.REPEATED_TEMPER);
            if (tempered.stream().noneMatch(temper::touches))
                flaws.add(Flaw.LOOSE_TEMPER);
        }
        return flaws;
    }

    private static void checkLayout(Rune rune, Set<Flaw> flaws)
    {
        var laid = Rune.blank(rune.slate());
        for (var placement : rune.placements())
        {
            var refusal = laid.refusal(placement.glyph(), placement.x(), placement.y(), placement.rotation());
            if (refusal == Rune.Refusal.OUTSIDE)
                flaws.add(Flaw.OUTSIDE_SLATE);
            else if (refusal == Rune.Refusal.OVERLAPS)
                flaws.add(Flaw.OVERLAPPING);
            laid = laid.with(placement);
        }
    }
}
