package net.voxelindustry.voidheart.client.render.conquest.portal;

import net.voxelindustry.voidheart.common.content.conquest.haul.Haul;
import net.voxelindustry.voidheart.common.content.conquest.portal.Crosser;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateLook;
import net.voxelindustry.voidheart.common.content.conquest.portal.Storming;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class DoorLookTest
{
    private static final Optional<WorldSpec> WORLD = Optional.of(WorldSpec.of(4, WorldSize.SMALL));

    static GateLook open(int landing, int taken, long since)
    {
        return new GateLook(WORLD, landing, taken, Storming.NONE, since, GateLook.OPEN, false, List.<Crosser>of(), Haul.NOT_BEGUN);
    }

    private static GateLook shut(long at, boolean fell)
    {
        return new GateLook(WORLD, 8, 0, Storming.NONE, 0, at, fell, List.<Crosser>of(), Haul.NOT_BEGUN);
    }

    @Test
    void opensFromAPinprickInTwoSeconds()
    {
        var look = new DoorLook();
        assertThat(look.tick(GateLook.DARK, 99)).isFalse();
        assertThat(look.phase(0)).isEqualTo(DoorLook.Phase.SHUT);
        assertThat(look.tick(open(0, 0, 100), 100)).isTrue();
        assertThat(look.phase(0)).isEqualTo(DoorLook.Phase.OPEN);
        float before = look.opened(0, 6);
        assertThat(before).isLessThan(0.01F);
        for (int tick = 1; tick < DoorLook.OPENS; tick++)
        {
            assertThat(look.tick(open(0, 0, 100), 100 + tick)).isFalse();
            assertThat(look.opened(0, 6)).isGreaterThanOrEqualTo(before);
            before = look.opened(0, 6);
            if (tick == 8)
                assertThat(before).isLessThan(0.3F);
        }
        look.tick(open(0, 0, 100), 140);
        assertThat(look.opened(1, 6)).isGreaterThanOrEqualTo(6);
    }

    /** Its light gutters while its landing may fall, at no steady time and never to nothing, and steadies after. */
    @Test
    void guttersWhileItsLandingMayFall()
    {
        var look = new DoorLook();
        var calm = open(0, 0, 100);
        var dire = calm.storming(new Storming(true, false, List.of()));
        look.tick(calm, 100);
        assertThat(look.dims(0)).isZero();
        for (int tick = 0; tick < 100; tick++)
            look.tick(dire, 200 + tick);
        assertThat(look.alarm(1)).isGreaterThan(0.95F);
        float least = 1, most = 0;
        for (int tick = 0; tick < 400; tick++)
        {
            float before = look.dims(1);
            look.tick(dire, 300 + tick);
            assertThat(look.dims(0)).isCloseTo(before, within(0.001F));
            least = Math.min(least, look.dims(1));
            most = Math.max(most, look.dims(1));
        }
        assertThat(least).isLessThan(0.15F);
        assertThat(most).isBetween(0.5F, 0.75F);
        for (int tick = 0; tick < 200; tick++)
            look.tick(calm, 700 + tick);
        assertThat(look.dims(1)).isLessThan(0.02F);
    }

    @Test
    void oneFoundOpenStandsOpen()
    {
        var look = new DoorLook();
        look.tick(open(GateLook.STEPS, GateLook.STEPS, 100), 90_000);
        assertThat(look.opened(0, 6)).isGreaterThanOrEqualTo(6);
        assertThat(look.day(0)).isLessThan(0.05F);
        assertThat(look.steeped(0)).isGreaterThan(400);
    }

    @Test
    void oneShutClosesAndOneFellenFallsInShards()
    {
        var closes = new DoorLook();
        closes.tick(open(8, 0, 0), 500);
        closes.tick(shut(501, false), 501);
        assertThat(closes.phase(0)).isEqualTo(DoorLook.Phase.CLOSING);
        for (int tick = 0; tick < DoorLook.CLOSES; tick++)
            closes.tick(shut(501, false), 502 + tick);
        assertThat(closes.phase(0)).isEqualTo(DoorLook.Phase.SHUT);

        var falls = new DoorLook();
        falls.tick(open(8, 0, 0), 500);
        falls.tick(shut(501, true), 501);
        assertThat(falls.phase(0)).isEqualTo(DoorLook.Phase.DARK);
        for (int tick = 0; tick < DoorLook.DARKENS; tick++)
            falls.tick(shut(501, true), 502 + tick);
        assertThat(falls.phase(0)).isEqualTo(DoorLook.Phase.FALLING);
        for (int tick = 0; tick < DoorLook.FALLS; tick++)
            falls.tick(shut(501, true), 510 + tick);
        assertThat(falls.phase(0)).isEqualTo(DoorLook.Phase.SHUT);
    }

    @Test
    void oneFoundShutLongAgoShowsNothing()
    {
        var look = new DoorLook();
        look.tick(shut(100, true), 40_000);
        assertThat(look.phase(0)).isEqualTo(DoorLook.Phase.SHUT);
    }

    @Test
    void steepsFurtherAndDarkerAsItIsTaken()
    {
        float steeped = -1, day = 2;
        for (int landing = 0; landing <= GateLook.STEPS; landing++)
        {
            assertThat(DoorLook.steepedTo(open(landing, 0, 0))).isGreaterThan(steeped);
            steeped = DoorLook.steepedTo(open(landing, 0, 0));
        }
        for (int taken = 1; taken <= GateLook.STEPS; taken++)
        {
            var look = open(GateLook.STEPS, taken, 0);
            assertThat(DoorLook.steepedTo(look)).isGreaterThan(steeped);
            assertThat(DoorLook.dayOf(look)).isLessThanOrEqualTo(day);
            steeped = DoorLook.steepedTo(look);
            day = DoorLook.dayOf(look);
        }
        assertThat(DoorLook.dayOf(open(0, 0, 0))).isEqualTo(1);
    }
}
