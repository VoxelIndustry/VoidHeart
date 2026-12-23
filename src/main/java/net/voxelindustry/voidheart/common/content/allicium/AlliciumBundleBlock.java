package net.voxelindustry.voidheart.common.content.allicium;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.crystal.BundleSize;
import org.jspecify.annotations.Nullable;

/**
 * A bundle of allicium, grown only in the Daedalus and the Shores' tombs. It gives no light: it draws the dark around it ({@link AlliciumShade}), glowing faintly through
 * itself, and motes of the void drift in to it. Broken, it always comes apart into its worth in shards, never whole, and no cradle grows it again.
 */
public class AlliciumBundleBlock extends AmethystClusterBlock implements EntityBlock
{
    private final BundleSize size;

    public AlliciumBundleBlock(BundleSize size, float height, float inset, Properties properties)
    {
        super(height, inset, properties);
        this.size = size;
    }

    public BundleSize size()
    {
        return size;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        // Portal motes are drawn in to where they are spawned from, so they read as the void drifting into it
        if (random.nextInt(4 - size.ordinal()) != 0)
            return;
        var reach = 1.5 + size.ordinal();
        level.addParticle(ParticleTypes.PORTAL, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                (random.nextDouble() - 0.5) * reach * 2, (random.nextDouble() - 0.5) * reach, (random.nextDouble() - 0.5) * reach * 2);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new AlliciumBundleTile(pos, state);
    }
}
