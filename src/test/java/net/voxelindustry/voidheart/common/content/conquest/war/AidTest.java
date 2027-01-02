package net.voxelindustry.voidheart.common.content.conquest.war;

import net.minecraft.SharedConstants;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.Bootstrap;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** What each rite does to the land it is poured on, held to what its plate tells a player. */
class AidTest
{
    private static final WorldPlan WORLD = WorldPlan.of(WorldSpec.of(8, WorldSize.MIDDLING, Land.VERDANT, People.FEUDAL));
    private static final int       CITY  = WORLD.capital();
    private static final Doctrine  STAND = new Doctrine(Role.VANGUARD, Seek.NEAREST, Losses.TO_THE_LAST, null);

    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static War war()
    {
        var war = new War(WORLD, 1, Army.POUR);
        war.world.clear();
        war.front(CITY).seen = true;
        return war;
    }

    private static Squad ours(War war, int count)
    {
        war.land(Collections.nCopies(count, Troop.of(Army.medium(FrameForm.EARTH, AbominationPart.CLAWS))), STAND, 0);
        var squad = war.army.getLast();
        squad.at = squad.dest = CITY;
        return squad;
    }

    private static Squad theirs(War war, int count)
    {
        return war.raise(List.of(new Rank(Defenders.LEVY, count)), CITY, true);
    }

    private static void run(War war, int seconds)
    {
        for (int second = 0; second < seconds; second++)
            war.step();
    }

    @Test
    void cast_givenLandNobodyKnows_thenRefusedUntilItIsSeenOrBorderedOn()
    {
        var war = new War(WORLD, 1, Army.POUR);
        int far = WORLD.territories().stream().mapToInt(land -> land.index()).filter(index -> WORLD.steps(WORLD.landing(), index) > 1 && !war.front(index).seen)
                .findFirst().orElseThrow();
        war.front(WORLD.landing()).held = true;
        int near = WORLD.territory(WORLD.landing()).neighbours().getFirst();

        assertThat(war.cast(Aid.FIERY, far)).isFalse();
        assertThat(war.taking(far)).isEqualTo(Aid.Taking.UNKNOWN);
        assertThat(war.cast(Aid.FIERY, near)).isTrue();
        war.front(far).seen = true;
        assertThat(war.cast(Aid.FIERY, far)).isTrue();
    }

    @Test
    void cast_givenOneJustPoured_thenTheLandRestsTenMinutes()
    {
        var war = war();
        ours(war, 12);
        assertThat(war.cast(Aid.OFFERING, CITY)).isTrue();
        assertThat(war.chronicle().getLast()).matches(report -> report.kind() == Report.Kind.CAST && report.aid() == Aid.OFFERING);

        assertThat(war.cast(Aid.FIERY, CITY)).isFalse();
        assertThat(war.taking(CITY)).isEqualTo(Aid.Taking.RESTS);
        run(war, Aid.REST - 1);
        assertThat(war.taking(CITY)).isEqualTo(Aid.Taking.RESTS);
        run(war, 1);
        assertThat(war.taking(CITY)).isEqualTo(Aid.Taking.TAKES);
    }

    @Test
    void fiery_givenACity_thenItsWallsFallAndAboutAQuarterBurns()
    {
        var war = war();
        var garrison = theirs(war, 200);
        war.front(CITY).walls = WarBalance.BURNS_WALLS;
        double before = garrison.health();

        war.cast(Aid.FIERY, CITY);
        run(war, Aid.FIERY.lasts);

        assertThat(war.front(CITY).walls).isZero();
        assertThat(war.front(CITY).razedFor).isPositive();
        assertThat(1 - garrison.health() / before).isBetween(0.15, 0.35);
        double burnt = garrison.health();
        run(war, 60);
        assertThat(garrison.health()).isGreaterThanOrEqualTo(burnt);
    }

    @Test
    void stillness_givenAFight_thenNobodyIsHurtUntilItEnds()
    {
        var war = war();
        var squad = ours(war, 12);
        var garrison = theirs(war, 60);
        run(war, 5);
        double ours = squad.health();
        double theirs = garrison.health();

        war.cast(Aid.STILLNESS, CITY);
        run(war, Aid.STILLNESS.lasts - 1);
        assertThat(squad.at).isEqualTo(CITY);
        assertThat(squad.marching()).isFalse();
        assertThat(squad.health()).isEqualTo(ours);
        assertThat(garrison.health()).isEqualTo(theirs);

        run(war, 10);
        assertThat(garrison.health()).isLessThan(theirs);
    }

    @Test
    void suffering_givenAFight_thenOurLossesAreFarLess()
    {
        assertThat(lostIn(Aid.SUFFERING)).isLessThan(lostIn(null) * 0.75);
    }

    private static double lostIn(Aid aid)
    {
        var war = war();
        var squad = ours(war, 12);
        theirs(war, 120);
        if (aid != null)
            war.cast(aid, CITY);
        double before = squad.health();
        run(war, 20);
        return before - squad.health();
    }

    @Test
    void offering_givenLosses_thenHalfOfThemGetUp()
    {
        var war = war();
        var squad = ours(war, 12);
        var rank = squad.ranks.getFirst();
        double whole = squad.health();
        rank.pool = whole / 3;

        war.cast(Aid.OFFERING, CITY);

        assertThat(squad.health()).isEqualTo(whole * 2 / 3, within(1e-6));
        assertThat(squad.count()).isEqualTo(8);
    }

    @Test
    void offering_givenASquadOthersJoined_thenItLosesNobody()
    {
        var war = war();
        var squad = ours(war, 6);
        squad.ranks.getFirst().pool *= 2;
        double joined = squad.health();

        war.cast(Aid.OFFERING, CITY);

        assertThat(squad.health()).isEqualTo(joined, within(1e-6));
    }

    @Test
    void contravoid_givenBothSidesThere_thenMostOfBothDieAndTheLandIsClean()
    {
        var war = war();
        var squad = ours(war, 12);
        var garrison = theirs(war, 100);
        var front = war.front(CITY);
        front.walls = 5000;
        front.steeped = 1000;
        double ours = squad.health();
        double theirs = garrison.health();

        war.cast(Aid.CONTRAVOID, CITY);

        assertThat(squad.health()).isEqualTo(ours * 0.4, within(1e-6));
        assertThat(garrison.health()).isEqualTo(theirs * 0.4, within(1e-6));
        assertThat(front.walls).isZero();
        assertThat(front.steeped).isEqualTo(front.scar);
    }

    @Test
    void shroud_givenAHostBoundThere_thenItTurnsAway()
    {
        var war = war();
        var host = war.raise(List.of(new Rank(Defenders.LEVY, 40)), WORLD.territory(CITY).neighbours().getFirst(), false);
        host.aim = host.dest = CITY;

        war.cast(Aid.VOID, CITY);

        assertThat(host.aim).isEqualTo(Squad.NOWHERE);
        assertThat(host.dest).isEqualTo(host.at);
    }

    @Test
    void aRiteAndASquadSetOutUnseenAreReadBack()
    {
        var war = war();
        ours(war, 12).unseen = true;
        war.cast(Aid.VOID, CITY);
        run(war, 7);

        var read = War.CODEC.parse(NbtOps.INSTANCE, War.CODEC.encodeStart(NbtOps.INSTANCE, war).getOrThrow()).getOrThrow();

        assertThat(read.front(CITY).aid).isEqualTo(Aid.VOID);
        assertThat(read.front(CITY).aidRest).isEqualTo(Aid.REST - 7);
        assertThat(read.army.getFirst().unseen).isEqualTo(war.army.getFirst().unseen);
        assertThat(read.chronicle()).isEqualTo(war.chronicle());
        assertThat(WarSight.of(read).fields().get(CITY).rite()).hasValueSatisfying(rite ->
        {
            assertThat(rite.works()).isTrue();
            assertThat(rite.left()).isEqualTo(Aid.VOID.lasts - 7);
        });
        assertThat(WarSight.of(read).taking(WORLD, CITY)).isEqualTo(read.taking(CITY));
    }
}
