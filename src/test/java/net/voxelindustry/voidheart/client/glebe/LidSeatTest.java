package net.voxelindustry.voidheart.client.glebe;

import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage;
import org.assertj.core.data.Offset;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import static org.assertj.core.api.Assertions.assertThat;

/** That an eye finds its place on what every habit yields, from the faces of its growth alone. */
class LidSeatTest
{
    private static final Offset<Float> NEAR    = Offset.offset(0.01F);
    private static final List<Allele>  FLESHY  = List.of(Allele.FRUIT, Allele.GLOW, Allele.SAP, Allele.SHADE, Allele.SPORES);

    /** The corners of a part's faces, wound as a model bakes them. */
    private static void faces(GlebeFoliage.Part part, List<Vector3f[]> into)
    {
        var corners = part.corners();
        for (var face : part.faces().keySet())
        {
            int axis = face.getAxis().ordinal(), a = 1 << (axis + 1) % 3, b = 1 << (axis + 2) % 3;
            int at = face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 << axis : 0;
            var quad = new Vector3f[4];
            int[] round = { at, at | a, at | a | b, at | b };
            for (int i = 0; i < 4; i++)
            {
                var corner = corners.get(round[i]);
                quad[i] = new Vector3f(corner[0], corner[1], corner[2]);
            }
            into.add(quad);
        }
    }

    private static List<Vector3f[]> harvest(List<GlebeFoliage.Part> parts)
    {
        var quads = new ArrayList<Vector3f[]>();
        parts.stream().filter(part -> part.tint() == GlebeFoliage.Tint.YIELD).forEach(part -> faces(part, quads));
        return quads;
    }

    @Test
    void everyFleshyYieldHoldsOne()
    {
        for (var yield : FLESHY)
            for (int shape = 0; shape < GlebeFoliage.SHAPES; shape++)
            {
                holds(yield + " on a carpet", harvest(GlebeFoliage.carpet(2, shape, yield)));
                holds(yield + " on a stalk", harvest(GlebeFoliage.stalk(2, shape, yield, true)));
                holds(yield + " on a root", harvest(GlebeFoliage.rootGrowth(2, shape, yield)));
                holds(yield + " under a canopy", harvest(GlebeFoliage.canopy(2, shape, yield)));
                holds(yield + " on a ceiling", harvest(GlebeFoliage.creeperCeiling(2, shape, yield)));
                var wall = harvest(GlebeFoliage.creeperWall(2, shape, yield));
                if (!wall.isEmpty())
                    holds(yield + " on a wall", wall);
            }
    }

    private static void holds(String what, List<Vector3f[]> harvest)
    {
        var seat = LidSeat.among(harvest);
        assertThat(seat).as(what).isNotNull();
        assertThat(seat.faces()).as("sides open to look out of, %s", what).isNotZero();
        for (float size : seat.size())
            assertThat(size).as(what).isCloseTo(Math.round(size), NEAR).isBetween(2.9F, 5.1F);
        // From wherever they are looked at, the eye lies wholly on a side turned to whoever looks
        var random = new SplittableRandom(7);
        for (int i = 0; i < 40; i++)
        {
            var to = new Vector3f(random.nextFloat() - 0.5F, random.nextFloat() - 0.4F, random.nextFloat() - 0.5F).normalize();
            int side = seat.facing(to, -1, 0);
            var spot = seat.spot(side, new Vector3f(to).negate());
            assertThat(spot.out().dot(new Vector3f(spot.across()).cross(spot.up()))).as("seen from outside, %s", what).isCloseTo(1, NEAR);
            assertThat(spot.up().dot(0, 1, 0) >= -0.01F || Math.abs(spot.out().y) > 0.7F).as("the right way up, %s", what).isTrue();
            for (int corner = 0; corner < 4; corner++)
            {
                var from = spot.corner(corner, 0).sub(seat.middle());
                assertThat(from.dot(spot.out())).isCloseTo(seat.size()[side / 2] / 2, NEAR);
                for (int axis = 0; axis < 3; axis++)
                    assertThat(Math.abs(from.dot(seat.axes()[axis]))).as("over the edge, %s", what).isLessThanOrEqualTo(seat.size()[axis] / 2 + 0.01F);
            }
        }
    }

    /** A pod's mouth has a hood over it. */
    @Test
    void aPodNeverLooksThroughItsHood()
    {
        for (int shape = 0; shape < GlebeFoliage.SHAPES; shape++)
        {
            var seat = LidSeat.among(harvest(GlebeFoliage.carpet(2, shape, Allele.SHADE)));
            assertThat(seat.out(seat.facing(new Vector3f(0, 1, 0), -1, 0)).y).isLessThan(0.5F);
        }
    }

    @Test
    void nothingLargeEnoughHoldsNone()
    {
        assertThat(LidSeat.among(List.of())).isNull();
        assertThat(LidSeat.among(harvest(GlebeFoliage.carpet(2, 0, Allele.NOTHING)))).isNull();
    }

    /** Watching someone cross a corner, it keeps to its side until another faces them clearly more. */
    @Test
    void itKeepsToItsSideByACorner()
    {
        var box = LidSeat.box(new Vector3f(8, 5, 8), 0, 4);
        assertThat(box.facing(new Vector3f(0.75F, 0, 0.66F), -1, 0)).isEqualTo(0);
        assertThat(box.facing(new Vector3f(0.66F, 0, 0.75F), 0, 0.2F)).isEqualTo(0);
        assertThat(box.facing(new Vector3f(0.5F, 0, 0.87F), 0, 0.2F)).isEqualTo(4);
        assertThat(box.outward(new Vector3f(0, -1, 0.1F))).as("never the one under it").isNotEqualTo(3);
    }
}
