package net.voxelindustry.voidheart.common.content.shores;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.voxelindustry.voidheart.common.world.shores.ShoresRelief;

/** Pale ashlar carved on its south face with one tile of a frieze; broken, it drops plain ashlar. */
public class PaleReliefBlock extends Block
{
    public static final IntegerProperty PICTURE = IntegerProperty.create("picture", 0, ShoresRelief.PICTURES - 1);
    public static final IntegerProperty TILE    = IntegerProperty.create("tile", 0, ShoresRelief.TILES - 1);

    public PaleReliefBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(PICTURE, 0).setValue(TILE, 0));
    }

    public static BlockState of(ShoresRelief relief, int x, int y, int z)
    {
        return ShoresContent.PALE_RELIEF.defaultBlockState().setValue(PICTURE, relief.picture()).setValue(TILE, Math.max(0, relief.tile(x, y, z)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(PICTURE, TILE);
    }
}
