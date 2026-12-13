package net.voxelindustry.voidheart.common.energy.fold;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.content.crystal.CrystalRecordings;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.energy.grid.VoidGridBalance;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * Holds the memoriam set in a Reverse Field Fold, and joins {@link ReverseFieldFolds} while loaded so the grid of the place it grew in draws on this
 * one's field through it. What the far grid reports back, which pylons it reached and what passed, and the far land as the globe shows it, taken while
 * that place is loaded, are synced for the globe and Jade.
 */
public class ReverseFieldFoldTile extends TileBase
{
    /** Where a fold's memory reaches: the recorded place's level and the cradle it grew in, the middle of the reach. */
    public record Target(ResourceKey<Level> dimension, BlockPos center)
    {
    }

    /** How often the far land is looked at again while loaded, in ticks. */
    private static final int RELIEF_TICKS = 200;

    // The memoriam set in it, one item, or empty
    private ItemStack memory = ItemStack.EMPTY;
    // Resolved from the memoriam on the server, null while unknown or when an old Deep recording is gone
    private @Nullable Target target;
    private boolean targetResolved;

    // What the far grid reported on its last display, synced
    private List<BlockPos> reached = List.of();
    private long rate;
    private boolean homeFed;
    private long reportedAt = Long.MIN_VALUE;
    // The far land as last seen, synced and saved so the globe still shows it while that place is unloaded
    private @Nullable FoldRelief relief;
    private long reliefAt = Long.MIN_VALUE;

    public ReverseFieldFoldTile(BlockPos pos, BlockState state)
    {
        super(FoldContent.REVERSE_FIELD_FOLD_TILE, pos, state);
    }

    @Override
    public void setLevel(Level level)
    {
        super.setLevel(level);
        join();
    }

    @Override
    public void clearRemoved()
    {
        super.clearRemoved();
        join();
    }

    @Override
    public void setRemoved()
    {
        super.setRemoved();
        if (getLevel() instanceof ServerLevel serverLevel)
            ReverseFieldFolds.leave(serverLevel, this);
    }

    private void join()
    {
        if (getLevel() instanceof ServerLevel serverLevel)
            ReverseFieldFolds.join(serverLevel, this);
    }

    /**
     * Breaking it lets the memoriam set in it fall.
     */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        if (level instanceof ServerLevel server)
            ReverseFieldFoldBlock.dropMemory(server, pos, this);
        super.preRemoveSideEffects(pos, state);
    }

    public static void tickServer(Level level, BlockPos pos, BlockState state, ReverseFieldFoldTile fold)
    {
        if (!(level instanceof ServerLevel server) || server.getGameTime() % VoidGridBalance.DISPLAY_TICKS != 0)
            return;
        int now = server.getServer().getTickCount();
        // Loaded with what it last saved, it gives the far grid a few windows to report before forgetting that
        if (fold.reportedAt == Long.MIN_VALUE)
            fold.reportedAt = now;
        // A far grid that stopped reporting, unloaded or with no pylon left, reaches nothing any more
        boolean stale = now - fold.reportedAt > 3L * VoidGridBalance.DISPLAY_TICKS;
        // As draw takes it: the fields here and Deep fields through portals, never worn frames walking as pylons
        fold.lookFar(server, now);
        boolean fed = !fold.memory.isEmpty() && (VoidEnergy.availableHere(server, pos) > 0
                                              || net.voxelindustry.voidheart.common.energy.grid.DeepReach.available(server, pos) > 0);
        if (stale && (!fold.reached.isEmpty() || fold.rate != 0))
        {
            fold.reached = List.of();
            fold.rate = 0;
            fold.sync();
        }
        if (fed != fold.homeFed)
        {
            fold.homeFed = fed;
            fold.sync();
        }
    }

    /**
     * Looks at the far land again when it is due and loaded there, syncing only what changed.
     */
    private void lookFar(ServerLevel server, int now)
    {
        var place = target().orElse(null);
        if (place == null || (relief != null && now - reliefAt < RELIEF_TICKS && reliefAt != Long.MIN_VALUE))
            return;
        var far = server.getServer().getLevel(place.dimension());
        reliefAt = now;
        if (far == null)
            return;
        var seen = FoldRelief.sample(far, place.center(), relief);
        if (seen == null || seen.sameAs(relief))
            return;
        relief = seen;
        setChanged();
        sync();
    }

    /**
     * Takes energy for the far grid from the fields covering this fold, in its own level only.
     */
    long draw(long amount)
    {
        if (!(getLevel() instanceof ServerLevel server) || isRemoved() || memory.isEmpty())
            return 0;
        return VoidEnergy.drawStanding(server, getBlockPos(), amount);
    }

    /**
     * What the far grid reached and passed through this fold over its last display window.
     */
    void report(List<BlockPos> reached, long rate, int tick)
    {
        reportedAt = tick;
        if (reached.equals(this.reached) && rate == this.rate)
            return;
        this.reached = List.copyOf(reached);
        this.rate = rate;
        sync();
    }

    /**
     * The place this fold reaches, or nothing without a memoriam or once an old Deep recording it relied on is forgotten. Server side.
     */
    public Optional<Target> target()
    {
        if (memory.isEmpty())
            return Optional.empty();
        if (!targetResolved && getLevel() instanceof ServerLevel server)
        {
            target = targetOf(server, memory);
            targetResolved = true;
        }
        return Optional.ofNullable(target);
    }

    /**
     * Where a memoriam reaches: where it grew, or for a Deep memoriam grown before memoriam kept that, where its recording was made.
     */
    static @Nullable Target targetOf(ServerLevel server, ItemStack stack)
    {
        var place = stack.get(VoidHeartDataComponents.CRYSTAL_PLACE);
        if (place != null)
            return new Target(place.dimension(), place.center());
        var ref = stack.get(VoidHeartDataComponents.CRYSTAL_RECORDING);
        var recording = ref == null ? null : CrystalRecordings.find(server.getServer(), ref.id());
        return recording == null ? null : new Target(recording.dimension(), recording.center());
    }

    /**
     * Whether a stack is a memoriam bundle that knows where it grew, which a fold can be aimed with.
     */
    public static boolean remembersAPlace(ItemStack stack)
    {
        return CrystalBundles.bundleOf(stack) instanceof net.minecraft.world.level.block.Block bundle && CrystalBundles.kindOfBundle(bundle) == CrystalKind.MEMORIAM
               && (stack.has(VoidHeartDataComponents.CRYSTAL_PLACE) || stack.has(VoidHeartDataComponents.CRYSTAL_RECORDING));
    }

    /** The memoriam set in it, or empty. Never change the stack given back. */
    public ItemStack memory()
    {
        return memory;
    }

    public void setMemory(ItemStack memory)
    {
        this.memory = memory.copyWithCount(memory.isEmpty() ? 0 : 1);
        target = null;
        targetResolved = false;
        reached = List.of();
        rate = 0;
        homeFed = false;
        relief = null;
        reliefAt = Long.MIN_VALUE;
        setChanged();
        sync();
    }

    /** The far land as last seen, on either side. */
    public @Nullable FoldRelief relief()
    {
        return relief;
    }

    /** Positions of the far pylons and lanterns it fed on the last report. */
    public List<BlockPos> reached()
    {
        return reached;
    }

    /** Void energy per tick it passed on, averaged over the last report. */
    public long rate()
    {
        return rate;
    }

    /** Whether a field at home covers it with energy to give. */
    public boolean homeFed()
    {
        return homeFed;
    }

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        var loaded = input.read("memory", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        if (!ItemStack.matches(loaded, memory))
        {
            target = null;
            targetResolved = false;
        }
        memory = loaded;
        var center = input.read("relief_center", BlockPos.CODEC).orElse(null);
        var tops = input.getIntArray("relief_tops").orElse(null);
        var states = input.getIntArray("relief_states").orElse(null);
        int cells = FoldRelief.CELLS * FoldRelief.CELLS;
        relief = center != null && tops != null && states != null && tops.length == cells && states.length == cells
                 ? new FoldRelief(center, input.getIntOr("relief_surface", center.getY()), tops, states) : null;
        reached = input.read("reached", BlockPos.CODEC.listOf()).orElse(List.of());
        rate = input.getLongOr("rate", 0);
        homeFed = input.getBooleanOr("home_fed", false);
    }

    @Override
    protected void saveAdditional(ValueOutput output)
    {
        super.saveAdditional(output);
        if (!memory.isEmpty())
            output.store("memory", ItemStack.OPTIONAL_CODEC, memory);
        if (relief != null)
        {
            output.store("relief_center", BlockPos.CODEC, relief.center());
            output.putInt("relief_surface", relief.surface());
            output.putIntArray("relief_tops", relief.tops());
            output.putIntArray("relief_states", relief.states());
        }
        output.store("reached", BlockPos.CODEC.listOf(), reached);
        output.putLong("rate", rate);
        output.putBoolean("home_fed", homeFed);
    }
}
