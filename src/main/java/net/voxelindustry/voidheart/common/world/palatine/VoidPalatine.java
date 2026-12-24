package net.voxelindustry.voidheart.common.world.palatine;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.abysswell.PalatineGate;
import net.voxelindustry.voidheart.common.content.secondheart.SecondHeart;
import net.voxelindustry.voidheart.common.util.TeleportUtil;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What the rest of the mod uses to reach the palatine halls: an Abyss Well, and commands.
 */
public final class VoidPalatine
{
    public static final ResourceKey<Level> WORLD_KEY = ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath(MODID, "palatine"));

    /** How far out, in nodes, a player arriving may be set down, and how many cells are tried for somewhere to stand. */
    private static final int ENTRY_RANGE_NODES = 64;
    private static final int ENTRY_ATTEMPTS = 8;
    /** A newcomer looks up a little, the road and the whole Seat both in view. */
    private static final float THRESHOLD_PITCH = -8;
    /** The spots a player arriving may be stood on. */
    private static final java.util.Set<String> ARRIVALS = java.util.Set.of("floor", "gallery", "ring", "bridge", "loft", "tier", "landing");
    /** How far round the player to look for a space of a kind, doubling from the first, and how many of the nearest to try each time. */
    private static final int KIND_SEARCH_FROM = 512;
    private static final int KIND_SEARCH_TO = 2048;
    private static final int KIND_CANDIDATES = 6;

    /** How far round where a player lands the world is loaded before they are set down. */
    private static final int LANDING_REACH = 8;

    private VoidPalatine()
    {
    }

    public static @Nullable ServerLevel level(MinecraftServer server)
    {
        return server.getLevel(WORLD_KEY);
    }

    /**
     * Somewhere new each time, far out: on the dais of a {@link Threshold}, the Seat and the road toward it before them, or where none stands near
     * enough, in a space of a cell.
     *
     * @return whether somewhere to stand was found and the player taken there
     */
    public static boolean enter(ServerPlayer player)
    {
        var level = level(player.level().getServer());
        if (level == null)
            return false;
        var random = player.getRandom();
        long key = Palatine.key(level.getSeed());
        int range = ENTRY_RANGE_NODES * Palatine.PITCH;
        var threshold = thresholdNear(key, random.nextInt(range * 2) - range, random.nextInt(range * 2) - range);
        if (threshold != null)
        {
            standOn(player, level, threshold);
            return true;
        }
        for (int attempt = 0; attempt < ENTRY_ATTEMPTS; attempt++)
        {
            var node = new NodePos(random.nextInt(ENTRY_RANGE_NODES * 2) - ENTRY_RANGE_NODES, random.nextInt(ENTRY_RANGE_NODES * 2) - ENTRY_RANGE_NODES);
            var plan = PalatinePlans.get(key, node);
            var spot = plan.spots.stream()
                    .filter(candidate -> ARRIVALS.contains(candidate.kindOf()) && standable(key, candidate))
                    .min(Comparator.comparingInt(candidate -> Math.abs(candidate.x() - node.centreX()) + Math.abs(candidate.z() - node.centreZ())))
                    .orElse(null);
            if (spot != null)
            {
                land(player, level, new Vec3(spot.x() + 0.5, spot.y(), spot.z() + 0.5), yawToward(spot, node.centreX(), node.centreZ()), 0);
                return true;
            }
        }
        return false;
    }

    /**
     * A threshold a well opens onto.
     *
     * @param stand  where whoever comes through stands on its dais
     * @param facing the way the Seat lies, which they face
     */
    public record Arrival(BlockPos stand, Direction facing)
    {
        public static final Codec<Arrival> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("stand").forGetter(Arrival::stand),
                Direction.CODEC.fieldOf("facing").forGetter(Arrival::facing)
        ).apply(instance, Arrival::new));

        private static Arrival of(Threshold threshold)
        {
            var spot = threshold.stand();
            var facing = threshold.axis() == PalatineVolumes.X ? threshold.sense() > 0 ? Direction.EAST : Direction.WEST
                    : threshold.sense() > 0 ? Direction.SOUTH : Direction.NORTH;
            return new Arrival(new BlockPos(spot.x(), spot.y(), spot.z()), facing);
        }

        /** The foot of the seam of the shut gate behind the dais, on its face. */
        public Vec3 gate()
        {
            // The dais's middle line runs along the low edge of the blocks one stands on, the gate's leaves to either side of it
            double far = facing.getAxisDirection() == Direction.AxisDirection.POSITIVE ? -Threshold.STAND : Threshold.STAND + 1;
            return facing.getAxis() == Direction.Axis.X ? new Vec3(stand.getX() + far, stand.getY(), stand.getZ()) : new Vec3(stand.getX(), stand.getY(), stand.getZ() + far);
        }
    }

    /**
     * A threshold somewhere far out, drawn from a roll, or null if none stands round the places it draws. It plans the halls round them, so it is slow,
     * and reads nothing of the level but its seed, so it may run off the server's thread.
     */
    public static @Nullable Arrival find(MinecraftServer server, long roll)
    {
        var level = level(server);
        if (level == null)
            return null;
        long key = Palatine.key(level.getSeed());
        int range = ENTRY_RANGE_NODES * Palatine.PITCH;
        var random = new java.util.SplittableRandom(roll);
        for (int attempt = 0; attempt < ENTRY_ATTEMPTS; attempt++)
        {
            var threshold = thresholdNear(key, random.nextInt(-range, range), random.nextInt(-range, range));
            if (threshold != null)
                return Arrival.of(threshold);
        }
        return null;
    }

    /** Stands a player on a threshold's dais facing the Seat, the gate behind them ready to let them back. */
    public static boolean arrive(ServerPlayer player, Arrival arrival)
    {
        var level = level(player.level().getServer());
        if (level == null)
            return false;
        land(player, level, Vec3.atBottomCenterOf(arrival.stand()), arrival.facing().toYRot(), THRESHOLD_PITCH);
        player.resetFallDistance();
        PalatineGate.ready(level, arrival);
        return true;
    }

    /** How far round a place a threshold is looked for, a tile of processionals each way, and how many of the nearest are tried. */
    private static final int THRESHOLD_SEARCH = PalatineVolumes.PROCESSIONAL_PITCH;
    private static final int THRESHOLD_CANDIDATES = 4;

    /** The nearest threshold the regions keep whose dais can be stood on, or null. */
    private static @Nullable Threshold thresholdNear(long key, int x, int z)
    {
        return Threshold.near(key, x - THRESHOLD_SEARCH, z - THRESHOLD_SEARCH, x + THRESHOLD_SEARCH, z + THRESHOLD_SEARCH).stream()
                .sorted(Comparator.comparingDouble(threshold -> threshold.hall().distanceTo(x, z)))
                .limit(THRESHOLD_CANDIDATES)
                .filter(threshold -> threshold.stands(key) && standable(key, threshold.stand()))
                .findFirst().orElse(null);
    }

    private static void standOn(ServerPlayer player, ServerLevel level, Threshold threshold)
    {
        var spot = threshold.stand();
        boolean alongX = threshold.axis() == PalatineVolumes.X;
        float yaw = yawToward(spot, spot.x() + (alongX ? threshold.sense() : 0), spot.z() + (alongX ? 0 : threshold.sense()));
        land(player, level, new Vec3(spot.x() + 0.5, spot.y(), spot.z() + 0.5), yaw, THRESHOLD_PITCH);
    }

    /** Stands the player on the dais of the nearest threshold, facing the Seat. */
    public static CellPlan.Spot visitThreshold(ServerPlayer player)
    {
        var level = level(player.level().getServer());
        if (level == null)
            throw new IllegalStateException("The palatine halls are not loaded");
        boolean inside = player.level() == level;
        var threshold = thresholdNear(Palatine.key(level.getSeed()), inside ? player.getBlockX() : 0, inside ? player.getBlockZ() : 0);
        if (threshold == null)
            throw new IllegalStateException("No threshold stands within " + THRESHOLD_SEARCH + " blocks");
        standOn(player, level, threshold);
        return threshold.stand();
    }

    /**
     * Stands the player in the nearest space of a kind, searching out from where they stand or from the middle: on its floor, or on a deck hung in it,
     * looking across it.
     *
     * @return the space reached
     */
    public static PalatineVolumes.Volume visit(ServerPlayer player, PalatineVolumes.Kind kind)
    {
        if (kind == PalatineVolumes.Kind.PROCESSIONAL)
            return visitProcessional(player);
        return visit(player, (key, v) -> v.kind() == kind, kind.id());
    }

    /** Stands the player in the nearest processional, which lie thousands of blocks apart, further than the other kinds are looked for. */
    private static PalatineVolumes.Volume visitProcessional(ServerPlayer player)
    {
        var level = level(player.level().getServer());
        if (level == null)
            throw new IllegalStateException("The palatine halls are not loaded");
        long key = Palatine.key(level.getSeed());
        int x = player.level() == level ? player.getBlockX() : 0;
        int z = player.level() == level ? player.getBlockZ() : 0;
        var processionals = new java.util.ArrayList<>(PalatineVolumes.processionals(key, x - PROCESSIONAL_SEARCH, z - PROCESSIONAL_SEARCH, x + PROCESSIONAL_SEARCH,
                z + PROCESSIONAL_SEARCH));
        processionals.sort(Comparator.comparingDouble(v -> v.distanceTo(x, z)));
        for (var space : processionals)
        {
            var spot = spotIn(key, space);
            if (spot == null)
                continue;
            land(player, level, new Vec3(spot.x() + 0.5, spot.y(), spot.z() + 0.5), yawToward(spot, space.centreX(), space.centreZ()), 0);
            return space;
        }
        throw new IllegalStateException("No processional one can stand in within " + PROCESSIONAL_SEARCH + " blocks");
    }

    /** The interiors a hall or court may be filled with, as the review commands name them. */
    public static java.util.List<String> interiors()
    {
        return java.util.Arrays.stream(HallInterior.Kind.values()).filter(kind -> kind != HallInterior.Kind.PLAIN && kind != HallInterior.Kind.THRESHOLD).map(VoidPalatine::nameOf).toList();
    }

    /** Stands the player in the nearest hall or court filled with the interior named, as {@link #visit(ServerPlayer, PalatineVolumes.Kind)} does. */
    public static PalatineVolumes.Volume visitInterior(ServerPlayer player, String interior)
    {
        var kind = HallInterior.Kind.valueOf(interior.toUpperCase(java.util.Locale.ROOT));
        return visit(player, (key, v) ->
        {
            var filling = HallInterior.kindOf(key, v) == HallInterior.Kind.PLAIN ? null : HallInterior.of(key, v, null);
            return filling != null && filling.kind == kind;
        }, interior);
    }

    /** Whether a space is a hall newcomers enter the halls by. */
    public static boolean isThreshold(long key, PalatineVolumes.Volume space)
    {
        return HallInterior.kindOf(key, space) == HallInterior.Kind.THRESHOLD;
    }

    private static String nameOf(HallInterior.Kind kind)
    {
        return kind.name().toLowerCase(java.util.Locale.ROOT);
    }

    private static PalatineVolumes.Volume visit(ServerPlayer player, java.util.function.BiPredicate<Long, PalatineVolumes.Volume> wanted, String name)
    {
        var level = level(player.level().getServer());
        if (level == null)
            throw new IllegalStateException("The palatine halls are not loaded");
        long key = Palatine.key(level.getSeed());
        int x = player.level() == level ? player.getBlockX() : 0;
        int z = player.level() == level ? player.getBlockZ() : 0;
        var tried = new java.util.HashSet<PalatineVolumes.Volume>();
        for (int radius = KIND_SEARCH_FROM; radius <= KIND_SEARCH_TO; radius *= 2)
        {
            var field = PalatineVolumes.scatter(key, x - radius, z - radius, x + radius, z + radius);
            var candidates = field.volumes().stream()
                    .filter(v -> !tried.contains(v) && wanted.test(key, v))
                    .sorted(Comparator.comparingDouble(v -> v.distanceTo(x, z)))
                    .limit(KIND_CANDIDATES)
                    .toList();
            for (var space : candidates)
            {
                tried.add(space);
                var spot = spotIn(key, space);
                if (spot == null)
                    continue;
                land(player, level, new Vec3(spot.x() + 0.5, spot.y(), spot.z() + 0.5), yawToward(spot, space.centreX(), space.centreZ()), 0);
                return space;
            }
        }
        throw new IllegalStateException("No " + name + " one can stand in within " + KIND_SEARCH_TO + " blocks");
    }

    /** How many cells out from the player's to look for a spot of a kind. */
    private static final int SPOT_SEARCH_NODES = 8;
    /** How far round the player the narrow ways are looked for, past the reach of a few regions' sealed doors. */
    private static final int WAY_SEARCH = 1536;
    /** How far along each way from a spot to look for what it faces. */
    private static final int FACING_REACH = 32;
    /** How far round the player to look for a processional, two of their tiles each way. */
    private static final int PROCESSIONAL_SEARCH = 2 * PalatineVolumes.PROCESSIONAL_PITCH;
    /** How far round the player to look for a confluence, which about one wide well in fourteen holds. */
    private static final int CONFLUENCE_SEARCH = 4096;

    /** The middle of the nearest confluence's bulb to a place in the halls and its radius, {x, y, z, radius}, or null if none lies near. */
    public static int @Nullable [] confluenceNear(long key, int x, int z)
    {
        return Confluence.near(key, x - CONFLUENCE_SEARCH, z - CONFLUENCE_SEARCH, x + CONFLUENCE_SEARCH, z + CONFLUENCE_SEARCH).stream()
                .min(Comparator.comparingDouble(confluence -> Math.hypot(confluence.cx() - x, confluence.cz() - z)))
                .map(confluence -> new int[] { confluence.cx(), confluence.cy(), confluence.cz(), confluence.radius() })
                .orElse(null);
    }

    /**
     * Stands the player on the nearest spot of a kind the plans hold, a reliquary's dais, before a colossus, on a balcony or on a tier before a fallen shard or a confluence, searching the cells out
     * from theirs, or from the middle, a ring at a time: facing the Seat from a balcony, else the nearest thing standing before them at eye height.
     *
     * @return the spot reached
     */
    public static CellPlan.Spot visitSpot(ServerPlayer player, String kindOf)
    {
        var level = level(player.level().getServer());
        if (level == null)
            throw new IllegalStateException("The palatine halls are not loaded");
        long key = Palatine.key(level.getSeed());
        int x = player.level() == level ? player.getBlockX() : 0;
        int z = player.level() == level ? player.getBlockZ() : 0;
        if (kindOf.equals("shard") || kindOf.equals("confluence"))
        {
            // In the wells of the nearest fallen shards, one to a tile at most, or of the nearest confluences
            var wells = new java.util.ArrayList<PalatineVolumes.Volume>();
            if (kindOf.equals("shard"))
                FallenShard.near(key, x - PROCESSIONAL_SEARCH, z - PROCESSIONAL_SEARCH, x + PROCESSIONAL_SEARCH, z + PROCESSIONAL_SEARCH).forEach(shard -> wells.add(shard.well()));
            else
                Confluence.near(key, x - CONFLUENCE_SEARCH, z - CONFLUENCE_SEARCH, x + CONFLUENCE_SEARCH, z + CONFLUENCE_SEARCH).forEach(confluence -> wells.add(confluence.well()));
            wells.sort(Comparator.comparingDouble(well -> well.distanceTo(x, z)));
            for (var well : wells)
            {
                var nodes = new java.util.ArrayList<NodePos>();
                for (int j = Palatine.nodeOf(well.z0()); j <= Palatine.nodeOf(well.z1()); j++)
                {
                    for (int i = Palatine.nodeOf(well.x0()); i <= Palatine.nodeOf(well.x1()); i++)
                        nodes.add(new NodePos(i, j));
                }
                var spot = nearestSpot(key, nodes, kindOf, well.centreX(), well.centreZ());
                if (spot != null)
                    return standAt(player, level, key, spot);
            }
            throw new IllegalStateException("No " + kindOf + " one can stand before near");
        }
        if (kindOf.equals("threshold"))
            return visitThreshold(player);
        if (kindOf.equals("way") || kindOf.equals("way_out"))
        {
            // Behind the wicket of the nearest sealed door a way finds room behind, facing along it, or past the nearest of its or its forks' far doors,
            // facing back at it
            var ways = new java.util.ArrayList<>(NarrowWay.near(key, x - WAY_SEARCH, z - WAY_SEARCH, x + WAY_SEARCH, z + WAY_SEARCH));
            ways.sort(Comparator.comparingDouble(way -> Math.hypot(way.entry()[0] - x, way.entry()[2] - z)));
            if (ways.isEmpty())
                throw new IllegalStateException("No narrow way within " + WAY_SEARCH + " blocks");
            int[] at = ways.getFirst().entry();
            int[] second = ways.getFirst().squares().get(1);
            int[] toward = { second[0] + 1, 0, second[2] + 1 };
            if (kindOf.equals("way_out"))
            {
                var run = ways.stream().flatMap(way -> way.runs().stream())
                        .min(Comparator.comparingDouble(r -> Math.hypot(r.exit()[0] - x, r.exit()[2] - z))).orElseThrow();
                at = run.exit();
                toward = new int[] { at[0] - (run.axis() == PalatineVolumes.X ? run.sense() : 0), 0, at[2] - (run.axis() == PalatineVolumes.Z ? run.sense() : 0) };
            }
            var spot = new CellPlan.Spot(at[0], at[1], at[2], kindOf);
            land(player, level, new Vec3(at[0] + 0.5, at[1], at[2] + 0.5), yawToward(spot, toward[0], toward[2]), 0);
            return spot;
        }
        if (kindOf.equals("colossus") || kindOf.equals("balcony"))
        {
            // Along the nearest processionals, which stand thousands of blocks apart, a cell at a time from the nearest
            var processionals = new java.util.ArrayList<>(PalatineVolumes.processionals(key, x - PROCESSIONAL_SEARCH, z - PROCESSIONAL_SEARCH, x + PROCESSIONAL_SEARCH,
                    z + PROCESSIONAL_SEARCH));
            processionals.sort(Comparator.comparingDouble(v -> v.distanceTo(x, z)));
            for (var processional : processionals)
            {
                if (PalatineReach.fate(key, processional) == VolumePlan.Fate.LEFT_OUT)
                    continue;
                var nodes = new java.util.ArrayList<NodePos>();
                for (int j = Palatine.nodeOf(processional.z0()); j <= Palatine.nodeOf(processional.z1()); j++)
                {
                    for (int i = Palatine.nodeOf(processional.x0()); i <= Palatine.nodeOf(processional.x1()); i++)
                        nodes.add(new NodePos(i, j));
                }
                nodes.sort(Comparator.comparingLong(node -> (long) (node.centreX() - x) * (node.centreX() - x) + (long) (node.centreZ() - z) * (node.centreZ() - z)));
                for (var node : nodes)
                {
                    var spot = nearestSpot(key, java.util.List.of(node), kindOf, x, z);
                    if (spot != null)
                        return standAt(player, level, key, spot);
                }
            }
            throw new IllegalStateException("No " + kindOf + " one can stand at along the processionals within " + PROCESSIONAL_SEARCH + " blocks");
        }
        int nodeX = Palatine.nodeOf(x);
        int nodeZ = Palatine.nodeOf(z);
        for (int ring = 0; ring <= SPOT_SEARCH_NODES; ring++)
        {
            var nodes = new java.util.ArrayList<NodePos>();
            for (int j = nodeZ - ring; j <= nodeZ + ring; j++)
            {
                for (int i = nodeX - ring; i <= nodeX + ring; i++)
                {
                    if (Math.max(Math.abs(i - nodeX), Math.abs(j - nodeZ)) == ring)
                        nodes.add(new NodePos(i, j));
                }
            }
            var spot = nearestSpot(key, nodes, kindOf, x, z);
            if (spot != null)
                return standAt(player, level, key, spot);
        }
        throw new IllegalStateException("No " + kindOf + " one can stand at within " + SPOT_SEARCH_NODES + " cells");
    }

    /** The spot of a kind nearest a column that one can stand at in the cells given, or null if they hold none. */
    private static CellPlan.@Nullable Spot nearestSpot(long key, java.util.List<NodePos> nodes, String kindOf, int x, int z)
    {
        CellPlan.Spot best = null;
        long bestDistance = Long.MAX_VALUE;
        for (var node : nodes)
        {
            for (var spot : PalatinePlans.get(key, node).spots)
            {
                if (!spot.kindOf().equals(kindOf) || !standable(key, spot))
                    continue;
                long distance = (long) (spot.x() - x) * (spot.x() - x) + (long) (spot.z() - z) * (spot.z() - z);
                if (distance < bestDistance)
                {
                    bestDistance = distance;
                    best = spot;
                }
            }
        }
        return best;
    }

    private static CellPlan.Spot standAt(ServerPlayer player, ServerLevel level, long key, CellPlan.Spot spot)
    {
        land(player, level, new Vec3(spot.x() + 0.5, spot.y(), spot.z() + 0.5), facing(key, spot), 0);
        return spot;
    }

    /** What of a machines' site a spot in it looks at, or null for any other. */
    private static int @Nullable [] wreckBefore(long key, CellPlan.Spot spot)
    {
        // Another site's field may reach into its hall, so what it looks at is the nearest of its kind
        var sites = PalatinePlans.get(key, NodePos.containing(spot.x(), spot.z())).sites.stream().filter(one -> one.holds(spot.x(), spot.y(), spot.z())).toList();
        java.util.stream.Stream<int[]> seen = switch (spot.kindOf())
        {
            case "stand", "titan" -> sites.stream().map(WreckSite::titan).filter(java.util.Objects::nonNull).map(titan -> spot.kindOf().equals("stand") ? titan.heart() : titan.stash())
                    .map(at -> new int[] { at[0], at[2] });
            case "skirmish", "pylon" -> sites.stream().filter(site -> spot.kindOf().equals("pylon") || !site.stand()).flatMap(site -> site.pylons().stream())
                    .map(pylon -> new int[] { pylon.x(), pylon.z() });
            case "mess", "dragoon" -> sites.stream().flatMap(site -> site.wrecks().stream()).filter(wreck -> spot.kindOf().equals("mess") ? wreck.kind().mess() : wreck.kind().dragoon())
                    .map(wreck -> new int[] { wreck.x(), wreck.z() });
            default -> java.util.stream.Stream.empty();
        };
        return seen.min(Comparator.comparingDouble(at -> Math.hypot(at[0] - spot.x(), at[1] - spot.z()))).orElse(null);
    }

    /** Which way to face from a spot: the Seat's from a balcony, else the way the nearest block at eye height lies. */
    private static float facing(long key, CellPlan.Spot spot)
    {
        if (spot.kindOf().equals("balcony"))
        {
            boolean alongX = PalatineSeat.axis(key) == PalatineVolumes.X;
            int sense = PalatineSeat.sense(key);
            return yawToward(spot, spot.x() + (alongX ? sense : 0), spot.z() + (alongX ? 0 : sense));
        }
        int[] wreck = wreckBefore(key, spot);
        if (wreck != null)
            return yawToward(spot, wreck[0], wreck[1]);
        int[][] ways = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
        if (spot.kindOf().equals("confluence"))
        {
            // From a tier, the way the bulb's glass lies
            int[] toward = ways[0];
            int nearest = Integer.MAX_VALUE;
            for (int[] way : ways)
            {
                for (int step = 1; step < 128 && step < nearest; step++)
                {
                    boolean glass = false;
                    for (int dy = -96; dy <= 96 && !glass; dy += 4)
                        glass = PalatinePlans.materialAt(key, spot.x() + way[0] * step, spot.y() + dy, spot.z() + way[1] * step) == PalatineMaterial.CONDUIT;
                    if (glass)
                    {
                        nearest = step;
                        toward = way;
                    }
                }
            }
            return yawToward(spot, spot.x() + toward[0], spot.z() + toward[1]);
        }
        if (spot.kindOf().equals("shard"))
        {
            // From a tier, the way the crystal lies, looked for within three storeys over and under the eyes
            int[] toward = ways[0];
            int nearest = Integer.MAX_VALUE;
            for (int[] way : ways)
            {
                for (int dy = -96; dy <= 96; dy += 4)
                {
                    for (int step = 1; step < 128 && step < nearest; step++)
                    {
                        var material = PalatinePlans.materialAt(key, spot.x() + way[0] * step, spot.y() + dy, spot.z() + way[1] * step);
                        if (material == PalatineMaterial.SHARD)
                        {
                            nearest = step;
                            toward = way;
                        }
                        if (material != PalatineMaterial.AIR)
                            break;
                    }
                }
            }
            return yawToward(spot, spot.x() + toward[0], spot.z() + toward[1]);
        }
        int[] nearest = ways[0];
        int nearestReach = Integer.MAX_VALUE;
        for (int[] way : ways)
        {
            for (int step = 1; step <= FACING_REACH && step < nearestReach; step++)
            {
                if (PalatinePlans.materialAt(key, spot.x() + way[0] * step, spot.y() + 1, spot.z() + way[1] * step) != PalatineMaterial.AIR)
                {
                    nearestReach = step;
                    nearest = way;
                }
            }
        }
        return yawToward(spot, spot.x() + nearest[0], spot.z() + nearest[1]);
    }

    /** Where one can stand in a space, nearest its middle, from the spots the cells it meets hold, or null if it was left out or holds none. */
    static CellPlan.@Nullable Spot spotIn(long key, PalatineVolumes.Volume space)
    {
        if (PalatineReach.fate(key, space) == VolumePlan.Fate.LEFT_OUT)
            return null;
        CellPlan.Spot best = null;
        int bestDistance = Integer.MAX_VALUE;
        for (int j = Palatine.nodeOf(space.z0()); j <= Palatine.nodeOf(space.z1()); j++)
        {
            for (int i = Palatine.nodeOf(space.x0()); i <= Palatine.nodeOf(space.x1()); i++)
            {
                for (var spot : PalatinePlans.get(key, new NodePos(i, j)).spots)
                {
                    if (!space.holds(spot.x(), spot.z()) || spot.y() < space.y0() || spot.y() > space.y1() - 2 || !standable(key, spot))
                        continue;
                    int distance = Math.abs(spot.x() - space.centreX()) + Math.abs(spot.z() - space.centreZ());
                    if (distance < bestDistance)
                    {
                        bestDistance = distance;
                        best = spot;
                    }
                }
            }
        }
        return best;
    }

    /** Whether a spot has something under it and room for a player over it. */
    static boolean standable(long key, CellPlan.Spot spot)
    {
        return PalatinePlans.materialAt(key, spot.x(), spot.y() - 1, spot.z()) != PalatineMaterial.AIR
                && PalatinePlans.materialAt(key, spot.x(), spot.y(), spot.z()) == PalatineMaterial.AIR
                && PalatinePlans.materialAt(key, spot.x(), spot.y() + 1, spot.z()) == PalatineMaterial.AIR;
    }

    /** Sets a player down where the plan says one can stand, or beside it if the world no longer lets them: the halls are planned, but may have been built in since. */
    private static void land(ServerPlayer player, ServerLevel level, Vec3 at, float yaw, float pitch)
    {
        // What isn't loaded reads as air
        for (int cx = SectionPos.blockToSectionCoord(at.x - LANDING_REACH); cx <= SectionPos.blockToSectionCoord(at.x + LANDING_REACH); cx++)
        {
            for (int cz = SectionPos.blockToSectionCoord(at.z - LANDING_REACH); cz <= SectionPos.blockToSectionCoord(at.z + LANDING_REACH); cz++)
                level.getChunk(cx, cz);
        }
        TeleportUtil.teleport(player, level, SecondHeart.standingSpot(player, level, at), yaw, pitch);
    }

    public static void leave(ServerPlayer player)
    {
        var overworld = player.level().getServer().overworld();
        var spawn = overworld.getRespawnData().pos();
        TeleportUtil.teleport(player, overworld, Vec3.atBottomCenterOf(spawn), player.getYHeadRot(), player.getViewXRot(0));
    }

    /** Every space the place given lies in, the lowest first, tiers aside. */
    public static java.util.List<PalatineVolumes.Volume> spacesAt(long key, int x, int y, int z)
    {
        return PalatinePlans.get(key, NodePos.containing(x, z)).spaces.stream()
                .filter(v -> v.holds(x, z) && y >= v.bottom() && y <= v.y1())
                .sorted(Comparator.comparingInt(PalatineVolumes.Volume::y0))
                .toList();
    }

    /** A space as the review commands name it: its kind, its floor's storey and its extent. */
    public static String describe(PalatineVolumes.Volume space)
    {
        return describe(space, space.kind().id());
    }

    /** A space as the review commands name it, a hall or court with the interior filling it. */
    public static String describe(long key, PalatineVolumes.Volume space)
    {
        var interior = HallInterior.of(key, space, null);
        if (interior == null)
            return describe(space, space.kind().id());
        var name = nameOf(interior.kind);
        return describe(space, space.kind().id() + " filled as " + ("aeiou".indexOf(name.charAt(0)) >= 0 ? "an " : "a ") + name);
    }

    private static String describe(PalatineVolumes.Volume space, String kind)
    {
        return "a " + kind + (space.floored() ? " floored at storey " + space.floorStorey() : " open to the abyss") + " from "
                + space.x0() + " " + space.z0() + " to " + space.x1() + " " + space.z1() + ", up to " + space.y1();
    }

    /** Minecraft's yaw facing from a spot toward a place: 0 looks south, 90 west. */
    private static float yawToward(CellPlan.Spot spot, int x, int z)
    {
        double dx = x - spot.x();
        double dz = z - spot.z();
        if (Math.abs(dx) < 1 && Math.abs(dz) < 1)
            return 0;
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }

    /** The storey a height stands on, counted from the floor at 0. */
    public static int storeyAt(int y)
    {
        return Math.floorDiv(y - 1, Palatine.STOREY);
    }
}
