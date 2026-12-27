package net.voxelindustry.voidheart.common.content.star.nursery;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryLayout.Kind;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

class NurseryLayoutTest
{
    private static HashSet<BlockPos> placed()
    {
        var placed = new HashSet<BlockPos>();
        for (var part : NurseryLayout.parts())
            assertThat(placed.add(part.offset())).as(part.toString()).isTrue();
        return placed;
    }

    @Test
    void itTakesFourSluicesTwentyKerbsAndTwentyEightRibs()
    {
        assertThat(placed()).hasSize(52).doesNotContain(BlockPos.ZERO);
        assertThat(NurseryLayout.parts().stream().filter(part -> part.part().kind() == Kind.SLUICE)).hasSize(4);
        assertThat(NurseryLayout.parts().stream().filter(part -> part.part().kind() == Kind.KERB)).hasSize(20);
        assertThat(NurseryLayout.parts().stream().filter(part -> part.part().kind() == Kind.RIB)).hasSize(28);
    }

    @Test
    void theRimClosesRoundTheMouth()
    {
        var level = placed();
        level.removeIf(offset -> offset.getY() != -NurseryLayout.HEIGHT);
        for (int spot = 1; spot <= NurseryLayout.MOUTHS; spot++)
            assertThat(level.add(NurseryLayout.mouth(spot))).as("mouth " + spot).isTrue();
        assertThat(level).hasSize(49);
        for (var offset : level)
            assertThat(Math.max(Math.abs(offset.getX()), Math.abs(offset.getZ()))).isLessThanOrEqualTo(NurseryLayout.REACH);
    }

    /** From the lance every block is reached face to face, so nothing of it hangs loose. */
    @Test
    void everyBlockIsJoinedToTheLance()
    {
        var left = placed();
        var next = new ArrayDeque<BlockPos>();
        next.add(BlockPos.ZERO);
        while (!next.isEmpty())
        {
            var at = next.poll();
            for (var way : Direction.values())
            {
                if (left.remove(at.relative(way)))
                    next.add(at.relative(way));
            }
        }
        assertThat(left).isEmpty();
    }

    @Test
    void theBeamsWayAndTheMouthAreClear()
    {
        var placed = placed();
        for (int y = 1 - NurseryLayout.HEIGHT; y < 0; y++)
            assertThat(placed).doesNotContain(new BlockPos(0, y, 0));
        // Room to walk round over the mouth, under where the ribs lean in
        for (int spot = 1; spot <= NurseryLayout.MOUTHS; spot++)
        {
            for (int up = 1; up <= 3; up++)
                assertThat(placed).doesNotContain(NurseryLayout.mouth(spot).above(up));
        }
    }

    @Test
    void aBlockKnowsItsLanceByItsSpotAndSide()
    {
        for (var placed : NurseryLayout.parts())
        {
            var part = NurseryLayout.part(placed.part().kind(), placed.part().spot());
            assertThat(part.offset(placed.side())).isEqualTo(placed.offset());
        }
        assertThat(NurseryLayout.part(Kind.RIB, 1).offset(Direction.EAST)).isEqualTo(new BlockPos(3, -4, 0));
        assertThat(NurseryLayout.part(Kind.RIB, 1).offset(Direction.SOUTH)).isEqualTo(new BlockPos(0, -4, 3));
    }
}
