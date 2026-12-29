package net.voxelindustry.voidheart.common.content.rune;

import net.voxelindustry.voidheart.common.content.kleinstar.KleinStarLitany;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;
import static org.assertj.core.api.Assertions.assertThat;

class LitanyLayoutTest
{
    private static final Map<String, Rune> ARRANGEMENTS = Map.ofEntries(
            Map.entry("klein_star", KleinStarLitany.ARRANGEMENT),
            Map.entry("apostles_court", ApostlesCourtLitany.ARRANGEMENT),
            Map.entry("bile", BileLitany.ARRANGEMENT),
            Map.entry("cap_sprouts", CapSproutsLitany.ARRANGEMENT),
            Map.entry("colony_bell", ColonyBellLitany.ARRANGEMENT),
            Map.entry("devouring_bite", DevouringBiteLitany.ARRANGEMENT),
            Map.entry("dragoon_beam", DragoonBeamLitany.ARRANGEMENT),
            Map.entry("funerary_flame", FuneraryFlameLitany.ARRANGEMENT),
            Map.entry("ingrown_ridge", IngrownRidgeLitany.ARRANGEMENT),
            Map.entry("lammergeier_lift", LammergeierLiftLitany.ARRANGEMENT),
            Map.entry("nuncios_blessing", NuncioBlessingLitany.ARRANGEMENT),
            Map.entry("peacock_fan", PeacockFanLitany.ARRANGEMENT),
            Map.entry("pendulum_swing", PendulumSwingLitany.ARRANGEMENT),
            Map.entry("rime_glaze", RimeGlazeLitany.ARRANGEMENT),
            Map.entry("stoker_ram", StokerRamLitany.ARRANGEMENT),
            Map.entry("tallymans_count", TallymansCountLitany.ARRANGEMENT),
            Map.entry("treant_rooting", TreantRootingLitany.ARRANGEMENT),
            Map.entry("worms_gulp", WormsGulpLitany.ARRANGEMENT));

    @Test
    void anEmptySlateOfTheExamplesSizeTakesTheExample()
    {
        ARRANGEMENTS.forEach((name, example) ->
        {
            var plan = LitanyLayout.plan(Litany.of(example), example, Rune.blank(example.slate()));
            assertThat(plan.status()).as(name).isEqualTo(LitanyLayout.Status.READY);
            assertThat(plan.adding()).as(name).containsExactlyElementsOf(example.placements());
        });
    }

    @Test
    void withoutAnExampleTheSolverFindsAnArrangementThatMatches()
    {
        ARRANGEMENTS.forEach((name, example) ->
        {
            var litany = Litany.of(example);
            for (var size : SlateSize.values())
            {
                var plan = LitanyLayout.plan(litany, null, Rune.blank(size));
                if (plan.ready())
                {
                    assertThat(litany.matches(plan.whole())).as(name + " on " + size).isTrue();
                    assertThat(plan.whole().placements()).as(name).allMatch(placement -> Rune.blank(size).refusal(placement.glyph(), placement.x(), placement.y(), placement.rotation()) == null);
                }
                else
                    assertThat(plan.status()).as(name + " on " + size).isEqualTo(LitanyLayout.Status.TOO_SMALL);
            }
            // The example's own size always holds it
            assertThat(LitanyLayout.plan(litany, null, Rune.blank(SlateSize.SUPREME)).ready()).as(name).isTrue();
        });
    }

    @Test
    void aLargerSlateTakesTheExampleInItsCorner()
    {
        var example = KleinStarLitany.ARRANGEMENT;
        var plan = LitanyLayout.plan(Litany.of(example), example, Rune.blank(SlateSize.SUPREME));
        assertThat(plan.adding()).containsExactlyElementsOf(example.placements());
        assertThat(Litany.of(example).matches(plan.whole())).isTrue();
    }

    @Test
    void aSlateTooSmallSaysWhichSizeHoldsIt()
    {
        var example = KleinStarLitany.ARRANGEMENT;
        var plan = LitanyLayout.plan(Litany.of(example), example, Rune.blank(SlateSize.LESSER));
        assertThat(plan.status()).isEqualTo(LitanyLayout.Status.TOO_SMALL);
        assertThat(plan.smallest()).isEqualTo(SlateSize.GREATER);
        assertThat(plan.whole()).isEqualTo(example);
    }

    @Test
    void whatIsAlreadyLaidIsKeptAndTheRestAdded()
    {
        var example = KleinStarLitany.ARRANGEMENT;
        var half = new Rune(SlateSize.GREATER, example.placements().subList(0, 2));
        var plan = LitanyLayout.plan(Litany.of(example), example, half);
        assertThat(plan.adding()).containsExactlyElementsOf(example.placements().subList(2, 4));
    }

    @Test
    void aGlyphLaidElsewhereIsWorkedAround()
    {
        var example = KleinStarLitany.ARRANGEMENT;
        // The Contravoid in the far corner, turned, where the example has it at the origin
        var moved = new Rune(SlateSize.SUPREME, List.of(new Placement(CONTRAVOID, 3, 4, 0)));
        var plan = LitanyLayout.plan(Litany.of(example), example, moved);
        assertThat(plan.ready()).isTrue();
        assertThat(plan.adding()).noneMatch(placement -> placement.glyph() == CONTRAVOID);
        assertThat(Litany.of(example).matches(plan.whole())).isTrue();
    }

    @Test
    void aTriggerIsLeftWhereItLiesAndNeverCovered()
    {
        var example = KleinStarLitany.ARRANGEMENT;
        var withTrigger = new Rune(SlateSize.GREATER, List.of(new Placement(CAST, 0, 3, 0)));
        var plan = LitanyLayout.plan(Litany.of(example), example, withTrigger);
        if (plan.ready())
        {
            assertThat(Litany.of(example).matches(plan.whole())).isTrue();
            assertThat(plan.whole().placements()).contains(new Placement(CAST, 0, 3, 0));
        }
        else
            assertThat(plan.status()).isEqualTo(LitanyLayout.Status.CROWDED);
    }

    @Test
    void aForeignGlyphIsRefused()
    {
        var example = KleinStarLitany.ARRANGEMENT;
        var foreign = new Rune(SlateSize.GREATER, List.of(new Placement(SUFFERING, 0, 0, 0)));
        assertThat(LitanyLayout.plan(Litany.of(example), example, foreign).status()).isEqualTo(LitanyLayout.Status.FOREIGN);
    }

    @Test
    void glyphsLaidApartThatShouldTouchAreNeverReady()
    {
        var example = KleinStarLitany.ARRANGEMENT;
        var litany = Litany.of(example);
        var first = example.placements().stream()
                .filter(placement -> example.placements().stream().anyMatch(other -> other != placement && placement.touches(other))).findFirst().orElseThrow();
        var partner = example.placements().stream().filter(other -> other != first && first.touches(other)).findFirst().orElseThrow();
        var start = new Rune(SlateSize.SUPREME, List.of(first));
        Placement apart = null;
        for (int y = 0; y < SlateSize.SUPREME.grid() && apart == null; y++)
            for (int x = 0; x < SlateSize.SUPREME.grid() && apart == null; x++)
            {
                var candidate = new Placement(partner.glyph(), x, y, partner.rotation());
                if (start.refusal(partner.glyph(), x, y, partner.rotation()) == null && !candidate.touches(first))
                    apart = candidate;
            }
        assertThat(apart).isNotNull();
        var plan = LitanyLayout.plan(litany, example, start.with(apart));
        assertThat(plan.ready()).isFalse();
    }

    @Test
    void aLaidLitanyIsLaid()
    {
        var example = KleinStarLitany.ARRANGEMENT;
        assertThat(LitanyLayout.plan(Litany.of(example), example, example).status()).isEqualTo(LitanyLayout.Status.LAID);
    }
}
