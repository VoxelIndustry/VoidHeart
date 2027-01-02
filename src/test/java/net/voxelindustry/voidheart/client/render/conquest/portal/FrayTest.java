package net.voxelindustry.voidheart.client.render.conquest.portal;

import net.voxelindustry.voidheart.common.content.conquest.factory.HeldArms;
import net.voxelindustry.voidheart.common.content.conquest.portal.Crosser;
import net.voxelindustry.voidheart.common.content.conquest.portal.Storming;
import net.voxelindustry.voidheart.common.content.conquest.war.War;
import net.voxelindustry.voidheart.common.content.conquest.war.WarSight;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashSet;
import java.util.List;
import java.util.function.DoubleUnaryOperator;

import static org.assertj.core.api.Assertions.assertThat;

class FrayTest
{
    private static final Crosser             SOMEBODY = new Crosser(null, HeldArms.NONE);
    private static final DoubleUnaryOperator ROAD     = z -> Math.min(0, z + 15) * -0.2;
    private static final float               HALF     = 2;

    private final Ghosts ghosts = new Ghosts();
    private final Fray   fray   = new Fray(7);

    private static Storming storming(boolean here, Object... foes)
    {
        var told = new java.util.ArrayList<Storming.Foe>();
        for (int i = 0; i < foes.length; i += 2)
            told.add(new Storming.Foe((String) foes[i], 1, (int) foes[i + 1]));
        return new Storming(true, here, told);
    }

    private void garrison(int count)
    {
        for (int crosser = 0; crosser < count; crosser++)
            ghosts.enter(SOMEBODY, crosser - 1, -0.2F);
        for (int tick = 0; tick < 200; tick++)
            ghosts.tick();
    }

    private void run(Storming told, int ticks)
    {
        for (int tick = 0; tick < ticks; tick++)
        {
            ghosts.rank(told.dire() || told.here());
            ghosts.tick();
            fray.tick(told, ghosts, ROAD, HALF);
        }
    }

    private long standing()
    {
        return fray.foes.stream().filter(foe -> !foe.down()).count();
    }

    @Test
    void waitsShortOfTheCampUntilTheStormBreaks()
    {
        garrison(3);
        run(storming(false, "levy", 5, "knight", 1), 500);
        assertThat(standing()).isEqualTo(6);
        assertThat(fray.foes).allSatisfy(foe -> assertThat(foe.z).isLessThan(Fray.GATHERS + 0.5F));
        assertThat(fray.blows).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = { "levy", "bowman", "knight", "king", "packbeast", "brute", "eldest", "automaton", "gun", "engine", "acolyte", "templar", "saint", "giant", "oldest", "flier",
            "healer", "firebrand", "sorcerer" })
    void everyKindFightsAndNeverComesThrough(String kind)
    {
        garrison(4);
        int blows = 0;
        run(storming(false, kind, 3), 60);
        for (int tick = 0; tick < 600; tick++)
        {
            run(storming(true, kind, 3), 1);
            blows += fray.blows;
            assertThat(fray.foes).allSatisfy(foe ->
            {
                assertThat(foe.z + (foe.breed == Breed.FLIER ? 0 : foe.half)).isLessThan(0);
                assertThat(foe.x).isFinite();
                assertThat(foe.lift(1)).isBetween(0F, 8.5F);
            });
        }
        assertThat(blows).as("blows by or on %s", kind).isPositive();
    }

    @ParameterizedTest
    @EnumSource(People.class)
    void whoeverAWorldSendsIsKnown(People people)
    {
        for (int seed = 0; seed < 20; seed++)
        {
            var war = new War(WorldPlan.of(WorldSpec.of(seed, WorldSize.SMALL, Land.VERDANT, people)), 5, 0);
            war.step();
            war.sendOutChampion(true);
            war.sendStorm(40);
            var sight = WarSight.comers(war, war.plan().landing());
            assertThat(sight).isNotEmpty().allSatisfy(body -> assertThat(Breed.of(body.kind())).isNotNull());
        }
    }

    @Test
    void nobodyJumps()
    {
        garrison(5);
        run(storming(false, "levy", 6, "brute", 2, "flier", 2), 200);
        for (int tick = 0; tick < 500; tick++)
        {
            run(storming(true, "levy", 6, "brute", 2, "flier", 2), 1);
            assertThat(fray.foes).allSatisfy(foe -> assertThat(foe.far(foe.x(0), foe.z(0))).as("%s at %.1f %.1f", foe.breed, foe.x, foe.z).isLessThan(1));
        }
    }

    /** They stand apart from one another, from whoever they fight and from the braziers. */
    @Test
    void nobodyStandsInAnybody()
    {
        garrison(4);
        run(storming(true, "levy", 8, "giant", 1), 400);
        for (var foe : fray.foes)
        {
            for (var other : fray.foes)
                if (other != foe)
                    assertThat(foe.far(other.x, other.z)).as("%d and %d", foe.number, other.number).isGreaterThan((foe.half + other.half) * 0.45F);
            for (var brazier : FarLanding.BRAZIERS)
                assertThat(foe.far(brazier[0], brazier[1])).isGreaterThan(foe.half);
        }
    }

    /** Giants, each nearly as wide as the portal, neither wait nor beat on it in one another. */
    @Test
    void theWidestStandOneBehindAnother()
    {
        run(storming(false, "giant", 3, "levy", 4), 500);
        apart(0.95F);
        run(storming(true, "giant", 3, "levy", 4), 900);
        apart(0.8F);
        run(storming(true, "giant", 3), 400);
        apart(0.8F);
        assertThat(fray.foes).hasSize(3).filteredOn(foe -> foe.z > -3).hasSize(1);
    }

    private void apart(float share)
    {
        for (var foe : fray.foes)
            for (var other : fray.foes)
                if (other != foe)
                    assertThat(foe.far(other.x, other.z)).as("%s %d and %s %d", foe.breed, foe.number, other.breed, other.number).isGreaterThan((foe.half + other.half) * share);
    }

    @Test
    void theyFallOneByOneAsTheyAreCounted()
    {
        garrison(4);
        run(storming(true, "levy", 8), 200);
        run(storming(true, "levy", 3), 2);
        assertThat(standing()).isGreaterThanOrEqualTo(6);
        run(storming(true, "levy", 3), 60);
        assertThat(standing()).isEqualTo(3);
        run(storming(true, "levy", 3), 120);
        assertThat(fray.foes).hasSize(3);
    }

    @Test
    void withNobodyLeftTheyBeatOnThePortal()
    {
        run(storming(true, "levy", 5, "brute", 1), 200);
        var struck = new HashSet<Fray.Beating>();
        for (int tick = 0; tick < 200; tick++)
        {
            run(storming(true, "levy", 5, "brute", 1), 1);
            struck.addAll(fray.beatings);
        }
        assertThat(struck).hasSizeGreaterThan(8).allSatisfy(beating ->
        {
            assertThat(Math.abs(beating.x())).isLessThanOrEqualTo(HALF + 0.3F);
            assertThat(beating.y()).isBetween(0.5F, 3F);
        });
    }

    @Test
    void thoseLeftRunOnceItIsOver()
    {
        garrison(4);
        run(storming(true, "levy", 4, "flier", 1), 150);
        run(Storming.NONE, 10);
        assertThat(fray.foes).hasSize(5).allSatisfy(foe -> assertThat(foe.doing).isEqualTo(Fray.Doing.FLEES));
        run(Storming.NONE, 500);
        assertThat(fray.foes).isEmpty();
    }

    /** The war may have settled half of it before those who come are seen to reach anybody. */
    @Test
    void nobodyFallsBeforeTheFirstBlow()
    {
        garrison(4);
        run(storming(false, "levy", 6), 300);
        int closing = 0;
        while (closing < 400)
        {
            run(storming(true, "levy", 3), 1);
            if (!fray.closes())
                break;
            closing++;
            assertThat(standing()).isEqualTo(6);
        }
        assertThat(closing).isBetween(20, 159);
        run(storming(true, "levy", 3), 60);
        assertThat(standing()).isEqualTo(3);
        run(Storming.NONE, 1);
        assertThat(fray.closes()).isFalse();
    }

    @Test
    void nothingMoreIsStruckOnOneThatShuts()
    {
        run(storming(true, "levy", 5), 200);
        for (int tick = 0; tick < 200 && fray.beatings.isEmpty(); tick++)
            run(storming(true, "levy", 5), 1);
        assertThat(fray.beatings).isNotEmpty();
        fray.shut(false);
        assertThat(fray.beatings).isEmpty();
        assertThat(fray.foes).hasSize(5);
        fray.shut(true);
        assertThat(fray.foes).isEmpty();
    }

    /** One portal come upon in the middle of a storm shows it, rather than wait for them to walk up. */
    @Test
    void isUnderWayWhenComeUpon()
    {
        garrison(3);
        run(storming(true, "levy", 5), 80);
        assertThat(fray.foes).anySatisfy(foe -> assertThat(foe.z).isGreaterThan(-12));
    }

    /** Ours stand across the way in while anybody comes, and go down to as many as are left. */
    @Test
    void oursFallToThoseLeft()
    {
        garrison(6);
        run(storming(true, "levy", 8), 150);
        for (int tick = 0; tick < 200; tick++)
        {
            ghosts.lose(2);
            run(storming(true, "levy", 8), 1);
        }
        assertThat(ghosts.standing()).hasSize(2);
        run(Storming.NONE, 400);
        assertThat(ghosts.all).hasSize(2);
    }
}
