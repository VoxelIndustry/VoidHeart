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
 * What the rest of the mod uses to reach the palatine halls, which phase 1 only reaches by command.
 */
public final class VoidPalatine
{
    public static final ResourceKey<Level> WORLD_KEY = ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath(MODID, "palatine"));

    /** How far out, in nodes, a player arriving may be set down. */
    private static final int ENTRY_RANGE_NODES = 64;
    private static final int KIND_SEARCH_RADIUS = 12;
    /** How far short of a crossing's bands a player arriving at a nave stands, so the crossing lies ahead. */
    private static final int CROSSING_CLEARANCE = 8;

    private VoidPalatine()
    {
    }

    public static @Nullable ServerLevel level(MinecraftServer server)
    {
        return server.getLevel(WORLD_KEY);
    }

    /** Somewhere new each time, at a lookout of a node far out. */
    public static void enter(ServerPlayer player)
    {
        var level = level(player.level().getServer());
        if (level == null)
            return;
        var random = player.getRandom();
        var node = new NodePos(random.nextInt(ENTRY_RANGE_NODES * 2) - ENTRY_RANGE_NODES, random.nextInt(ENTRY_RANGE_NODES * 2) - ENTRY_RANGE_NODES);
        arrive(player, level, node);
    }

    /**
     * Stands the player at a lookout of the nearest node of a kind, searching out from the node they are in or from the middle.
     *
     * @return the node reached
     */
    public static NodePos visit(ServerPlayer player, NodeKind kind)
    {
        var level = level(player.level().getServer());
        if (level == null)
            throw new IllegalStateException("The palatine halls are not loaded");
        var from = player.level() == level ? NodePos.containing(player.getBlockX(), player.getBlockZ()) : new NodePos(0, 0);
        for (int radius = 0; radius <= KIND_SEARCH_RADIUS; radius++)
        {
            for (int j = -radius; j <= radius; j++)
            {
                for (int i = -radius; i <= radius; i++)
                {
                    if (Math.max(Math.abs(i), Math.abs(j)) != radius)
                        continue;
                    var node = from.offset(i, j);
                    if (NodeKind.at(node) != kind)
                        continue;
                    arrive(player, level, node);
                    return node;
                }
            }
        }
        throw new IllegalStateException("No " + kind.getSerializedName() + " within " + KIND_SEARCH_RADIUS + " nodes");
    }

    public static void leave(ServerPlayer player)
    {
        var overworld = player.level().getServer().overworld();
        var spawn = overworld.getRespawnData().pos();
        TeleportUtil.teleport(player, overworld, Vec3.atBottomCenterOf(spawn), player.getYHeadRot(), player.getViewXRot(0));
    }

    /**
     * At a well, a Carceri, a Hypostyle or an Audience, on the highest mouth, looking across the shaft or into the hall; at a nave, in a gallery short of the crossing, looking down it toward the crossing.
     */
    public static void arrive(ServerPlayer player, ServerLevel level, NodePos node)
    {
        var plan = PalatinePlans.get(Palatine.key(level.getSeed()), node);
        int centreX = node.centreX();
        int centreZ = node.centreZ();
        CellPlan.Spot spot = null;
        float yaw = 0;
        if (plan.kind != NodeKind.NAVE)
        {
            spot = plan.spots.stream().filter(candidate -> candidate.kindOf().equals("mouth")).max(Comparator.comparingInt(CellPlan.Spot::y)).orElse(null);
            if (spot != null)
                yaw = yawToward(spot, centreX, centreZ);
        }
        else
        {
            int nearest = Integer.MAX_VALUE;
            for (var candidate : plan.spots)
            {
                if (!candidate.kindOf().equals("gallery"))
                    continue;
                int dx = candidate.x() - centreX;
                int dz = candidate.z() - centreZ;
                // A row's gallery runs along x within its band, a column's along z
                boolean inRow = Math.abs(dz) <= Palatine.BAND && Math.abs(dx) > Palatine.BAND + CROSSING_CLEARANCE;
                boolean inColumn = Math.abs(dx) <= Palatine.BAND && Math.abs(dz) > Palatine.BAND + CROSSING_CLEARANCE;
                int along = inRow ? Math.abs(dx) : inColumn ? Math.abs(dz) : Integer.MAX_VALUE;
                if (along < nearest)
                {
                    nearest = along;
                    spot = candidate;
                    yaw = inRow ? yawToward(candidate, centreX, candidate.z()) : yawToward(candidate, candidate.x(), centreZ);
                }
            }
        }
        if (spot == null)
            spot = plan.spots.getFirst();
        TeleportUtil.teleport(player, level, new Vec3(spot.x() + 0.5, spot.y(), spot.z() + 0.5), yaw, 0);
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
