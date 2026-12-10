package net.voxelindustry.voidheart.common.curse;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CreedSiteTest
{
    /**
     * A floor at y 0 under open air, with a ring of walls around the origin at the given half width and open ground beyond, dark unless lit.
     */
    private record Room(int half, boolean lit, int height) implements CreedSite.Terrain
    {
        @Override
        public boolean wall(int x, int y, int z)
        {
            return y <= 0 || y <= height && (Math.abs(x) == half && Math.abs(z) <= half || Math.abs(z) == half && Math.abs(x) <= half);
        }

        @Override
        public boolean open(int x, int y, int z)
        {
            return !wall(x, y, z);
        }

        @Override
        public boolean floor(int x, int y, int z)
        {
            return wall(x, y, z);
        }

        @Override
        public boolean dark(int x, int y, int z)
        {
            return !lit;
        }
    }

    @Test
    void findsADoorwayInADarkRoom()
    {
        var room = new Room(9, false, 4);
        for (long seed = 0; seed < 16; seed++)
        {
            var site = CreedSite.find(room, 0.5, 1, 0.5, seed);
            assertThat(site).as("seed " + seed).isNotNull();
            assertThat(site.y()).isEqualTo(1);
            assertThat(room.wall(site.x(), site.y(), site.z())).isTrue();
            assertThat(room.wall(site.x(), site.y() + 1, site.z())).isTrue();
            assertThat(room.open(site.airX(), site.y(), site.airZ())).isTrue();
            assertThat(room.open(site.airX(), site.y() + 1, site.airZ())).isTrue();
            assertThat(Math.abs(site.faceX()) + Math.abs(site.faceZ())).isEqualTo(1);
            // The face looks back toward the player
            double toPlayerX = 0.5 - site.doorX();
            double toPlayerZ = 0.5 - site.doorZ();
            assertThat(toPlayerX * site.faceX() + toPlayerZ * site.faceZ()).isPositive();
            double away = Math.hypot(toPlayerX, toPlayerZ);
            assertThat(away).isBetween((double) CreedSite.NEAREST - 1, (double) CreedSite.FARTHEST + 1);
        }
    }

    @Test
    void noneInTheLight()
    {
        assertThat(CreedSite.find(new Room(9, true, 4), 0.5, 1, 0.5, 3)).isNull();
    }

    @Test
    void noneWhenEveryWallIsTooNearOrTooFar()
    {
        assertThat(CreedSite.find(new Room(3, false, 4), 0.5, 1, 0.5, 3)).isNull();
        // Reached by the scan, about 14.5 blocks off, but past the farthest a doorway may be
        assertThat(CreedSite.find(new Room(15, false, 4), 0.5, 1, 0.5, 3)).isNull();
        assertThat(CreedSite.find(new Room(30, false, 4), 0.5, 1, 0.5, 3)).isNull();
    }

    @Test
    void noneInAWallTooLowForADoor()
    {
        // A wall one block high: the eye passes over it
        assertThat(CreedSite.find(new Room(9, false, 1), 0.5, 1, 0.5, 3)).isNull();
    }
}
