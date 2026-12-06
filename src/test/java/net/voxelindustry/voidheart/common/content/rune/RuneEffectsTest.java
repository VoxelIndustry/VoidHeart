package net.voxelindustry.voidheart.common.content.rune;

import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import net.voxelindustry.voidheart.common.content.rune.RuneEffects.Cast;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;
import static org.assertj.core.api.Assertions.assertThat;

class RuneEffectsTest
{
    private static Rune rune(SlateSize slate, Placement... placements)
    {
        return new Rune(slate, List.of(placements));
    }

    private static Rune rune(Placement... placements)
    {
        return rune(SlateSize.LESSER, placements);
    }

    @Test
    void aBeamSparesWhatStandsCloseBehindTheWallThatStoppedIt()
    {
        // Stopped by a wall a tenth of a block out, it must not reach a creature just past it, though its width reaches back over the start
        var behind = new AABB(0.3, 0, -0.3, 0.9, 1.8, 0.3);
        assertThat(RuneCasting.crosses(behind, 0.4, new Vec3(0, 1, 0), new Vec3(0.1, 1, 0))).isFalse();
        // In open air the same creature, hugging the caster, is struck
        assertThat(RuneCasting.crosses(behind, 0.4, new Vec3(0, 1, 0), new Vec3(10, 1, 0))).isTrue();
        // One the beam starts inside is struck, as the Dragoon's head inside a foe
        assertThat(RuneCasting.crosses(new AABB(-0.3, 0, -0.3, 0.3, 1.8, 0.3), 0.4, new Vec3(0, 1, 0), new Vec3(0.1, 1, 0))).isTrue();
        // Nor does it reach one off to the side, past its width
        assertThat(RuneCasting.crosses(new AABB(2, 0, 2, 2.6, 1.8, 2.6), 0.4, new Vec3(0, 1, 0), new Vec3(10, 1, 0))).isFalse();
    }

    @Test
    void onlyFormsThatStrikeDealDamageOnLanding()
    {
        assertThat(Cast.of(FIERY, BOLT).damagesOnLanding()).isTrue();
        assertThat(Cast.of(FIERY, BURST).damagesOnLanding()).isTrue();
        assertThat(Cast.of(FIERY, CHAIN).damagesOnLanding()).isTrue();
        assertThat(Cast.of(SUFFERING, BOLT).damagesOnLanding()).isTrue();
        assertThat(Cast.of(SUFFERING, BEAM).damagesOnLanding()).isTrue();
        assertThat(Cast.of(FIERY, TOUCH).damagesOnLanding()).as("a Fiery Touch only sets alight").isFalse();
        assertThat(Cast.of(FIERY, WARD).damagesOnLanding()).as("a Fiery Ward's field burns later").isFalse();
        assertThat(Cast.of(SUFFERING, BURST).damagesOnLanding()).as("a Suffering Burst bleeds and feeds").isFalse();
        assertThat(Cast.of(SUFFERING, WARD).damagesOnLanding()).isFalse();
        assertThat(Cast.of(STILLNESS, BOLT).damagesOnLanding()).isFalse();
        assertThat(Cast.of(OFFERING, BURST).damagesOnLanding()).isFalse();
    }

    @Test
    void elementAndFormNameTheCast()
    {
        assertThat(RuneEffects.resolve(rune(new Placement(FIERY, 0, 0, 0), new Placement(TOUCH, 0, 2, 0)), RuneCarrier.STAFF)).isEqualTo(Cast.of(FIERY, TOUCH));
        assertThat(RuneEffects.resolve(rune(new Placement(FIERY, 0, 0, 0), new Placement(BOLT, 0, 2, 0)), RuneCarrier.STAFF)).isEqualTo(Cast.of(FIERY, BOLT));
        assertThat(RuneEffects.resolve(rune(new Placement(STILLNESS, 0, 0, 0), new Placement(TOUCH, 2, 0, 0)), RuneCarrier.STAFF)).isEqualTo(Cast.of(STILLNESS, TOUCH));
    }

    @Test
    void everyElementAnswersInEveryForm()
    {
        for (var element : Glyph.of(GlyphRole.ELEMENT))
            for (var form : Glyph.of(GlyphRole.FORM))
            {
                // A Supreme slate fits any element over any form, the element on top
                var rune = rune(SlateSize.SUPREME, new Placement(element, 0, 0, 0), new Placement(form, 0, 3, 0));
                assertThat(RuneEffects.resolve(rune, RuneCarrier.STAFF)).as("%s %s", element, form).isEqualTo(Cast.of(element, form));
            }
    }

    @Test
    void theCastCarriesItsTempers()
    {
        var tempered = rune(new Placement(FIERY, 0, 0, 0), new Placement(TOUCH, 2, 0, 0), new Placement(SEARING, 0, 1, 0));
        var cast = RuneEffects.resolve(tempered, RuneCarrier.STAFF);
        assertThat(cast).isEqualTo(Cast.of(FIERY, TOUCH, SEARING));
        assertThat(cast.tempered(SEARING)).isTrue();
        assertThat(cast.tempered(STILL)).isFalse();
    }

    @Test
    void aRuneThatDoesNotReadCastsNothing()
    {
        assertThat(RuneEffects.resolve(rune(new Placement(FIERY, 0, 0, 0)), RuneCarrier.STAFF)).isNull();
        // A weapon needs a trigger the staff does not
        assertThat(RuneEffects.resolve(rune(new Placement(FIERY, 0, 0, 0), new Placement(TOUCH, 2, 0, 0)), RuneCarrier.WEAPON)).isNull();
    }

    @Test
    void aRuneNamingATargetWaitsToBeLaidInTheWorld()
    {
        var targeted = rune(SlateSize.GREATER, new Placement(FIERY, 0, 0, 0), new Placement(TOUCH, 2, 0, 0), new Placement(BLOCK, 0, 2, 0));
        assertThat(RuneGrammar.reads(targeted, RuneCarrier.STAFF)).isTrue();
        assertThat(RuneEffects.resolve(targeted, RuneCarrier.STAFF)).isNull();
    }

    @Test
    void onlyBoltsFlyAndOnlyBurstsWardsAndGulletsSpread()
    {
        for (var form : Glyph.of(GlyphRole.FORM))
        {
            var cast = Cast.of(FIERY, form);
            assertThat(cast.flies()).isEqualTo(form == BOLT);
            assertThat(cast.spreads()).isEqualTo(form == BURST || form == WARD || form == GULLET);
        }
    }

    @Test
    void theElementsFallInThreeOpposedPairs()
    {
        assertThat(RuneEffects.opposed(FIERY)).isEqualTo(STILLNESS);
        assertThat(RuneEffects.opposed(SUFFERING)).isEqualTo(OFFERING);
        assertThat(RuneEffects.opposed(CONTRAVOID)).isEqualTo(VOID);
        for (var element : Glyph.of(GlyphRole.ELEMENT))
        {
            if (element.profane())
                continue;
            assertThat(RuneEffects.opposed(RuneEffects.opposed(element))).isEqualTo(element);
            assertThat(RuneEffects.quenches(element, RuneEffects.opposed(element))).isTrue();
            assertThat(RuneEffects.quenches(element, element)).isFalse();
        }
        assertThat(RuneEffects.quenches(FIERY, SUFFERING)).isFalse();
        assertThat(RuneEffects.quenches(FIERY, TOUCH)).isFalse();
    }

    @Test
    void hungerStandsOutsideTheOpposedPairs()
    {
        assertThat(RuneEffects.opposed(HUNGER)).isNull();
        for (var element : Glyph.of(GlyphRole.ELEMENT))
        {
            assertThat(RuneEffects.quenches(HUNGER, element)).as("Hunger quenching %s", element).isFalse();
            assertThat(RuneEffects.quenches(element, HUNGER)).as("%s quenching Hunger", element).isFalse();
        }
    }

    @Test
    void hungerNeverReachesBlocksOrItems()
    {
        var onCreatures = rune(SlateSize.GREATER, new Placement(HUNGER, 0, 0, 0), new Placement(TOUCH, 3, 0, 0), new Placement(TREAD, 3, 2, 0));
        assertThat(RuneEffects.resolveLaid(onCreatures, RuneCarrier.FACE)).isEqualTo(Cast.of(HUNGER, TOUCH));
        var onBlocks = rune(SlateSize.GREATER, new Placement(HUNGER, 0, 0, 0), new Placement(TOUCH, 3, 0, 0), new Placement(TREAD, 3, 2, 0),
                new Placement(BLOCK, 0, 3, 0));
        assertThat(RuneGrammar.reads(onBlocks, RuneCarrier.FACE)).isTrue();
        assertThat(RuneEffects.resolveLaid(onBlocks, RuneCarrier.FACE)).isNull();
    }

    @Test
    void aSpreadingRuneHarmsItsUserUnlessClear()
    {
        var burst = Cast.of(FIERY, BURST);
        assertThat(RuneEffects.reaches(burst, false, true, true)).isTrue();
        assertThat(RuneEffects.reaches(burst, false, false, true)).isTrue();
        assertThat(RuneEffects.reaches(burst, false, false, false)).isTrue();
        // Clear spares the user and their allies, and still reaches foes
        assertThat(RuneEffects.reaches(burst, true, true, true)).isFalse();
        assertThat(RuneEffects.reaches(burst, true, false, true)).isFalse();
        assertThat(RuneEffects.reaches(burst, true, false, false)).isTrue();
        // A rune that reaches never turns back on its user
        assertThat(RuneEffects.reaches(Cast.of(FIERY, BEAM), false, true, true)).isFalse();
    }

    @Test
    void anOfferingNeverGivesToItsUser()
    {
        for (var form : Glyph.of(GlyphRole.FORM))
        {
            assertThat(RuneEffects.reaches(Cast.of(OFFERING, form), false, true, true)).isFalse();
            assertThat(RuneEffects.reaches(Cast.of(OFFERING, form), true, true, true)).isFalse();
        }
        // Clear, it gives only to allies
        assertThat(RuneEffects.reaches(Cast.of(OFFERING, WARD), true, false, true)).isTrue();
        assertThat(RuneEffects.reaches(Cast.of(OFFERING, WARD), true, false, false)).isFalse();
        assertThat(RuneEffects.reaches(Cast.of(OFFERING, WARD), false, false, false)).isTrue();
    }

    @Test
    void tempersAreASetNotAnOrder()
    {
        assertThat(new Cast(FIERY, TOUCH, Set.of(SEARING, DEEP))).isEqualTo(Cast.of(FIERY, TOUCH, DEEP, SEARING));
    }
}
