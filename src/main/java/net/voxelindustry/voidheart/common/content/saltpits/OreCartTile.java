package net.voxelindustry.voidheart.common.content.saltpits;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.TripWireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

/**
 * Holds where an ore cart's tripwire runs, and lets the cart go when something crosses it. It runs once: the block it stood in becomes a bare rail.
 */
public class OreCartTile extends TileBase
{
    private static final int CHECK_INTERVAL = 2;
    /** How far down its line a cart looks for its tripwire, the first time it ticks. */
    public static final int TRIP_SEARCH = 24;

    /** The tripwire, relative to the cart. */
    private @Nullable BlockPos trip;
    private boolean searched;

    public OreCartTile(BlockPos pos, BlockState state)
    {
        super(SaltPitsContent.ORE_CART_TILE, pos, state);
    }

    /**
     * Set as the dungeon is written: one cell of the tripwire that lets it go.
     */
    public void hold(BlockPos tripwire)
    {
        trip = tripwire.subtract(getBlockPos());
        setChanged();
    }

    public @Nullable BlockPos trip()
    {
        return trip == null ? null : getBlockPos().offset(trip);
    }

    void tickServer(ServerLevel level, BlockState state)
    {
        if ((level.getGameTime() + getBlockPos().asLong()) % CHECK_INTERVAL != 0)
            return;
        if (trip == null && !searched)
        {
            searched = true;
            var found = findTrip(level, getBlockPos(), state.getValue(HorizontalDirectionalBlock.FACING));
            if (found != null)
                hold(found);
        }
        if (trip == null)
            return;
        var wire = level.getBlockState(getBlockPos().offset(trip));
        if (wire.is(Blocks.TRIPWIRE) && wire.getValue(TripWireBlock.POWERED))
            release(level, getBlockPos(), state);
    }

    /**
     * The first tripwire down the line ahead of the cart, at its level or one block down where its slope leads.
     */
    public static @Nullable BlockPos findTrip(ServerLevel level, BlockPos cart, net.minecraft.core.Direction facing)
    {
        for (int along = 1; along <= TRIP_SEARCH; along++)
        {
            for (int down = 0; down <= 1; down++)
            {
                var at = cart.relative(facing, along).below(down);
                if (level.getBlockState(at).is(Blocks.TRIPWIRE))
                    return at;
            }
        }
        return null;
    }

    public static void release(ServerLevel level, BlockPos pos, BlockState state)
    {
        var facing = state.getValue(HorizontalDirectionalBlock.FACING);
        var shape = facing.getAxis() == net.minecraft.core.Direction.Axis.X ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH;
        level.setBlock(pos, Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, shape), Block.UPDATE_ALL);
        RunawayCart.launch(level, pos, facing, state);
        level.playSound(null, pos, VoidHeartSounds.CART_RELEASE, SoundSource.BLOCKS, 1.5F, 0.9F + level.getRandom().nextFloat() * 0.2F);
    }

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        trip = input.getIntArray("trip").filter(a -> a.length == 3).map(a -> new BlockPos(a[0], a[1], a[2])).orElse(null);
    }

    @Override
    protected void saveAdditional(ValueOutput output)
    {
        super.saveAdditional(output);
        if (trip != null)
            output.putIntArray("trip", new int[] { trip.getX(), trip.getY(), trip.getZ() });
    }
}
