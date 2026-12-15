package net.voxelindustry.voidheart.common.content.oculus;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.energy.grid.VoidGrid;
import net.voxelindustry.voidheart.common.energy.grid.VoidGridBalance;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The current of the network a table sees through, for tables with their grid layer on: its pylons and lanterns, what runs along each arc, and the
 * sources, machines and stores in its fields with what runs between them and the pylons. Amounts are per tick, averaged over the grid's last display
 * window.
 */
public final class OculusGridPayloads
{
    private static final int    REQUEST_INTERVAL = VoidGridBalance.DISPLAY_TICKS;
    private static final double VIEWER_DISTANCE  = 48;
    static final         int    MAX_NODES        = 512;
    static final         int    MAX_ENDS         = 512;

    private static final Map<RequestKey, Long> LAST_REQUEST = new HashMap<>();

    private OculusGridPayloads()
    {
    }

    private record RequestKey(UUID player, BlockPos table)
    {
    }

    public enum Kind
    {
        /**
         * Gives energy into the grid: an engine, a reactor or anything else offering.
         */
        SOURCE,
        /**
         * Draws from the grid.
         */
        MACHINE,
        /**
         * Holds energy, charged and drained by the grid.
         */
        STORE
    }

    /**
     * @param bundle where the arcs end: a pylon's bundle, or a lantern's own block
     * @param field  how far its field reaches round the bundle, none for a lantern
     */
    public record Node(BlockPos bundle, boolean lantern, int field, long cap, long throughput)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Node> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Node::bundle,
                ByteBufCodecs.BOOL, Node::lantern,
                ByteBufCodecs.VAR_INT, Node::field,
                ByteBufCodecs.VAR_LONG, Node::cap,
                ByteBufCodecs.VAR_LONG, Node::throughput,
                Node::new);
    }

    /**
     * An arc between two nodes, as indices into the layer's nodes.
     *
     * @param flow what runs from {@code from} to {@code to}, negative when it runs the other way
     */
    public record Link(int from, int to, long flow)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Link> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Link::from,
                ByteBufCodecs.VAR_INT, Link::to,
                ByteBufCodecs.VAR_LONG, Link::flow,
                Link::new);
    }

    /**
     * @param given what it gave into the grid
     * @param taken what the grid handed it
     */
    public record End(BlockPos pos, Kind kind, long given, long taken)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, End> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, End::pos,
                ByteBufCodecs.idMapper(index -> Kind.values()[index], Kind::ordinal), End::kind,
                ByteBufCodecs.VAR_LONG, End::given,
                ByteBufCodecs.VAR_LONG, End::taken,
                End::new);
    }

    /**
     * What runs between an end and a node whose field holds it.
     *
     * @param flow from the node to the end, negative when the end gives into the node
     */
    public record Tie(int end, int node, long flow)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Tie> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Tie::end,
                ByteBufCodecs.VAR_INT, Tie::node,
                ByteBufCodecs.VAR_LONG, Tie::flow,
                Tie::new);
    }

    public record Request(BlockPos table) implements CustomPacketPayload
    {
        public static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "oculus_grid_request"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = BlockPos.STREAM_CODEC.map(Request::new, Request::table).cast();

        @Override
        public Type<Request> type()
        {
            return TYPE;
        }
    }

    public record Layer(BlockPos table, List<Node> nodes, List<Link> links, List<End> ends, List<Tie> ties) implements CustomPacketPayload
    {
        public static final Type<Layer> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "oculus_grid_layer"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Layer> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Layer::table,
                Node.CODEC.apply(ByteBufCodecs.list(MAX_NODES)), Layer::nodes,
                Link.CODEC.apply(ByteBufCodecs.list()), Layer::links,
                End.CODEC.apply(ByteBufCodecs.list(MAX_ENDS)), Layer::ends,
                Tie.CODEC.apply(ByteBufCodecs.list()), Layer::ties,
                Layer::new);

        @Override
        public Type<Layer> type()
        {
            return TYPE;
        }
    }

    public static void register()
    {
        PayloadTypeRegistry.serverboundPlay().register(Request.TYPE, Request.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Layer.TYPE, Layer.CODEC);
    }

    public static void handle(Request request, ServerPlayNetworking.Context context)
    {
        var player = context.player();
        var level = player.level();
        if (player.position().distanceToSqr(Vec3.atCenterOf(request.table())) > VIEWER_DISTANCE * VIEWER_DISTANCE)
            return;

        long now = level.getGameTime();
        var key = new RequestKey(player.getUUID(), request.table());
        var last = LAST_REQUEST.get(key);
        if (last != null && now - last < REQUEST_INTERVAL)
            return;

        var tile = OculusTableStructure.getTile(level, request.table());
        var footprint = OculusTableStructure.footprint(level, request.table());
        var grid = VoidGrid.get(level);
        if (tile == null || footprint.isEmpty() || !tile.getView().grid())
            return;
        LAST_REQUEST.put(key, now);

        // Numbered by the layout the flow was measured on, which a rebuild since may have replaced
        if (grid == null || OculusGridSight.of(level, request.table()).isEmpty())
        {
            ServerPlayNetworking.send(player, new Layer(request.table(), List.of(), List.of(), List.of(), List.of()));
            return;
        }
        var flow = grid.flow();
        var network = OculusGridSight.of(flow.layout(), footprint.get()).network();
        ServerPlayNetworking.send(player, collect(request.table(), flow, network));
    }

    /**
     * Gathers the network's pylons in the flow's layout, and every end their fields hold or feed.
     */
    static Layer collect(BlockPos table, VoidGrid.Flow flow, BitSet network)
    {
        var layout = flow.layout();
        var nodeIndex = new HashMap<BlockPos, Integer>();
        var layoutIndex = new ArrayList<Integer>();
        var nodes = new ArrayList<Node>();
        for (int pylon = network.nextSetBit(0); pylon >= 0 && nodes.size() < MAX_NODES; pylon = network.nextSetBit(pylon + 1))
        {
            var found = layout.pylons().get(pylon);
            long throughput = pylon < flow.pylons().size() ? flow.pylons().get(pylon).throughput() : 0;
            nodeIndex.put(found.pos(), nodes.size());
            layoutIndex.add(pylon);
            nodes.add(new Node(found.bundle(), found.lantern(), found.radius(), found.cap(), throughput));
        }

        var links = new ArrayList<Link>();
        for (int[] arc : layout.arcs())
        {
            var from = nodeIndex.get(layout.pylons().get(arc[0]).pos());
            var to = nodeIndex.get(layout.pylons().get(arc[1]).pos());
            if (from == null || to == null)
                continue;
            long flowing = 0;
            if (arc[0] < flow.pylons().size())
                flowing = flow.pylons().get(arc[0]).arcs().getOrDefault(layout.pylons().get(arc[1]).pos(), 0L);
            links.add(new Link(from, to, flowing));
        }

        // Every end with the ties binding it, first what the pylons fed, then what was given into them
        var fedBy = new LinkedHashMap<BlockPos, Map<Integer, Long>>();
        for (int node = 0; node < nodes.size(); node++)
        {
            int pylon = layoutIndex.get(node);
            if (pylon >= flow.pylons().size())
                continue;
            int at = node;
            flow.pylons().get(pylon).fed().entrySet().stream()
                    .sorted(Map.Entry.comparingByKey(Comparator.comparingLong(BlockPos::asLong)))
                    .forEach(entry -> fedBy.computeIfAbsent(entry.getKey(), pos -> new LinkedHashMap<>()).merge(at, entry.getValue(), Long::sum));
        }
        var positions = new java.util.TreeSet<BlockPos>(Comparator.comparingLong(BlockPos::asLong));
        positions.addAll(fedBy.keySet());
        // Each position's nearest node, worked out once: the supplied and holders span the whole level
        var nearestOf = new HashMap<BlockPos, Integer>();
        for (var pos : flow.supplied().keySet())
            if (nearestOf.computeIfAbsent(pos, at -> nearestNode(at, layout, network, nodeIndex, nodes)) >= 0)
                positions.add(pos);
        for (var pos : flow.holders())
            if (nearestOf.computeIfAbsent(pos, at -> nearestNode(at, layout, network, nodeIndex, nodes)) >= 0)
                positions.add(pos);

        var ends = new ArrayList<End>();
        var ties = new ArrayList<Tie>();
        for (var pos : positions)
        {
            if (ends.size() >= MAX_ENDS)
                break;
            var fed = fedBy.getOrDefault(pos, Map.of());
            long taken = fed.values().stream().mapToLong(Long::longValue).sum();
            long given = flow.supplied().getOrDefault(pos, 0L);
            var kind = flow.holders().contains(pos) ? Kind.STORE : given > 0 ? Kind.SOURCE : Kind.MACHINE;
            int end = ends.size();
            ends.add(new End(pos, kind, given, taken));

            var tied = new LinkedHashMap<>(fed);
            int nearest = nearestOf.computeIfAbsent(pos, at -> nearestNode(at, layout, network, nodeIndex, nodes));
            if (given > 0 && nearest >= 0)
                tied.merge(nearest, -given, Long::sum);
            // A store at rest still shows which pylon holds it
            if (tied.isEmpty() && nearest >= 0)
                tied.put(nearest, 0L);
            tied.forEach((node, amount) -> ties.add(new Tie(end, node, amount)));
        }
        return new Layer(table, nodes, links, ends, ties);
    }

    /**
     * The node of the network whose bundle is nearest among the pylons whose fields cover the position, or -1.
     */
    private static int nearestNode(BlockPos pos, net.voxelindustry.voidheart.common.energy.grid.GridLayout layout, BitSet network, Map<BlockPos, Integer> nodeIndex,
                                   List<Node> nodes)
    {
        int nearest = -1;
        double best = Double.MAX_VALUE;
        for (int pylon : layout.covering(pos))
        {
            if (!network.get(pylon))
                continue;
            var node = nodeIndex.get(layout.pylons().get(pylon).pos());
            if (node == null)
                continue;
            double distance = nodes.get(node).bundle().distSqr(pos);
            if (distance < best)
            {
                best = distance;
                nearest = node;
            }
        }
        return nearest;
    }

    public static void clear()
    {
        LAST_REQUEST.clear();
    }
}
