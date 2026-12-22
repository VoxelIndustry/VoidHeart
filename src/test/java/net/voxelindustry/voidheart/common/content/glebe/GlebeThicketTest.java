package net.voxelindustry.voidheart.common.content.glebe;

import net.voxelindustry.voidheart.common.content.glebe.GlebeThicket.Column;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GlebeThicketTest
{
    @Test
    void itStandsSquareToTheWayTheFoeComes()
    {
        assertThat(GlebeThicket.row(0, 0, 2.5, 0.9, 0.3, false)).containsExactlyInAnyOrder(new Column(0, -1), new Column(0, 0), new Column(0, 1));
        assertThat(GlebeThicket.row(0, 0, -1.5, 0.5, 0.3, false)).containsExactlyInAnyOrder(new Column(0, -1), new Column(0, 0), new Column(0, 1));
        assertThat(GlebeThicket.row(-4, 7, -3.2, 5.1, 0.3, false)).containsExactlyInAnyOrder(new Column(-5, 7), new Column(-4, 7), new Column(-3, 7));
    }

    @Test
    void itsMiddleComesFirst()
    {
        assertThat(GlebeThicket.row(3, 3, 6, 3.5, 0.3, false).getFirst()).isEqualTo(new Column(3, 3));
    }

    @Test
    void itNeverRisesWhereItsFoeStands()
    {
        for (double x = -3; x <= 4; x += 0.1)
        {
            for (double z = -3; z <= 4; z += 0.1)
            {
                for (var column : GlebeThicket.row(0, 0, x, z, 0.3, true))
                {
                    boolean over = x + 0.3 > column.x() + 1E-6 && x - 0.3 < column.x() + 1 - 1E-6
                                   && z + 0.3 > column.z() + 1E-6 && z - 0.3 < column.z() + 1 - 1E-6;
                    assertThat(over).as("a foe at " + x + ", " + z + " in " + column).isFalse();
                }
            }
        }
        assertThat(GlebeThicket.row(0, 0, 0.6, 0.4, 0.3, false)).isEmpty();
    }

    @Test
    void aGreatPlantsIsWiderAndTaller()
    {
        assertThat(GlebeThicket.row(0, 0, 3, 0.5, 0.3, true)).hasSize(5);
        assertThat(GlebeThicket.height(true)).isGreaterThan(GlebeThicket.height(false));
    }
}
