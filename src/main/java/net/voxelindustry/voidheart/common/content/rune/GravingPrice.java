package net.voxelindustry.voidheart.common.content.rune;

import net.voxelindustry.voidheart.common.content.rune.complex.ComplexDesign;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What several glyphs cost laid together, summed as the Graving Table would take them one after another: ink, the essence of each element, a shard of each
 * temper's habit, listed under the first temper of that habit, and corruption. A whole complex also takes the slate of each of its runes, with the memoriam and ink that remember it.
 */
public record GravingPrice(Map<SlateSize, Integer> slates, int memoriam, int ink, Map<Glyph, Integer> essence, Map<Glyph, Integer> shards, int corruption)
{
    public static GravingPrice of(List<Rune.Placement> glyphs)
    {
        int ink = 0;
        int corruption = 0;
        var essence = new LinkedHashMap<Glyph, Integer>();
        var shards = new LinkedHashMap<Glyph, Integer>();
        for (var placement : glyphs)
        {
            var glyph = placement.glyph();
            var cost = RuneBalance.cost(glyph);
            switch (cost.payment())
            {
                case INK -> ink += cost.amount();
                case ESSENCE -> essence.merge(glyph, cost.amount(), Integer::sum);
                // Tempers of one habit, as an addon's may share one of the mod's own, are paid from the same shards, so they are counted as one
                case SHARD -> shards.merge(shards.keySet().stream().filter(temper -> temper.habit() == glyph.habit()).findFirst().orElse(glyph), cost.amount(),
                        Integer::sum);
                case CORRUPTION -> corruption += cost.amount();
            }
        }
        return new GravingPrice(Map.of(), 0, ink, essence, shards, corruption);
    }

    /** What setting every rune of the design into a blank tablet costs, blank slates included. Edges are free to draw. */
    public static GravingPrice of(ComplexDesign design)
    {
        var glyphs = new ArrayList<Rune.Placement>();
        var slates = new EnumMap<SlateSize, Integer>(SlateSize.class);
        for (var rune : design.nodes())
        {
            glyphs.addAll(rune.placements());
            slates.merge(rune.slate(), 1, Integer::sum);
        }
        var graved = of(glyphs);
        return new GravingPrice(slates, design.size() * RuneBalance.TABLET_NODE_MEMORIAM, graved.ink() + design.size() * RuneBalance.TABLET_NODE_INK,
                graved.essence(), graved.shards(), graved.corruption());
    }
}
