package net.voxelindustry.voidheart.common.curse;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AlmsSiteTest
{
    /** Flat ground at y 0, open above, with a wall along x = wallX if any. */
    private record Field(int wallX) implements PsalmSite.Terrain
    {
        @Override
        public boolean standsOn(int x, int y, int z)
        {
            return y == 0 || x == wallX && y <= 3;
        }

        @Override
        public boolean open(int x, int y, int z)
        {
            return y > 0 && !(x == wallX && y <= 3);
        }
    }

    @Test
    void rarerEnchantedAndFinerThingsSeemWorthMore()
    {
        int dirt = AlmsSite.worth("minecraft", "dirt", 0, false, 64);
        int iron = AlmsSite.worth("minecraft", "iron_sword", 0, false, 1);
        int diamond = AlmsSite.worth("minecraft", "diamond_sword", 0, false, 1);
        int enchanted = AlmsSite.worth("minecraft", "iron_sword", 0, true, 1);
        int netherite = AlmsSite.worth("minecraft", "netherite_sword", 2, false, 1);
        int ours = AlmsSite.worth("voidheart", "ravenous_gold_pickaxe", 1, false, 1);
        assertThat(iron).isGreaterThan(dirt);
        assertThat(diamond).isGreaterThan(iron);
        assertThat(enchanted).isGreaterThan(diamond);
        assertThat(netherite).isGreaterThan(enchanted);
        assertThat(ours).isGreaterThan(enchanted);
    }

    @Test
    void leavesItAheadOnOpenGround()
    {
        // Facing north, yaw 180
        var spot = AlmsSite.find(new Field(Integer.MIN_VALUE), 0.5, 1, 0.5, 180, 4);
        assertThat(spot).isNotNull();
        assertThat(spot.y()).isEqualTo(1);
        double dx = spot.centerX() - 0.5;
        double dz = spot.centerZ() - 0.5;
        assertThat(Math.hypot(dx, dz)).isBetween(AlmsSite.NEAREST - 1.0, AlmsSite.FARTHEST + 1.0);
        assertThat(dz).isNegative();
        assertThat(Math.abs(Math.atan2(dx, -dz))).isLessThan(Math.toRadians(40));
    }

    @Test
    void neverPastAWall()
    {
        // A wall three blocks east: nothing found that way, so ahead to the north still is
        var field = new Field(3);
        for (long seed = 0; seed < 24; seed++)
        {
            var spot = AlmsSite.find(field, 0.5, 1, 0.5, 270, seed);
            assertThat(spot).isNotNull();
            assertThat(spot.x()).isLessThan(3);
        }
    }

    @Test
    void findsTheShoreBeyondWater()
    {
        // Water all round from five blocks out to six, ground beyond it
        PsalmSite.Terrain island = new PsalmSite.Terrain()
        {
            @Override
            public boolean standsOn(int x, int y, int z)
            {
                // From the player at the middle of cell 0, 0 to the middle of this one
                double distance = Math.hypot(x, z);
                return y == 0 && (distance < 4.5 || distance >= 6.5);
            }

            @Override
            public boolean open(int x, int y, int z)
            {
                return y > 0;
            }
        };
        var spot = AlmsSite.find(island, 0.5, 1, 0.5, 180, 4);
        assertThat(spot).isNotNull();
        assertThat(Math.hypot(spot.centerX() - 0.5, spot.centerZ() - 0.5)).isGreaterThanOrEqualTo(6);
    }

    @Test
    void noneWhenBoxedIn()
    {
        PsalmSite.Terrain cell = new PsalmSite.Terrain()
        {
            @Override
            public boolean standsOn(int x, int y, int z)
            {
                return true;
            }

            @Override
            public boolean open(int x, int y, int z)
            {
                return x == 0 && z == 0 && y >= 1;
            }
        };
        assertThat(AlmsSite.find(cell, 0.5, 1, 0.5, 0, 1)).isNull();
    }
}
