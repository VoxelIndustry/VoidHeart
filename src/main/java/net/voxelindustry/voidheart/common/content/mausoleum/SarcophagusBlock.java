package net.voxelindustry.voidheart.common.content.mausoleum;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.blight.BlessedContraptionItem;
import net.voxelindustry.voidheart.common.content.blight.BlueprintOwner;
import net.voxelindustry.voidheart.common.content.fight.RewardClaims;
import net.voxelindustry.voidheart.common.content.fight.RewardPresses;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A sarcophagus three blocks long, lying with its head toward {@link #FACING}. Each block is a part of its chest; the middle one keeps its state and
 * draws its lid, which cracks open once the mausoleum's rider is dead, baring what was laid inside.
 */
public class SarcophagusBlock extends Block implements EntityBlock
{
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

    /** The lid lies over all three parts, its ends flush with the coffin's. */
    private static final Map<Part, Map<Direction, VoxelShape>> SHAPES = Map.of(
            Part.FOOT, Shapes.rotateHorizontal(box(1, 0, 0, 15, 14, 15)),
            Part.BODY, Shapes.rotateHorizontal(box(1, 0, 0, 15, 14, 16)),
            Part.HEAD, Shapes.rotateHorizontal(box(1, 0, 1, 15, 14, 16)));

    public enum Part implements StringRepresentable
    {
        FOOT(-1),
        BODY(0),
        HEAD(1);

        /** Blocks from the middle toward the head. */
        public final int offset;

        Part(int offset)
        {
            this.offset = offset;
        }

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public SarcophagusBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(FACING, Direction.NORTH).setValue(PART, Part.BODY));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, PART);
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

    /** @return the middle block of the sarcophagus a part belongs to */
    public static BlockPos body(BlockPos pos, BlockState state)
    {
        return pos.relative(state.getValue(FACING), -state.getValue(PART).offset);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!(level.getBlockEntity(body(pos, state)) instanceof SarcophagusTile sarcophagus) || sarcophagus.getContents().isEmpty())
            return InteractionResult.PASS;
        if (level.isClientSide())
            return InteractionResult.SUCCESS;

        int index = Mausoleums.indexAt(pos);
        if (index < 0 || !(level instanceof ServerLevel server))
        {
            var taken = sarcophagus.take();
            if (!player.getInventory().add(taken))
                Block.popResource(level, body(pos, state).above(), taken);
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1, 0.6F);
            return InteractionResult.SUCCESS;
        }
        var mausoleums = Mausoleums.state(server.getServer());
        var before = mausoleums.get(index);
        var owner = before == null ? Optional.<UUID>empty() : before.claims().ownerOfNext(player.getUUID());
        if (RewardPresses.heldOver(player, owner))
            return InteractionResult.SUCCESS;
        var outcome = mausoleums.claim(index, player.getUUID());
        var mausoleum = mausoleums.get(index);
        share(server, body(pos, state), player, sarcophagus.getContents(), owner, outcome, mausoleum != null && mausoleum.claims().left(), sarcophagus::lay);
        return InteractionResult.SUCCESS;
    }

    /**
     * Gives the player a share if one is theirs to take: everyone who fought here has one contraption in their name, their own taken first. Each
     * takes what they see lying there, and the next share is rolled into its place until the last is taken.
     *
     * @param owner whose name the share bears, if the fight is recorded
     * @param lay lays what shows there next, or empties it
     */
    public static void share(ServerLevel level, BlockPos pos, Player player, ItemStack shown, Optional<UUID> owner,
                             RewardClaims.Outcome outcome, boolean anyLeft,
                             java.util.function.Consumer<ItemStack> lay)
    {
        switch (outcome)
        {
            case GIVEN ->
            {
                var share = shown.copy();
                owner.ifPresent(id -> BlessedContraptionItem.keptFor(share, BlueprintOwner.of(level.getServer(), id)));
                lay.accept(anyLeft ? nextShare(level, shown) : ItemStack.EMPTY);
                if (!player.getInventory().add(share))
                    Block.popResource(level, pos.above(), share);
                level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1, 0.6F);
            }
            case CLAIMED -> player.sendOverlayMessage(Component.translatable(MODID + ".reward.claimed"));
            case STRANGER -> player.sendOverlayMessage(Component.translatable(MODID + ".reward.stranger"));
            case SPENT -> lay.accept(ItemStack.EMPTY);
        }
    }

    /** Rolls the next contraption, keeping the litany the boss's own reward favours so every participant's share leans to it. */
    private static ItemStack nextShare(ServerLevel level, ItemStack shown)
    {
        var next = BuiltInRegistries.ITEM.getRandomElementOf(VoidHeartTags.BLESSED_CONTRAPTIONS, level.getRandom()).map(ItemStack::new).orElse(shown.copy());
        var favour = shown.get(VoidHeartDataComponents.BLUEPRINT_FAVOUR);
        if (favour != null)
            next.set(VoidHeartDataComponents.BLUEPRINT_FAVOUR, favour);
        return next;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPES.get(state.getValue(PART)).get(state.getValue(FACING));
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return state.getValue(PART) == Part.BODY ? new SarcophagusTile(pos, state) : null;
    }
}
