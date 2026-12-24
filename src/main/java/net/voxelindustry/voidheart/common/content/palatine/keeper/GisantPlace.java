package net.voxelindustry.voidheart.common.content.palatine.keeper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.daedalus.KnittingWalls;
import net.voxelindustry.voidheart.common.content.palatine.PalatineContent;
import net.voxelindustry.voidheart.common.world.palatine.NodePos;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.palatine.PalatineBlocks;
import net.voxelindustry.voidheart.common.world.palatine.PalatineMaterial;
import net.voxelindustry.voidheart.common.world.palatine.PalatinePlans;
import net.voxelindustry.voidheart.common.world.palatine.Sleeper;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/**
 * The palatine halls' figures of living metal as a {@link Gisant} takes them: the one struck at a place, those near one, and a figure's blocks taken up as
 * it steps out of them and set back as it stands still in them again.
 */
final class GisantPlace
{
    private GisantPlace()
    {
    }

    /** The figure one of whose blocks the plan sets here, or null. */
    static @Nullable Sleeper at(ServerLevel level, BlockPos pos)
    {
        for (var sleeper : near(level, Vec3.atCenterOf(pos), Sleeper.HEIGHT + 1))
        {
            if (sleeper.holds(pos.getX(), pos.getY(), pos.getZ()))
                return sleeper;
        }
        return null;
    }

    /** Every figure the plan stands within so many blocks. */
    static List<Sleeper> near(ServerLevel level, Vec3 at, double reach)
    {
        var found = new ArrayList<Sleeper>();
        if (level.dimension() != VoidPalatine.WORLD_KEY)
            return found;
        long key = Palatine.key(level.getSeed());
        var nodes = new HashSet<NodePos>();
        for (int corner = 0; corner < 4; corner++)
            nodes.add(NodePos.containing((int) Math.floor(at.x + (corner < 2 ? reach : -reach)), (int) Math.floor(at.z + (corner % 2 == 0 ? reach : -reach))));
        for (var node : nodes)
        {
            for (var sleeper : PalatinePlans.get(key, node).sleepers)
            {
                if (sleeper.distance(at.x, at.y, at.z) <= reach)
                    found.add(sleeper);
            }
        }
        return found;
    }

    static Vec3 middle(Sleeper sleeper)
    {
        return new Vec3(sleeper.middleX(), sleeper.y(), sleeper.middleZ());
    }

    static Direction facing(Sleeper sleeper)
    {
        return sleeper.dx() > 0 ? Direction.EAST : sleeper.dx() < 0 ? Direction.WEST : sleeper.dz() > 0 ? Direction.SOUTH : Direction.NORTH;
    }

    static boolean isLoaded(ServerLevel level, Sleeper sleeper)
    {
        return sleeper.all(cell -> level.isLoaded(new BlockPos(cell[0], cell[1], cell[2])));
    }

    /** Whether it stands whole, no block of it taken. */
    static boolean isWhole(ServerLevel level, Sleeper sleeper)
    {
        return isLoaded(level, sleeper) && sleeper.all(cell -> level.getBlockState(new BlockPos(cell[0], cell[1], cell[2])).is(PalatineContent.METAL));
    }

    /** Takes its blocks up, the halls hearing nothing of it. */
    static void lift(ServerLevel level, Sleeper sleeper)
    {
        KnittingWalls.hush(() -> sleeper.cells((x, y, z) ->
        {
            var pos = new BlockPos(x, y, z);
            if (level.isLoaded(pos) && level.getBlockState(pos).is(PalatineContent.METAL))
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }));
    }

    /** Sets its blocks back whole, unless somebody stands where they go, something else was built there or it isn't loaded. */
    static boolean restore(ServerLevel level, Sleeper sleeper)
    {
        var middle = middle(sleeper);
        var room = new AABB(middle.x - 1.5, middle.y, middle.z - 1.5, middle.x + 1.5, middle.y + Sleeper.HEIGHT, middle.z + 1.5);
        if (!isLoaded(level, sleeper) || !level.getEntitiesOfClass(LivingEntity.class, room, creature -> !(creature instanceof PalatineKeeper) && !creature.isSpectator()).isEmpty())
            return false;
        if (!sleeper.all(cell ->
        {
            var state = level.getBlockState(new BlockPos(cell[0], cell[1], cell[2]));
            return state.canBeReplaced() || state.is(PalatineContent.METAL);
        }))
            return false;
        KnittingWalls.hush(() -> sleeper.cells((x, y, z) ->
        {
            var pos = new BlockPos(x, y, z);
            if (level.getBlockState(pos).canBeReplaced())
                level.setBlock(pos, PalatineBlocks.state(PalatineMaterial.METAL, x, y, z), Block.UPDATE_ALL);
        }));
        return true;
    }
}
