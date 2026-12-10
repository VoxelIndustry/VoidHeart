package net.voxelindustry.voidheart.common.content.abomination;

import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BloodClotsTest
{
    private static boolean clotsAt(int difficulty)
    {
        var origin = new DungeonAddress(DungeonSize.SMALL, DungeonTheme.CATHEDRAL, difficulty, 0).origin();
        return BloodClots.deepDungeonAt(origin.getX(), origin.getZ());
    }

    @Test
    void deepDungeonAt_givenTheDeepestDepths_thenClotsForm()
    {
        for (var depth = AbominationBalance.VOID_CLOT_DEPTH; depth <= DungeonAddress.MAX_DIFFICULTY; depth++)
            assertThat(clotsAt(depth)).as("depth %d", depth).isTrue();
    }

    @Test
    void deepDungeonAt_givenShallowerDepths_thenNone()
    {
        for (var depth = DungeonAddress.MIN_DIFFICULTY; depth < AbominationBalance.VOID_CLOT_DEPTH; depth++)
            assertThat(clotsAt(depth)).as("depth %d", depth).isFalse();
    }

    @Test
    void deepDungeonAt_givenNoDungeon_thenNone()
    {
        var origin = new DungeonAddress(DungeonSize.MEDIUM, DungeonTheme.DEPTHS, 5, 0).origin();
        assertThat(BloodClots.deepDungeonAt(origin.getX(), origin.getZ() - 1024)).isFalse();
    }
}
