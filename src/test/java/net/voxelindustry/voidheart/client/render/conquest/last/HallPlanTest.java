package net.voxelindustry.voidheart.client.render.conquest.last;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashMap;

import static org.assertj.core.api.Assertions.assertThat;

class HallPlanTest
{
    private static final int MOST_HIGH = HallPlan.DAIS_TOP + 18;

    private static HallGrid hall;

    @BeforeAll
    static void lay()
    {
        hall = HallPlan.lay(SeatPlan.MOST_GLOBES);
    }

    @Test
    void nothingStandsInTheWayOfTheViewNorBetweenItAndTheSeat()
    {
        for (int tick = 0; tick <= LastWay.GLIDES; tick += 4)
        {
            var eye = LastWay.eye(tick);
            for (double aside = -0.5; aside <= 0.5; aside += 0.25)
                assertThat(hall.solid(aside, eye.y(), eye.z())).as("in the view's way at " + tick).isFalse();
            for (double high = HallPlan.DAIS_TOP + 3; high < MOST_HIGH; high += 2)
            {
                double y = eye.y(), z = eye.z(), rises = (high - y) / (HallPlan.SEAT_Z - z);
                while (!hall.solid(0.5, y, z))
                {
                    z += 0.1;
                    y += 0.1 * rises;
                }
                assertThat(hall.at(0, (int) Math.floor(y), (int) Math.floor(z))).as("what is seen toward the seat's " + high + " at " + tick)
                        .isIn(HallStuff.GOLD, HallStuff.VELVET, HallStuff.GLOBE);
            }
        }
    }

    @Test
    void bothItsSidesAreAlikeButForTheWorldsOnThem()
    {
        for (int x = 0; x < hall.lowX + hall.wide; x++)
            for (int y = hall.lowY; y < hall.lowY + hall.tall; y++)
                for (int z = hall.lowZ; z < hall.lowZ + hall.deep; z++)
                    assertThat(hall.at(x, y, z)).isEqualTo(hall.at(-1 - x, y, z));
    }

    @Test
    void setsAWholeGlobeForEachWorldUpToNine()
    {
        for (int worlds = 0; worlds <= SeatPlan.MOST_GLOBES + 3; worlds++)
        {
            var globes = globes(HallPlan.lay(worlds));
            assertThat(globes).as(worlds + " worlds").hasSize(Math.min(worlds, SeatPlan.MOST_GLOBES));
            assertThat(globes.values()).allMatch(halves -> halves == 8);
        }
    }

    private static HashMap<Integer, Integer> globes(HallGrid grid)
    {
        var globes = new HashMap<Integer, Integer>();
        for (int x = grid.lowX; x < grid.lowX + grid.wide; x++)
            for (int y = grid.lowY; y < grid.lowY + grid.tall; y++)
                for (int z = grid.lowZ; z < grid.lowZ + grid.deep; z++)
                    if (grid.mark(x, y, z) >= HallStuff.GLOBE.ordinal())
                        globes.merge(grid.mark(x, y, z), 1, Integer::sum);
        return globes;
    }
}
