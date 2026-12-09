package net.voxelindustry.voidheart.common.content.shores;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Pale ashlar black blood has run down from a rune over it; the lowest stone it reaches shows where the run ends. */
public class BledAshlarBlock extends CoursedBlock
{
    public static final BooleanProperty END = BooleanProperty.create("end");

    public BledAshlarBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(END, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        super.createBlockStateDefinition(builder);
        builder.add(END);
    }
}
