package net.voxelindustry.voidheart.common.content.glebe;

import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static org.assertj.core.api.Assertions.assertThat;

/** What a pot takes from a head, and which of a player's pots may stand. */
class PottedCuttingTest
{
    private static final Genome STRAIN = Genome.pure(STALK, RUNNER, LIGHT, ARMED, THORNED, YIELDS, FIXED);
    /** The same to look at and to be struck by: only how it spreads differs. */
    private static final Genome SPREADS_OTHERWISE = Genome.pure(STALK, SPORE, LIGHT, ARMED, THORNED, YIELDS, FIXED);
    private static final Genome OTHER_TEMPER = Genome.pure(STALK, RUNNER, LIGHT, ARMED, SNARING, YIELDS, FIXED);
    private static final Genome OTHER_FEED = Genome.pure(STALK, RUNNER, CARRION, ARMED, THORNED, YIELDS, FIXED);

    @Test
    void headsFillAPotAFewStrikesEach()
    {
        PottedCutting held = null;
        for (int heads = 1; heads * GlebeBalance.POT_STRIKES_PER_HEAD <= GlebeBalance.POT_STRIKES; heads++)
        {
            assertThat(PottedCutting.refusal(held, STRAIN, false)).isNull();
            held = PottedCutting.taking(held, STRAIN, false);
            assertThat(held.strikes()).isEqualTo(heads * GlebeBalance.POT_STRIKES_PER_HEAD);
        }
        assertThat(held.full()).isTrue();
        assertThat(PottedCutting.refusal(held, STRAIN, false)).isEqualTo(PottedCutting.Refusal.FULL);
    }

    @Test
    void aGreatHeadFillsItAtOnceAndReplacesLesserStrikes()
    {
        var great = PottedCutting.taking(null, STRAIN, true);
        assertThat(great.full()).isTrue();
        assertThat(great.strike()).isEqualTo(new HeadStrike(STALK, THORNED, true));

        var lesser = PottedCutting.taking(null, STRAIN, false);
        assertThat(PottedCutting.refusal(lesser, STRAIN, true)).isNull();
        assertThat(PottedCutting.taking(lesser, STRAIN, true)).isEqualTo(great);
        assertThat(PottedCutting.refusal(great.changed(-1), STRAIN, false)).isEqualTo(PottedCutting.Refusal.GREATER);
        assertThat(PottedCutting.refusal(great.changed(-1), STRAIN, true)).isNull();
    }

    @Test
    void strikesOfTwoStrainsNeverMix()
    {
        var held = PottedCutting.taking(null, STRAIN, false);
        assertThat(PottedCutting.refusal(held, SPREADS_OTHERWISE, false)).isNull();
        assertThat(PottedCutting.refusal(held, OTHER_TEMPER, false)).isEqualTo(PottedCutting.Refusal.OTHER_STRAIN);
        assertThat(PottedCutting.refusal(held, OTHER_FEED, false)).isEqualTo(PottedCutting.Refusal.OTHER_STRAIN);
        // Nothing is left of it to mix once it is spent
        assertThat(PottedCutting.refusal(held.emptied(), OTHER_TEMPER, false)).isNull();
        assertThat(PottedCutting.taking(held.emptied(), OTHER_TEMPER, false)).isEqualTo(new PottedCutting(OTHER_TEMPER, GlebeBalance.POT_STRIKES_PER_HEAD, false));
    }

    @Test
    void strikesNeverPassWhatItHoldsNorFallBelowNone()
    {
        var full = new PottedCutting(STRAIN, GlebeBalance.POT_STRIKES, false);
        assertThat(full.changed(1)).isEqualTo(full);
        assertThat(full.emptied().changed(-1).spent()).isTrue();
        assertThat(new PottedCutting(STRAIN, 500, false)).isEqualTo(full);
    }

    @Test
    void itIsReadBackAsItWasSaved()
    {
        var cutting = new PottedCutting(STRAIN, 5, true);
        var saved = PottedCutting.CODEC.encodeStart(JsonOps.INSTANCE, cutting).getOrThrow();
        assertThat(PottedCutting.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow()).isEqualTo(cutting);
    }

    @Test
    void theOldestOfAPlayersPotsGivesWayToTheNewest()
    {
        var pots = new GlebePots();
        var owner = new UUID(1, 1);
        var stood = new UUID[GlebeBalance.POTS_STANDING + 1];
        for (int i = 0; i < stood.length; i++)
        {
            stood[i] = new UUID(2, i);
            assertThat(pots.set(owner, stood[i])).as("pot " + i).isEqualTo(i < GlebeBalance.POTS_STANDING ? null : stood[0]);
            // Another player's never count
            assertThat(pots.set(new UUID(3, i), new UUID(4, i))).isNull();
        }
        assertThat(pots.standing(owner)).containsExactly(stood[1], stood[2], stood[3]);
        assertThat(pots.stands(owner, stood[0])).isFalse();

        pots.gone(owner, stood[2]);
        assertThat(pots.set(owner, stood[0])).isNull();
        assertThat(pots.standing(owner)).containsExactly(stood[1], stood[3], stood[0]);
    }

    @Test
    void whichPotsStandIsReadBackAsItWasSaved()
    {
        var pots = new GlebePots();
        var owner = new UUID(1, 1);
        pots.set(owner, new UUID(2, 0));
        pots.set(owner, new UUID(2, 1));
        var saved = GlebePots.TYPE.codec().encodeStart(JsonOps.INSTANCE, pots).getOrThrow();
        var read = GlebePots.TYPE.codec().parse(JsonOps.INSTANCE, saved).getOrThrow();
        assertThat(read.standing(owner)).containsExactly(new UUID(2, 0), new UUID(2, 1));
        // And goes on from there
        assertThat(read.set(owner, new UUID(2, 2))).isNull();
    }
}
