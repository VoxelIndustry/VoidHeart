package net.voxelindustry.voidheart.common.world.daedalus;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.util.TeleportUtil;
import net.voxelindustry.voidheart.common.world.atelier.AtelierPlan;
import net.voxelindustry.voidheart.common.world.atelier.AtelierSite;
import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What the rest of the mod uses to reach the Daedalus, and the announcing of districts, and of the ateliers under them, as players walk into them.
 */
public final class VoidDaedalus
{
    public static final ResourceKey<Level> WORLD_KEY = ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath(MODID, "daedalus"));

    private static final int ENTRY_RANGE_DISTRICTS = 512;
    private static final int THEME_SEARCH_RADIUS = 32;
    private static final int SHROUD_SEARCH_RADIUS = 8;
    /** How far behind its altar, from the gate, the player is stood. */
    private static final int SHROUD_STAND_BACK = 2;
    /** How far out of its doorway, from a bulkhead, the player is stood. */
    private static final int BULKHEAD_STAND_BACK = 4;
    private static final int MIDDLE_OF_SPAN = DistrictPos.CHASM / 2;
    private static final int LANE_CENTRE = 3;
    private static final int ANNOUNCE_INTERVAL_TICKS = 10;
    private static final int TITLE_FADE_IN_TICKS = 20;
    private static final int TITLE_STAY_TICKS = 50;
    private static final int TITLE_FADE_OUT_TICKS = 30;
    private static final float FACING_EAST = -90;
    private static final float FACING_SOUTH = 0;
    private static final int ATELIER_COLOR = 0xC9A35A;

    private static final Map<UUID, DistrictPos> lastAnnounced = new HashMap<>();
    private static final Map<UUID, AtelierSite> inAtelier = new HashMap<>();

    private VoidDaedalus()
    {
    }

    public static ServerLevel level(MinecraftServer server)
    {
        return server.getLevel(WORLD_KEY);
    }

    /**
     * Sends the player somewhere new each time, onto a bridge of a random district far out.
     */
    public static void enter(ServerPlayer player)
    {
        var server = player.level().getServer();
        var random = player.getRandom();
        var pos = new DistrictPos(random.nextInt(ENTRY_RANGE_DISTRICTS * 2) - ENTRY_RANGE_DISTRICTS, random.nextInt(ENTRY_RANGE_DISTRICTS * 2) - ENTRY_RANGE_DISTRICTS);
        var bridges = DaedalusBridges.between(level(server).getSeed(), pos, random.nextBoolean() ? Compass.EAST : Compass.SOUTH);
        arriveOn(player, bridges.get(random.nextInt(bridges.size())));
    }

    /**
     * @return the district chosen, the closest one of that theme to the middle of the world
     */
    public static DistrictPos visit(ServerPlayer player, DaedalusTheme theme)
    {
        var server = player.level().getServer();
        for (int radius = 0; radius <= THEME_SEARCH_RADIUS; radius++)
        {
            for (int z = -radius; z <= radius; z++)
            {
                for (int x = -radius; x <= radius; x++)
                {
                    if (Math.max(Math.abs(x), Math.abs(z)) != radius)
                        continue;
                    var pos = new DistrictPos(x, z);
                    if (DaedalusTheme.at(pos) != theme)
                        continue;
                    arriveOn(player, DaedalusBridges.between(level(server).getSeed(), pos, Compass.EAST).getFirst());
                    return pos;
                }
            }
        }
        throw new IllegalStateException("No " + theme + " district within " + THEME_SEARCH_RADIUS + " districts of the middle");
    }

    /**
     * Stands the player behind the altar of the nearest shroud gate, facing it, searching out from the district they are in or from the middle.
     *
     * @return the gate reached
     */
    public static ShroudGate visitShroud(ServerPlayer player)
    {
        var level = level(player.level().getServer());
        long seed = level.getSeed();
        var from = player.level() == level ? DistrictPos.at(player.getBlockX(), player.getBlockZ()) : new DistrictPos(0, 0);
        for (int radius = 0; radius <= SHROUD_SEARCH_RADIUS; radius++)
        {
            for (int z = -radius; z <= radius; z++)
            {
                for (int x = -radius; x <= radius; x++)
                {
                    if (Math.max(Math.abs(x), Math.abs(z)) != radius)
                        continue;
                    var gate = DistrictPlans.get(seed, new DistrictPos(from.x() + x, from.z() + z)).shroudGate();
                    if (gate == null)
                        continue;
                    double standX = gate.worldX(0, ShroudGate.ALTAR_DEPTH + SHROUD_STAND_BACK) + 0.5;
                    double standZ = gate.worldZ(0, ShroudGate.ALTAR_DEPTH + SHROUD_STAND_BACK) + 0.5;
                    TeleportUtil.teleport(player, level, new Vec3(standX, gate.y(), standZ), Compass.yaw(gate.altarFacing()), 0);
                    return gate;
                }
            }
        }
        throw new IllegalStateException("No shroud gate within " + SHROUD_SEARCH_RADIUS + " districts");
    }

    /**
     * The middle column of a bulkhead's doorway.
     *
     * @param floorY the floor under it, the air starting a block higher
     */
    public record BulkheadSite(DaedalusBulkheads.Bulkhead bulkhead, int x, int floorY, int z)
    {
    }

    /** The bulkhead nearest the player in the district they stand in, or in the first district when they are out of the Daedalus. */
    public static BulkheadSite nearestBulkhead(ServerPlayer player)
    {
        var level = level(player.level().getServer());
        var district = player.level() == level ? DistrictPos.at(player.getBlockX(), player.getBlockZ()) : new DistrictPos(0, 0);
        var plan = DistrictPlans.get(level.getSeed(), district);
        var bulkheads = plan.bulkheads();
        BulkheadSite[] nearest = { null };
        double[] best = { Double.MAX_VALUE };
        for (var bulkhead : bulkheads.all())
        {
            bulkheads.forEachColumn(bulkhead, (x, z, floorY, middle) ->
            {
                if (!middle)
                    return;
                double distance = player.level() == level ? player.distanceToSqr(x + 0.5, floorY + 1, z + 0.5) : bulkhead.k() * 1e6 + x + z;
                if (distance < best[0])
                {
                    best[0] = distance;
                    nearest[0] = new BulkheadSite(bulkhead, x, floorY, z);
                }
            });
        }
        if (nearest[0] == null)
            throw new IllegalStateException("No bulkhead in district " + district.x() + " " + district.z());
        return nearest[0];
    }

    /** Stands the player a few blocks out from the nearest bulkhead's doorway, facing it. */
    public static BulkheadSite visitBulkhead(ServerPlayer player)
    {
        var level = level(player.level().getServer());
        var site = nearestBulkhead(player);
        int direction = site.bulkhead().direction();
        double x = site.x() + Compass.dx(direction) * BULKHEAD_STAND_BACK + 0.5;
        double z = site.z() + Compass.dz(direction) * BULKHEAD_STAND_BACK + 0.5;
        TeleportUtil.teleport(player, level, new Vec3(x, site.floorY() + 1, z), Compass.yaw(Compass.opposite(direction)), 0);
        return site;
    }

    public static void arriveOn(ServerPlayer player, DaedalusBridge bridge)
    {
        arriveOn(player, bridge, MIDDLE_OF_SPAN, false);
    }

    /**
     * @param span      how far along the crossing, from the district it starts from
     * @param facingBack facing the district it starts from, rather than the one it leads to
     */
    public static void arriveOn(ServerPlayer player, DaedalusBridge bridge, int span, boolean facingBack)
    {
        var level = level(player.level().getServer());
        double x = bridge.worldX(span, LANE_CENTRE) + 0.5;
        double z = bridge.worldZ(span, LANE_CENTRE) + 0.5;
        float facing = bridge.isAlongX() ? FACING_EAST : FACING_SOUTH;
        if (facingBack)
            facing += 180;
        TeleportUtil.teleport(player, level, new Vec3(x, bridge.walkY(span), z), facing, 0);
    }

    public static void leave(ServerPlayer player)
    {
        var overworld = player.level().getServer().overworld();
        var spawn = overworld.getRespawnData().pos();
        TeleportUtil.teleport(player, overworld, Vec3.atBottomCenterOf(spawn), player.getYHeadRot(), player.getViewXRot(0));
    }

    public static Component nameOf(long worldSeed, DistrictPos pos)
    {
        var name = DistrictName.of(worldSeed, pos);
        var words = name.words().stream().map(word -> (Object) Component.translatable(word)).toArray();
        return Component.translatable(name.pattern(), words).withColor(DaedalusTheme.at(pos).color());
    }

    public static void tickServer(MinecraftServer server)
    {
        if (server.getTickCount() % ANNOUNCE_INTERVAL_TICKS != 0)
            return;

        var level = level(server);
        if (level == null)
            return;

        for (var player : level.players())
        {
            announceDistrict(player, level.getSeed());
            announceAtelier(player, level.getSeed());
        }
    }

    /**
     * Shown as a subtitle under an empty title, since the title's size runs a long name off the screen. The Underway beneath a district is not part of it, so nothing is announced there.
     */
    private static void announceDistrict(ServerPlayer player, long worldSeed)
    {
        if (player.getBlockY() < 0 || !DistrictPos.isInsideDistrict(player.getBlockX(), player.getBlockZ()))
            return;

        var pos = DistrictPos.at(player.getBlockX(), player.getBlockZ());
        if (pos.equals(lastAnnounced.put(player.getUUID(), pos)))
            return;
        announce(player, nameOf(worldSeed, pos));
    }

    /** Each time a player comes into an atelier's walls from outside them, as a district is announced. */
    private static void announceAtelier(ServerPlayer player, long worldSeed)
    {
        var site = player.getBlockY() < 0 ? Ateliers.at(worldSeed, DistrictPos.at(player.getBlockX(), player.getBlockZ())) : null;
        if (site != null)
        {
            int x = site.planX(player.getBlockX(), player.getBlockZ()), z = site.planZ(player.getBlockX(), player.getBlockZ());
            if (x < 0 || x >= AtelierPlan.WIDTH || z < 0 || z >= AtelierPlan.LENGTH || player.getBlockY() < UnderwayLevels.MIN_Y)
                site = null;
        }
        if (site == null)
            inAtelier.remove(player.getUUID());
        else if (!site.equals(inAtelier.put(player.getUUID(), site)))
            announce(player, Component.translatable("voidheart.atelier.name").withColor(ATELIER_COLOR));
    }

    private static void announce(ServerPlayer player, Component name)
    {
        player.connection.send(new ClientboundSetTitlesAnimationPacket(TITLE_FADE_IN_TICKS, TITLE_STAY_TICKS, TITLE_FADE_OUT_TICKS));
        player.connection.send(new ClientboundSetSubtitleTextPacket(name));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.empty()));
    }

    public static void clear()
    {
        lastAnnounced.clear();
        inAtelier.clear();
    }
}
