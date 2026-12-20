package net.voxelindustry.voidheart.common.content.shores.mark;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.voxelindustry.voidheart.common.content.shores.ShoresClocks;
import net.voxelindustry.voidheart.common.content.shores.ShoresEnvironment;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import net.voxelindustry.voidheart.common.world.shores.WeepingStones;

import java.util.Locale;

/**
 * A course of one of the Weeper's menhirs, rough pale stone. Most show the stone alone; one face of a stone's courses is cut with what it weeps: two
 * hollow eyes near its top, black runnels down the courses under them and a stain at its foot. While the Weeping falls over it, the eyes weep black
 * tears that run off and splash on the rim below.
 */
public class WeepingMenhirBlock extends Block
{
    public enum Mark implements StringRepresentable
    {
        PLAIN,
        EYE,
        RUNNEL,
        FOOT;

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** The face its mark is cut on. */
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<Mark>      MARK   = EnumProperty.create("mark", Mark.class);

    /**
     * How likely an eye is to shed a tear each time the client looks it over, about one tick in fifty, at the rain's full strength, and to be heard
     * doing so: about a tear every three seconds an eye.
     */
    public static final float TEAR_CHANCE  = 0.7F;
    public static final float DRIP_CHANCE  = 0.1F;
    /** How far out of its face a tear hangs, and how far apart the two eyes stand. */
    static final double       TEAR_OUT     = 0.06;
    static final double       EYES_APART   = 0.19;
    static final double       EYES_HEIGHT  = 0.56;

    public WeepingMenhirBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(FACING, Direction.NORTH).setValue(MARK, Mark.PLAIN));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, MARK);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    /** The state a menhir code of {@link WeepingStones#menhir} names. */
    public BlockState of(int code)
    {
        var mark = switch (code >> 2)
        {
            case WeepingStones.EYE -> Mark.EYE;
            case WeepingStones.RUNNEL -> Mark.RUNNEL;
            case WeepingStones.FOOT -> Mark.FOOT;
            default -> Mark.PLAIN;
        };
        return defaultBlockState().setValue(FACING, Direction.from2DDataValue(code & 3)).setValue(MARK, mark);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (state.getValue(MARK) != Mark.EYE || level.dimension() != VoidShores.WORLD_KEY)
            return;
        float rain = ShoresClocks.weeping(level, ShoresTerrain.dominionNear(pos.getX()));
        if (rain <= 0 || random.nextFloat() >= TEAR_CHANCE * rain)
            return;
        var face = state.getValue(FACING);
        if (!level.getBlockState(pos.relative(face)).isAir())
            return;
        // From under one eye or the other, just out of the face
        double side = random.nextBoolean() ? EYES_APART : -EYES_APART;
        double x = pos.getX() + 0.5 + face.getStepX() * (0.5 + TEAR_OUT) + face.getStepZ() * side;
        double z = pos.getZ() + 0.5 + face.getStepZ() * (0.5 + TEAR_OUT) - face.getStepX() * side;
        double y = pos.getY() + EYES_HEIGHT;
        level.addParticle(ShoresEnvironment.WEEPING_TEAR, x, y, z, 0, 0, 0);
        if (random.nextFloat() < DRIP_CHANCE / TEAR_CHANCE)
            level.playLocalSound(x, y, z, SoundEvents.POINTED_DRIPSTONE_DRIP_WATER, SoundSource.BLOCKS, 0.5F, 0.55F + random.nextFloat() * 0.1F, false);
    }
}
