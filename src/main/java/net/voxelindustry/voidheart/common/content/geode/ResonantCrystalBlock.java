package net.voxelindustry.voidheart.common.content.geode;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

import java.util.function.BiConsumer;

/**
 * A tall lone point of azurium or rubrum standing in a geode, clearer than the clusters lining it, that rings faintly when someone is near. Struck by
 * anything, shot, blasted, or rung by a fight close by, it shatters into a burst of shards that sets off its neighbours, and leaves nothing.
 */
public class ResonantCrystalBlock extends AmethystClusterBlock
{
    public static final EnumProperty<GeodeCrystal> CRYSTAL = GeodeClusterBlock.CRYSTAL;

    private static final int HEIGHT = 14;
    private static final int WIDTH_OFFSET = 5;

    public ResonantCrystalBlock(Properties properties)
    {
        super(HEIGHT, WIDTH_OFFSET, properties);
        registerDefaultState(defaultBlockState().setValue(CRYSTAL, GeodeCrystal.AZURIUM));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        super.createBlockStateDefinition(builder);
        builder.add(CRYSTAL);
    }

    @Override
    protected void attack(BlockState state, Level level, BlockPos pos, Player player)
    {
        if (level instanceof ServerLevel server)
            GeodeHazards.shatter(server, pos, state);
    }

    /**
     * Also as a creative player breaks it outright, which never strikes it first.
     */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player)
    {
        var result = super.playerWillDestroy(level, pos, state, player);
        if (level instanceof ServerLevel server)
            GeodeHazards.shatter(server, pos, state);
        return result;
    }

    @Override
    protected void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile)
    {
        if (level instanceof ServerLevel server)
            GeodeHazards.shatter(server, hit.getBlockPos(), state);
    }

    @Override
    protected void onExplosionHit(BlockState state, ServerLevel level, BlockPos pos, Explosion explosion, BiConsumer<ItemStack, BlockPos> onHit)
    {
        GeodeHazards.shatter(level, pos, state);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        GeodeHazards.shatter(level, pos, state);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        GeodeEffects.ring(level, pos, state.getValue(CRYSTAL), random);
    }
}
