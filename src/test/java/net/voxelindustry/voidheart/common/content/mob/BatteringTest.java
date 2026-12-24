package net.voxelindustry.voidheart.common.content.mob;

import net.voxelindustry.voidheart.common.content.mob.Battering.Next;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BatteringTest
{
    @Test
    void harderWallsBuyMoreTimeButNoneHolds()
    {
        assertThat(Battering.blows(0)).as("glass").isEqualTo(2);
        assertThat(Battering.blows(2)).as("cobblestone").isEqualTo(2);
        assertThat(Battering.blows(50)).as("obsidian").isBetween(3, 10);
        assertThat(Battering.blows(5000)).isEqualTo(Battering.blows(50));
    }

    @Test
    void itBattersOnceStuckAndResurfacesOnlyWithNothingToBreak()
    {
        assertThat(Battering.next(0, true)).isEqualTo(Next.GO_ON);
        assertThat(Battering.next(Battering.STUCK_TICKS, true)).isEqualTo(Next.BATTER);
        assertThat(Battering.next(Battering.STUCK_TICKS, false)).isEqualTo(Next.GO_ON);
        assertThat(Battering.next(Battering.RESURFACE_TICKS, false)).isEqualTo(Next.RESURFACE);
        assertThat(Battering.next(Battering.RESURFACE_TICKS, true)).isEqualTo(Next.BATTER);
    }
}
