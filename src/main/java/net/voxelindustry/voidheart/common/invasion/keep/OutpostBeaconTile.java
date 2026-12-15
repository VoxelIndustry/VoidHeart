package net.voxelindustry.voidheart.common.invasion.keep;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;

/**
 * An outpost's beacon at work: it finds its outpost by where it stands and tells clients where its keep's top is, so they draw the beam feeding it; one
 * whose outpost is gone, its keep closed or cleared while it lay unloaded, goes out.
 */
public class OutpostBeaconTile extends TileBase
{
    static final int LOOK_EVERY = 40;

    // Synced
    private boolean feeding;
    private int     targetX;
    private int     targetY;
    private int     targetZ;

    public OutpostBeaconTile(BlockPos pos, BlockState state)
    {
        super(InvasionContent.OUTPOST_BEACON_TILE, pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, OutpostBeaconTile beacon)
    {
        if (level instanceof ServerLevel server && (server.getGameTime() + pos.asLong()) % LOOK_EVERY == 0)
            beacon.look(server);
    }

    private void look(ServerLevel level)
    {
        var outpost = KeepOutposts.at(level, worldPosition);
        var keep = outpost == null ? null : KeepState.get(level).get(outpost.keepNode());
        if (keep == null)
        {
            // Fallen while unloaded: it goes out, leaving the ruin
            level.sendParticles(ParticleTypes.LARGE_SMOKE, worldPosition.getX() + 0.5, worldPosition.getY() + 0.8, worldPosition.getZ() + 0.5, 12, 0.4, 0.5, 0.4, 0.02);
            level.setBlock(worldPosition, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            return;
        }
        // The keep's roof, over its tear; its own base unknown yet, it is reckoned from the outpost's
        int base = keep.base() == KeepBreach.NO_BASE ? outpost.base() : keep.base();
        int x = keep.x(), y = base + KeepPlan.KEEP_ROOF + 1, z = keep.z();
        if (!feeding || x != targetX || y != targetY || z != targetZ)
        {
            feeding = true;
            targetX = x;
            targetY = y;
            targetZ = z;
            setChanged();
            sync();
        }
    }

    /** Whether it knows its keep, so it feeds it. */
    public boolean feeding()
    {
        return feeding;
    }

    /** Where the beam lands: the block over the middle of its keep's roof. */
    public BlockPos target()
    {
        return new BlockPos(targetX, targetY, targetZ);
    }

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        feeding = input.getBooleanOr("feeding", false);
        targetX = input.getIntOr("targetX", 0);
        targetY = input.getIntOr("targetY", 0);
        targetZ = input.getIntOr("targetZ", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output)
    {
        super.saveAdditional(output);
        output.putBoolean("feeding", feeding);
        output.putInt("targetX", targetX);
        output.putInt("targetY", targetY);
        output.putInt("targetZ", targetZ);
    }
}
