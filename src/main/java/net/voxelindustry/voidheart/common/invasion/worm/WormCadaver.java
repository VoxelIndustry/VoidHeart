package net.voxelindustry.voidheart.common.invasion.worm;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.invasion.FleshBlocks;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;

/**
 * What a dead worm leaves: its body laid as blocks along where it lay, severed tissue round a spine of bone with ribs arching over it, at sea floating
 * on the surface as the raft does. It only takes the air, water and loose growth its body lay in, never the ground, a block entity or a warded column,
 * and stays for good, its tissue mined as a severed tentacle's is.
 */
public final class WormCadaver
{
    // Ribs arch over its back every so many blocks along it
    private static final int RIB_EVERY = 3;
    private static final float SHRINK  = 0.85F;

    private WormCadaver()
    {
    }

    /**
     * @return the cadaver's maw: the place just before its head and the way it faces, as {x, y, z, yaw}
     */
    public static double[] lay(ServerLevel level, Jormungandr worm)
    {
        var spine = worm.spine();
        boolean sea = worm.isSea();
        var tissue = InvasionContent.SEVERED_TISSUE.defaultBlockState();
        var bone = InvasionContent.BREACH_BONE.defaultBlockState();
        var cursor = new BlockPos.MutableBlockPos();
        double[] head = spine.at(0);
        double headY = sea ? Jormungandr.seaTop(level, head[0], head[2]) - 0.4 : head[1];
        for (double back = 0; back <= JormungandrBalance.LENGTH; back += 1)
        {
            double[] pose = spine.at(back);
            int segment = (int) Math.floor(back / JormungandrBalance.SPACING) - 1;
            float girth = segment < 0 ? JormungandrBalance.HEAD_GIRTH : JormungandrBalance.girth(Math.min(segment, JormungandrBalance.SEGMENTS - 1));
            float radius = Math.max(0.6F, girth / 2 * SHRINK);
            double cy = sea ? Jormungandr.seaTop(level, pose[0], pose[2]) - 0.4 : pose[1];
            boolean rib = Math.floorMod((int) back, RIB_EVERY) == 0 && back > 2;
            int r = Mth.ceil(radius);
            for (int dy = -r; dy <= r; dy++)
                for (int dz = -r; dz <= r; dz++)
                    for (int dx = -r; dx <= r; dx++)
                    {
                        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                        if (d > radius)
                            continue;
                        cursor.set(Mth.floor(pose[0]) + dx, Mth.floor(cy) + dy, Mth.floor(pose[2]) + dz);
                        BlockState state;
                        if (d < 0.75)
                            state = bone;
                        else if (rib && dy >= 0 && d > radius - 1.1)
                            state = bone;
                        else
                            state = tissue;
                        put(level, cursor, state);
                    }
        }
        double rad = Math.toRadians(head[3]);
        double ahead = JormungandrBalance.HEAD_GIRTH / 2 + 0.6;
        return new double[] { head[0] - Math.sin(rad) * ahead, headY, head[2] + Math.cos(rad) * ahead, head[3] };
    }

    private static void put(ServerLevel level, BlockPos pos, BlockState state)
    {
        if (!level.isLoaded(pos) || FleshBlocks.warded(level, pos.getX(), pos.getY(), pos.getZ()))
            return;
        var there = level.getBlockState(pos);
        // A waterlogged chest holds source water too
        if (there.hasBlockEntity())
            return;
        boolean water = there.getFluidState().is(FluidTags.WATER) && there.getFluidState().isSource();
        boolean loose = there.isAir() || there.canBeReplaced() && there.getFluidState().isEmpty() || WormBlood.eaten(there);
        if (!water && !loose)
            return;
        level.setBlock(pos, state, Block.UPDATE_ALL);
    }

    /** @return where someone put out at a cadaver's maw stands: a little before it, on the ground or the water */
    public static Vec3 before(ServerLevel level, BlockPos maw, float yaw)
    {
        double rad = Math.toRadians(yaw);
        double x = maw.getX() + 0.5 - Math.sin(rad) * 3, z = maw.getZ() + 0.5 + Math.cos(rad) * 3;
        double y = Math.max(Jormungandr.groundY(level, x, z), Jormungandr.seaTop(level, x, z));
        return new Vec3(x, y, z);
    }
}
