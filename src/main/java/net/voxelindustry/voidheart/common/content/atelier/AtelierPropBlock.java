package net.voxelindustry.voidheart.common.content.atelier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.block.FittedShape;
import net.voxelindustry.voidheart.common.world.atelier.AtelierProp;

import java.util.HashMap;
import java.util.Map;

/**
 * A block of one of the atelier's props. A prop spanning several blocks has a piece property saying which of its blocks this is; those are part
 * of the atelier and can't be broken, while a prop in one block can be carried off.
 */
public class AtelierPropBlock extends Block
{
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Whether a lamp is lit. A lamp placed by hand is; the atelier's are written dark and lit as it wakes. */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    /** The prop a block is being made for, read while its states are defined, which happens before its constructor's body. */
    private static final ThreadLocal<AtelierProp> MAKING = new ThreadLocal<>();
    private static final String PIECE = "piece";

    private final AtelierProp prop;
    private final IntegerProperty piece;
    private final Map<Integer, Map<Direction, VoxelShape>> shapes = new HashMap<>();

    protected AtelierPropBlock(Properties properties, AtelierProp prop)
    {
        super(properties);
        this.prop = prop;
        piece = prop.isSingle() ? null : (IntegerProperty) getStateDefinition().getProperty(PIECE);
        for (var part : prop.pieces())
            shapes.put(part.index(), Shapes.rotateHorizontal(FittedShape.of(part.boxes())));
        var initial = getStateDefinition().any().setValue(FACING, Direction.NORTH);
        registerDefaultState(prop.isLamp() ? initial.setValue(LIT, true) : initial);
    }

    public static AtelierPropBlock create(Properties properties, AtelierProp prop)
    {
        MAKING.set(prop);
        try
        {
            if (prop == AtelierProp.STUDY_DESK || prop == AtelierProp.REWARD_VAULT)
                return new AtelierWorkingPropBlock(properties, prop);
            return prop.drawn() == AtelierProp.Drawn.NONE ? new AtelierPropBlock(properties, prop) : new AtelierDrawnPropBlock(properties, prop);
        } finally
        {
            MAKING.remove();
        }
    }

    private static IntegerProperty pieceProperty(AtelierProp prop)
    {
        return IntegerProperty.create(PIECE, 0, prop.pieceCount() - 1);
    }

    public AtelierProp prop()
    {
        return prop;
    }

    /** @return the property saying which block of the prop a block is, or null for a prop in one block */
    public IntegerProperty pieceProperty()
    {
        return piece;
    }

    public int piece(BlockState state)
    {
        return piece == null ? 0 : state.getValue(piece);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        var turned = shapes.get(piece(state));
        return turned == null ? Shapes.empty() : turned.get(state.getValue(FACING));
    }

    /** Whatever stands on a prop or leans on it finds its whole extent, gaps between its parts included. */
    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos)
    {
        var shape = getShape(state, level, pos, CollisionContext.empty());
        return shape.isEmpty() ? shape : Shapes.create(shape.bounds());
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        var face = context.getClickedFace();
        if (prop.mount() == AtelierProp.Mount.WALL && face.getAxis().isHorizontal())
            return defaultBlockState().setValue(FACING, face);
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING);
        var making = MAKING.get();
        if (making != null && !making.isSingle())
            builder.add(pieceProperty(making));
        if (making != null && making.isLamp())
            builder.add(LIT);
    }
}
