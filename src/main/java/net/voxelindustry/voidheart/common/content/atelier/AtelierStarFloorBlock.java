package net.voxelindustry.voidheart.common.content.atelier;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessFloor;

/**
 * The Orrery Hall's star chart, whose stars glow faintly once the Core powers the atelier. Under the Kernacian Mess its tiles crack, then break
 * into a jagged hole down to the steam line, which vents.
 */
public class AtelierStarFloorBlock extends Block
{
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final IntegerProperty CRACK = IntegerProperty.create("crack", MessFloor.WHOLE, MessFloor.BROKEN);
    /** The light a powered tile gives, enough to fight by and no more. */
    public static final int GLOW = 5;
    /** What is left of a broken tile: shards standing along its edges, as boxes in sixteenths. */
    public static final int[][] SHARDS = {
            { 0, 0, 0, 6, 13, 2 }, { 6, 0, 0, 11, 8, 2 }, { 11, 0, 0, 16, 15, 3 },
            { 0, 0, 14, 5, 10, 16 }, { 5, 0, 13, 12, 14, 16 }, { 12, 0, 14, 16, 7, 16 },
            { 0, 0, 2, 2, 11, 7 }, { 0, 0, 7, 3, 15, 13 },
            { 14, 0, 3, 16, 12, 9 }, { 13, 0, 9, 16, 9, 14 },
    };
    private static final VoxelShape BROKEN_SHAPE = brokenShape();

    public AtelierStarFloorBlock(Properties properties)
    {
        super(properties.lightLevel(state -> state.getValue(LIT) && state.getValue(CRACK) < MessFloor.BROKEN ? GLOW : 0));
        registerDefaultState(getStateDefinition().any().setValue(LIT, false).setValue(CRACK, MessFloor.WHOLE));
    }

    private static VoxelShape brokenShape()
    {
        var shape = Shapes.empty();
        for (int[] shard : SHARDS)
            shape = Shapes.or(shape, Block.box(shard[0], shard[1], shard[2], shard[3], shard[4], shard[5]));
        return shape.optimize();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return state.getValue(CRACK) == MessFloor.BROKEN ? BROKEN_SHAPE : Shapes.block();
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state)
    {
        return state.getValue(CRACK) == MessFloor.BROKEN;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(LIT, CRACK);
    }
}
