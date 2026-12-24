package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.content.hoard.CovenantLook;
import net.voxelindustry.voidheart.common.content.hoard.Widening;
import org.jspecify.annotations.Nullable;

/**
 * Lets whoever set it have their glebes grow over built materials within {@link GlebeBalance#TRELLIS_REACH} blocks, and their covenant's once they widen it
 * by sneaking with an empty hand. Set on the ground where two strains it serves meet, it has their hedge crosses come up beside it, far sooner than on a
 * border left alone. Where carpet, stalks and leaves it serves stand round it as a bower ({@link Bowers}) it blooms in their colour, the dew one gathered
 * hanging on it. Its level's {@link GlebeState} remembers who set it and whom it serves, not a block entity; the block only shows the
 * covenant's sigil.
 */
public class TrellisBlock extends Block
{
    public static final EnumProperty<BowerBloom> BLOOM = EnumProperty.create("bloom", BowerBloom.class);
    /** The drops of dew hanging on it. */
    public static final IntegerProperty          DEW   = IntegerProperty.create("dew", 0, GlebeBalance.DEW_HOLDS);

    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 16, 15);

    public TrellisBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(CovenantLook.COVENANT, false).setValue(BLOOM, BowerBloom.NONE).setValue(DEW, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(CovenantLook.COVENANT, BLOOM, DEW);
    }

    /** Has the Trellis at a position bloom for the bower round it, null for none, with this much dew on it. */
    static void show(ServerLevel level, BlockPos pos, @Nullable Bower bower, int drops)
    {
        var state = level.getBlockState(pos);
        if (!state.is(GlebeContent.TRELLIS))
            return;
        var shown = state.setValue(BLOOM, BowerBloom.of(bower)).setValue(DEW, bower == null ? 0 : drops);
        if (shown != state)
            level.setBlock(pos, shown, Block.UPDATE_CLIENTS);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!player.isShiftKeyDown())
            return InteractionResult.PASS;
        if (level instanceof ServerLevel server && player instanceof ServerPlayer clicker)
        {
            var glebes = GlebeState.get(server);
            var outcome = Widening.toggle(clicker, glebes.trellisOwner(pos), glebes.trellisWidenedTo(pos));
            if (outcome.changed())
            {
                glebes.widenTrellis(pos, outcome.widenedTo());
                level.setBlock(pos, state.setValue(CovenantLook.COVENANT, outcome.widenedTo() != null), Block.UPDATE_CLIENTS);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack)
    {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel server && placer instanceof Player player)
            GlebeState.get(server).setTrellis(pos, player.getUUID());
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean moved)
    {
        GlebeState.get(level).removeTrellis(pos);
        super.affectNeighborsAfterRemoval(state, level, pos, moved);
    }
}
