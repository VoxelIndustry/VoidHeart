package net.voxelindustry.voidheart.common.content.coalescence;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A caged lantern of voidstone around a boundless crystal, standing on a block. Set under a ringed pearl with only air between, it takes the essence the pearl
 * presses, and once full holds it as matter: a coalesced essence, which it drops as when broken.
 */
public class BoundlessVesselBlock extends Block
{
    public static final EnumProperty<VesselFill> FILL = EnumProperty.create("fill", VesselFill.class);

    private static final VoxelShape SHAPE = box(4, 0, 4, 12, 13, 12);

    public BoundlessVesselBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FILL, VesselFill.EMPTY));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FILL);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    /** A full vessel picks as its coalesced essence. */
    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData)
    {
        var fill = state.getValue(FILL);
        return fill == VesselFill.EMPTY ? super.getCloneItemStack(level, pos, state, includeData) : new ItemStack(CoalescenceContent.coalesced(fill));
    }

    public static boolean isEmpty(BlockState state)
    {
        return state.getBlock() instanceof BoundlessVesselBlock && state.getValue(FILL) == VesselFill.EMPTY;
    }
}
