package net.voxelindustry.voidheart.common.content.hoard.shelf;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class ShelfLayoutTest
{
    @Test
    void middleOfEachPlace_isAimedAtAsThatPlace()
    {
        for (int place = 0; place < ShelfLayout.PLACES; place++)
            assertThat(ShelfLayout.placeAt(ShelfLayout.across(place), ShelfLayout.floor(place) + ShelfLayout.CELL / 32D)).isEqualTo(place);
    }

    @Test
    void boardsAndPosts_areNoPlace()
    {
        assertThat(ShelfLayout.placeAt(0.5 / 16, 0.5)).isEqualTo(ShelfLayout.NONE);
        assertThat(ShelfLayout.placeAt(15.5 / 16, 0.5)).isEqualTo(ShelfLayout.NONE);
        assertThat(ShelfLayout.placeAt(0.3, 0.5 / 16)).isEqualTo(ShelfLayout.NONE);
        assertThat(ShelfLayout.placeAt(0.3, 8.5 / 16)).isEqualTo(ShelfLayout.NONE);
    }

    @Test
    void across_runsRightwardSeenFromBeforeEachFront()
    {
        for (var facing : Direction.Plane.HORIZONTAL)
        {
            // Looking at the front, the viewer's right is a quarter turn counter-clockwise of the way it faces
            var right = facing.getCounterClockWise();
            double x = 0.5 + right.getStepX() * 0.4;
            double z = 0.5 + right.getStepZ() * 0.4;
            assertThat(ShelfLayout.acrossOf(facing, x, z)).as("%s", facing).isCloseTo(0.9, within(1e-9));
        }
    }
}
