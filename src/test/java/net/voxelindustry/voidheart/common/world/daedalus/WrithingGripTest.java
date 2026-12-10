package net.voxelindustry.voidheart.common.world.daedalus;

import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.world.daedalus.WrithingGrip.Event;
import static net.voxelindustry.voidheart.common.world.daedalus.WrithingGrip.Stage;
import static org.assertj.core.api.Assertions.assertThat;

class WrithingGripTest
{
    /** Steps a hold the given ticks, touching or not, and returns the last event. */
    private static Event run(WrithingGrip.Hold hold, int ticks, boolean touching, boolean player)
    {
        var last = Event.NONE;
        for (int i = 0; i < ticks; i++)
        {
            var event = hold.step(touching, player);
            if (event != Event.NONE)
                last = event;
        }
        return last;
    }

    @Test
    void swallowsAfterTwoSecondsAgainstTheWall()
    {
        var hold = new WrithingGrip.Hold();
        for (int tick = 1; tick < WrithingGrip.SWALLOW_AFTER; tick++)
        {
            var event = hold.step(true, true);
            assertThat(event).isEqualTo(tick == WrithingGrip.RIPPLE_AFTER ? Event.RIPPLE : Event.NONE);
        }
        assertThat(hold.stage()).isEqualTo(Stage.RIPPLING);
        assertThat(hold.step(true, true)).isEqualTo(Event.SWALLOW);
        assertThat(hold.stage()).isEqualTo(Stage.SWALLOWED);
    }

    @Test
    void brushingPastSettlesAndForgets()
    {
        var hold = new WrithingGrip.Hold();
        run(hold, WrithingGrip.SWALLOW_AFTER - 5, true, true);
        assertThat(hold.stage()).isEqualTo(Stage.RIPPLING);

        // A few ticks off the wall don't break the contact, one more does
        assertThat(run(hold, WrithingGrip.GRACE, false, true)).isEqualTo(Event.NONE);
        assertThat(hold.step(false, true)).isEqualTo(Event.SETTLE);
        assertThat(hold.reached()).isEqualTo(WrithingGrip.SWALLOW_AFTER - 5);
        assertThat(run(hold, WrithingGrip.SETTLE_TICKS - 1, false, true)).isEqualTo(Event.NONE);
        assertThat(hold.step(false, true)).isEqualTo(Event.FORGET);
        assertThat(hold.isIdle()).isTrue();
    }

    @Test
    void shortGapsStillCountAsStayingAgainstIt()
    {
        var hold = new WrithingGrip.Hold();
        int touched = 0;
        Event last = Event.NONE;
        while (last != Event.SWALLOW && touched < 200)
        {
            last = run(hold, 3, true, true);
            touched += 3;
            if (last != Event.SWALLOW)
                last = run(hold, WrithingGrip.GRACE, false, true) == Event.SETTLE ? Event.SETTLE : last;
            assertThat(last).isNotEqualTo(Event.SETTLE);
        }
        assertThat(hold.stage()).isEqualTo(Stage.SWALLOWED);
        assertThat(touched).isBetween(WrithingGrip.SWALLOW_AFTER, WrithingGrip.SWALLOW_AFTER + 2);
    }

    @Test
    void aSwallowedPlayerIsHurtUntilTheyTearFree()
    {
        var hold = new WrithingGrip.Hold();
        hold.swallow();
        int hurts = 0;
        for (int tick = 1; tick <= WrithingGrip.MOB_HOLD * 3; tick++)
        {
            var event = hold.step(true, true);
            assertThat(event).isIn(Event.NONE, Event.HURT);
            if (event == Event.HURT)
            {
                hurts++;
                assertThat(tick % WrithingGrip.HURT_EVERY).isZero();
            }
        }
        assertThat(hurts).isEqualTo(WrithingGrip.MOB_HOLD * 3 / WrithingGrip.HURT_EVERY);
        assertThat(hold.stage()).isEqualTo(Stage.SWALLOWED);
    }

    @Test
    void aMobIsHeldThenSpatOutUnhurt()
    {
        var hold = new WrithingGrip.Hold();
        hold.swallow();
        for (int tick = 1; tick < WrithingGrip.MOB_HOLD; tick++)
            assertThat(hold.step(true, false)).isEqualTo(Event.NONE);
        assertThat(hold.step(true, false)).isEqualTo(Event.SPIT);
        assertThat(hold.stage()).isEqualTo(Stage.SPAT);
    }

    @Test
    void blowsTearFreeOnlyWhenSpacedOut()
    {
        var hold = new WrithingGrip.Hold();
        assertThat(hold.strike()).isEqualTo(WrithingGrip.Blow.LOST);
        hold.swallow();
        for (int blow = 1; blow < WrithingGrip.STRIKES; blow++)
        {
            assertThat(hold.strike()).isEqualTo(WrithingGrip.Blow.LOOSENED);
            // Spamming the button between blows lands nothing
            assertThat(hold.strike()).isEqualTo(WrithingGrip.Blow.LOST);
            run(hold, WrithingGrip.STRIKE_SPACING, true, true);
        }
        assertThat(hold.strikes()).isEqualTo(WrithingGrip.STRIKES - 1);
        assertThat(hold.strike()).isEqualTo(WrithingGrip.Blow.TORN_FREE);
        assertThat(hold.stage()).isEqualTo(Stage.SPAT);
    }

    @Test
    void whatWasSpatOutSlipsTheWallsAWhile()
    {
        var hold = new WrithingGrip.Hold();
        hold.swallow();
        hold.spit();
        assertThat(run(hold, WrithingGrip.SPAT_TICKS - 1, true, true)).isEqualTo(Event.NONE);
        assertThat(hold.step(true, true)).isEqualTo(Event.FORGET);
        assertThat(hold.stage()).isEqualTo(Stage.FREE);
        assertThat(run(hold, WrithingGrip.SWALLOW_AFTER, true, true)).isEqualTo(Event.SWALLOW);
    }

    /** Living stone at x = 10 and beyond, nothing else. */
    private static boolean wallEast(int x, int y, int z)
    {
        return x >= 10;
    }

    @Test
    void findsTheWallASideTouches()
    {
        var contact = WrithingGrip.contact(9.4, 64, 4.7, 10, 65.8, 5.3, 65.62, WrithingGripTest::wallEast);
        assertThat(contact).isEqualTo(new WrithingGrip.Contact(10, 65, 5, 1, 0));
        assertThat(contact.face()).isEqualTo(10);
        assertThat(contact.gap(9.4, 4.7, 10, 5.3)).isZero();

        // A hair off the face still counts, a step off doesn't
        assertThat(WrithingGrip.contact(9.36, 64, 4.7, 9.96, 65.8, 5.3, 65.62, WrithingGripTest::wallEast)).isNotNull();
        assertThat(WrithingGrip.contact(9.2, 64, 4.7, 9.8, 65.8, 5.3, 65.62, WrithingGripTest::wallEast)).isNull();
    }

    @Test
    void findsWallsOnEverySide()
    {
        WrithingGrip.Living west = (x, y, z) -> x <= 9;
        var contact = WrithingGrip.contact(10, 64, 4.7, 10.6, 65.8, 5.3, 65.62, west);
        assertThat(contact).isEqualTo(new WrithingGrip.Contact(9, 65, 5, -1, 0));
        assertThat(contact.face()).isEqualTo(10);

        WrithingGrip.Living south = (x, y, z) -> z >= 6;
        assertThat(WrithingGrip.contact(4.7, 64, 5.4, 5.3, 65.8, 6, 65.62, south)).isEqualTo(new WrithingGrip.Contact(5, 65, 6, 0, 1));
        WrithingGrip.Living north = (x, y, z) -> z <= 5;
        var northern = WrithingGrip.contact(4.7, 64, 6, 5.3, 65.8, 6.6, 65.62, north);
        assertThat(northern).isEqualTo(new WrithingGrip.Contact(5, 65, 5, 0, -1));
        assertThat(northern.gap(4.7, 6.2, 5.3, 6.8)).isEqualTo(0.2, org.assertj.core.data.Offset.offset(1e-9));
    }

    @Test
    void aCreatureMovedAlongTheWallIsNoLongerBeforeIt()
    {
        var contact = new WrithingGrip.Contact(10, 65, 5, 1, 0);
        assertThat(contact.before(9.4, 64, 4.7, 10, 65.8, 5.3)).isTrue();
        // Half a block past the block's edge across the face, or up it, still counts
        assertThat(contact.before(9.4, 64, 5.9, 10, 65.8, 6.4)).isTrue();
        assertThat(contact.before(9.4, 66.2, 4.7, 10, 68, 5.3)).isTrue();
        // A teleport along the wall, no further out, leaves it
        assertThat(contact.before(9.4, 64, 8.7, 10, 65.8, 9.3)).isFalse();
        assertThat(contact.before(9.4, 70, 4.7, 10, 71.8, 5.3)).isFalse();

        var northern = new WrithingGrip.Contact(5, 65, 5, 0, -1);
        assertThat(northern.before(4.7, 64, 6, 5.3, 65.8, 6.6)).isTrue();
        assertThat(northern.before(1.7, 64, 6, 2.3, 65.8, 6.6)).isFalse();
    }

    @Test
    void theFloorAndDeadStoneHoldNothing()
    {
        // Standing on living stone with no wall beside
        assertThat(WrithingGrip.contact(4.7, 64, 4.7, 5.3, 65.8, 5.3, 65.62, (x, y, z) -> y < 64)).isNull();
        // Against a wall that isn't living
        assertThat(WrithingGrip.contact(9.4, 64, 4.7, 10, 65.8, 5.3, 65.62, (x, y, z) -> false)).isNull();
    }

    @Test
    void aWallGrazedAtOneEdgeStillCounts()
    {
        // Only the column of blocks at z = 5 is living, and the box reaches a tenth of a block past z = 5 on its far edge
        WrithingGrip.Living pillar = (x, y, z) -> x >= 10 && z == 5;
        var contact = WrithingGrip.contact(9.4, 64, 4.5, 10, 65.8, 5.1, 65.62, pillar);
        assertThat(contact).isNotNull();
        assertThat(contact.z()).isEqualTo(5);
    }

    @Test
    void theSideTouchingMostWinsACorner()
    {
        // Living stone east, and one block of it north at the eyes only
        WrithingGrip.Living corner = (x, y, z) -> x >= 10 || z <= 4 && y == 65;
        var contact = WrithingGrip.contact(9.4, 64, 5, 10, 65.8, 5.6, 65.62, corner);
        assertThat(contact.stepX()).isEqualTo(1);
    }
}
