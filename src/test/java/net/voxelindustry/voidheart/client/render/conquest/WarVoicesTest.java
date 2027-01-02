package net.voxelindustry.voidheart.client.render.conquest;

import net.voxelindustry.voidheart.client.render.conquest.WarVoices.Heard;
import net.voxelindustry.voidheart.client.render.conquest.WarVoices.Voice;
import net.voxelindustry.voidheart.common.content.conquest.war.Alarm;
import net.voxelindustry.voidheart.common.content.conquest.war.Role;
import net.voxelindustry.voidheart.common.content.conquest.war.Storm;
import net.voxelindustry.voidheart.common.content.conquest.war.War;
import net.voxelindustry.voidheart.common.content.conquest.war.WarSight;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class WarVoicesTest
{
    private static final WorldSpec     SPEC  = WorldSpec.of(7, WorldSize.SMALL, Land.VERDANT, People.FEUDAL);
    private static final WarSight.Host SQUAD = squad(1, 2), OTHER = squad(2, 0);

    private static WarSight.Host squad(int id, int at)
    {
        return new WarSight.Host(id, Optional.of(new WarSight.Sent(0, Role.VANGUARD)), false, true, at, at, WarSight.NOWHERE, 0, 0, List.of());
    }

    private static WarSight sight(int second, List<Integer> held, WarSight.Host... hosts)
    {
        var fields = IntStream.range(0, 4).mapToObj(at -> new WarSight.Field(0, held.contains(at), false, true, false, false, false, Optional.empty())).toList();
        return new WarSight(SPEC, second, Alarm.ROUSED, War.Outcome.FOUGHT, Storm.NONE, fields, List.of(hosts), List.of(""), Optional.empty());
    }

    @Test
    void nothingIsHeardWhileNothingChanges()
    {
        assertThat(WarVoices.between(sight(1, List.of(0), SQUAD), sight(2, List.of(0), SQUAD), 1)).isEmpty();
    }

    @Test
    void landTakenAndLandLostAreHeardWhereTheyLie()
    {
        assertThat(WarVoices.between(sight(1, List.of(0)), sight(2, List.of(0, 3)), 1)).containsExactly(new Heard(Voice.TAKEN, 3));
        assertThat(WarVoices.between(sight(1, List.of(0, 3)), sight(2, List.of(0)), 1)).containsExactly(new Heard(Voice.LOST, 3));
    }

    @Test
    void eachKindIsHeardOnceHoweverMuchOfItThereWas()
    {
        assertThat(WarVoices.between(sight(1, List.of(0)), sight(2, List.of(0, 1, 2, 3)), 1)).hasSize(1);
        assertThat(WarVoices.between(sight(1, List.of(0), SQUAD, OTHER), sight(2, List.of(0)), 1)).hasSize(1);
    }

    @Test
    void aSquadIsHeardToFallWhereItStoodAndNobodyOfTheWorlds()
    {
        var levy = new WarSight.Host(7, Optional.empty(), false, true, 1, 1, WarSight.NOWHERE, 0, 0, List.of());

        assertThat(WarVoices.between(sight(1, List.of(0), SQUAD, OTHER, levy), sight(2, List.of(0), OTHER), 1)).containsExactly(new Heard(Voice.FALLEN, 2));
        assertThat(WarVoices.between(sight(1, List.of(0), SQUAD), sight(2, List.of(0), SQUAD, OTHER), 1)).isEmpty();
    }

    @Test
    void whatWentOnWhileNobodyWasThereIsNotHeard()
    {
        var was = sight(0, List.of(0), SQUAD);

        assertThat(WarVoices.between(was, sight(WarVoices.LATE + 1, List.of(0, 1)), 1)).isEmpty();
        assertThat(WarVoices.between(was, sight(WarVoices.LATE + 1, List.of(0, 1)), 10)).containsExactly(new Heard(Voice.TAKEN, 1), new Heard(Voice.FALLEN, 2));
    }
}
