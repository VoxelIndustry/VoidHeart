package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.IEssenceReceiver;

import net.voxelindustry.voidheart.common.content.creation.CreationStrandItem;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Herbals;
import org.jspecify.annotations.Nullable;

import java.util.SplittableRandom;
import java.util.UUID;

/**
 * Two parent scions, a mutagen and the scions grafted from them. While grafting is on and both parents lie in place, each graft pays its Offering, takes
 * {@link GlebeBalance#GRAFT_TICKS} and lays a child crossed from them in the first free output, the parents staying for the next. A mutagen lying there
 * is spent on each graft and forces its allele on the child, unless it misses ({@link Mutagen}). It asks relays for
 * Offering only while grafting is on.
 */
public class GraftingBenchTile extends TileBase implements WorldlyContainer, IEssenceReceiver
{
    public static final int MOTHER  = 0;
    public static final int FATHER  = 1;
    public static final int OUTPUT  = 2;
    public static final int OUTPUTS = 3;
    /** Kept last, so the slots of a bench from before mutagens keep their places. */
    public static final int MUTAGEN = OUTPUT + OUTPUTS;
    public static final int SIZE    = MUTAGEN + 1;

    private static final int[] SLOTS = java.util.stream.IntStream.range(0, SIZE).toArray();

    public static final int BUTTON_GRAFT  = 0;
    /** Plus an allele's ordinal: a strand's choice, from the bred alleles. */
    public static final int BUTTON_CHOOSE = 100;

    /** How far the graft has got, in thousandths. */
    public static final int DATA_PROGRESS = 0;
    public static final int DATA_OFFERING = 1;
    /** 0 while off, 1 while grafting, 2 while on but waiting on parents, room or Offering. */
    public static final int DATA_STATE    = 2;
    /** One past the ordinal of the allele a strand forces, or 0 with none chosen. */
    public static final int DATA_CHOICE   = 3;
    public static final int DATA_COUNT    = 4;

    private final NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);

    private boolean grafting;
    private boolean started;
    private int     progress;
    private int     offering;
    /** Not saved: a reloaded bench draws its children from a fresh seed. */
    private SplittableRandom random;
    private boolean waiting;
    /** Whose Herbal its grafts are written in: whoever last set it grafting, or first opened one left grafting before anyone's was. */
    private @Nullable UUID gardener;
    /** The allele a Strand of Creation in the mutagen slot forces, chosen on the screen. */
    private @Nullable Allele strandChoice;

    private final ContainerData data = new ContainerData()
    {
        @Override
        public int get(int index)
        {
            return switch (index)
            {
                case DATA_PROGRESS -> progress * 1000 / GlebeBalance.GRAFT_TICKS;
                case DATA_OFFERING -> offering;
                case DATA_STATE -> !grafting ? 0 : waiting ? 2 : 1;
                case DATA_CHOICE -> strandChoice == null ? 0 : Alleles.rawId(strandChoice) + 1;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value)
        {
        }

        @Override
        public int getCount()
        {
            return DATA_COUNT;
        }
    };

    public GraftingBenchTile(BlockPos pos, BlockState state)
    {
        super(GlebeContent.GRAFTING_BENCH_TILE, pos, state);
    }

    public ContainerData data()
    {
        return data;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, GraftingBenchTile bench)
    {
        if (level instanceof ServerLevel server)
            bench.serverTick(server);
    }

    private void serverTick(ServerLevel level)
    {
        if (!grafting)
        {
            waiting = false;
            return;
        }
        var mother = items.get(MOTHER);
        var father = items.get(FATHER);
        int free = freeOutput();
        if (!mother.is(GlebeContent.SCION) || !father.is(GlebeContent.SCION) || free < 0)
        {
            waiting = true;
            return;
        }
        if (!started)
        {
            if (offering < GlebeBalance.GRAFT_OFFERING)
            {
                waiting = true;
                return;
            }
            offering -= GlebeBalance.GRAFT_OFFERING;
            started = true;
            progress = 0;
            setChanged();
        }
        waiting = false;
        if (++progress < GlebeBalance.GRAFT_TICKS)
            return;

        if (random == null)
            random = new SplittableRandom(level.getRandom().nextLong());
        var child = Genome.cross(ScionItem.genome(mother), ScionItem.genome(father), random);
        var mutagen = items.get(MUTAGEN);
        if (GlebeMutagens.isStrand(mutagen) && CreationStrandItem.isSpent(mutagen, level.getGameTime()))
            items.set(MUTAGEN, mutagen = CreationStrandItem.settle(mutagen, level.getGameTime()));
        var push = GlebeMutagens.push(mutagen, strandChoice);
        boolean took = false;
        if (push != null)
        {
            var forced = Mutagen.force(child, push, random.nextDouble(), GlebeMutagens.isSure(mutagen));
            took = forced != child;
            child = forced;
            // Spent whether it took or missed
            mutagen.shrink(1);
        }
        items.set(free, ScionItem.of(child));
        if (gardener != null)
            Herbals.grafted(level.getServer(), gardener, ScionItem.genome(mother), ScionItem.genome(father), child, took ? push : null);
        started = false;
        progress = 0;
        level.playSound(null, worldPosition, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 0.7F, 1.1F);
        if (took)
            level.playSound(null, worldPosition, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.6F, 1.3F);
        setChanged();
    }

    private int freeOutput()
    {
        for (int slot = OUTPUT; slot < OUTPUT + OUTPUTS; slot++)
            if (items.get(slot).isEmpty())
                return slot;
        return -1;
    }

    /** Opened by a player, who becomes its gardener if it has none. */
    void opened(Player player)
    {
        if (gardener != null)
            return;
        gardener = player.getUUID();
        setChanged();
    }

    /** A button pressed on the bench's screen. */
    public void press(ServerPlayer player, int id)
    {
        if (id == BUTTON_GRAFT)
        {
            grafting = !grafting;
            if (grafting)
                gardener = player.getUUID();
            if (!grafting && started)
            {
                // Breaking a graft off keeps what it paid for the next
                offering = Math.min(GlebeBalance.GRAFT_TANK, offering + GlebeBalance.GRAFT_OFFERING);
                started = false;
                progress = 0;
            }
            setChanged();
        }
        else if (id >= BUTTON_CHOOSE && id < BUTTON_CHOOSE + Alleles.MOST)
        {
            var allele = Alleles.byRawId(id - BUTTON_CHOOSE);
            if (allele != null && allele.bred)
            {
                strandChoice = allele;
                setChanged();
            }
        }
    }

    // Offering through relays

    @Override
    public int spaceFor(EssenceType type)
    {
        // A graft paid for keeps room for its Offering, so stopping it always gives the payment back whole
        int held = offering + (started ? GlebeBalance.GRAFT_OFFERING : 0);
        return grafting && type == EssenceRegistry.OFFERING ? Math.max(0, GlebeBalance.GRAFT_TANK - held) : 0;
    }

    @Override
    public int receive(EssenceType type, int amount)
    {
        int taken = Math.min(amount, spaceFor(type));
        if (taken <= 0)
            return 0;
        offering += taken;
        setChanged();
        return taken;
    }

    @Override
    public int amountOf(EssenceType type)
    {
        return 0;
    }

    @Override
    public int extract(EssenceType type, int amount)
    {
        return 0;
    }

    // Container

    @Override
    public int getContainerSize()
    {
        return SIZE;
    }

    @Override
    public boolean isEmpty()
    {
        return items.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(int slot)
    {
        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount)
    {
        var removed = ContainerHelper.removeItem(items, slot, amount);
        if (!removed.isEmpty())
            parentsChanged(slot);
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot)
    {
        var removed = ContainerHelper.takeItem(items, slot);
        parentsChanged(slot);
        return removed;
    }

    @Override
    public void setItem(int slot, ItemStack stack)
    {
        boolean same = ItemStack.isSameItemSameComponents(items.get(slot), stack);
        items.set(slot, stack);
        stack.limitSize(getMaxStackSize(stack));
        if (!same)
            parentsChanged(slot);
        setChanged();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack)
    {
        if (slot == MUTAGEN)
            return GlebeMutagens.isMutagen(stack);
        return slot < OUTPUT && isParent(stack);
    }

    /** Whether a scion can be crossed: a Barren one can't. */
    static boolean isParent(ItemStack stack)
    {
        return stack.is(GlebeContent.SCION) && !ScionItem.genome(stack).barren();
    }

    @Override
    public int[] getSlotsForFace(Direction side)
    {
        return SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side)
    {
        return canPlaceItem(slot, stack);
    }

    /** Hoppers take the grafted scions and nothing else, leaving the parents and the mutagen for the next graft. */
    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side)
    {
        return slot >= OUTPUT && slot < OUTPUT + OUTPUTS;
    }

    /** A graft under way starts over once a parent changes, keeping the Offering it paid. */
    private void parentsChanged(int slot)
    {
        if (slot < OUTPUT && started)
        {
            offering = Math.min(GlebeBalance.GRAFT_TANK, offering + GlebeBalance.GRAFT_OFFERING);
            started = false;
            progress = 0;
        }
        setChanged();
    }

    @Override
    public int getMaxStackSize()
    {
        return 64;
    }

    @Override
    public boolean stillValid(Player player)
    {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent()
    {
        items.clear();
        setChanged();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        if (level != null && !level.isClientSide())
            Containers.dropContents(level, pos, items);
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        items.clear();
        ContainerHelper.loadAllItems(tag, items);
        grafting = tag.getBooleanOr("grafting", false);
        started = tag.getBooleanOr("started", false);
        progress = started ? Math.clamp(tag.getIntOr("progress", 0), 0, GlebeBalance.GRAFT_TICKS) : 0;
        offering = Math.clamp(tag.getIntOr("offering", 0), 0, GlebeBalance.GRAFT_TANK);
        gardener = tag.read("gardener", UUIDUtil.CODEC).orElse(null);
        strandChoice = tag.getString("strand_choice").flatMap(GraftingBenchTile::allele).orElse(null);
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        super.saveAdditional(tag);
        ContainerHelper.saveAllItems(tag, items);
        tag.putBoolean("grafting", grafting);
        tag.putBoolean("started", started);
        tag.putInt("progress", progress);
        tag.putInt("offering", offering);
        tag.storeNullable("gardener", UUIDUtil.CODEC, gardener);
        if (strandChoice != null)
            tag.putString("strand_choice", strandChoice.name());
    }

    private static java.util.Optional<Allele> allele(String name)
    {
        return java.util.Optional.ofNullable(Allele.byName(name)).filter(allele -> allele.bred);
    }
}
