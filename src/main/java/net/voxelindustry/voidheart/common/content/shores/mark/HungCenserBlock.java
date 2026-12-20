package net.voxelindustry.voidheart.common.content.shores.mark;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The great stone censer hung from a Thurifer's censer gallows on its chain, smouldering: embers glow through its piercings and wisps leak from them,
 * while its smoke lies in the court under it ({@link CenserSmokes}). Nothing breaks it.
 */
public class HungCenserBlock extends Block
{
    /** Its boxes, in pixels: the ring it hangs by, its domed lid in two steps, its pierced bowl and its foot. */
    public static final double[][] BOXES = { { 6, 14, 6, 10, 16, 10 }, { 5, 12, 5, 11, 14, 11 }, { 3, 10, 3, 13, 12, 13 }, { 2, 3, 2, 14, 10, 14 },
                                             { 5, 1, 5, 11, 3, 11 } };
    /** How much light its embers give. */
    public static final int        LIGHT = 7;
    /** How often a wisp leaks from it a tick, and how often its embers crackle. */
    private static final float     WISPS   = 0.35F;
    private static final float     CRACKLE = 0.02F;

    private static final VoxelShape SHAPE;

    static
    {
        var shape = Shapes.empty();
        for (double[] box : BOXES)
            shape = Shapes.or(shape, Block.box(box[0], box[1], box[2], box[3], box[4], box[5]));
        SHAPE = shape;
    }

    public HungCenserBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (random.nextFloat() < WISPS)
        {
            // From a piercing round its bowl, drifting out and sinking a little before the smoke takes it up
            double angle = random.nextDouble() * Math.PI * 2;
            double x = pos.getX() + 0.5 + Math.cos(angle) * 0.4;
            double z = pos.getZ() + 0.5 + Math.sin(angle) * 0.4;
            double y = pos.getY() + 0.25 + random.nextDouble() * 0.35;
            level.addParticle(ParticleTypes.SMOKE, x, y, z, Math.cos(angle) * 0.02, -0.02, Math.sin(angle) * 0.02);
        }
        if (random.nextFloat() < CRACKLE)
            level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS,
                    0.3F + random.nextFloat() * 0.2F, 0.6F + random.nextFloat() * 0.2F, false);
    }
}
