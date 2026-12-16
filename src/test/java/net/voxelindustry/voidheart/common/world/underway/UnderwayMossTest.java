package net.voxelindustry.voidheart.common.world.underway;

import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Condensate moss creeps a block or two down the bare wall under about a third of the lengths of steam main, on the main's own wall, in open air with
 * no prop, and nowhere else.
 */
class UnderwayMossTest
{
    private static final long[] SEEDS = { 1L, 1234L };
    private static final int RANGE = 2;
    private static final int[] DX = { 0, 1, 0, -1 };
    private static final int[] DZ = { -1, 0, 1, 0 };

    @Test
    void mossCreepsDownTheWallUnderAThirdOfTheMains()
    {
        int mains = 0, mossed = 0;
        for (long seed : SEEDS)
        {
            for (int dz = -RANGE; dz <= RANGE; dz++)
            {
                for (int dx = -RANGE; dx <= RANGE; dx++)
                {
                    var pos = new DistrictPos(dx, dz);
                    if (Ateliers.at(seed, pos) != null)
                        continue;
                    var fort = UnderwayPlans.fort(seed, pos);
                    var canvas = new UnderwayCanvas(DistrictPos.PITCH, DistrictPos.PITCH);
                    canvas.reset(fort.pos().originX(), fort.pos().originZ());
                    UnderwayPlans.paint(seed, canvas);
                    for (int x = canvas.minX(); x <= canvas.maxX(); x++)
                    {
                        for (int z = canvas.minZ(); z <= canvas.maxZ(); z++)
                        {
                            for (int y = UnderwayLevels.LIVING_FLOOR; y <= UnderwayLevels.LIVING_FLOOR + 12; y++)
                            {
                                var prop = canvas.propAt(x, y, z);
                                if (prop != null && UnderwayMoss.isMain(prop))
                                {
                                    mains++;
                                    if (UnderwayMoss.wallSide(canvas, x, y - 1, z) >= 0)
                                        mossed++;
                                }
                                int wall = UnderwayMoss.wallSide(canvas, x, y, z);
                                if (wall < 0)
                                    continue;
                                String at = x + " " + y + " " + z + " under " + pos + " seed " + seed;
                                assertThat(canvas.get(x, y, z)).as("moss at %s", at).isEqualTo(UnderwayMaterial.AIR);
                                assertThat(canvas.propAt(x, y, z)).as("moss over a prop at %s", at).isNull();
                                assertThat(canvas.get(x + DX[wall], y, z + DZ[wall])).as("moss on no wall at %s", at).isEqualTo(UnderwayMaterial.SHELL);
                                boolean under = false;
                                for (int up = 1; up <= UnderwayMoss.MOST_DRIP; up++)
                                {
                                    var above = canvas.propAt(x, y + up, z);
                                    under |= above != null && UnderwayMoss.isMain(above);
                                }
                                assertThat(under).as("moss under no main at %s", at).isTrue();
                            }
                        }
                    }
                }
            }
        }
        assertThat(mains).isGreaterThan(100);
        assertThat((double) mossed / mains).as("%d of %d mains sweat moss", mossed, mains).isBetween(0.15, 0.45);
    }
}
