package net.voxelindustry.voidheart.common.content.rune;

import net.voxelindustry.voidheart.common.content.rune.RuneOutcome.Afflict;
import net.voxelindustry.voidheart.common.content.rune.RuneOutcome.Bless;
import net.voxelindustry.voidheart.common.content.rune.RuneOutcome.Cleanse;
import net.voxelindustry.voidheart.common.content.rune.RuneOutcome.FoldAround;
import net.voxelindustry.voidheart.common.content.rune.RuneOutcome.Heal;
import net.voxelindustry.voidheart.common.content.rune.RuneOutcome.Hold;
import net.voxelindustry.voidheart.common.content.rune.RuneOutcome.Hurt;
import net.voxelindustry.voidheart.common.content.rune.RuneOutcome.Ignite;
import net.voxelindustry.voidheart.common.content.rune.RuneOutcome.Push;
import net.voxelindustry.voidheart.common.content.rune.RuneOutcome.Status;
import net.voxelindustry.voidheart.common.content.rune.RuneOutcome.Then;
import net.voxelindustry.voidheart.common.content.rune.RuneOutcome.Who;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;
import static org.assertj.core.api.Assertions.assertThat;

class RuneOutcomeTest
{
    private static final RuneTempering PLAIN = RuneTempering.PLAIN;

    @Test
    void everyElementFormAndTemperResolves()
    {
        var tempers = Glyph.of(GlyphRole.TEMPER);
        for (var element : Glyph.of(GlyphRole.ELEMENT))
            for (var form : Glyph.of(GlyphRole.FORM))
                for (var temper : tempers)
                    for (boolean inVoid : new boolean[] { false, true })
                    {
                        var cast = RuneEffects.Cast.of(element, form, temper);
                        var tempering = RuneTempering.of(cast, inVoid);
                        for (int link = 0; link < RuneBalance.CHAIN_LINKS; link++)
                            assertThat(RuneOutcome.landing(element, form, tempering, RuneColour.PLAIN, link)).doesNotContainNull();
                        assertThat(RuneOutcome.spread(element, tempering)).doesNotContainNull();
                        assertThat(RuneOutcome.pulse(element, tempering)).doesNotContainNull();
                        var reach = RuneOutcome.reach(cast, tempering);
                        assertThat(reach.links()).isPositive();
                        assertThat(reach.radius()).isLessThanOrEqualTo(Math.max(RuneBalance.WARD_WIDEST, RuneBalance.GULLET_RADIUS * 2));
                    }
    }

    @Test
    void everyHarmingElementDoesSomethingWhereverItLands()
    {
        for (var element : Glyph.of(GlyphRole.ELEMENT))
            for (var form : List.of(TOUCH, BOLT, CHAIN))
                assertThat(RuneOutcome.landing(element, form, PLAIN, RuneColour.PLAIN, 0)).as(element + " " + form).isNotEmpty();
    }

    @Test
    void aFieryBoltPushesBeforeItHurtsThenBurns_onlyIfTheHurtLands()
    {
        // Bound: a refused hurt undoes the push and leaves the creature unlit
        assertThat(RuneOutcome.landing(FIERY, BOLT, PLAIN, RuneColour.PLAIN, 0)).containsExactly(
                new Push(RuneBalance.FIERY_BOLT_KNOCKBACK), new Hurt(RuneBalance.FIERY_BOLT_DAMAGE, Then.NOTHING, 0, true), new Ignite(RuneBalance.FIERY_BURN_SECONDS));
        assertThat(RuneOutcome.landing(FIERY, TOUCH, PLAIN, RuneColour.PLAIN, 0)).containsExactly(new Ignite(RuneBalance.FIERY_BURN_SECONDS));
        assertThat(RuneOutcome.landing(FIERY, BEAM, PLAIN, RuneColour.PLAIN, 0)).as("only the bolt's hurt carries what comes with it")
                .noneMatch(effect -> effect instanceof Hurt hurt && hurt.bound());
    }

    @Test
    void aGulletsFireDoesNotBlowOutWhatItDrewIn()
    {
        assertThat(RuneOutcome.spread(FIERY, PLAIN, true)).noneMatch(Push.class::isInstance);
        assertThat(RuneOutcome.spread(FIERY, PLAIN, false)).anyMatch(Push.class::isInstance);
    }

    @Test
    void aScouredRuneOnlyCleansesOrGives()
    {
        var scoured = RuneTempering.of(Set.of(SCOURED), false);
        for (var element : Glyph.of(GlyphRole.ELEMENT))
            for (var form : Glyph.of(GlyphRole.FORM))
            {
                var effects = RuneOutcome.landing(element, form, scoured, RuneColour.PLAIN, 0);
                assertThat(effects.getFirst()).isEqualTo(new Cleanse());
                assertThat(effects).noneMatch(effect -> effect instanceof Hurt || effect instanceof Ignite || effect instanceof Afflict || effect instanceof Push);
                if (element != OFFERING)
                    assertThat(effects).hasSize(1);
            }
        assertThat(RuneOutcome.spread(FIERY, scoured)).containsExactly(new Cleanse());
        assertThat(RuneOutcome.pulse(OFFERING, scoured)).contains(new Bless(Status.REGENERATION, scoured.ticks(RuneBalance.SHRINE_TICKS), 0));
    }

    @Test
    void offeringGivesByItsForm()
    {
        assertThat(RuneOutcome.landing(OFFERING, TOUCH, PLAIN, RuneColour.PLAIN, 0)).containsExactly(new Heal(RuneBalance.OFFERING_HEAL));
        assertThat(RuneOutcome.landing(OFFERING, BEAM, PLAIN, RuneColour.PLAIN, 0)).isEmpty();
        assertThat(RuneOutcome.spread(OFFERING, PLAIN)).extracting(effect -> ((Bless) effect).status()).containsExactly(Status.SPEED, Status.HASTE);
    }

    @Test
    void hungerKeepsWhatItTakesAndStarvesOnlyPlayers()
    {
        var effects = RuneOutcome.landing(HUNGER, BOLT, PLAIN, RuneColour.PLAIN, 0);
        assertThat(effects).containsExactly(new Hurt(RuneBalance.HUNGER_BOLT_DAMAGE, Then.DEVOUR, 0),
                new Afflict(Status.HUNGER, PLAIN.ticks(RuneBalance.HUNGER_STARVE_TICKS), 1, Who.PLAYER));
    }

    @Test
    void aVoidBoltFoldsAllAroundWhereItStrikes()
    {
        assertThat(RuneOutcome.landing(VOID, BOLT, PLAIN, RuneColour.PLAIN, 0)).containsExactly(new FoldAround());
        assertThat(RuneOutcome.spread(VOID, PLAIN)).isEmpty();
    }

    @Test
    void aVoidChainGathersItsLinks_andAScouredVoidBoltPullsNothing()
    {
        assertThat(RuneOutcome.landing(VOID, CHAIN, PLAIN, RuneColour.PLAIN, 0)).containsExactly(new RuneOutcome.Gather());
        assertThat(RuneOutcome.landing(VOID, TOUCH, PLAIN, RuneColour.PLAIN, 0)).containsExactly(new RuneOutcome.Fold(RuneBalance.FOLD_TICKS));
        var scoured = RuneTempering.of(Set.of(SCOURED), false);
        assertThat(RuneOutcome.reach(RuneEffects.Cast.of(VOID, BOLT), PLAIN).radius()).isPositive();
        assertThat(RuneOutcome.reach(RuneEffects.Cast.of(VOID, BOLT, SCOURED), scoured).radius()).isZero();
        assertThat(RuneOutcome.reach(RuneEffects.Cast.of(VOID, BURST, SCOURED), scoured).radius()).as("its hole still cleanses around it").isPositive();
    }

    @Test
    void aStillnessChainFadesAlongItsLinks()
    {
        var first = (Hold) RuneOutcome.landing(STILLNESS, CHAIN, PLAIN, RuneColour.PLAIN, 0).getFirst();
        var third = (Hold) RuneOutcome.landing(STILLNESS, CHAIN, PLAIN, RuneColour.PLAIN, 2).getFirst();
        assertThat(third.ticks()).isLessThan(first.ticks());
    }

    @Test
    void aContravoidWardSearsOnlyVoidCreatures()
    {
        assertThat(RuneOutcome.pulse(CONTRAVOID, PLAIN)).contains(new Afflict(Status.RADIANT, RuneBalance.WARD_PULSE + 10, 0, Who.VOID_CREATURE));
    }

    @Test
    void shownAppliesTheSinAndTheTempers()
    {
        var searing = RuneTempering.of(Set.of(SEARING), false);
        var wrath = new RuneColour(1.2F, 1.5F, 1);
        var hurt = (Hurt) RuneOutcome.shown(new Hurt(4, Then.NOTHING, 0), wrath, searing);
        assertThat(hurt.base()).isEqualTo(4 * 1.2F * searing.strength());
        var burn = (Ignite) RuneOutcome.shown(new Ignite(5), wrath, searing);
        assertThat(burn.seconds()).isEqualTo(wrath.burnSeconds(searing.seconds(5)) * searing.strength());
        var push = (Push) RuneOutcome.shown(new Push(1), RuneColour.PLAIN, PLAIN);
        assertThat(push.strength()).isEqualTo(1);
    }

    @Test
    void reachStretchesWithDeepAndChainsGainLinks()
    {
        var deep = RuneTempering.of(Set.of(DEEP), true);
        var plainChain = RuneOutcome.reach(RuneEffects.Cast.of(SUFFERING, CHAIN), PLAIN);
        var deepChain = RuneOutcome.reach(RuneEffects.Cast.of(SUFFERING, CHAIN, DEEP), deep);
        assertThat(plainChain.links()).isEqualTo(RuneBalance.CHAIN_LINKS);
        assertThat(deepChain.links()).isGreaterThan(plainChain.links());
        assertThat(deepChain.radius()).isGreaterThan(plainChain.radius());
        // As RuneBolt flies it
        assertThat(RuneOutcome.reach(RuneEffects.Cast.of(FIERY, BOLT, DEEP), deep).reach()).isEqualTo(deep.reach(RuneBalance.BOLT_RANGE))
                .isGreaterThan(RuneBalance.BOLT_RANGE);
        assertThat(RuneOutcome.reach(RuneEffects.Cast.of(FIERY, WARD), PLAIN).lasts()).isEqualTo(RuneBalance.WARD_TICKS);
        assertThat(RuneOutcome.reach(RuneEffects.Cast.of(VOID, BURST), PLAIN).lasts()).isEqualTo(RuneBalance.HOLE_TICKS);
        assertThat(RuneOutcome.reach(RuneEffects.Cast.of(FIERY, BURST, STILL), RuneTempering.of(Set.of(STILL), false)).waits())
                .isEqualTo(RuneBalance.STILL_WAIT_TICKS);
    }

    @Test
    void everyStatusIsUsedSomewhere()
    {
        var used = EnumSet.noneOf(Status.class);
        for (var element : Glyph.of(GlyphRole.ELEMENT))
        {
            for (var form : Glyph.of(GlyphRole.FORM))
                collect(RuneOutcome.landing(element, form, PLAIN, RuneColour.PLAIN, 0), used);
            collect(RuneOutcome.spread(element, PLAIN), used);
            collect(RuneOutcome.pulse(element, PLAIN), used);
        }
        assertThat(used).containsExactlyInAnyOrder(Status.values());
    }

    private static void collect(List<RuneOutcome.Effect> effects, Set<Status> used)
    {
        for (var effect : effects)
            switch (effect)
            {
                case Afflict afflict -> used.add(afflict.status());
                case Hold hold -> used.add(hold.status());
                case Bless bless -> used.add(bless.status());
                default ->
                {
                }
            }
    }
}
