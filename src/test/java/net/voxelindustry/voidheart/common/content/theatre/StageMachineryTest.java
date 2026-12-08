package net.voxelindustry.voidheart.common.content.theatre;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class StageMachineryTest
{
    private static final int DECK = 6;

    @Test
    void joinedTraps_springTogetherUpToTheirLimit()
    {
        Set<BlockPos> traps = new HashSet<>();
        for (int x = 0; x < 6; x++)
        {
            for (int z = 0; z < 4; z++)
                traps.add(new BlockPos(x, 0, z));
        }
        // A trap apart from the patch, and one a level down, are never joined to it
        traps.add(new BlockPos(10, 0, 0));
        traps.add(new BlockPos(0, -1, 0));

        var joined = StageTraps.joined(new BlockPos(0, 0, 0), traps::contains, StageTrapBlock.MOST_JOINED);
        assertThat(joined).hasSize(StageTrapBlock.MOST_JOINED).allSatisfy(pos -> assertThat(pos.getY()).isZero()).doesNotContain(new BlockPos(10, 0, 0));
        assertThat(StageTraps.joined(new BlockPos(0, 0, 0), traps::contains, 100)).hasSize(24);
    }

    @Test
    void liftAtRest_risesUntilFlushWithTheDeckAround()
    {
        var platform = platform(0);
        Set<BlockPos> solid = new HashSet<>(floorUnder(platform));
        solid.addAll(deckAround(platform));
        assertThat(StageLift.travel(platform, solid::contains)).isEqualTo(DECK);
    }

    @Test
    void raisedLift_sinksBackToTheFloor()
    {
        var raised = platform(DECK);
        Set<BlockPos> solid = new HashSet<>(floorUnder(platform(0)));
        solid.addAll(deckAround(platform(0)));
        assertThat(StageLift.travel(raised, solid::contains)).isEqualTo(-DECK);
    }

    @Test
    void lift_stopsUnderWhateverBlocksItsShaft()
    {
        var platform = platform(0);
        Set<BlockPos> solid = new HashSet<>(floorUnder(platform));
        solid.addAll(deckAround(platform));
        solid.add(platform.getFirst().above(4));
        assertThat(StageLift.travel(platform, solid::contains)).isEqualTo(3);
    }

    @Test
    void lift_neverTravelsFurtherThanItsCables()
    {
        var platform = platform(0);
        Set<BlockPos> solid = new HashSet<>(floorUnder(platform));
        assertThat(StageLift.travel(platform, solid::contains)).isEqualTo(StageLift.MOST_STEPS);
        assertThat(StageLift.travel(List.of(), pos -> true)).isZero();
    }

    private static List<BlockPos> platform(int y)
    {
        var platform = new ArrayList<BlockPos>();
        for (int x = 0; x < 2; x++)
        {
            for (int z = 0; z < 2; z++)
                platform.add(new BlockPos(x, y, z));
        }
        return platform;
    }

    private static List<BlockPos> floorUnder(List<BlockPos> platform)
    {
        return platform.stream().map(BlockPos::below).toList();
    }

    private static List<BlockPos> deckAround(List<BlockPos> platform)
    {
        var deck = new ArrayList<BlockPos>();
        for (int x = -2; x < 4; x++)
        {
            for (int z = -2; z < 4; z++)
            {
                var pos = new BlockPos(x, DECK, z);
                if (platform.stream().noneMatch(lift -> lift.getX() == pos.getX() && lift.getZ() == pos.getZ()))
                    deck.add(pos);
            }
        }
        return deck;
    }
}
