package net.voxelindustry.voidheart.client.render.conquest.factory;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.BodyShape;
import net.voxelindustry.voidheart.common.content.abomination.Calling;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.conquest.factory.HungBody;
import net.voxelindustry.voidheart.common.content.conquest.factory.LinePath;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationGeometry;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class HungShapeTest
{
    private static final List<AbominationPart> PARTS = List.of(AbominationPart.CLAWS, AbominationPart.HORNS, AbominationPart.SPINES, AbominationPart.LEGS);

    private static List<AbominationDesign> designs()
    {
        var designs = new ArrayList<AbominationDesign>();
        for (var size : FrameSize.values())
            for (long seed = 0; seed < 40; seed++)
            {
                var beast = new AbominationDesign(size, FrameForm.FLESH, BloodTier.QUICKENED, PARTS, Set.of(), Calling.GUARDIAN, seed);
                designs.add(beast);
                designs.add(beast.withShape(BodyShape.BIPED));
            }
        return designs;
    }

    /** East to a corner, then north. */
    private static LinePath path()
    {
        var rails = new HashMap<BlockPos, LinePath.Length>();
        for (int x = 1; x < 4; x++)
            rails.put(new BlockPos(x, 3, 0), new LinePath.Length(Direction.EAST, Direction.WEST, null, null));
        rails.put(new BlockPos(4, 3, 0), new LinePath.Length(Direction.WEST, Direction.NORTH, null, null));
        for (int z = 1; z < 4; z++)
            rails.put(new BlockPos(4, 3, -z), new LinePath.Length(Direction.SOUTH, Direction.NORTH, null, null));
        return LinePath.walk(new Laid(rails), new BlockPos(0, 3, 0), Direction.EAST);
    }

    private record Laid(Map<BlockPos, LinePath.Length> rails) implements LinePath.Rails
    {
        @Override
        public LinePath.@Nullable Length at(BlockPos pos)
        {
            return rails.get(pos);
        }

        @Override
        public boolean isLoaded(BlockPos pos)
        {
            return true;
        }
    }

    @Test
    void everyBodyHangsOverTheFloorAndUnderTheChain()
    {
        for (var design : designs())
        {
            var shape = HungShape.of(design);
            assertThat(shape.hooks()).as("%s", design).hasSize(2);
            assertThat(shape.feet()).as("%s", design).isBetween(HungShape.LOWEST, HungShape.HIGHEST);
            for (var hook : shape.hooks())
                assertThat(shape.feet() + hook.y).as("%s", design).isLessThan(StationGeometry.CHAIN - 0.15F);
            assertThat(shape.parts().keySet()).as("%s", design).containsAll(PARTS);
        }
    }

    @Test
    void aBeastLooksTheWayTheChainGoesAndAnUprightOneToItsRight()
    {
        for (var design : designs())
        {
            var shape = HungShape.of(design);
            var at = new BlockPos(2, 3, 0);
            var body = new HungBody(3, design, HungBody.Stage.BLED, 0, at, at, 0);
            var looks = Hanging.of(path(), BlockPos.ZERO, body, shape, 0, 100, 0, 0).body().transformDirection(new Vector3f(0, 0, -1));
            var expected = design.biped() ? new Vector3f(0, 0, 1) : new Vector3f(1, 0, 0);
            assertThat(looks.distance(expected)).as("%s looks %s", design, looks).isLessThan(1e-3F);
        }
    }

    @Test
    void aBodyGoesOnWithoutAJumpFromOneBeatToTheNextRoundTheCorner()
    {
        var path = path();
        var design = designs().getFirst();
        var shape = HungShape.of(design);
        Vector3f last = null;
        for (int cell = 1; cell < path.cells().size(); cell++)
            for (float since = 0; since < 20; since += 0.25F)
            {
                var body = new HungBody(5, design, HungBody.Stage.BLED, 0, path.cells().get(cell), path.cells().get(cell - 1), 0);
                var head = Hanging.of(path, BlockPos.ZERO, body, shape, 0, since, 0, 1).body().transformPosition(new Vector3f(0, 0.5F, -0.5F));
                if (last != null)
                    assertThat(head.distance(last)).as("cell %d, tick %s", cell, since).isLessThan(0.14F);
                last = head;
            }
    }
}
