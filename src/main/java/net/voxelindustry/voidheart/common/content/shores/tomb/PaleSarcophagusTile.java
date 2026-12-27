package net.voxelindustry.voidheart.common.content.shores.tomb;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.ContainerUser;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The head of a sarcophagus: what its void-walker was laid with, rolled from the tomb's table the first time anything reaches in, the slate graven with the
 * rune its husk casts beside it, and the husk itself, which rises the first time someone in survival steps into its chamber. The chunk writer gives it
 * its rune and the boxes of its chamber and tomb.
 */
public class PaleSarcophagusTile extends RandomizableContainerBlockEntity
{
    public static final ResourceKey<LootTable> TABLE = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(MODID, "chests/shores_tomb"));

    private static final Component NAME           = Component.translatable("block." + MODID + ".pale_sarcophagus");
    private static final int       SIZE           = 27;
    private static final int       CHECK_INTERVAL = 10;

    private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
    private @Nullable Rune rune;
    /** Its chamber's inner box and its tomb's, low and high corners in x, y and z, inclusive. */
    private int @Nullable [] chamber, tomb;
    private boolean risen, slateGiven;

    public PaleSarcophagusTile(BlockPos pos, BlockState state)
    {
        super(ShoresContent.PALE_SARCOPHAGUS_TILE, pos, state);
    }

    /** Lays a void-walker in it, as the chunk writer does. */
    public void lay(@Nullable Rune rune, int[] chamber, int[] tomb, long seed)
    {
        this.rune = rune;
        this.chamber = chamber;
        this.tomb = tomb;
        risen = false;
        slateGiven = false;
        setLootTable(TABLE, seed);
        setChanged();
    }

    public @Nullable Rune rune()
    {
        return rune;
    }

    public boolean risen()
    {
        return risen;
    }

    public int @Nullable [] chamber()
    {
        return chamber;
    }

    void serverTick(ServerLevel level)
    {
        // On Peaceful a husk would vanish as it rose, and its tomb would stay spent
        if (risen || chamber == null || level.getDifficulty() == Difficulty.PEACEFUL || (level.getGameTime() + getBlockPos().asLong()) % CHECK_INTERVAL != 0)
            return;
        var box = new AABB(chamber[0], chamber[1], chamber[2], chamber[3] + 1, chamber[4] + 1, chamber[5] + 1);
        if (!level.getEntitiesOfClass(Player.class, box, player -> player.isAlive() && !player.isCreative() && !player.isSpectator()).isEmpty())
            rise(level);
    }

    /** Slides its lid half off and raises its husk on its foot. */
    public @Nullable UnraisedHusk rise(ServerLevel level)
    {
        var state = getBlockState();
        if (!state.is(ShoresContent.PALE_SARCOPHAGUS))
            return null;
        risen = true;
        setChanged();
        var head = getBlockPos();
        var headward = state.getValue(PaleSarcophagusBlock.FACING);
        var foot = head.relative(headward.getOpposite());
        setOpen(level, true);
        level.playSound(null, foot, VoidHeartSounds.UNRAISED_HUSK_RISE, SoundSource.HOSTILE, 1, 1);
        level.sendParticles(ParticleTypes.WHITE_ASH, foot.getX() + 0.5, foot.getY() + 0.9, foot.getZ() + 0.5, 30, 0.4, 0.3, 0.4, 0.02);
        return UnraisedHusk.rise(level, foot, headward, rune, tomb);
    }

    private void setOpen(ServerLevel level, boolean open)
    {
        var head = getBlockPos();
        var state = getBlockState();
        var foot = head.relative(state.getValue(PaleSarcophagusBlock.FACING).getOpposite());
        level.setBlockAndUpdate(head, state.setValue(PaleSarcophagusBlock.OPEN, open));
        var footState = level.getBlockState(foot);
        if (footState.is(ShoresContent.PALE_SARCOPHAGUS))
            level.setBlockAndUpdate(foot, footState.setValue(PaleSarcophagusBlock.OPEN, open));
    }

    /** Lays it back as the chunk writer left it, its lid shut, its gear unrolled and its husk waiting to rise again, for review. */
    public void reset(ServerLevel level)
    {
        items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        risen = false;
        slateGiven = false;
        setLootTable(TABLE, level.getSeed() ^ getBlockPos().asLong());
        setOpen(level, false);
        setChanged();
    }

    @Override
    public void unpackLootTable(@Nullable Player player)
    {
        super.unpackLootTable(player);
        if (slateGiven || rune == null || level == null || level.isClientSide())
            return;
        slateGiven = true;
        var slate = new ItemStack(RuneContent.GREATER_SLATE);
        slate.set(VoidHeartDataComponents.RUNE, rune);
        int free = nearMiddle(false);
        // Rolling its table splits stacks over every slot there is, so two of a kind often have to lie together again to leave it one
        if (free < 0)
            free = nearMiddle(true);
        if (free >= 0)
            items.set(free, slate);
        else
            Containers.dropItemStack(level, getBlockPos().getX(), getBlockPos().getY() + 1, getBlockPos().getZ(), slate);
        setChanged();
    }

    /**
     * The empty slot nearest the middle of what it holds, where the walker's hands were crossed, or -1.
     *
     * @param merging whether to empty a slot by laying its stack onto another of its kind
     */
    private int nearMiddle(boolean merging)
    {
        for (int offset = 0; offset < SIZE; offset++)
        {
            int slot = (SIZE / 2 + (offset % 2 == 0 ? offset / 2 : -(offset + 1) / 2) + SIZE) % SIZE;
            if (items.get(slot).isEmpty() || merging && mergeAway(slot))
                return slot;
        }
        return -1;
    }

    /** Lays the whole of a slot's stack onto another of its kind with room for it, if there is one. */
    private boolean mergeAway(int slot)
    {
        var stack = items.get(slot);
        for (int other = 0; other < SIZE; other++)
        {
            var onto = items.get(other);
            if (other == slot || !ItemStack.isSameItemSameComponents(stack, onto) || stack.getCount() + onto.getCount() > onto.getMaxStackSize())
                continue;
            onto.grow(stack.getCount());
            items.set(slot, ItemStack.EMPTY);
            return true;
        }
        return false;
    }

    @Override
    protected void saveAdditional(ValueOutput output)
    {
        super.saveAdditional(output);
        if (!trySaveLootTable(output))
            ContainerHelper.saveAllItems(output, items);
        if (rune != null)
            output.store("rune", Rune.CODEC, rune);
        if (chamber != null)
            output.putIntArray("chamber", chamber);
        if (tomb != null)
            output.putIntArray("tomb", tomb);
        output.putBoolean("risen", risen);
        output.putBoolean("slate_given", slateGiven);
    }

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
        if (!tryLoadLootTable(input))
            ContainerHelper.loadAllItems(input, items);
        rune = input.read("rune", Rune.CODEC).orElse(null);
        chamber = input.getIntArray("chamber").filter(read -> read.length == 6).orElse(null);
        tomb = input.getIntArray("tomb").filter(read -> read.length == 6).orElse(null);
        risen = input.getBooleanOr("risen", false);
        slateGiven = input.getBooleanOr("slate_given", false);
    }

    @Override
    public int getContainerSize()
    {
        return SIZE;
    }

    @Override
    protected NonNullList<ItemStack> getItems()
    {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items)
    {
        this.items = items;
    }

    @Override
    protected Component getDefaultName()
    {
        return NAME;
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory)
    {
        return ChestMenu.threeRows(containerId, inventory, this);
    }

    @Override
    public void startOpen(ContainerUser user)
    {
        if (!remove && !user.getLivingEntity().isSpectator() && level != null)
            level.playSound(null, getBlockPos(), SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.4F, 0.6F);
    }
}
