package net.voxelindustry.voidheart.common.energy.grid;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorScars;
import net.voxelindustry.voidheart.common.energy.FoundationBalance;
import net.voxelindustry.voidheart.common.energy.IVoidHolder;
import net.voxelindustry.voidheart.common.energy.VoidNetworkProvider;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.energy.creative.CreativeSources;
import net.voxelindustry.voidheart.common.energy.fold.ReverseFieldFolds;
import org.jspecify.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

/**
 * The void grid of one level: its loaded pylons and lanterns, the arcs between them and the holders in the pylons' fields. It rebuilds its layout when a pylon or bundle
 * changes and every few seconds for line of sight, and settles its ledger before anything else in the level ticks. Reverse Field Folds reaching into
 * it are handed to the ledger as feeds each tick.
 */
public final class VoidGrid
{
    private static final Map<ServerLevel, VoidGrid> GRIDS = new WeakHashMap<>();

    public static final VoidNetworkProvider PROVIDER = new VoidNetworkProvider()
    {
        @Override
        public long available(ServerLevel level, BlockPos pos)
        {
            var grid = GRIDS.get(level);
            return grid == null ? 0 : grid.ledger.available(pos);
        }

        @Override
        public long draw(ServerLevel level, BlockPos pos, long amount)
        {
            var grid = GRIDS.get(level);
            return grid == null ? 0 : grid.ledger.draw(pos, amount);
        }

        @Override
        public long offer(ServerLevel level, BlockPos pos, long amount)
        {
            var grid = GRIDS.get(level);
            return grid == null ? 0 : grid.ledger.offer(pos, amount);
        }

        @Override
        public java.util.Set<Object> drawsFrom(ServerLevel level, BlockPos pos)
        {
            var grid = GRIDS.get(level);
            return grid == null ? java.util.Set.of() : grid.ledger.poolsOf(pos);
        }

        @Override
        public long exclusive(ServerLevel level, BlockPos pos)
        {
            var grid = GRIDS.get(level);
            return grid == null ? 0 : grid.ledger.readyAt(pos);
        }
    };

    private final Map<BlockPos, AzuriumPylonTile> pylons = new HashMap<>();
    private final VoidGridLedger                  ledger = new VoidGridLedger();
    /** The pylons of the last layout whose bundle grew Verdant. */
    private List<GridLayout.Pylon>                verdant = List.of();

    private boolean dirty = true;
    private long    lastRebuild;
    private Flow    flow  = Flow.EMPTY;

    /**
     * What the grid passed over the last display window, as tables seeing the network show it.
     *
     * @param layout   the layout the window was measured on, whose pylons {@code pylons} follows
     * @param supplied what each source and store gave per tick
     */
    public record Flow(GridLayout layout, List<VoidGridLedger.PylonDisplay> pylons, Map<BlockPos, Long> supplied, java.util.Set<BlockPos> holders)
    {
        static final Flow EMPTY = new Flow(GridLayout.EMPTY, List.of(), Map.of(), java.util.Set.of());
    }

    private VoidGrid()
    {
    }

    public static @Nullable VoidGrid get(ServerLevel level)
    {
        return GRIDS.get(level);
    }

    static void join(ServerLevel level, AzuriumPylonTile pylon)
    {
        var grid = GRIDS.computeIfAbsent(level, key -> new VoidGrid());
        grid.pylons.put(pylon.getBlockPos().immutable(), pylon);
        grid.dirty = true;
    }

    static void leave(ServerLevel level, AzuriumPylonTile pylon)
    {
        var grid = GRIDS.get(level);
        if (grid != null && grid.pylons.remove(pylon.getBlockPos(), pylon))
        {
            grid.dirty = true;
            if (grid.pylons.isEmpty())
                DeepReach.set(level, List.of());
        }
    }

    public static void markDirty(ServerLevel level)
    {
        var grid = GRIDS.get(level);
        if (grid != null)
            grid.dirty = true;
    }

    public static void clear()
    {
        GRIDS.clear();
        DeepReach.clear();
    }

    /**
     * Called at the start of every level tick, before block entities.
     */
    public static void tick(ServerLevel level)
    {
        var grid = GRIDS.get(level);
        if (grid == null)
            return;

        long time = level.getGameTime();
        if (grid.dirty || time - grid.lastRebuild >= VoidGridBalance.REBUILD_TICKS)
            grid.rebuild(level, time);
        var feeds = new ArrayList<>(ReverseFieldFolds.feedsInto(level, grid.ledger));
        feeds.addAll(DeepReach.feedsInto(level, grid.ledger));
        grid.ledger.setFeeds(feeds, DeepReach.barredIn(level));
        grid.ledger.startTick(time);
        if (time % VoidGridBalance.DISPLAY_TICKS == 0)
        {
            grid.display();
            ReverseFieldFolds.display(level, grid.ledger);
        }
    }

    /**
     * Pylons with a bundle whose fields cover the position.
     */
    public static List<GridLayout.Pylon> pylonsCovering(ServerLevel level, BlockPos pos)
    {
        var grid = GRIDS.get(level);
        if (grid == null)
            return List.of();
        var layout = grid.ledger.layout();
        var covering = new ArrayList<GridLayout.Pylon>();
        for (int index : layout.covering(pos))
            covering.add(layout.pylons().get(index));
        return covering;
    }

    /**
     * Creative wells whose fields cover the position.
     */
    public static List<BlockPos> creativeWellsCovering(ServerLevel level, BlockPos pos)
    {
        var reach = (double) FoundationBalance.CREATIVE_WELL_RADIUS * FoundationBalance.CREATIVE_WELL_RADIUS;
        return CreativeSources.wells(level).centers().stream()
                .filter(candidate -> candidate.distSqr(pos) <= reach)
                .map(BlockPos::immutable)
                .toList();
    }

    /**
     * Where a machine's output arc lands: the nearest creative well covering it, since those answer first, or else the bundle of the nearest pylon
     * covering it, which is where the grid takes what it accepts.
     */
    public static Optional<BlockPos> arcTarget(ServerLevel level, BlockPos pos)
    {
        var center = Vec3.atCenterOf(pos);
        Comparator<BlockPos> nearest = Comparator.comparingDouble(target -> target.distToCenterSqr(center));
        var well = creativeWellsCovering(level, pos).stream().min(nearest);
        if (well.isPresent())
            return well;
        return pylonsCovering(level, pos).stream().map(GridLayout.Pylon::bundle).min(nearest);
    }

    /**
     * Whether a Scoured bundle's field covers the position, where the seep is held back. Reads the last layout, so it never waits on a rebuild.
     */
    public static boolean inScouredField(ServerLevel level, BlockPos pos)
    {
        var grid = GRIDS.get(level);
        if (grid == null)
            return false;
        for (var pylon : grid.ledger.layout().pylons())
        {
            if (pylon.scoured() && pylon.covers(pos))
                return true;
        }
        return false;
    }

    /**
     * Whether a Verdant bundle's field covers the position, where glebes feed as if on a ley line. Reads the last layout, so it never waits on a rebuild.
     */
    public static boolean inVerdantField(ServerLevel level, BlockPos pos)
    {
        var grid = GRIDS.get(level);
        if (grid == null)
            return false;
        for (var pylon : grid.verdant)
        {
            if (pylon.covers(pos))
                return true;
        }
        return false;
    }

    public VoidGridLedger ledger()
    {
        return ledger;
    }

    public GridLayout layout()
    {
        return ledger.layout();
    }

    public Flow flow()
    {
        return flow;
    }

    private void rebuild(ServerLevel level, long time)
    {
        dirty = false;
        lastRebuild = time;

        var found = new ArrayList<GridLayout.Pylon>();
        var sorted = new ArrayList<>(pylons.keySet());
        sorted.sort(Comparator.comparingLong(BlockPos::asLong));
        for (var pos : sorted)
        {
            var bundle = PylonBundle.held(level, pos);
            // A failed reactor's dead zone darkens every pylon and lantern standing in it
            if (bundle == PylonBundle.NONE || AzuriumPylonBlock.disabled(level.getBlockState(pos)) || ReactorScars.inDeadZone(level, pos))
            {
                forgetDeepReaches(pos);
                continue;
            }
            if (bundle == PylonBundle.LANTERN)
            {
                found.add(GridLayout.Pylon.lantern(pos, capOf(pos, bundle)));
                continue;
            }
            var bundlePos = AzuriumPylonBlock.bundlePos(level.getBlockState(pos), pos);
            boolean clear = PylonBundle.isClear(level, bundlePos);
            if (clear && PylonBundle.isDarkInSeep(level, bundlePos))
            {
                forgetDeepReaches(pos);
                continue;
            }
            found.add(new GridLayout.Pylon(pos, bundlePos, bundle.radius(), capOf(pos, bundle), clear, PylonBundle.isScoured(level, bundlePos)));
        }
        var layout = GridLayout.link(found, (a, b) -> inSight(level, a, b));
        verdant = found.stream().filter(pylon -> !pylon.lantern() && PylonBundle.isVerdant(level, pylon.bundle())).toList();

        // Deep fields reach on through the open portals they hold
        var reaches = new ArrayList<DeepReach.Reach>();
        for (var pylon : found)
        {
            var through = PylonBundle.isDeep(level, pylon.bundle()) ? DeepReach.through(level, pylon.bundle(), pylon.radius()) : List.<DeepReach.Reach>of();
            reaches.addAll(through);
            var tile = pylons.get(pylon.pos());
            if (tile != null)
                tile.setDeepReaches(through.stream().map(DeepReach.Reach::nearMiddle).toList());
        }
        DeepReach.set(level, reaches);

        var holders = new HashMap<BlockPos, int[]>();
        for (var pylon : found)
            scanHolders(level, pylon, layout, holders);

        var levelRef = new WeakReference<>(level);
        ledger.setLayout(layout, holders, pos -> holderAt(levelRef.get(), pos));
    }

    /**
     * Its bundle's cap, multiplied by the superfluid rings it wears.
     */
    private long capOf(BlockPos pos, PylonBundle bundle)
    {
        var tile = pylons.get(pos);
        return VoidGridBalance.ringedCap(bundle.cap(), tile == null ? 0 : tile.rings());
    }

    /**
     * A pylon left out of the layout draws no Deep threads, so it doesn't keep those of an earlier one.
     */
    private void forgetDeepReaches(BlockPos pos)
    {
        var tile = pylons.get(pos);
        if (tile != null)
            tile.setDeepReaches(List.of());
    }

    private static void scanHolders(ServerLevel level, GridLayout.Pylon pylon, GridLayout layout, Map<BlockPos, int[]> holders)
    {
        var center = pylon.bundle();
        int radius = pylon.radius();
        if (radius <= 0)
            return;
        for (int chunkX = (center.getX() - radius) >> 4; chunkX <= (center.getX() + radius) >> 4; chunkX++)
        {
            for (int chunkZ = (center.getZ() - radius) >> 4; chunkZ <= (center.getZ() + radius) >> 4; chunkZ++)
            {
                var chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk == null)
                    continue;
                for (var entry : chunk.getBlockEntities().entrySet())
                {
                    var pos = entry.getKey();
                    if (!holders.containsKey(pos) && pylon.covers(pos) && holderAt(level, pos) != null && !ReactorScars.inDeadZone(level, pos))
                        holders.put(pos.immutable(), layout.covering(pos));
                }
            }
        }
    }

    private static @Nullable IVoidHolder holderAt(@Nullable ServerLevel level, BlockPos pos)
    {
        if (level == null || !level.isLoaded(pos))
            return null;
        if (level.getBlockState(pos).is(CreativeEnergyContent.CREATIVE_VOID_WELL))
            return EndlessHolder.INSTANCE;
        return level.getBlockEntity(pos) instanceof IVoidHolder holder ? holder : null;
    }

    /**
     * From bundle to bundle: any block with a collision shape between them breaks the arc, the two pylons and their bundles excepted.
     */
    static boolean inSight(ServerLevel level, GridLayout.Pylon a, GridLayout.Pylon b)
    {
        var from = Vec3.atCenterOf(a.bundle());
        var to = Vec3.atCenterOf(b.bundle());
        int steps = Mth.ceil(from.distanceTo(to) * 4);
        var cursor = new BlockPos.MutableBlockPos();
        for (int i = 1; i < steps; i++)
        {
            var point = from.lerp(to, i / (double) steps);
            cursor.set(point.x, point.y, point.z);
            if (cursor.equals(a.bundle()) || cursor.equals(b.bundle()) || cursor.equals(a.pos()) || cursor.equals(b.pos()))
                continue;
            if (!level.isLoaded(cursor))
                return false;
            var state = level.getBlockState(cursor);
            if (!state.getCollisionShape(level, cursor).isEmpty())
                return false;
        }
        return true;
    }

    private void display()
    {
        var layout = ledger.layout();
        var displays = ledger.takeDisplay();
        flow = new Flow(layout, displays, ledger.takeSupplied(), java.util.Set.copyOf(ledger.holders()));
        var shown = new HashMap<BlockPos, VoidGridLedger.PylonDisplay>();
        for (int i = 0; i < layout.pylons().size(); i++)
            shown.put(layout.pylons().get(i).pos(), displays.get(i));
        for (var pylon : pylons.values())
            if (!pylon.isRemoved())
                pylon.setDisplay(shown.getOrDefault(pylon.getBlockPos(), VoidGridLedger.PylonDisplay.IDLE));
    }

    /**
     * A creative void well inside a field: endless energy, and room for any amount.
     */
    static final class EndlessHolder implements IVoidHolder
    {
        static final  EndlessHolder INSTANCE = new EndlessHolder();
        private static final long   ENDLESS  = 1L << 40;

        @Override
        public long stored()
        {
            return ENDLESS;
        }

        @Override
        public long capacity()
        {
            return ENDLESS;
        }

        @Override
        public long maxRate()
        {
            return ENDLESS;
        }

        @Override
        public long insert(long amount, boolean simulate)
        {
            return Math.max(0, amount);
        }

        @Override
        public long extract(long amount, boolean simulate)
        {
            return Math.max(0, amount);
        }
    }
}
