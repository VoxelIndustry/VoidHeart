package net.voxelindustry.voidheart.common.content.shores.tomb;

import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;

import java.util.List;
import java.util.SplittableRandom;

/**
 * The rune an Unraised husk carries on its slate, the last it graved before it lay down: one of the harming elements over a form that reaches from afar,
 * on a greater slate, picked from its chamber's seed. Pure.
 */
public final class TombRunes
{
    static final List<Glyph> ELEMENTS = List.of(Glyph.FIERY, Glyph.STILLNESS, Glyph.SUFFERING, Glyph.VOID);
    static final List<Glyph> FORMS    = List.of(Glyph.BOLT, Glyph.BOLT, Glyph.BEAM, Glyph.CHAIN);

    private TombRunes()
    {
    }

    /** The rune of a chamber's husk, the element laid over its form. */
    public static Rune of(long seed)
    {
        var random = new SplittableRandom(seed);
        var element = ELEMENTS.get(random.nextInt(ELEMENTS.size()));
        var form = FORMS.get(random.nextInt(FORMS.size()));
        return new Rune(SlateSize.GREATER, List.of(new Placement(element, 0, 0, 0), new Placement(form, 0, 2, 0)));
    }
}
