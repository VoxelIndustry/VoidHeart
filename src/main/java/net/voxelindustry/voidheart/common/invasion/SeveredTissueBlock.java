package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A lump of a severed sky tentacle, fallen by the spire when its last valve burst. It rots on its own a stage at a time ({@link #ROT}); fresh, it is
 * only meat, but rotted through and cut with a hoe by someone who knows its part it gives up Tentacle Tissue, the Feeding Mouth's reagent.
 */
public class SeveredTissueBlock extends Block
{
    public static final int           ROTTED = 3;
    public static final IntegerProperty ROT  = IntegerProperty.create("rot", 0, ROTTED);

    /** The odds a random tick rots it a stage further, about three and a half minutes a stage at the default tick speed. */
    public static final float ROT_CHANCE = 0.5F;

    public SeveredTissueBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ROT, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(ROT);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state)
    {
        return state.getValue(ROT) < ROTTED;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        if (random.nextFloat() < ROT_CHANCE)
            level.setBlockAndUpdate(pos, state.setValue(ROT, state.getValue(ROT) + 1));
    }

    @Override
    public void playerDestroy(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state, @Nullable BlockEntity blockEntity, ItemStack destroyedWith)
    {
        super.playerDestroy(level, player, pos, state, blockEntity, destroyedWith);
        // Like every reagent, it only comes away for a cutter who knows its part
        if (state.getValue(ROT) >= ROTTED && destroyedWith.is(ItemTags.HOES) && Knowledge.hasCompleted(level.getServer(), player.getUUID(),
                Identifier.fromNamespaceAndPath(MODID, AbominationPart.FEEDING_MOUTH.research())))
            popResource(level, pos, new ItemStack(AbominationContent.TENTACLE_TISSUE, 1 + level.getRandom().nextInt(2)));
    }
}
