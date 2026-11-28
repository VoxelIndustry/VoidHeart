package net.voxelindustry.voidheart.common.content.atelier;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** The Orrery Hall's star chart, whose stars glow faintly once the Core powers the atelier. */
public class AtelierStarFloorBlock extends Block
{
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    /** The light a powered tile gives, enough to fight by and no more. */
    public static final int GLOW = 5;

    public AtelierStarFloorBlock(Properties properties)
    {
        super(properties.lightLevel(state -> state.getValue(LIT) ? GLOW : 0));
        registerDefaultState(getStateDefinition().any().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(LIT);
    }
}
