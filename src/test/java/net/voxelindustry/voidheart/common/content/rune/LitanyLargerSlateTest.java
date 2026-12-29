package net.voxelindustry.voidheart.common.content.rune;

import net.voxelindustry.voidheart.common.content.kleinstar.KleinStarLitany;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A litany's arrangement answers on any slate that holds it, not only the size its page shows.
 */
class LitanyLargerSlateTest
{
    private static final Map<String, Rune> EXAMPLES = Map.ofEntries(
            Map.entry("klein_star", KleinStarLitany.ARRANGEMENT),
            Map.entry("funerary_flame", FuneraryFlameLitany.ARRANGEMENT),
            Map.entry("dragoon_beam", DragoonBeamLitany.ARRANGEMENT),
            Map.entry("bile", BileLitany.ARRANGEMENT),
            Map.entry("rime_glaze", RimeGlazeLitany.ARRANGEMENT),
            Map.entry("ingrown_ridge", IngrownRidgeLitany.ARRANGEMENT),
            Map.entry("peacock_fan", PeacockFanLitany.ARRANGEMENT),
            Map.entry("pendulum_swing", PendulumSwingLitany.ARRANGEMENT),
            Map.entry("lammergeier_lift", LammergeierLiftLitany.ARRANGEMENT),
            Map.entry("cap_sprouts", CapSproutsLitany.ARRANGEMENT),
            Map.entry("stoker_ram", StokerRamLitany.ARRANGEMENT),
            Map.entry("treant_rooting", TreantRootingLitany.ARRANGEMENT),
            Map.entry("colony_bell", ColonyBellLitany.ARRANGEMENT),
            Map.entry("devouring_bite", DevouringBiteLitany.ARRANGEMENT),
            Map.entry("tallymans_count", TallymansCountLitany.ARRANGEMENT),
            Map.entry("worms_gulp", WormsGulpLitany.ARRANGEMENT),
            Map.entry("apostles_court", ApostlesCourtLitany.ARRANGEMENT),
            Map.entry("nuncios_blessing", NuncioBlessingLitany.ARRANGEMENT));

    @Test
    void everyArrangementAnswersOnALargerSlate()
    {
        EXAMPLES.forEach((name, example) ->
        {
            var litany = Litany.of(example);
            for (var size : SlateSize.values())
            {
                if (!example.slate().fitsWithin(size))
                    continue;
                int spare = size.grid() - example.slate().grid();
                for (int shift = 0; shift <= spare; shift++)
                {
                    var moved = moved(example, size, shift);
                    assertThat(RuneGrammar.flaws(moved, RuneCarrier.STAFF)).as(name + " on " + size + " shifted " + shift).isEmpty();
                    assertThat(litany.matches(moved)).as(name + " on " + size + " shifted " + shift).isTrue();
                }
                var plan = LitanyLayout.plan(litany, example, Rune.blank(size));
                assertThat(plan.status()).as(name + " planned on " + size).isEqualTo(LitanyLayout.Status.READY);
                assertThat(litany.matches(plan.whole())).as(name + " laid on " + size).isTrue();
            }
        });
    }

    private static Rune moved(Rune rune, SlateSize size, int shift)
    {
        return new Rune(size, rune.placements().stream()
                .map(placement -> new Rune.Placement(placement.glyph(), placement.x() + shift, placement.y() + shift, placement.rotation()))
                .toList());
    }
}
