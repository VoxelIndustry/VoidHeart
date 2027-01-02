package net.voxelindustry.voidheart.common.content.essence;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.energy.engine.RavenousEngineBlock;
import net.voxelindustry.voidheart.common.invasion.BreachCoreTile;
import net.voxelindustry.voidheart.common.invasion.cannon.CannonFrameBlock;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Links every collector, storage and relay in range and line of sight. Linked relays form a network routing essence
 * from collectors into storages, each relay carrying a single aspect at a time. A fissure or a breach it links only once a player has bound it to them,
 * sneaking with an empty hand.
 */
public class RavenousRelayTile extends TileBase
{
    public static final int RANGE = 8;

    private static final int SCAN_INTERVAL_TICKS = 40;

    private final List<BlockPos> linkedRelays     = new ArrayList<>();
    private final List<BlockPos> linkedCollectors = new ArrayList<>();
    private final List<BlockPos> linkedReceivers  = new ArrayList<>();
    // Saved and synced: the fissures and breaches a player bound it to
    private final Set<BlockPos> bound = new LinkedHashSet<>();
    private long lastScan = -SCAN_INTERVAL_TICKS;
    // Not saved, only told to Jade: how many blocks it would link but for something in the way, at the last scan
    private int blockedLinks;
    // Saved and synced: links that held once and are now cut by something in the way, drawn as severed until they clear or their end goes
    private final Set<BlockPos> severed = new LinkedHashSet<>();

    private EssenceType    transmitted = EssenceRegistry.EMPTY;
    /**
     * Collectors this relay draws from.
     */
    private List<BlockPos> flowSources = List.of();
    /**
     * Relays or storages this relay sends essence to.
     */
    private List<BlockPos> flowTargets = List.of();

    ////////////
    // CLIENT //
    ////////////

    private static final int STRAND_TICKS = 20;

    /**
     * Strands keyed by the other end of the strand.
     */
    private final Map<BlockPos, StrandSegments> incomingStrands = new HashMap<>();
    private final Map<BlockPos, StrandSegments> outgoingStrands = new HashMap<>();
    private static final int OBSTRUCTION_RECHECK_TICKS = 10;
    // Where each severed link meets what cuts it, looked up again now and then as blocks change
    private final Map<BlockPos, Vec3> obstructions = new HashMap<>();
    private long obstructionsAt = Long.MIN_VALUE / 2;
    private EssenceType displayedAspect = EssenceRegistry.EMPTY;

    public RavenousRelayTile(BlockPos pos, BlockState state)
    {
        super(VoidHeartTiles.RAVENOUS_RELAY, pos, state);
    }

    public static void tick(Level world, BlockPos pos, BlockState state, RavenousRelayTile relay)
    {
        if (world.isClientSide())
        {
            relay.tickStrands();
            return;
        }

        if (world.getGameTime() - relay.lastScan >= SCAN_INTERVAL_TICKS)
            relay.scan();

        // Spread across relays so they do not all route on the same tick
        if (Math.floorMod(world.getGameTime() + pos.asLong(), RelayNetwork.ROUTE_INTERVAL_TICKS) == 0)
            RelayNetwork.route(relay);
    }

    private void scan()
    {
        lastScan = level.getGameTime();
        // A fissure closed or a breach sutured lets go of the relay, so a new one torn where it stood isn't bound unasked
        if (bound.removeIf(pos -> level.isLoaded(pos) && !(level.getBlockEntity(pos) instanceof IEssenceReceiver receiver && receiver.bindsDeliberately())))
        {
            setChanged();
            sync();
        }
        var links = scanLinks(level, worldPosition);
        // A link that held, or was already severed, and is now out of sight is severed; one never seen whole is only in range, not cut
        var nowSevered = new LinkedHashSet<BlockPos>();
        for (var pos : links.blocked())
            if (severed.contains(pos) || linkedRelays.contains(pos) || linkedCollectors.contains(pos) || linkedReceivers.contains(pos))
                nowSevered.add(pos);
        // An end in a chunk not loaded yet isn't scanned at all, so its cut is kept until a scan can see it rather than forgotten for good
        for (var pos : severed)
            if (!level.isLoaded(pos))
                nowSevered.add(pos);
        if (!nowSevered.equals(severed))
        {
            severed.clear();
            severed.addAll(nowSevered);
            setChanged();
            sync();
        }
        linkedRelays.clear();
        linkedRelays.addAll(links.relays());
        linkedCollectors.clear();
        linkedCollectors.addAll(links.collectors());
        linkedReceivers.clear();
        linkedReceivers.addAll(links.receivers());
        blockedLinks = links.blocked().size();
    }

    /**
     * Whether any breach it is bound to is as asked.
     */
    public boolean isBoundToBreach(Predicate<BreachCoreTile> asked)
    {
        return bound.stream().anyMatch(pos -> level.isLoaded(pos) && level.getBlockEntity(pos) instanceof BreachCoreTile core && asked.test(core));
    }

    public int blockedLinks()
    {
        return blockedLinks;
    }

    /**
     * Links that held once and are now cut by a block in the way.
     */
    public Set<BlockPos> severed()
    {
        return severed;
    }

    /**
     * Client side: where each severed link meets the block cutting it, in world space; a link whose cut the client doesn't see yet is left out.
     */
    public Map<BlockPos, Vec3> severedObstructions()
    {
        var now = level.getGameTime();
        if (now - obstructionsAt >= OBSTRUCTION_RECHECK_TICKS || now < obstructionsAt)
        {
            obstructionsAt = now;
            obstructions.clear();
            for (var pos : severed)
            {
                var cut = obstruction(level, worldPosition, pos);
                if (cut != null)
                    obstructions.put(pos, cut);
            }
        }
        return obstructions;
    }

    /**
     * What a relay at a position links to, and what is in range but out of its sight.
     */
    public record Links(List<BlockPos> relays, List<BlockPos> collectors, List<BlockPos> receivers, List<BlockPos> blocked)
    {
    }

    /**
     * Collectors, storages and relays a relay at this position links to, whether or not one stands there. The client
     * uses it to show the links of a hovered relay, and those of one about to be placed.
     */
    public static Links scanLinks(Level level, BlockPos origin)
    {
        var links = new Links(new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        RelayNetwork.forEachTileInRange(level, origin, RANGE, tile ->
        {
            List<BlockPos> kind;
            if (tile.getBlockPos().equals(origin))
                return;
            else if (tile instanceof RavenousRelayTile)
                kind = links.relays();
            else if (tile instanceof RavenousCollectorTile)
                kind = links.collectors();
            else if (tile instanceof IEssenceReceiver receiver && receiver.linkable())
            {
                // A fissure or breach only once bound to it by hand
                if (receiver.bindsDeliberately() && !(level.getBlockEntity(origin) instanceof RavenousRelayTile relay && relay.bound.contains(tile.getBlockPos())))
                    return;
                kind = links.receivers();
            }
            else
                return;

            (hasLineOfSight(level, origin, tile.getBlockPos()) ? kind : links.blocked()).add(tile.getBlockPos().immutable());
        });
        for (var pos : EssenceReceivers.unblockedWithin(level, origin, RANGE))
            // A receiver standing in a rune's front block was linked as a tile already, and one that refuses links takes none through the rune either. A
            // front in a chunk not loaded waits for a later scan rather than being loaded by this one
            if (!pos.equals(origin) && level.isLoaded(pos) && !links.receivers().contains(pos) && !links.blocked().contains(pos)
                    && !(EssenceReceivers.at(level, pos) instanceof IEssenceReceiver receiver && !receiver.linkable()))
                (hasLineOfSight(level, origin, pos) ? links.receivers() : links.blocked()).add(pos);
        return links;
    }

    /**
     * Binds it to every fissure and breach it sees in range, or, if it was bound to any, lets go of them all.
     *
     * @return how many it is bound to now, 0 when it let go or saw none
     */
    public int toggleBound()
    {
        if (!bound.isEmpty())
            bound.clear();
        else
        {
            RelayNetwork.forEachTileInRange(level, worldPosition, RANGE, tile ->
            {
                if (tile instanceof IEssenceReceiver receiver && receiver.linkable() && receiver.bindsDeliberately()
                        && hasLineOfSight(level, worldPosition, tile.getBlockPos()))
                    bound.add(tile.getBlockPos().immutable());
            });
        }
        lastScan = -SCAN_INTERVAL_TICKS;
        setChanged();
        sync();
        return bound.size();
    }

    public Set<BlockPos> bound()
    {
        return bound;
    }

    /**
     * Relays that link to the collector or storage at this position, the other way round from {@link #scanLinks}.
     */
    public static List<BlockPos> relaysReaching(Level level, BlockPos target)
    {
        var relays = new ArrayList<BlockPos>();
        RelayNetwork.forEachTileInRange(level, target, RANGE, tile ->
        {
            if (tile instanceof RavenousRelayTile && hasLineOfSight(level, tile.getBlockPos(), target))
                relays.add(tile.getBlockPos().immutable());
        });
        return relays;
    }

    /**
     * Only blocks with a collision shape break the link, the two ends, their parts and the void pillars ringing either end excluded.
     */
    private static boolean hasLineOfSight(Level level, BlockPos worldPosition, BlockPos target)
    {
        return obstruction(level, worldPosition, target) == null;
    }

    /**
     * Where the line from one block's center to another's first meets a block that cuts it, null when nothing does.
     */
    public static @Nullable Vec3 obstruction(Level level, BlockPos worldPosition, BlockPos target)
    {
        var from = Vec3.atCenterOf(worldPosition);
        var to = Vec3.atCenterOf(target);
        var steps = Mth.ceil(from.distanceTo(to) * 4);
        var cursor = new BlockPos.MutableBlockPos();
        // Only a link ending on a block that pillars ring sees through them, so a pillar standing anywhere else still hides what lies behind it
        Boolean ringedEnd = null;
        for (var i = 1; i < steps; i++)
        {
            var point = from.lerp(to, i / (double) steps);
            cursor.set(point.x, point.y, point.z);
            // Parts of either end never hide it, so a storage seeing straight out past its own pillar keeps its sight
            if (cursor.equals(worldPosition) || cursor.equals(target) || isPartOf(level.getBlockState(cursor), cursor, target)
                    || isPartOf(level.getBlockState(cursor), cursor, worldPosition) || CannonFrameBlock.isFrameOf(level, cursor, target)
                    || CannonFrameBlock.isFrameOf(level, cursor, worldPosition))
                continue;
            // A void pillar is part of the altar or forge it rings, and a store set behind one must still feed it
            if (level.getBlockState(cursor).getBlock() instanceof net.voxelindustry.voidheart.common.content.pillar.VoidPillarBlock)
            {
                if (ringedEnd == null)
                    ringedEnd = level.getBlockEntity(target) instanceof net.voxelindustry.voidheart.common.content.pillar.PillarLinkedTile
                            || level.getBlockEntity(worldPosition) instanceof net.voxelindustry.voidheart.common.content.pillar.PillarLinkedTile;
                if (ringedEnd)
                    continue;
            }
            var shape = level.getBlockState(cursor).getCollisionShape(level, cursor);
            if (!shape.isEmpty())
            {
                // The sample only says the line passes inside the block, the shape says where it enters it
                var hit = shape.clip(from, to, cursor);
                return hit != null ? hit.getLocation() : point;
            }
        }
        return null;
    }

    /**
     * The pillars of a storage, the columns of a matrix, the blocks of a great storage, the chamber of an engine and the parts of a line's station belong to
     * the block they rise from, so they never hide it.
     */
    private static boolean isPartOf(BlockState state, BlockPos pos, BlockPos target)
    {
        if (state.getBlock() instanceof RavenousStorageBlock)
            return state.getValue(RavenousStorageBlock.PART) == RavenousStorageBlock.RavenousStoragePart.PILLAR && pos.below().equals(target);
        if (state.getBlock() instanceof RavenousEngineBlock)
            return state.getValue(RavenousEngineBlock.PART) == RavenousEngineBlock.Part.CHAMBER && pos.below().equals(target);
        if (state.getBlock() instanceof net.voxelindustry.voidheart.common.content.conquest.factory.StationBlock station)
            return station.foot(pos, state).equals(target);
        return RavenousStorageMatrixBlock.isColumnOf(state, pos, target) || GreatRavenousStorageBlock.isPartOf(state, pos, target);
    }

    /**
     * Strands grow toward the end they feed while essence flows through them, then run on into it once it stops.
     */
    private void tickStrands()
    {
        if (transmitted != EssenceRegistry.EMPTY)
            displayedAspect = transmitted;

        tickStrands(incomingStrands, flowSources);
        tickStrands(outgoingStrands, flowTargets);
    }

    private static void tickStrands(Map<BlockPos, StrandSegments> strands, List<BlockPos> active)
    {
        for (var pos : active)
            strands.computeIfAbsent(pos, key -> new StrandSegments(STRAND_TICKS));

        strands.entrySet().removeIf(entry -> !entry.getValue().tick(active.contains(entry.getKey())));
    }

    /**
     * @return the strands from each collector drained, their stretches running toward this relay
     */
    public Map<BlockPos, Link> getIncomingStrands(float partialTicks)
    {
        return strandGrowths(incomingStrands, partialTicks);
    }

    /**
     * @return the strands toward each relay or storage fed, their stretches running toward it
     */
    public Map<BlockPos, Link> getOutgoingStrands(float partialTicks)
    {
        return strandGrowths(outgoingStrands, partialTicks);
    }

    /**
     * @param segments the stretches of essence along the strand, oldest first: one grows from the source while essence flows, and those cut loose when
     *                 it stopped run on into the target
     */
    public record Link(List<StrandSegments.Segment> segments)
    {
        /**
         * @return whether essence still flows along the strand
         */
        public boolean active()
        {
            return !segments.isEmpty() && segments.getLast().live();
        }

        /**
         * @return how far the flowing stretch has grown, 0 at the source and 1 reaching the target, or 0 when nothing flows
         */
        public float growth()
        {
            return active() ? segments.getLast().head() : 0;
        }
    }

    private static Map<BlockPos, Link> strandGrowths(Map<BlockPos, StrandSegments> strands, float partialTicks)
    {
        var growths = new HashMap<BlockPos, Link>();
        strands.forEach((pos, strand) -> growths.put(pos, new Link(strand.segments(partialTicks))));
        return growths;
    }

    /**
     * Aspect of the strands, kept while they run on into what they fed after the flow stopped.
     */
    public EssenceType getDisplayedAspect()
    {
        return displayedAspect;
    }

    void updateFlow(EssenceType transmitted, List<BlockPos> sources, List<BlockPos> targets)
    {
        if (this.transmitted == transmitted && flowSources.equals(sources) && flowTargets.equals(targets))
            return;

        this.transmitted = transmitted;
        flowSources = List.copyOf(sources);
        flowTargets = List.copyOf(targets);
        setChanged();
        sync();
    }

    public List<BlockPos> linkedRelays()
    {
        return linkedRelays;
    }

    public List<BlockPos> linkedCollectors()
    {
        return linkedCollectors;
    }

    public List<BlockPos> linkedReceivers()
    {
        return linkedReceivers;
    }

    List<BlockPos> flowSources()
    {
        return flowSources;
    }

    public EssenceType transmitted()
    {
        return transmitted;
    }

    @Override
    protected void loadAdditional(ValueInput nbt)
    {
        super.loadAdditional(nbt);

        transmitted = nbt.read("transmitted", EssenceRegistry.TYPE_CODEC).map(EssenceRegistry.ESSENCE_REGISTRY::getValue).orElse(EssenceRegistry.EMPTY);
        flowSources = nbt.read("flowSources", BlockPos.CODEC.listOf()).orElse(List.of());
        flowTargets = nbt.read("flowTargets", BlockPos.CODEC.listOf()).orElse(List.of());
        bound.clear();
        bound.addAll(nbt.read("bound", BlockPos.CODEC.listOf()).orElse(List.of()));
        severed.clear();
        severed.addAll(nbt.read("severed", BlockPos.CODEC.listOf()).orElse(List.of()));
        obstructionsAt = Long.MIN_VALUE / 2;
    }

    @Override
    protected void saveAdditional(ValueOutput nbt)
    {
        super.saveAdditional(nbt);

        nbt.store("transmitted", EssenceRegistry.TYPE_CODEC, EssenceRegistry.ESSENCE_REGISTRY.getResourceKey(transmitted).get());
        nbt.store("flowSources", BlockPos.CODEC.listOf(), flowSources);
        nbt.store("flowTargets", BlockPos.CODEC.listOf(), flowTargets);
        if (!bound.isEmpty())
            nbt.store("bound", BlockPos.CODEC.listOf(), List.copyOf(bound));
        if (!severed.isEmpty())
            nbt.store("severed", BlockPos.CODEC.listOf(), List.copyOf(severed));
    }
}
