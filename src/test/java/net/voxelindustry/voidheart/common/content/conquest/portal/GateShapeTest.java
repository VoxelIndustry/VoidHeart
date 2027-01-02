package net.voxelindustry.voidheart.common.content.conquest.portal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateShape.Trouble;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class GateShapeTest
{
    private static final BlockPos LOW = new BlockPos(-3, 64, 7);

    private static Set<BlockPos> ringOf(GateShape shape)
    {
        return new HashSet<>(shape.ring());
    }

    private static GateShape.Found find(BlockPos core, Set<BlockPos> bricks)
    {
        return GateShape.find(core, bricks::contains, pos -> !bricks.contains(pos) && !pos.equals(core));
    }

    @ParameterizedTest
    @EnumSource(value = Axis.class, names = { "X", "Z" })
    void isFoundFromEveryBrickOfItsRing(Axis along)
    {
        var shape = new GateShape(LOW, 4, 5, along);
        var ring = ringOf(shape);
        assertThat(ring).hasSize(2 * (4 + 5));
        for (var core : ring)
            assertThat(find(core, ring)).isEqualTo(new GateShape.Found(shape, Trouble.NONE));
    }

    @Test
    void needsNoCornersButEveryOtherBrick()
    {
        var shape = new GateShape(LOW, 3, 3, Axis.X);
        for (var missing : shape.ring())
        {
            var ring = ringOf(shape);
            ring.remove(missing);
            var core = shape.ring().stream().filter(pos -> !pos.equals(missing)).findFirst().orElseThrow();
            assertThat(find(core, ring).trouble()).as("without %s", missing).isEqualTo(Trouble.OPEN);
        }
    }

    @Test
    void sayWhatIsWrong()
    {
        var small = new GateShape(LOW, 2, 2, Axis.X);
        assertThat(find(small.ring().getFirst(), ringOf(small)).trouble()).isEqualTo(Trouble.SMALL);
        var shape = new GateShape(LOW, 5, 5, Axis.X);
        var ring = ringOf(shape);
        var barred = LOW.offset(4, 4, 0);
        var found = GateShape.find(LOW.below(), ring::contains, pos -> !ring.contains(pos) && !pos.equals(barred));
        assertThat(found.trouble()).isEqualTo(Trouble.BLOCKED);
        assertThat(found.shape()).isNull();
    }

    @ParameterizedTest
    @EnumSource(value = Axis.class, names = { "X", "Z" })
    void placesReadBackAsTheyAreLaid(Axis along)
    {
        var shape = new GateShape(LOW, 4, 5, along);
        var at = shape.at(1.25, 2.5, -0.75);
        assertThat(shape.across(at)).isEqualTo(1.25);
        assertThat(shape.up(at)).isEqualTo(2.5);
        assertThat(shape.out(at)).isEqualTo(-0.75);
        assertThat(shape.at(1.25, 2.5, 0).add(shape.outward(-0.75).scale(0.75))).isEqualTo(at);
        assertThat(shape.box(0.1).contains(shape.middle())).isTrue();
        for (var pos : shape.opening())
            assertThat(shape.box(0.1).contains(Vec3.atCenterOf(pos))).isTrue();
    }

    @Test
    void crossingsAreMetOnlyInTheOpening()
    {
        var shape = new GateShape(LOW, 4, 5, Axis.X);
        assertThat(shape.crosses(shape.at(1, 1, -2), shape.at(3, 1, 2))).isEqualTo(shape.at(2, 1, 0));
        assertThat(shape.crosses(shape.at(1, 1, 2), shape.at(1, 1, 1))).isNull();
        assertThat(shape.crosses(shape.at(5, 1, 2), shape.at(5, 1, -2))).isNull();
        assertThat(shape.crosses(shape.at(1, 6, 2), shape.at(1, 6, -2))).isNull();
    }

    @Test
    void ringBricksKnowTheWayIn()
    {
        var shape = new GateShape(LOW, 4, 5, Axis.X);
        assertThat(shape.inward(LOW.below())).isEqualTo(Direction.UP);
        assertThat(shape.inward(LOW.above(5))).isEqualTo(Direction.DOWN);
        assertThat(shape.inward(LOW.west())).isEqualTo(Direction.EAST);
        assertThat(shape.inward(LOW.east(4))).isEqualTo(Direction.WEST);
        assertThat(shape.inward(LOW.west().below())).isNull();
        assertThat(shape.inward(LOW)).isNull();
    }

    @Test
    void twoSquadsCrossSideBySideFromEightWide()
    {
        assertThat(new GateShape(LOW, 7, 5, Axis.X).lanes()).isEqualTo(1);
        var wide = new GateShape(LOW, 8, 5, Axis.X);
        assertThat(wide.lanes()).isEqualTo(2);
        assertThat(wide.lane(0)).isEqualTo(2);
        assertThat(wide.lane(1)).isEqualTo(6);
    }
}
