package net.voxelindustry.voidheart.common.content.conquest.war;

import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class LessonsTest
{
    private static final int AN_HOUR = 3600 / WarBalance.ORDERS_EVERY;

    private static final AbominationDesign FLESH  = Army.medium(FrameForm.FLESH);
    private static final AbominationDesign EARTH  = Army.medium(FrameForm.EARTH);
    private static final AbominationDesign METAL  = Army.medium(FrameForm.METAL, AbominationPart.CARAPACE);
    private static final AbominationDesign WRAITH = Army.medium(FrameForm.WRAITH);

    private static Lessons lessons(People people)
    {
        return new Lessons(new WorldSpec(0, WorldSize.MIDDLING, Land.ARID, people, Set.of()));
    }

    private static List<Squad> army(AbominationDesign... designs)
    {
        var army = new ArrayList<Squad>();
        for (var design : designs)
            army.add(new Squad(army.size(), 0, null, List.of(new Rank(Troop.of(design), 8)), 0, false));
        return army;
    }

    private static Lessons learned(People people, int turns, AbominationDesign... designs)
    {
        var lessons = lessons(people);
        for (int turn = 0; turn < turns; turn++)
            lessons.learn(army(designs), Alarm.UNITED);
        return lessons;
    }

    @Test
    void learn_givenAnArmyOfOneKind_thenAnsweredFarHarderThanAVariedOne()
    {
        double one = learned(People.FEUDAL, AN_HOUR, FLESH).against(Troop.of(FLESH));
        double varied = learned(People.FEUDAL, AN_HOUR, FLESH, EARTH, METAL, WRAITH).against(Troop.of(FLESH));

        assertThat(one - 1).isGreaterThan(3 * (varied - 1));
    }

    @Test
    void learn_givenThingsNoLongerSent_thenForgotten()
    {
        var lessons = learned(People.FEUDAL, AN_HOUR, FLESH);
        double before = lessons.of(Lesson.FIRE);

        for (int turn = 0; turn < AN_HOUR; turn++)
            lessons.learn(army(EARTH), Alarm.UNITED);

        assertThat(lessons.of(Lesson.FIRE)).isLessThan(before / 10);
        assertThat(lessons.of(Lesson.HEXES)).isGreaterThan(0.5);
    }

    @Test
    void learn_givenPeoples_thenMachinesSoonerAndTheWildsNever()
    {
        int soon = AN_HOUR / 12;

        assertThat(learned(People.MACHINES, soon, FLESH).of(Lesson.FIRE)).isGreaterThan(learned(People.FEUDAL, soon, FLESH).of(Lesson.FIRE));
        assertThat(learned(People.WILDS, AN_HOUR, FLESH).of(Lesson.FIRE)).isZero();
    }

    @Test
    void learn_givenALessonWellLearned_thenToldOfOnce()
    {
        var lessons = lessons(People.FEUDAL);
        var told = new ArrayList<Lesson>();
        for (int turn = 0; turn < AN_HOUR; turn++)
            told.addAll(lessons.learn(army(WRAITH), Alarm.UNITED));

        assertThat(told).containsExactly(Lesson.SALT);
    }

    @Test
    void learn_givenTwoLearnedAtOnce_thenBothToldOf()
    {
        var lessons = lessons(People.FEUDAL);
        var winged = Army.medium(FrameForm.FLESH, AbominationPart.WINGS);
        var told = new ArrayList<Lesson>();
        for (int turn = 0; turn < AN_HOUR; turn++)
            told.addAll(lessons.learn(army(winged), Alarm.UNITED));

        assertThat(told).contains(Lesson.FIRE, Lesson.NETS).doesNotHaveDuplicates();
    }

    @Test
    void learn_givenBows_thenAnsweredWithPavisesAsSpitIs()
    {
        var lessons = lessons(People.FEUDAL);
        var archer = Troop.of(Army.upright(FrameForm.EARTH), Army.BOW);
        for (int turn = 0; turn < AN_HOUR; turn++)
            lessons.learn(List.of(new Squad(0, 0, null, List.of(new Rank(archer, 8)), 0, false)), Alarm.UNITED);

        assertThat(lessons.of(Lesson.PAVISES)).isGreaterThan(0.5);
    }
}
