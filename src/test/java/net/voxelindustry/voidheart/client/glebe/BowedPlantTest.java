package net.voxelindustry.voidheart.client.glebe;

import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage;
import net.voxelindustry.voidheart.common.content.glebe.Leaning;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** How a plant's faces move as it bows: leaves toward the spot, what it bears unbent, and what lies on the ground not at all. */
class BowedPlantTest
{
    private static final Leaning EAST = new Leaning(1, 0, 0, 1);

    private static BowedPlant plant(BowedPlant.Hold hold, float foot)
    {
        return new BowedPlant(EAST, BowedPlant.Stand.on(hold, foot));
    }

    private static BowedPlant stalk(int under, boolean top)
    {
        return new BowedPlant(EAST, new BowedPlant.Stand(BowedPlant.Hold.STEM, 0, under * 16, top ? 12 : Float.MAX_VALUE, false, new Vector3f()));
    }

    /** The faces of a box standing square, one after another. */
    private static List<Vector3f[]> box(Vector3f middle, float size)
    {
        var faces = new ArrayList<Vector3f[]>();
        for (int axis = 0; axis < 3; axis++)
            for (int side = -1; side <= 1; side += 2)
            {
                var face = new Vector3f[4];
                for (int i = 0; i < 4; i++)
                {
                    var at = new float[3];
                    at[axis] = side;
                    at[(axis + 1) % 3] = i == 0 || i == 3 ? -1 : 1;
                    at[(axis + 2) % 3] = i < 2 ? -1 : 1;
                    face[i] = new Vector3f(at[0], at[1], at[2]).mul(size / 2).add(middle);
                }
                faces.add(face);
            }
        return faces;
    }

    @Test
    void leavesReachTowardItAndTheGroundStays()
    {
        var bed = plant(BowedPlant.Hold.GROUND, 0);
        var tip = bed.moved(new Vector3f(8, 8, 8));
        assertThat(tip.x - 8).as("a leaf's tip").isBetween(4F, 8F);
        assertThat(tip.y).isLessThan(8).isPositive();
        assertThat(bed.moved(new Vector3f(3, 0, 12))).isEqualTo(new Vector3f(3, 0, 12));
        var litter = new Vector3f[] { new Vector3f(0, 0.25F, 0), new Vector3f(0, 0.25F, 16), new Vector3f(16, 0.25F, 16), new Vector3f(16, 0.25F, 0) };
        bed.bow(List.of(new BowedPlant.Quad(litter, true)));
        assertThat(litter[2]).isEqualTo(new Vector3f(16, 0.25F, 16));
    }

    @Test
    void aStalkBendsNoMoreThanFivePixelsAndItsSegmentsMeet()
    {
        for (int under = 0; under < 3; under++)
        {
            var below = stalk(under, false).moved(new Vector3f(8, 16, 8));
            var over = stalk(under + 1, under == 2).moved(new Vector3f(8, 0, 8));
            assertThat(below.x).isEqualTo(over.x, within(1E-4F));
        }
        assertThat(stalk(0, false).moved(new Vector3f(8, 0, 8)).x).isEqualTo(8);
        assertThat(stalk(3, true).moved(new Vector3f(8, 12, 8)).x - 8).isBetween(3F, 5F);
    }

    /** Whatever its shape, no leaf of a stalk or a canopy ends up on the far side of where it was, nor much longer. */
    @Test
    void leavesSweepRoundRatherThanStretch()
    {
        for (var plant : List.of(stalk(0, false), plant(BowedPlant.Hold.ROOF, 0)))
            for (int angle = 0; angle < 360; angle += 15)
            {
                var from = new Vector3f(8, 14.5F, 8);
                var tip = new Vector3f(8 + 10 * (float) Math.cos(Math.toRadians(angle)), 16, 8 + 10 * (float) Math.sin(Math.toRadians(angle)));
                var to = plant.moved(tip);
                assertThat(to.x).isGreaterThanOrEqualTo(tip.x - 1E-4F);
                assertThat(to.distance(plant.moved(from))).isLessThan(tip.distance(from) * 1.25F);
            }
    }

    @Test
    void whatItBearsKeepsItsShape()
    {
        var box = box(new Vector3f(6, 3, 9), 4);
        var quads = box.stream().map(face -> new BowedPlant.Quad(face, false)).toList();
        plant(BowedPlant.Hold.GROUND, 0).bow(quads);
        var seat = LidSeat.among(box);
        assertThat(seat).isNotNull();
        for (float side : seat.size())
            assertThat(side).isEqualTo(4, within(0.01F));
        assertThat(seat.middle().x).isGreaterThan(7);
        // And is turned with the leaves round it
        assertThat(Math.abs(seat.axes()[0].dot(1, 0, 0))).isNotCloseTo(1F, within(0.01F));
    }

    @Test
    void whatHangsIsDrawnAsideAndHangsOnStraight()
    {
        var roof = plant(BowedPlant.Hold.ROOF, 0);
        assertThat(roof.moved(new Vector3f(5, 6, 5)).x).isBetween(6.5F, 11F);
        assertThat(roof.moved(new Vector3f(5, 6, 5)).y).isEqualTo(6);
        assertThat(roof.moved(new Vector3f(5, -30, 5)).x).isLessThanOrEqualTo(11.01F);
    }

    /** What clings to a wall is combed along it, never into it. */
    @Test
    void leavesOffAWallAreCombedAlongIt()
    {
        var out = new Vector3f(0, 0, 1);
        var bows = new Leaning(0.6F, 0, -0.8F, 1);
        var wall = new BowedPlant(bows, new BowedPlant.Stand(BowedPlant.Hold.WALL, 0, 0, 0, false, out));
        var tip = wall.moved(new Vector3f(8, 8, 7));
        assertThat(tip.x).isGreaterThan(10);
        assertThat(tip.z).isEqualTo(7, within(1E-4F));
        assertThat(wall.moved(new Vector3f(8, 8, 1))).isEqualTo(new Vector3f(8, 8, 1));
    }

    @Test
    void noLeafGoesFurtherThanHalfABlock()
    {
        for (int shape = 0; shape < GlebeFoliage.SHAPES; shape++)
            for (var part : GlebeFoliage.carpet(2, shape, Allele.FRUIT))
                for (var corner : part.corners())
                {
                    var at = new Vector3f(corner[0], corner[1], corner[2]);
                    var to = plant(BowedPlant.Hold.GROUND, 0).moved(at);
                    assertThat(Math.hypot(to.x - at.x, to.z - at.z)).as("a corner of a " + part.tint()).isLessThan(8.01);
                    assertThat(Math.abs(to.y - at.y)).isLessThan(9);
                    assertThat(to.y).isGreaterThan(-6);
                }
    }
}
