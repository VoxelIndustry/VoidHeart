package net.voxelindustry.voidheart.common.content.palatine.forge;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** A tongue of the forge's fire, twice as tall as a block, black within and pale at its edge. Out, nothing of it is seen. */
public class ForgeFireBlock extends Block
{
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private static final float DAMAGE = 3, BURNS = 4;

    public ForgeFireBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(LIT, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(LIT);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise)
    {
        if (!(level instanceof ServerLevel server) || !state.getValue(LIT) || entity.fireImmune())
            return;
        entity.igniteForSeconds(BURNS);
        entity.hurtServer(server, level.damageSources().inFire(), DAMAGE);
    }
}
