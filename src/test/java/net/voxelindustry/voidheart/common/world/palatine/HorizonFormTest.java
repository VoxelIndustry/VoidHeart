package net.voxelindustry.voidheart.common.world.palatine;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

class HorizonFormTest
{
    private static final long KEY = Palatine.key(1234L);
    private static final List<NodePos> NODES = nodes();
    private static final int[] SCALES = { 4, 8, 16 };
    /** Quads a cell may take at each scale, so the horizon stays cheap to hold and draw. */
    private static final int[] MOST_QUADS = { 60_000, 24_000, 9_000 };

    /** A few nodes near the middle and a few far out. */
    private static List<NodePos> nodes()
    {
        return List.of(new NodePos(0, 0), new NodePos(1, 0), new NodePos(2, -1), new NodePos(-1, 3), new NodePos(-7, -5), new NodePos(11, 4));
    }

    @Test
    void voxelsAgreeWithThePlanWhereTheyAreWhole()
    {
        var random = new Random(7);
        for (var node : NODES)
        {
            var plan = VolumePlan.cell(KEY, node);
            var grid = HorizonForm.paint(plan).fine();
            int solidWhole = 0;
            int airWhole = 0;
            for (int sample = 0; sample < 3000; sample++)
            {
                int vx = random.nextInt(grid.sizeX);
                int vy = random.nextInt(grid.sizeY);
                int vz = random.nextInt(grid.sizeZ);
                int opaque = 0;
                int total = HorizonForm.FINE * HorizonForm.FINE * HorizonForm.FINE;
                for (int dy = 0; dy < HorizonForm.FINE; dy++)
                {
                    for (int dz = 0; dz < HorizonForm.FINE; dz++)
                    {
                        for (int dx = 0; dx < HorizonForm.FINE; dx++)
                        {
                            var material = plan.materialAt(node.minX() + vx * HorizonForm.FINE + dx, Palatine.MIN_Y + vy * HorizonForm.FINE + dy, node.minZ() + vz * HorizonForm.FINE + dz);
                            if (material.isOpaque())
                                opaque++;
                        }
                    }
                }
                if (opaque == total)
                {
                    solidWhole++;
                    assertThat(grid.solid(vx, vy, vz)).as("voxel %d %d %d of %s is all stone", vx, vy, vz, node).isTrue();
                }
                else if (opaque == 0)
                {
                    airWhole++;
                    assertThat(grid.solid(vx, vy, vz)).as("voxel %d %d %d of %s is all air", vx, vy, vz, node).isFalse();
                }
            }
            assertThat(solidWhole).as("whole stone voxels sampled in %s", node).isGreaterThan(20);
            assertThat(airWhole).as("whole air voxels sampled in %s", node).isGreaterThan(200);
        }
    }

    @Test
    void formsStayWithinTheirBudgetAndLeaveCellSidesOpen()
    {
        for (var node : NODES)
        {
            for (int i = 0; i < SCALES.length; i++)
            {
                long start = System.nanoTime();
                var form = HorizonForm.form(KEY, node, SCALES[i]);
                long micros = (System.nanoTime() - start) / 1000;
                int lit = 0;
                int extended = 0;
                for (int q = 0; q < form.quadCount(); q++)
                {
                    int at = q * HorizonForm.STRIDE;
                    int[] quads = form.quads();
                    int face = quads[at];
                    if (quads[at + 7] > 0)
                        lit++;
                    if (quads[at + 2] > Palatine.MAX_Y || quads[at + 5] <= Palatine.MIN_Y)
                        extended++;
                    // A face across a cell's side would cap the gallery running on into the next cell
                    if (face == 4 || face == 5)
                        assertThat(quads[at + 1]).isStrictlyBetween(0, Palatine.PITCH);
                    if (face == 2 || face == 3)
                        assertThat(quads[at + 3]).isStrictlyBetween(0, Palatine.PITCH);
                }
                System.out.printf("horizon %s scale %d: %d quads, %d lit, %d past the world, %d ms%n", node, SCALES[i], form.quadCount(), lit, extended, micros / 1000);
                assertThat(form.quadCount()).as("quads of %s at %d", node, SCALES[i]).isLessThan(MOST_QUADS[i]);
                assertThat(lit).as("lit quads of %s at %d", node, SCALES[i]).isGreaterThan(0);
            }
        }
    }

    @Test
    void theFrameCarriesOnPastTheWorld()
    {
        for (var node : NODES)
        {
            var form = HorizonForm.form(KEY, node, HorizonForm.FINE);
            int[] quads = form.quads();
            int below = 0;
            for (int at = 0; at < quads.length; at += HorizonForm.STRIDE)
            {
                if (quads[at + 2] == Palatine.MAX_Y + 1)
                    assertThat(quads[at + 5]).isEqualTo(Palatine.MAX_Y + 1 + HorizonForm.EXTENT);
                if (quads[at + 5] == Palatine.MIN_Y)
                {
                    below++;
                    assertThat(quads[at + 2]).isEqualTo(Palatine.MIN_Y - HorizonForm.EXTENT);
                }
            }
            assertThat(below).as("pier faces falling into the abyss under %s", node).isGreaterThan(8);
        }
    }

    @Test
    void litFacesShowTheirLight()
    {
        var random = new Random(11);
        for (var node : NODES)
        {
            var plan = VolumePlan.cell(KEY, node);
            var faces = HorizonForm.paint(plan).litFaces();
            assertThat(faces.size()).as("lit faces of %s", node).isGreaterThan(100);
            int[][] steps = { { 0, -1, 0 }, { 0, 1, 0 }, { 0, 0, -1 }, { 0, 0, 1 }, { -1, 0, 0 }, { 1, 0, 0 } };
            for (int sample = 0; sample < 500; sample++)
            {
                int packed = faces.getInt(random.nextInt(faces.size()));
                int x = node.minX() + (packed & 511);
                int z = node.minZ() + (packed >>> 9 & 511);
                int y = Palatine.MIN_Y + (packed >>> 18 & 1023);
                int[] step = steps[packed >>> 28];
                assertThat(plan.materialAt(x, y, z)).isIn(PalatineMaterial.LIGHT, PalatineMaterial.GLYPH, PalatineMaterial.SCRIPT, PalatineMaterial.CARVED, PalatineMaterial.SOCKET);
                assertThat(PalatinePlans.materialAt(KEY, x + step[0], y + step[1], z + step[2]).isOpaque()).as("before the lit face at %d %d %d", x, y, z).isFalse();
            }
        }
    }

    @Test
    void lightStepsKeepThinLines()
    {
        assertThat(HorizonForm.level(0)).isZero();
        assertThat(HorizonForm.level(1F / 256)).isEqualTo(1);
        assertThat(HorizonForm.level(1F / 16)).isEqualTo(2);
        assertThat(HorizonForm.level(1)).isEqualTo(HorizonForm.GLOW_LEVELS);
        assertThat(HorizonForm.level(3)).isEqualTo(HorizonForm.GLOW_LEVELS);
    }

    @Test
    void theSeatStandsOnOneBearingFacingBack()
    {
        double bearing = PalatineSeat.bearing(KEY);
        assertThat(bearing).isBetween(0.0, Math.PI * 2).isEqualTo(PalatineSeat.bearing(KEY));
        // Square to the plan, and not the same way for every world
        assertThat(bearing / (Math.PI / 2)).isCloseTo(Math.rint(bearing / (Math.PI / 2)), org.assertj.core.api.Assertions.within(1e-9));
        var quarters = new java.util.HashSet<Integer>();
        for (long seed = 0; seed < 16; seed++)
            quarters.add(PalatineSeat.quarter(Palatine.key(seed)));
        assertThat(quarters).hasSize(4);
        for (long seed = 0; seed < 16; seed++)
        {
            long key = Palatine.key(seed);
            double b = PalatineSeat.bearing(key);
            double ahead = PalatineSeat.axis(key) == PalatineVolumes.X ? Math.sin(b) : -Math.cos(b);
            assertThat(ahead).isCloseTo(PalatineSeat.sense(key), org.assertj.core.api.Assertions.within(1e-9));
        }
        int[] quads = PalatineSeat.quads();
        assertThat(quads.length % HorizonForm.STRIDE).isZero();
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        boolean socket = false;
        for (int at = 0; at < quads.length; at += HorizonForm.STRIDE)
        {
            lowest = Math.min(lowest, quads[at + 2]);
            highest = Math.max(highest, quads[at + 5]);
            socket |= quads[at + 7] == HorizonForm.GLOW_LEVELS;
            for (int i = 1; i <= 6; i++)
                assertThat(Math.abs(quads[at + i])).as("a corner of the Seat fits a vertex's short").isLessThan(Short.MAX_VALUE);
        }
        // It rises out of the abyss to stand well over every floor of the halls, its socket lit
        assertThat(lowest * PalatineSeat.UNIT).isLessThan(Palatine.MIN_Y - HorizonForm.EXTENT);
        assertThat(highest * PalatineSeat.UNIT).isGreaterThan(Palatine.MAX_Y + HorizonForm.EXTENT);
        assertThat(socket).isTrue();
    }

    @Test
    void formsAreTheSameEachTime()
    {
        var node = new NodePos(2, -1);
        assertThat(HorizonForm.form(KEY, node, 8).quads()).isEqualTo(HorizonForm.form(KEY, node, 8).quads());
    }
}
