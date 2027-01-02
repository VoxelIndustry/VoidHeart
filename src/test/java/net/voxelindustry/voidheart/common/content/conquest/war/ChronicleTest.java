package net.voxelindustry.voidheart.common.content.conquest.war;

import net.voxelindustry.voidheart.common.content.conquest.war.Report.Kind;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ChronicleTest
{
    private static final int TOWN  = 4;
    private static final int WOODS = 7;

    private static Report report(int second, Kind kind, int territory, int score, @Nullable Undoing undoing)
    {
        return new Report(second, kind, territory, score, undoing, null, null);
    }

    private static Chronicle told(Report... reports)
    {
        var chronicle = new Chronicle();
        chronicle.hear(List.of(reports));
        return chronicle;
    }

    @Test
    void hear_givenASquadThrownBackOverAndOver_thenOneLineWithItsCommonestUndoing()
    {
        var chronicle = told(report(10, Kind.FELL_BACK, TOWN, 2, Undoing.WALLS), report(20, Kind.FELL_BACK, WOODS, 1, Undoing.AMBUSH),
                report(30, Kind.FELL_BACK, TOWN, 2, Undoing.WALLS), report(50, Kind.FELL_BACK, TOWN, 2, Undoing.NUMBERS));

        assertThat(chronicle.entries()).containsExactly(new Chronicle.Entry(report(50, Kind.FELL_BACK, TOWN, 2, Undoing.WALLS), 3),
                new Chronicle.Entry(report(20, Kind.FELL_BACK, WOODS, 1, Undoing.AMBUSH), 1));
        assertThat(chronicle.heard()).isEqualTo(4);
    }

    @Test
    void hear_givenThePlaceTakenMeanwhile_thenWhatCameBeforeStaysItsOwnLine()
    {
        var chronicle = told(report(10, Kind.BROKE, TOWN, 2, Undoing.WALLS), report(20, Kind.TOOK, TOWN, 1, null), report(30, Kind.LOST, TOWN, 0, null),
                report(40, Kind.BROKE, TOWN, 2, Undoing.FIRE));

        assertThat(chronicle.entries()).extracting(entry -> entry.report().kind()).containsExactly(Kind.BROKE, Kind.LOST, Kind.TOOK, Kind.BROKE);
        assertThat(chronicle.entries()).extracting(Chronicle.Entry::times).containsOnly(1);
    }

    @Test
    void hear_givenSquadsLandingOneAfterTheOther_thenGatheredOnlyWhileNothingComesBetween()
    {
        var chronicle = told(report(1, Kind.LANDED, 0, 0, null), report(2, Kind.LANDED, 0, 0, null), report(3, Kind.TOOK, TOWN, 0, null),
                report(4, Kind.LANDED, 0, 0, null));

        assertThat(chronicle.entries()).extracting(Chronicle.Entry::times).containsExactly(1, 1, 2);
    }

    @Test
    void hear_givenAWholeWarInPieces_thenAsShortAsHeardAtOnce()
    {
        var plan = WorldPlan.of(WorldSpec.of(5, WorldSize.MIDDLING, Land.VERDANT, People.FEUDAL));
        var war = Army.made().stream().filter(army -> army.name().equals("combined")).findFirst().orElseThrow().wage(plan, 5, 2 * 3600);
        var whole = new Chronicle();
        whole.hear(war.chronicle());
        var pieces = new Chronicle();
        for (int from = 0; from < war.chronicle().size(); from += 7)
            pieces.hear(war.chronicle().subList(from, Math.min(from + 7, war.chronicle().size())));

        assertThat(pieces.entries()).isEqualTo(whole.entries());
        assertThat(pieces.heard()).isEqualTo(war.chronicle().size());
        assertThat(whole.entries().stream().mapToInt(Chronicle.Entry::times).sum()).isEqualTo(war.chronicle().size());
        assertThat(whole.entries()).isSortedAccordingTo((one, other) -> other.report().second() - one.report().second());
    }

    @Test
    void hear_givenWhatTheyLearned_thenEveryLineBlamingItSaysWhich()
    {
        var plan = WorldPlan.of(WorldSpec.of(5, WorldSize.MIDDLING, Land.VERDANT, People.FEUDAL));
        var kites = Army.made().stream().filter(army -> army.name().equals("kites")).findFirst().orElseThrow().wage(plan, 5, 2 * 3600);
        var chronicle = new Chronicle();
        chronicle.hear(kites.chronicle());

        assertThat(chronicle.entries()).filteredOn(entry -> entry.report().undoing() == Undoing.LEARNED).isNotEmpty()
                .allSatisfy(entry -> assertThat(entry.report().lesson()).isNotNull());
        assertThat(chronicle.entries()).filteredOn(entry -> entry.report().undoing() != Undoing.LEARNED && entry.report().kind() != Kind.LEARNED)
                .allSatisfy(entry -> assertThat(entry.report().lesson()).isNull());
    }

    @Test
    void told_givenAChampionRising_thenNotWhere()
    {
        assertThat(report(9, Kind.CHAMPION_ROSE, TOWN, 0, null).told().territory()).isEqualTo(Report.NOWHERE);
        assertThat(report(9, Kind.TOOK, TOWN, 0, null).told().territory()).isEqualTo(TOWN);
    }
}
