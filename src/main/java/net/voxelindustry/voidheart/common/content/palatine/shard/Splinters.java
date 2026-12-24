package net.voxelindustry.voidheart.common.content.palatine.shard;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.palatine.PalatineContent;
import net.voxelindustry.voidheart.common.content.palatine.keeper.PalatineKeeper;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.palatine.FallenShard;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import org.jspecify.annotations.Nullable;

/**
 * What a fallen shard gives up: the first few blocks of its crystal each player breaks each leave a warp shard, and every keeper near enough to feel it
 * turns on them for it. The rest of it leaves nothing, and all of it grows back.
 */
public final class Splinters
{
    /** How many each player may take from one fallen shard. */
    public static final int EACH = 3;
    /** How far off a keeper feels one taken. */
    public static final double FELT = 128;

    private Splinters()
    {
    }

    public static void register()
    {
        PlayerBlockBreakEvents.AFTER.register(Splinters::broken);
    }

    private static void broken(Level level, Player player, BlockPos pos, BlockState state, @Nullable BlockEntity tile)
    {
        if (!state.is(PalatineContent.SHARD) || !(level instanceof ServerLevel halls) || halls.dimension() != VoidPalatine.WORLD_KEY || !(player instanceof ServerPlayer taker)
                || player.isCreative())
            return;
        take(halls, taker, pos);
    }

    /** @return whether it left them a splinter */
    public static boolean take(ServerLevel halls, ServerPlayer taker, BlockPos pos)
    {
        var shard = FallenShard.at(Palatine.key(halls.getSeed()), pos.getX(), pos.getZ());
        var state = SplinterState.get(halls);
        if (shard.isEmpty() || state.count(taker.getUUID(), shard.getAsLong()) >= EACH)
            return false;
        state.add(taker.getUUID(), shard.getAsLong());
        Block.popResource(halls, pos, new ItemStack(VoidHeartItems.WARP_SHARD));
        halls.playSound(null, pos, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 3, 0.5F);
        halls.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 4, 0.5F);
        for (var keeper : halls.getEntitiesOfClass(PalatineKeeper.class, taker.getBoundingBox().inflate(FELT), keeper -> keeper.isAlive() && !keeper.isDormant()))
            keeper.robbed(taker);
        return true;
    }
}
