package net.voxelindustry.voidheart.common.content.palace;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.voxelindustry.voidheart.common.content.palace.SeneschalDuel.Event;
import net.voxelindustry.voidheart.common.content.palace.SeneschalDuel.Move;
import net.voxelindustry.voidheart.common.content.palace.SeneschalDuel.Stance;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SeneschalRulesTest
{
    /** Facing south, +z */
    private static final float SOUTH = 0;

    private static SeneschalDuel guarding()
    {
        var duel = new SeneschalDuel();
        for (int i = 0; i < SeneschalDuel.GUARD_LEAST; i++)
            duel.tick();
        return duel;
    }

    private static List<Event> run(SeneschalDuel duel, int ticks)
    {
        var events = new ArrayList<Event>();
        for (int i = 0; i < ticks; i++)
            events.add(duel.tick());
        return events;
    }

    @Test
    void guard_parriesTheFrontOnly()
    {
        var duel = guarding();
        assertThat(duel.parries(SOUTH, 0, 3)).isTrue();
        // Within its front's sixty degrees either side
        assertThat(duel.parries(SOUTH, 2, 2)).isTrue();
        assertThat(duel.parries(SOUTH, 3, 0)).isFalse();
        assertThat(duel.parries(SOUTH, 0, -3)).isFalse();
        assertThat(duel.parries(90, -3, 0)).isTrue();
    }

    @Test
    void parry_ripostesAfterItsTellThenGuardsAgain()
    {
        var duel = guarding();
        duel.parry();
        assertThat(duel.stance()).isEqualTo(Stance.RIPOSTE);
        var events = run(duel, SeneschalDuel.RIPOSTE_TICKS + SeneschalDuel.RIPOSTE_RECOVERY);
        assertThat(events.indexOf(Event.RIPOSTE)).isEqualTo(SeneschalDuel.RIPOSTE_TICKS - 1);
        assertThat(events.getLast()).isEqualTo(Event.GUARDED);
        assertThat(duel.stance()).isEqualTo(Stance.GUARD);
    }

    @Test
    void parry_whileDrawnBackDoesNotPutTheRiposteOff()
    {
        var duel = guarding();
        duel.parry();
        run(duel, 5);
        assertThat(duel.parries(SOUTH, 0, 2)).isTrue();
        duel.parry();
        var events = run(duel, SeneschalDuel.RIPOSTE_TICKS - 5);
        assertThat(events.getLast()).isEqualTo(Event.RIPOSTE);
        // Once the blade comes round, a blow from the front lands
        assertThat(duel.parries(SOUTH, 0, 2)).isFalse();
    }

    @Test
    void run_strikesOnEachWindupThenStandsOpen()
    {
        var duel = guarding();
        var moves = List.of(Move.WIDE, Move.THRUST, Move.OVERHEAD);
        assertThat(duel.attack(moves)).isTrue();
        int length = moves.stream().mapToInt(Move::length).sum();
        var events = run(duel, length);
        assertThat(events.stream().filter(event -> event == Event.STRIKE).count()).isEqualTo(3);
        assertThat(events.get(Move.WIDE.windup - 1)).isEqualTo(Event.STRIKE);
        assertThat(events.get(Move.WIDE.length() + Move.THRUST.windup - 1)).isEqualTo(Event.STRIKE);
        assertThat(events.getLast()).isEqualTo(Event.OPENED);
        assertThat(duel.stance()).isEqualTo(Stance.OPEN);
    }

    @Test
    void open_landsFromTheFrontForItsWholeLength()
    {
        var duel = guarding();
        duel.attack(List.of(Move.THRUST));
        run(duel, Move.THRUST.length());
        for (int tick = 0; tick < SeneschalDuel.OPEN_TICKS - 1; tick++)
        {
            assertThat(duel.parries(SOUTH, 0, 2)).isFalse();
            assertThat(duel.tick()).isEqualTo(Event.NONE);
        }
        assertThat(duel.tick()).isEqualTo(Event.GUARDED);
        assertThat(duel.parries(SOUTH, 0, 2)).isTrue();
    }

    @Test
    void swinging_doesNotParry()
    {
        var duel = guarding();
        duel.attack(List.of(Move.OVERHEAD));
        duel.tick();
        assertThat(duel.parries(SOUTH, 0, 2)).isFalse();
    }

    @Test
    void attack_waitsOutItsLeastGuard()
    {
        var duel = new SeneschalDuel();
        assertThat(duel.attack(List.of(Move.WIDE))).isFalse();
        run(duel, SeneschalDuel.GUARD_LEAST);
        assertThat(duel.attack(List.of(Move.WIDE))).isTrue();
        assertThat(duel.attack(List.of(Move.WIDE))).isFalse();
    }

    @Test
    void runs_areOneToThreeSwingsWithoutRepeats_andOpenWithAThrustOutOfReach()
    {
        var random = RandomSource.create(4);
        var lengths = new int[4];
        for (int i = 0; i < 400; i++)
        {
            var near = SeneschalDuel.run(random, 2);
            assertThat(near).hasSizeBetween(1, SeneschalDuel.MOST_SWINGS).doesNotHaveDuplicates();
            lengths[near.size()]++;
            assertThat(SeneschalDuel.run(random, 4).getFirst()).isEqualTo(Move.THRUST);
        }
        assertThat(lengths[1]).isPositive();
        assertThat(lengths[3]).isGreaterThan(lengths[1]);
    }

    @Test
    void sweeps_reachAsFarAndWideAsTheirMove()
    {
        assertThat(SeneschalDuel.inSweep(Move.THRUST, SOUTH, 0, 4)).isTrue();
        assertThat(SeneschalDuel.inSweep(Move.WIDE, SOUTH, 0, 4)).isFalse();
        assertThat(SeneschalDuel.inSweep(Move.WIDE, SOUTH, 2, 1.5)).isTrue();
        assertThat(SeneschalDuel.inSweep(Move.THRUST, SOUTH, 2, 1.5)).isFalse();
    }

    // The seal --------------------------------------------------------------------------------------------------------

    private static SeneschalSeal.Room room(int x, int z)
    {
        return new SeneschalSeal.Room(x, 10, z, x + 10, 16, z + 10, List.of(new BlockPos(x + 5, 15, z)), List.of());
    }

    @Test
    void room_holdsWhatStandsWithinItsWalls()
    {
        var room = room(0, 0);
        assertThat(room.contains(5.5, 11, 5.5)).isTrue();
        assertThat(room.contains(1.2, 9, 9.8)).isTrue();
        // On a wall, past it, or under its floor's reach
        assertThat(room.contains(0.5, 11, 5.5)).isFalse();
        assertThat(room.contains(10.5, 11, 5.5)).isFalse();
        assertThat(room.contains(5.5, 7, 5.5)).isFalse();
        assertThat(SeneschalSeal.roomAt(List.of(room(20, 0), room), 5, 11, 5)).isSameAs(room);
    }

    @Test
    void seal_waitsForTheGatesAndItsCooldown()
    {
        assertThat(SeneschalSeal.canSeal(100, 0, 0)).isTrue();
        assertThat(SeneschalSeal.canSeal(100, 100 + SeneschalSeal.SEAL_TICKS, 0)).isFalse();
        assertThat(SeneschalSeal.canSeal(1000, 900, 900 + SeneschalSeal.COOLDOWN_TICKS)).isFalse();
        assertThat(SeneschalSeal.canSeal(900 + SeneschalSeal.COOLDOWN_TICKS, 900, 900 + SeneschalSeal.COOLDOWN_TICKS)).isTrue();
        assertThat(SeneschalSeal.HOLD_EVERY).isLessThan(PortcullisHousingBlock.HOLD_TICKS);
    }

    @Test
    void route_startsInItsRoomThenTakesTheNearest()
    {
        var home = room(0, 0);
        var near = room(20, 0);
        var far = room(60, 0);
        var nearOfNear = room(20, 20);
        var route = SeneschalSeal.route(List.of(far, near, nearOfNear, home), 5, 11, 5);
        assertThat(route).containsExactly(home, near, nearOfNear, far);
        var many = new ArrayList<SeneschalSeal.Room>();
        for (int i = 0; i < 8; i++)
            many.add(room(i * 20, 0));
        assertThat(SeneschalSeal.route(many, 5, 11, 5)).hasSize(SeneschalSeal.MOST_ON_ROUTE);
    }
}
