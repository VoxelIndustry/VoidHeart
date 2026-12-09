package net.voxelindustry.voidheart.common.content.trawler;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * A collar or rib of a World Trawler: a plain block until its crown finds the whole cage standing over an armillary, then the piece it takes there.
 * Used once formed, it acts on the crown.
 */
public class TrawlPartBlock extends Block
{
    /** What a block of the cage shows: loose, or the piece it takes in the formed cage. */
    public enum Part implements StringRepresentable
    {
        LOOSE(null),
        COLLAR_EDGE(TrawlerGeometry.Piece.COLLAR_EDGE),
        COLLAR_CORNER(TrawlerGeometry.Piece.COLLAR_CORNER),
        RIB_POST(TrawlerGeometry.Piece.RIB_POST),
        RIB_ARCH(TrawlerGeometry.Piece.RIB_ARCH),
        LEG_FOOT(TrawlerGeometry.Piece.LEG_FOOT),
        LEG_LOW(TrawlerGeometry.Piece.LEG_LOW),
        LEG_MID(TrawlerGeometry.Piece.LEG_MID),
        LEG_HIGH(TrawlerGeometry.Piece.LEG_HIGH),
        LEG_HEAD(TrawlerGeometry.Piece.LEG_HEAD);

        private final TrawlerGeometry.@Nullable Piece piece;

        Part(TrawlerGeometry.@Nullable Piece piece)
        {
            this.piece = piece;
        }

        public TrawlerGeometry.@Nullable Piece piece()
        {
            return piece;
        }

        public static Part of(TrawlerGeometry.Piece piece)
        {
            for (var part : values())
                if (part.piece == piece)
                    return part;
            return LOOSE;
        }

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final EnumProperty<Part>      PART   = EnumProperty.create("part", Part.class);
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;

    private final TrawlerLayout.Kind kind;

    public TrawlPartBlock(Properties properties, TrawlerLayout.Kind kind)
    {
        super(properties);
        this.kind = kind;
        registerDefaultState(getStateDefinition().any().setValue(PART, Part.LOOSE).setValue(FACING, Direction.NORTH));
    }

    public TrawlerLayout.Kind kind()
    {
        return kind;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(PART, FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        var piece = state.getValue(PART).piece();
        return piece == null ? Shapes.block() : TrawlerGeometry.shape(piece, state.getValue(FACING));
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

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (state.getValue(PART) == Part.LOOSE)
            return InteractionResult.PASS;
        var crown = TrawlerCrownTile.crownOf(level, pos);
        if (crown == null)
            return InteractionResult.PASS;
        return crown.use(player);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston)
    {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        if (state.getValue(PART) == Part.LOOSE)
            return;
        var crown = TrawlerCrownTile.crownOf(level, pos);
        if (crown != null)
            crown.requestCheck();
    }
}
