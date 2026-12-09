package net.voxelindustry.voidheart.common.energy.gnawer;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.common.energy.gnawer.GnawerBlock.message;

/**
 * A thin azurium stake marking a corner of a Gnawer's box. It needs nothing under it, so the upper corner can be set in the air.
 * <p>
 * Placed, it closes the box of a Gnawer waiting on a first stake, when the two make a box it may eat, and otherwise becomes the first corner of the
 * nearest idle Gnawer within {@link GnawerBalance#RANGE} blocks. Pulled, it gives up the box it marks.
 */
public class GnawingStakeBlock extends Block
{
    private static final VoxelShape SHAPE = Block.box(6.5, 0, 6.5, 9.5, 14, 9.5);

    public GnawingStakeBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack)
    {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel serverLevel && placer instanceof Player player)
            join(serverLevel, pos, player);
    }

    private static void join(ServerLevel level, BlockPos pos, Player player)
    {
        if (GnawerTile.refusesToRun(level))
        {
            player.sendOverlayMessage(message("refused"));
            return;
        }

        var waiting = GnawerTile.near(level, pos, GnawerBalance.RANGE + GnawerBalance.MAX_WIDTH).stream()
                .filter(gnawer -> gnawer.box() == null && gnawer.pending() != null && !gnawer.pending().equals(pos))
                .toList();
        for (var gnawer : waiting)
        {
            if (GnawerBox.check(gnawer.getBlockPos(), gnawer.pending(), pos) == null)
            {
                gnawer.link(pos, player);
                player.sendOverlayMessage(message("linked"));
                return;
            }
        }

        var close = GnawerTile.near(level, pos, GnawerBalance.RANGE);
        for (var gnawer : close)
        {
            if (gnawer.box() == null && gnawer.pending() == null)
            {
                gnawer.stakeFirst(pos);
                player.sendOverlayMessage(message("first_corner", GnawerBalance.MAX_WIDTH));
                return;
            }
        }

        if (!waiting.isEmpty())
        {
            var gnawer = waiting.getFirst();
            var refusal = GnawerBox.check(gnawer.getBlockPos(), gnawer.pending(), pos);
            player.sendOverlayMessage(message(refusal == GnawerBox.Refusal.TOO_WIDE ? "too_wide" : "too_far", GnawerBalance.MAX_WIDTH, GnawerBalance.RANGE));
        }
        else if (!close.isEmpty())
            player.sendOverlayMessage(message("busy"));
        else
            player.sendOverlayMessage(message("no_gnawer", GnawerBalance.RANGE));
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston)
    {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        for (var gnawer : GnawerTile.near(level, pos, GnawerBalance.RANGE + GnawerBalance.MAX_WIDTH))
        {
            if (gnawer.owns(pos))
                gnawer.stakeRemoved(level, pos);
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }
}
