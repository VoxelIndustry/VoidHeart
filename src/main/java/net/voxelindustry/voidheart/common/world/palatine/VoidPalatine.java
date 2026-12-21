package net.voxelindustry.voidheart.common.world.palatine;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.util.TeleportUtil;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What the rest of the mod uses to reach the palatine halls, which for now only commands reach.
 */
public final class VoidPalatine
{
    public static final ResourceKey<Level> WORLD_KEY = ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath(MODID, "palatine"));

    /** How far out, in nodes, a player arriving may be set down, and how many cells are tried for somewhere to stand. */
    private static final int ENTRY_RANGE_NODES = 64;
    private static final int ENTRY_ATTEMPTS = 8;
    /** The spots a player arriving may be stood on. */
    private static final java.util.Set<String> ARRIVALS = java.util.Set.of("floor", "gallery", "ring", "bridge", "loft", "tier", "landing");
    /** How far round the player to look for a space of a kind, doubling from the first, and how many of the nearest to try each time. */
    private static final int KIND_SEARCH_FROM = 512;
    private static final int KIND_SEARCH_TO = 2048;
    private static final int KIND_CANDIDATES = 6;

    private VoidPalatine()
    {
    }

    public static @Nullable ServerLevel level(MinecraftServer server)
    {
        return server.getLevel(WORLD_KEY);
    }

    /**
     * Somewhere new each time, standing in a space of a cell far out.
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
                TeleportUtil.teleport(player, level, new Vec3(spot.x() + 0.5, spot.y(), spot.z() + 0.5), yawToward(spot, node.centreX(), node.centreZ()), 0);
                return true;
            }
        }
        return false;
    }

    /**
     * Stands the player in the nearest space of a kind, searching out from where they stand or from the middle: on its floor, or on a deck hung in it,
     * looking across it.
     *
     * @return the space reached
     */
    public static PalatineVolumes.Volume visit(ServerPlayer player, PalatineVolumes.Kind kind)
    {
        return visit(player, (key, v) -> v.kind() == kind, kind.id());
    }

    /** The interiors a hall or court may be filled with, as the review commands name them. */
    public static java.util.List<String> interiors()
    {
        return java.util.Arrays.stream(HallInterior.Kind.values()).filter(kind -> kind != HallInterior.Kind.PLAIN).map(VoidPalatine::nameOf).toList();
    }

    /** Stands the player in the nearest hall or court filled with the interior named, as {@link #visit(ServerPlayer, PalatineVolumes.Kind)} does. */
    public static PalatineVolumes.Volume visitInterior(ServerPlayer player, String interior)
    {
        var kind = HallInterior.Kind.valueOf(interior.toUpperCase(java.util.Locale.ROOT));
        return visit(player, (key, v) -> HallInterior.kindOf(key, v) == kind && HallInterior.of(key, v, null) != null, interior);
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
                TeleportUtil.teleport(player, level, new Vec3(spot.x() + 0.5, spot.y(), spot.z() + 0.5), yawToward(spot, space.centreX(), space.centreZ()), 0);
                return space;
            }
        }
        throw new IllegalStateException("No " + name + " one can stand in within " + KIND_SEARCH_TO + " blocks");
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
