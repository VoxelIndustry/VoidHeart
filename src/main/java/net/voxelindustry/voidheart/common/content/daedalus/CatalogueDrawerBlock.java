package net.voxelindustry.voidheart.common.content.daedalus;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.Map;

/**
 * A catalogue drawer set into the wall of an archive's Registrar's room, its front to the room. What the Registrar stamps out of a player's hand it files
 * into one, and the drawer's label lights while it holds it; whoever pulls the drawer takes it back. A drawer holding something can't be broken, and it
 * keeps it through everything, its owner's death included. When the Registrar falls every drawer springs open.
 */
public class CatalogueDrawerBlock extends Block implements EntityBlock
{
    public static final EnumProperty<Direction> FACING   = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Contents>  CONTENTS = EnumProperty.create("contents", Contents.class);
    /** Its block with the drawer pulled six pixels out of its front, as the model draws it. */
    private static final Map<Direction, VoxelShape> OPEN_SHAPES = Shapes.rotateHorizontal(Shapes.or(Shapes.block(), Block.box(3, 5, -6, 13, 11, 0)));

    /** How bright its label burns while it holds something. */
    private static final int LABEL_LIGHT = 4;

    public enum Contents implements StringRepresentable
    {
        /** Shut, holding nothing. */
        EMPTY,
        /** Shut on what it was filed, its label lit. */
        FILLED,
        /** Sprung open by the Registrar's fall, whatever it still holds there to be taken. */
        OPEN;

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public CatalogueDrawerBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(FACING, Direction.NORTH).setValue(CONTENTS, Contents.EMPTY));
    }

    public static int light(BlockState state)
    {
        return state.getValue(CONTENTS) == Contents.FILLED ? LABEL_LIGHT : 0;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, CONTENTS);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation)
    {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror)
    {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    /** Pulling the drawer takes back what it holds, into the hand that pulled it or the inventory. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!(level.getBlockEntity(pos) instanceof CatalogueDrawerTile drawer))
            return InteractionResult.PASS;
        if (!drawer.isFull())
            return InteractionResult.CONSUME;
        if (!(level instanceof ServerLevel))
            return InteractionResult.SUCCESS;

        var taken = drawer.takeOut();
        level.playSound(null, pos, SoundEvents.CHISELED_BOOKSHELF_PICKUP, SoundSource.BLOCKS, 1, 0.8F);
        if (!player.getInventory().add(taken))
            player.drop(taken, false, Prediction.SERVER_ONLY);
        level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
        return InteractionResult.SUCCESS;
    }

    /**
     * Pulled out, the drawer stands before the wall, and its block is no longer a full cube: a full one has every face of its model lit from the
     * block beyond it, which for the drawer's sides and top is the wall about it, and they would show black.
     */
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return state.getValue(CONTENTS) == Contents.OPEN ? OPEN_SHAPES.get(state.getValue(FACING)) : Shapes.block();
    }

    /** And it lets light into its block, which the drawer's faces then take. */
    @Override
    protected VoxelShape getOcclusionShape(BlockState state)
    {
        return state.getValue(CONTENTS) == Contents.OPEN ? Shapes.empty() : Shapes.block();
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos)
    {
        // Read from its state, which the clients have too, so they never crack what the server won't break
        if (state.getValue(CONTENTS) == Contents.FILLED)
            return 0;
        return super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new CatalogueDrawerTile(pos, state);
    }
}
