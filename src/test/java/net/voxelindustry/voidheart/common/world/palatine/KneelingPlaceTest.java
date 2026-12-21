package net.voxelindustry.voidheart.common.world.palatine;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class KneelingPlaceTest
{
    private static final long[] SEEDS = { 1234L, 77L, -5700478399615702835L };
    private static final int CELLS = 3;

    /**
     * Each stands whole as the world is written, whichever cells it spans: a socket set in the floor one can stand on, five cushions round it with room
     * over them, a green line round them and a pier wound with lit fins behind them.
     */
    @Test
    void standsWhole()
    {
        int places = 0;
        for (long seed : SEEDS)
        {
            var region = new PalatineRegion(seed);
            for (int i = -CELLS; i <= CELLS; i++)
            {
                for (int j = -CELLS; j <= CELLS; j++)
                {
                    for (var spot : PalatinePlans.get(seed, new NodePos(i, j)).spots)
                    {
                        if (!spot.kindOf().equals("kneeling"))
                            continue;
                        String name = "the kneeling place at " + spot.x() + " " + spot.y() + " " + spot.z() + " of seed " + seed;
                        assertThat(region.get(spot.x(), spot.y() - 1, spot.z())).as("the socket of " + name).isEqualTo(PalatineMaterial.SOCKET);
                        assertThat(region.canStand(spot.x(), spot.y(), spot.z())).as("standing on the socket of " + name).isTrue();
                        int cushions = 0;
                        int line = 0;
                        int fins = 0;
                        int reach = KneelingPlace.OUT + PalatineVolumes.WALL;
                        for (int x = spot.x() - reach; x <= spot.x() + reach; x++)
                        {
                            for (int z = spot.z() - reach; z <= spot.z() + reach; z++)
                            {
                                double out = Math.hypot(x - spot.x(), z - spot.z());
                                if (out <= KneelingPlace.KNEEL + 1 && region.get(x, spot.y(), z) == PalatineMaterial.METAL)
                                {
                                    cushions++;
                                    assertThat(region.isAir(x, spot.y() + 1, z) && region.isAir(x, spot.y() + 2, z)).as("room over a cushion of " + name).isTrue();
                                }
                                if (out <= KneelingPlace.LINE + 1 && region.get(x, spot.y() - 1, z) == PalatineMaterial.GREEN)
                                    line++;
                                if (region.get(x, spot.y() + 8, z) == PalatineMaterial.LIGHT)
                                    fins++;
                            }
                        }
                        assertThat(cushions).as("the cushions of " + name).isEqualTo(KneelingPlace.CUSHIONS);
                        assertThat(line).as("the green line round " + name).isGreaterThanOrEqualTo(30);
                        assertThat(fins).as("the lit fins round the pier of " + name).isPositive();
                        places++;
                        System.out.printf("Seed %d: %s%n", seed, name);
                    }
                }
            }
        }
        System.out.printf("%d kneeling places%n", places);
        assertThat(places).isPositive();
    }

    /** A kneeling place whose pier stands in one cell and one of whose cushions lies in the next, which once left that cushion out. */
    @Test
    void layWholeAcrossACellEdge()
    {
        long key = -5700478399615702835L;
        var region = new PalatineRegion(key);
        int x = 11808, y = 0, z = -6878;
        assertThat(region.get(x, y - 1, z)).isEqualTo(PalatineMaterial.SOCKET);
        int cushions = 0;
        for (int dx = -5; dx <= 5; dx++)
        {
            for (int dz = -5; dz <= 5; dz++)
            {
                if (region.get(x + dx, y, z + dz) == PalatineMaterial.METAL)
                    cushions++;
            }
        }
        assertThat(cushions).as("the cushions round the socket on both sides of the cell's edge").isEqualTo(KneelingPlace.CUSHIONS);
    }
}
