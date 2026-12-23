package net.voxelindustry.voidheart.common.content.abysswell;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.abysswell.WellLayout.Kind;
import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

class WellLayoutTest
{
    @Test
    void fillsThreeBlocksASideRoundTheHeart()
    {
        for (var facing : Direction.Plane.HORIZONTAL)
        {
            var places = new HashSet<BlockPos>();
            for (var part : WellLayout.parts())
            {
                var at = part.offset(facing);
                assertThat(Math.max(Math.abs(at.getX()), Math.max(Math.abs(at.getY()), Math.abs(at.getZ())))).isEqualTo(1);
                places.add(at);
            }
            assertThat(places).hasSize(26).doesNotContain(BlockPos.ZERO);
        }
    }

    @Test
    void itsMirrorIsTheWholeFrontAndItsThroatTheMiddleOfTheBack()
    {
        for (var facing : Direction.Plane.HORIZONTAL)
        {
            for (var part : WellLayout.parts())
            {
                var at = part.offset(facing);
                int front = at.getX() * facing.getStepX() + at.getZ() * facing.getStepZ();
                assertThat(part.kind() == Kind.PANE).isEqualTo(front == 1);
                if (part.kind() == Kind.THROAT)
                    assertThat(at).isEqualTo(BlockPos.ZERO.relative(facing.getOpposite()));
            }
        }
    }

    @Test
    void countsEachKindFromOne()
    {
        for (var kind : Kind.values())
        {
            var spots = WellLayout.parts().stream().filter(part -> part.kind() == kind).map(WellLayout.Part::spot).toList();
            int wanted = switch (kind)
            {
                case PANE -> WellLayout.PANES;
                case STAY -> WellLayout.STAYS;
                case CASING -> WellLayout.CASINGS;
                case THROAT -> 1;
            };
            assertThat(spots).hasSize(wanted).doesNotHaveDuplicates().allMatch(spot -> spot >= 1 && spot <= wanted);
        }
    }

    @Test
    void aBlockFindsTheHeartItStandsRound()
    {
        var heart = new BlockPos(5, 64, -9);
        for (var facing : Direction.Plane.HORIZONTAL)
        {
            for (var part : WellLayout.parts())
                assertThat(WellLayout.heartsAround(heart.offset(part.offset(facing)), part.kind())).contains(heart);
        }
    }
}
