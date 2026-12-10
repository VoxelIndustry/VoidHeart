package net.voxelindustry.voidheart.common.content.abomination.organ;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.BloodBottleItem;

/**
 * A stone basin two blocks out from an organ's console. The maker bleeds into it while the hymn plays, and what the organ makes rises out of it. Bottled
 * blood is poured into it beforehand, a bottle at a time, and stands in its basin for the hymn to draw a draught at a time; an empty bottle takes a
 * bottle's worth back out.
 */
public class OrganFontBlock extends Block
{
    public static final EnumProperty<FontBlood> BLOOD    = EnumProperty.create("blood", FontBlood.class);
    public static final IntegerProperty         DRAUGHTS = IntegerProperty.create("draughts", 0, AbominationBalance.FONT_DRAUGHTS);

    private static final VoxelShape SHAPE = Shapes.join(
            Shapes.or(Block.box(1, 0, 1, 15, 2, 15), Block.box(2, 2, 2, 14, 14, 14)),
            Block.box(4, 10, 4, 12, 14, 12),
            BooleanOp.ONLY_FIRST);

    /** The heights its blood's surface is drawn at, each a quarter of the font. */
    public static final int SURFACE_LEVELS = 4;

    /** How brightly a font of Ichor lights its basin. */
    public static final int ICHOR_LIGHT = 6;

    public OrganFontBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BLOOD, FontBlood.EMPTY).setValue(DRAUGHTS, 0));
    }

    /** The light a font gives: a dim glow while Ichor stands in it. */
    public static int light(BlockState state)
    {
        return state.getValue(BLOOD) == FontBlood.ICHOR && state.getValue(DRAUGHTS) > 0 ? ICHOR_LIGHT : 0;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(BLOOD, DRAUGHTS);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    /** The blood standing in the font, empty when no draught is left. */
    public static FontBlood blood(BlockState state)
    {
        return state.getValue(DRAUGHTS) > 0 ? state.getValue(BLOOD) : FontBlood.EMPTY;
    }

    public static int draughts(BlockState state)
    {
        return state.getValue(DRAUGHTS);
    }

    /** The font holding this many draughts of this blood, standing empty at none. */
    public static BlockState holding(BlockState state, FontBlood blood, int draughts)
    {
        return draughts <= 0 ? state.setValue(BLOOD, FontBlood.EMPTY).setValue(DRAUGHTS, 0) : state.setValue(BLOOD, blood).setValue(DRAUGHTS, draughts);
    }

    /** Takes one draught out of the font at this place for the making the hymn plays, if one stands in it. */
    public static boolean draw(Level level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof OrganFontBlock) || draughts(state) <= 0)
            return false;
        level.setBlockAndUpdate(pos, holding(state, blood(state), draughts(state) - 1));
        return true;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                          BlockHitResult hitResult)
    {
        var standing = blood(state);
        int held = draughts(state);
        if (stack.getItem() instanceof BloodBottleItem bottle)
        {
            if (!FontBlood.canPour(standing, held, bottle.tier()))
            {
                if (!level.isClientSide())
                    player.sendOverlayMessage(Component.translatable(held + AbominationBalance.BOTTLE_DRAUGHTS > AbominationBalance.FONT_DRAUGHTS
                            ? "voidheart.organ.font.full" : "voidheart.organ.font.other_blood"));
                return InteractionResult.FAIL;
            }
            if (level instanceof ServerLevel serverLevel)
            {
                var blood = FontBlood.of(bottle.tier());
                level.setBlockAndUpdate(pos, holding(state, blood, held + AbominationBalance.BOTTLE_DRAUGHTS));
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.GLASS_BOTTLE)));
                level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 1, 0.7F);
                level.playSound(null, pos, SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.BLOCKS, 0.6F, 0.6F);
                splash(serverLevel, pos, blood);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Items.GLASS_BOTTLE) && FontBlood.canFill(standing, held))
        {
            if (level instanceof ServerLevel)
            {
                var bottle = standing == FontBlood.ICHOR ? AbominationContent.ICHOR : AbominationContent.QUICKENED_BLOOD;
                level.setBlockAndUpdate(pos, holding(state, standing, held - AbominationBalance.BOTTLE_DRAUGHTS));
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(bottle)));
                level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1, 0.7F);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Items.GLASS_BOTTLE) && FontBlood.dregs(standing, held))
        {
            // Too little to fill a bottle: tipped out, so another blood can be poured
            if (level instanceof ServerLevel serverLevel)
            {
                level.setBlockAndUpdate(pos, holding(state, standing, 0));
                level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.6F, 1.4F);
                splash(serverLevel, pos, standing);
                player.sendOverlayMessage(Component.translatable("voidheart.organ.font.dregs"));
            }
            return InteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    private static void splash(ServerLevel level, BlockPos pos, FontBlood blood)
    {
        var dust = new DustParticleOptions(blood == FontBlood.ICHOR ? 0xD8A62A : 0x5A0610, 1.1F);
        level.sendParticles(dust, pos.getX() + 0.5, pos.getY() + 0.85, pos.getZ() + 0.5, 8, 0.18, 0.05, 0.18, 0);
    }
}
