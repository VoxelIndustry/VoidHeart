package net.voxelindustry.voidheart.common.content.conquest.war;

import com.mojang.serialization.JsonOps;
import net.voxelindustry.voidheart.common.content.conquest.war.Report.Kind;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class AccountTest
{
    private static final WorldPlan WORLD = WorldPlan.of(WorldSpec.of(42, WorldSize.MIDDLING, Land.VERDANT, People.FEUDAL));
    private static final int       TOWN  = 4;
    /** What squads of each score are sent to do. */
    private static final Role[]    SENT  = { Role.VANGUARD, Role.SCOUT, Role.GARRISON, Role.RAIDER };

    private static Report report(Kind kind, int territory, int score, @Nullable Undoing undoing, @Nullable Lesson lesson)
    {
        return new Report(0, kind, territory, score, undoing, lesson, null);
    }

    private static Report fellBack(int score, Undoing undoing)
    {
        return report(Kind.FELL_BACK, TOWN, score, undoing, null);
    }

    private static Report landed(int score)
    {
        return report(Kind.LANDED, WORLD.landing(), score, null, null);
    }

    private static Account told(Report... reports)
    {
        return Account.of(WORLD, List.of(reports), score -> SENT[score]);
    }

    /** From the landing to the territory farthest from it, each bordering only on the one before it and the one after. */
    private static List<Integer> wayInland()
    {
        int farthest = 0;
        for (var territory : WORLD.territories())
            if (WORLD.steps(WORLD.landing(), territory.index()) > WORLD.steps(WORLD.landing(), farthest))
                farthest = territory.index();
        var way = new ArrayList<Integer>(List.of(farthest));
        while (way.getFirst() != WORLD.landing())
            for (int near : WORLD.territory(way.getFirst()).neighbours())
                if (WORLD.steps(WORLD.landing(), near) < WORLD.steps(WORLD.landing(), way.getFirst()))
                {
                    way.addFirst(near);
                    break;
                }
        return way;
    }

    private static Report[] cut(int held, int... landed)
    {
        var way = wayInland();
        var reports = new ArrayList<Report>();
        for (int score : landed)
            reports.add(landed(score));
        for (int step = 1; step <= held; step++)
            reports.add(report(Kind.TOOK, way.get(step), 0, null, null));
        reports.add(report(Kind.LOST, way.get(1), 0, null, null));
        return reports.toArray(Report[]::new);
    }

    @Test
    void of_givenSeveralUndoings_thenTheCommonestOfAllButTheScouts()
    {
        var account = told(landed(0), fellBack(0, Undoing.WALLS), fellBack(1, Undoing.NUMBERS), fellBack(1, Undoing.NUMBERS), fellBack(1, Undoing.NUMBERS),
                report(Kind.BROKE, TOWN, 2, Undoing.WALLS, null), fellBack(0, Undoing.FIRE));

        assertThat(account.undone()).contains(new Account.Undone(Undoing.WALLS, Optional.empty(), Optional.empty()));
        assertThat(account.hint()).contains(Hint.WALLS);
    }

    @Test
    void of_givenTheGroundUndidThem_thenWhatItWasOfIt()
    {
        var steep = WORLD.territories().stream().filter(territory -> territory.ground().steep()).findFirst().orElseThrow().index();
        var account = told(landed(0), report(Kind.BROKE, steep, 0, Undoing.GROUND, null));

        assertThat(account.undone()).contains(new Account.Undone(Undoing.GROUND, Optional.of(Footing.STEEP), Optional.empty()));
        assertThat(account.hint()).contains(Hint.CLIMB);
    }

    @Test
    void of_givenWhatTheWorldLearned_thenEachOnceInItsOrder()
    {
        var account = told(landed(0), report(Kind.LEARNED, TOWN, 0, null, Lesson.NETS), report(Kind.LEARNED, TOWN, 0, null, Lesson.FIRE),
                report(Kind.LEARNED, TOWN, 0, null, Lesson.NETS), report(Kind.BROKE, TOWN, 0, Undoing.LEARNED, Lesson.NETS));

        assertThat(account.learned()).containsExactly(Lesson.NETS, Lesson.FIRE);
        assertThat(account.undone()).contains(new Account.Undone(Undoing.LEARNED, Optional.empty(), Optional.of(Lesson.NETS)));
        assertThat(account.hint()).contains(Hint.MIX);
    }

    @Test
    void of_givenSquadsUndoneByWhatWasOnlyHalfLearned_thenCountedAsLearnedAsTheyWereTold()
    {
        var account = told(landed(0), report(Kind.LEARNED, TOWN, 0, null, Lesson.HEXES), report(Kind.BROKE, TOWN, 0, Undoing.LEARNED, Lesson.FIRE));

        assertThat(account.learned()).containsExactly(Lesson.HEXES, Lesson.FIRE);
    }

    @Test
    void of_givenTheWayBackCut_thenWhereAndWhoWouldHaveHeldIt()
    {
        int first = wayInland().get(1);

        assertThat(told(cut(4, 0)).cut()).contains(new Account.Cut(first, true));
        assertThat(told(cut(4, 0)).hint()).contains(Hint.GARRISON);
        assertThat(told(cut(4, 0, 2)).hint()).as("with one already sent").contains(Hint.ESCORT);
        assertThat(told(cut(2, 0)).cut()).as("with but one land behind it").isEmpty();
    }

    @Test
    void of_givenNobodySentToTakeLand_thenThatBeforeAnythingElse()
    {
        assertThat(told(landed(3), landed(2), fellBack(3, Undoing.WALLS)).hint()).contains(Hint.TAKERS);
    }

    @Test
    void of_givenNothingHappened_thenNothingIsTold()
    {
        assertThat(told().empty()).isTrue();
        assertThat(told(landed(0)).empty()).isTrue();
    }

    @ParameterizedTest
    @EnumSource(Undoing.class)
    void hint_givenAnyUndoingOnAnyFooting_thenThereIsOne(Undoing undoing)
    {
        assertThat(Hint.against(undoing, null)).isNotNull();
        for (var footing : Footing.values())
            assertThat(Hint.against(undoing, footing)).isNotIn(Hint.TAKERS, Hint.GARRISON, Hint.ESCORT);
    }

    @Test
    void codec_givenAnAccount_thenItComesBackTheSame()
    {
        for (var account : List.of(told(), told(cut(4, 0)), new Account(Optional.of(new Account.Undone(Undoing.LEARNED, Optional.empty(), Optional.of(Lesson.SALT))),
                List.of(Lesson.SALT, Lesson.FIRE), Optional.of(new Account.Cut(3, false)), Optional.of(Hint.MIX))))
            assertThat(Account.CODEC.parse(JsonOps.INSTANCE, Account.CODEC.encodeStart(JsonOps.INSTANCE, account).getOrThrow()).getOrThrow()).isEqualTo(account);
    }

    @Test
    void losing_givenTheLandingGivenUp_thenWhoeverLooksOnHearsOfIt()
    {
        var war = new War(WORLD, 5, Army.POUR);
        war.step();
        int second = war.second();
        war.lose();

        assertThat(war.second()).isGreaterThan(second);
        assertThat(WarSight.of(war).outcome()).isEqualTo(War.Outcome.LOST);
    }
}
