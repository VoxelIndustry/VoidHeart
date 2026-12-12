package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * The raft a breach lays over water in its reach: flesh swollen with gas that floats at the water's top, so its ribs and tear stand on something and
 * players have ground to fight on. Mined, it leaves water behind as ice does, so a hole cut in it is open water, not air, and the flesh lays raft over it
 * again while its breach stands.
 */
public class BreachBloatBlock extends BreachFleshBlock
{
    public BreachBloatBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    public void playerDestroy(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state, @Nullable BlockEntity blockEntity, ItemStack destroyedWith)
    {
        super.playerDestroy(level, player, pos, state, blockEntity, destroyedWith);
        // Over water, or where the world was made with water, as shallows whose floor under the raft turned to flesh
        if (BreachTethers.floatsOn(level.getBlockState(pos.below())) || Breaches.underWater(level, pos))
            level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
    }
}
