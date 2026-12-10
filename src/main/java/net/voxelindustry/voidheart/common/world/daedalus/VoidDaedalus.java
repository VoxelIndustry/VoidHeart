package net.voxelindustry.voidheart.common.world.daedalus;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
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
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;
import net.voxelindustry.voidheart.common.util.TeleportUtil;
import net.voxelindustry.voidheart.common.world.atelier.AtelierPlan;
import net.voxelindustry.voidheart.common.world.atelier.AtelierSite;
import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;
import org.jspecify.annotations.Nullable;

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
    private static final int WARDEN_SEARCH_RADIUS = 8;
    private static final int WARDEN_STAND_BACK = 6;
    /** How far from an intake to look for a walkway or causeway to stand on. */
    private static final int INTAKE_STAND_SEARCH = 10;
    /** How far out from a horn's mouth the player is stood, which a cell room's passage always has room for. */
    private static final int HORN_STAND_BACK = 2;
    /** How far to the side of an arc's aisle to stand, clear of its reach. */
    private static final int ARC_STAND_ASIDE = 4;
    private static final int WALL_SEARCH_RADIUS = 32;
    private static final int WALL_SEARCH_HEIGHT = 4;
    private static final double WALL_STAND_BACK = 2;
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

    /**
     * Stands the player in the room of the nearest warden, or the nearest of one theme's, between it and the door it watches, facing the spot it took
     * shape on, searching out from the district they are in or from the middle.
     *
     * @return the spot it took shape on
     */
    public static BlockPos visitWarden(ServerPlayer player, @Nullable DaedalusTheme theme)
    {
        var level = level(player.level().getServer());
        long seed = level.getSeed();
        var from = player.level() == level ? DistrictPos.at(player.getBlockX(), player.getBlockZ()) : new DistrictPos(0, 0);
        var canvas = new DaedalusCanvas(16, 16);
        for (int radius = 0; radius <= WARDEN_SEARCH_RADIUS; radius++)
        {
            for (int z = -radius; z <= radius; z++)
            {
                for (int x = -radius; x <= radius; x++)
                {
                    if (Math.max(Math.abs(x), Math.abs(z)) != radius)
                        continue;
                    var pos = new DistrictPos(from.x() + x, from.z() + z);
                    var here = DaedalusTheme.at(pos);
                    if (DaedalusWardens.of(here) == null || theme != null && here != theme)
                        continue;
                    var plan = DistrictPlans.get(seed, pos);
                    var warden = plan.mobs().placements().stream().filter(placement -> DaedalusWardens.isWarden(placement.mob())).findFirst().orElse(null);
                    if (warden == null)
                        continue;
                    // The Pendulum hangs over its well: the player is stood on its middle walkway, at the rail, facing across
                    var well = warden.mob() == DaedalusMob.PENDULUM ? plan.pendulum() : null;
                    if (well != null)
                    {
                        int floorY = well.floors().get(DaedalusPendulum.startFloor(plan, well));
                        for (int direction = 0; direction < Compass.COUNT; direction++)
                        {
                            boolean alongX = Compass.isAlongX(direction);
                            double out = (alongX ? well.halfX() : well.halfZ()) + 1.5;
                            var stand = new Vec3(well.centreX() + Compass.dx(direction) * out, floorY + 1, well.centreZ() + Compass.dz(direction) * out);
                            level.getChunk(BlockPos.containing(stand));
                            if (direction == Compass.COUNT - 1 || level.noCollision(player.getDimensions(player.getPose()).makeBoundingBox(stand)))
                            {
                                TeleportUtil.teleport(player, level, stand, Compass.yaw(Compass.opposite(direction)), 0);
                                return BlockPos.containing(well.centreX(), floorY + 1, well.centreZ());
                            }
                        }
                    }
                    int chunkX = warden.chunkX(pos);
                    int chunkZ = warden.chunkZ(pos);
                    canvas.reset(chunkX * 16, chunkZ * 16);
                    DistrictPainter.paint(plan, canvas);
                    for (var stood : DaedalusMobSpawner.stand(plan, canvas, plan.mobs().inChunk(chunkX, chunkZ)))
                    {
                        if (stood.placement() != warden)
                            continue;
                        var at = stood.pos();
                        int facing = warden.facing();
                        // Back toward the door it watches, as near as the room's furniture allows
                        for (int back = WARDEN_STAND_BACK; back >= 2; back--)
                        {
                            var stand = new Vec3(at.getX() + 0.5 + Compass.dx(facing) * back, at.getY(), at.getZ() + 0.5 + Compass.dz(facing) * back);
                            level.getChunk(BlockPos.containing(stand));
                            if (back == 2 || level.noCollision(player.getDimensions(player.getPose()).makeBoundingBox(stand)))
                            {
                                TeleportUtil.teleport(player, level, stand, Compass.yaw(Compass.opposite(facing)), 0);
                                return at;
                            }
                        }
                    }
                }
            }
        }
        throw new IllegalStateException("No warden within " + WARDEN_SEARCH_RADIUS + " districts");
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

    /**
     * The intake nearest the player, searching out from the district they are in or from the middle for a district with flooded rooms.
     */
    public static DaedalusIntakes.Intake nearestIntake(ServerPlayer player)
    {
        var level = level(player.level().getServer());
        long seed = level.getSeed();
        boolean inside = player.level() == level;
        var from = inside ? DistrictPos.at(player.getBlockX(), player.getBlockZ()) : new DistrictPos(0, 0);
        for (int radius = 0; radius <= SHROUD_SEARCH_RADIUS; radius++)
        {
            DaedalusIntakes.Intake nearest = null;
            double best = Double.MAX_VALUE;
            for (int z = -radius; z <= radius; z++)
            {
                for (int x = -radius; x <= radius; x++)
                {
                    if (Math.max(Math.abs(x), Math.abs(z)) != radius)
                        continue;
                    for (var intake : DistrictPlans.get(seed, new DistrictPos(from.x() + x, from.z() + z)).intakes())
                    {
                        double distance = inside ? player.distanceToSqr(intake.x() + 0.5, intake.y() + 1, intake.z() + 0.5) : 0;
                        if (nearest == null || distance < best)
                        {
                            nearest = intake;
                            best = distance;
                        }
                    }
                }
            }
            if (nearest != null)
                return nearest;
        }
        throw new IllegalStateException("No intake within " + SHROUD_SEARCH_RADIUS + " districts");
    }

    /**
     * Stands the player on the walkway or causeway nearest the nearest intake, at the pool's edge, facing the water over its grate.
     */
    public static DaedalusIntakes.Intake visitIntake(ServerPlayer player)
    {
        var level = level(player.level().getServer());
        var intake = nearestIntake(player);
        var at = new BlockPos.MutableBlockPos(intake.x(), intake.y() + 1, intake.z());
        while (at.getY() < intake.y() + IntakeCycle.DEPTH && level.getFluidState(at.above()).is(FluidTags.WATER))
            at.move(0, 1, 0);
        int surface = at.getY();
        BlockPos stand = null;
        double best = Double.MAX_VALUE;
        for (int dz = -INTAKE_STAND_SEARCH; dz <= INTAKE_STAND_SEARCH; dz++)
        {
            for (int dx = -INTAKE_STAND_SEARCH; dx <= INTAKE_STAND_SEARCH; dx++)
            {
                var floor = new BlockPos(intake.x() + dx, surface, intake.z() + dz);
                double distance = dx * dx + dz * dz;
                if (distance < best && level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)
                        && level.getBlockState(floor.above()).isAir() && level.getBlockState(floor.above(2)).isAir())
                {
                    stand = floor.above();
                    best = distance;
                }
            }
        }
        if (stand == null)
            stand = new BlockPos(intake.x(), surface + 1, intake.z());
        double dx = intake.x() - stand.getX(), dz = intake.z() - stand.getZ();
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90);
        TeleportUtil.teleport(player, level, Vec3.atBottomCenterOf(stand), yaw, 35);
        return intake;
    }

    /** The speaking horn nearest the player, searching out from the district they are in or from the middle for a warren. */
    public static DaedalusHorns.Horn nearestHorn(ServerPlayer player)
    {
        var level = level(player.level().getServer());
        long seed = level.getSeed();
        boolean inside = player.level() == level;
        var from = inside ? DistrictPos.at(player.getBlockX(), player.getBlockZ()) : new DistrictPos(0, 0);
        for (int radius = 0; radius <= SHROUD_SEARCH_RADIUS; radius++)
        {
            DaedalusHorns.Horn nearest = null;
            double best = Double.MAX_VALUE;
            for (int z = -radius; z <= radius; z++)
            {
                for (int x = -radius; x <= radius; x++)
                {
                    if (Math.max(Math.abs(x), Math.abs(z)) != radius)
                        continue;
                    for (var horn : DistrictPlans.get(seed, new DistrictPos(from.x() + x, from.z() + z)).horns())
                    {
                        double distance = inside ? player.distanceToSqr(horn.x() + 0.5, horn.y(), horn.z() + 0.5) : 0;
                        if (nearest == null || distance < best)
                        {
                            nearest = horn;
                            best = distance;
                        }
                    }
                }
            }
            if (nearest != null)
                return nearest;
        }
        throw new IllegalStateException("No speaking horn within " + SHROUD_SEARCH_RADIUS + " districts");
    }

    /** Stands the player in the passage before the nearest speaking horn, facing its mouth. */
    public static DaedalusHorns.Horn visitHorn(ServerPlayer player)
    {
        var level = level(player.level().getServer());
        var horn = nearestHorn(player);
        double x = horn.x() + 0.5 + Compass.dx(horn.facing()) * HORN_STAND_BACK;
        double z = horn.z() + 0.5 + Compass.dz(horn.facing()) * HORN_STAND_BACK;
        TeleportUtil.teleport(player, level, new Vec3(x, horn.y() - DaedalusHorns.HEIGHT + 1, z), Compass.yaw(Compass.opposite(horn.facing())), 0);
        return horn;
    }

    /** The arc pair nearest the player, searching out from the district they are in or from the middle for a gallery. */
    public static DaedalusArcs.Pair nearestArc(ServerPlayer player)
    {
        var level = level(player.level().getServer());
        long seed = level.getSeed();
        boolean inside = player.level() == level;
        var from = inside ? DistrictPos.at(player.getBlockX(), player.getBlockZ()) : new DistrictPos(0, 0);
        for (int radius = 0; radius <= SHROUD_SEARCH_RADIUS; radius++)
        {
            DaedalusArcs.Pair nearest = null;
            double best = Double.MAX_VALUE;
            for (int z = -radius; z <= radius; z++)
            {
                for (int x = -radius; x <= radius; x++)
                {
                    if (Math.max(Math.abs(x), Math.abs(z)) != radius)
                        continue;
                    for (var pair : DistrictPlans.get(seed, new DistrictPos(from.x() + x, from.z() + z)).arcs())
                    {
                        var middle = arcMiddle(pair);
                        double distance = inside ? player.distanceToSqr(middle) : 0;
                        if (nearest == null || distance < best)
                        {
                            nearest = pair;
                            best = distance;
                        }
                    }
                }
            }
            if (nearest != null)
                return nearest;
        }
        throw new IllegalStateException("No arc colonnade within " + SHROUD_SEARCH_RADIUS + " districts");
    }

    /** The middle of the pair's arc, on the floor under it. */
    public static Vec3 arcMiddle(DaedalusArcs.Pair pair)
    {
        var from = ArcCycle.from(pair.x(), pair.y(), pair.z(), pair.alongX());
        var to = ArcCycle.to(pair.x(), pair.y(), pair.z(), pair.alongX());
        return new Vec3((from.x + to.x) / 2, pair.y() - DaedalusArcs.COLLAR_HEIGHT + 1, (from.z + to.z) / 2);
    }

    /** Stands the player on the floor beside the nearest arc pair's aisle, out of its reach, facing the middle of the arc. */
    public static DaedalusArcs.Pair visitArc(ServerPlayer player)
    {
        var level = level(player.level().getServer());
        var pair = nearestArc(player);
        var middle = arcMiddle(pair);
        var at = pair.alongX() ? middle.add(0, 0, -ARC_STAND_ASIDE) : middle.add(-ARC_STAND_ASIDE, 0, 0);
        TeleportUtil.teleport(player, level, at, Compass.yaw(pair.alongX() ? Compass.SOUTH : Compass.EAST), 0);
        return pair;
    }

    /** The bay of rolling stacks nearest the player, searching out from the district they are in or from the middle for an archive. */
    public static DaedalusStacks.Bay nearestStacks(ServerPlayer player)
    {
        var level = level(player.level().getServer());
        long seed = level.getSeed();
        boolean inside = player.level() == level;
        var from = inside ? DistrictPos.at(player.getBlockX(), player.getBlockZ()) : new DistrictPos(0, 0);
        for (int radius = 0; radius <= SHROUD_SEARCH_RADIUS; radius++)
        {
            DaedalusStacks.Bay nearest = null;
            double best = Double.MAX_VALUE;
            for (int z = -radius; z <= radius; z++)
            {
                for (int x = -radius; x <= radius; x++)
                {
                    if (Math.max(Math.abs(x), Math.abs(z)) != radius)
                        continue;
                    for (var bay : DistrictPlans.get(seed, new DistrictPos(from.x() + x, from.z() + z)).stacks())
                    {
                        // Measured to the bay's floor and the floor past its ends, so whoever stands in or at the end of one finds it
                        int[] zone = DaedalusStacks.zone(bay);
                        var box = new net.minecraft.world.phys.AABB(zone[0], bay.y(), zone[1], zone[2] + 1, bay.y() + DaedalusStacks.HEIGHT, zone[3] + 1);
                        double distance = inside ? box.distanceToSqr(player.position()) : 0;
                        if (nearest == null || distance < best)
                        {
                            nearest = bay;
                            best = distance;
                        }
                    }
                }
            }
            if (nearest != null)
                return nearest;
        }
        throw new IllegalStateException("No rolling stacks within " + SHROUD_SEARCH_RADIUS + " districts");
    }

    /** The middle of a bay, on its floor. */
    public static Vec3 stacksMiddle(DaedalusStacks.Bay bay)
    {
        double across = bay.width() / 2.0, along = bay.length() / 2.0;
        return bay.alongX() ? new Vec3(bay.x() + along, bay.y(), bay.z() + across) : new Vec3(bay.x() + across, bay.y(), bay.z() + along);
    }

    /** Where to stand at the near end of an aisle of a bay, past the floor kept clear there, looking down it. */
    public static Vec3 stacksAisleEnd(DaedalusStacks.Bay bay, int aisle)
    {
        double across = DaedalusStacks.Bay.aisleAcross(aisle) + DaedalusStacks.AISLE / 2.0;
        double along = -DaedalusStacks.END_CLEAR - 0.5;
        return bay.alongX() ? new Vec3(bay.x() + along, bay.y(), bay.z() + across) : new Vec3(bay.x() + across, bay.y(), bay.z() + along);
    }

    /** Stands the player at the near end of the nearest bay's open aisle, looking down it. */
    public static DaedalusStacks.Bay visitStacks(ServerPlayer player)
    {
        var level = level(player.level().getServer());
        var bay = nearestStacks(player);
        var lead = new net.minecraft.core.BlockPos(bay.leadX(), bay.leadY(), bay.leadZ());
        TeleportUtil.teleport(player, level, stacksAisleEnd(bay, bay.aisle()), Compass.yaw(bay.alongX() ? Compass.EAST : Compass.SOUTH), 0);
        if (level.getBlockEntity(lead) instanceof net.voxelindustry.voidheart.common.content.daedalus.RollingStacksTile stacks && stacks.hasBay())
            TeleportUtil.teleport(player, level, stacksAisleEnd(bay, stacks.aisle()), Compass.yaw(bay.alongX() ? Compass.EAST : Compass.SOUTH), 0);
        return bay;
    }

    /** The swinging flight nearest the player, searching out from the district they are in or from the middle for a stairwell. */
    public static DaedalusFlights.Flight nearestFlight(ServerPlayer player)
    {
        var level = level(player.level().getServer());
        long seed = level.getSeed();
        boolean inside = player.level() == level;
        var from = inside ? DistrictPos.at(player.getBlockX(), player.getBlockZ()) : new DistrictPos(0, 0);
        for (int radius = 0; radius <= SHROUD_SEARCH_RADIUS; radius++)
        {
            DaedalusFlights.Flight nearest = null;
            double best = Double.MAX_VALUE;
            for (int z = -radius; z <= radius; z++)
            {
                for (int x = -radius; x <= radius; x++)
                {
                    if (Math.max(Math.abs(x), Math.abs(z)) != radius)
                        continue;
                    for (var flight : DistrictPlans.get(seed, new DistrictPos(from.x() + x, from.z() + z)).flights())
                    {
                        // Measured to the well it swings in, from the walkway under it to the one over it
                        var box = new net.minecraft.world.phys.AABB(flight.wellX() - DistrictPainter.RING_WIDTH, flight.floorY(), flight.wellZ() - DistrictPainter.RING_WIDTH,
                                flight.wellX() + flight.size() + DistrictPainter.RING_WIDTH, flight.highY() + 2, flight.wellZ() + flight.size() + DistrictPainter.RING_WIDTH);
                        double distance = inside ? box.distanceToSqr(player.position()) : 0;
                        if (nearest == null || distance < best)
                        {
                            nearest = flight;
                            best = distance;
                        }
                    }
                }
            }
            if (nearest != null)
                return nearest;
        }
        throw new IllegalStateException("No swinging flight within " + SHROUD_SEARCH_RADIUS + " districts");
    }

    /** Where to stand on the low walkway where a flight lands this way, inside the rail, looking up it. */
    public static Vec3 flightLanding(DaedalusFlights.Flight flight, int way)
    {
        double x = (flight.x(way, -2, 0) + flight.x(way, -2, 1)) / 2.0 + 0.5;
        double z = (flight.z(way, -2, 0) + flight.z(way, -2, 1)) / 2.0 + 0.5;
        return new Vec3(x, flight.floorY() + 1, z);
    }

    /** The turntable leading a flight, keeping its clock and the way it lies, if its chunk is loaded. */
    public static net.voxelindustry.voidheart.common.content.daedalus.SwingingFlightTile flightTile(ServerLevel level, DaedalusFlights.Flight flight)
    {
        var lead = new BlockPos(flight.leadX(), flight.turntableY(), flight.leadZ());
        return level.getBlockEntity(lead) instanceof net.voxelindustry.voidheart.common.content.daedalus.SwingingFlightTile tile && tile.hasFlight() ? tile : null;
    }

    /** Stands the player on the low walkway where the nearest swinging flight lands now, looking up it. */
    public static DaedalusFlights.Flight visitFlight(ServerPlayer player)
    {
        var level = level(player.level().getServer());
        var flight = nearestFlight(player);
        TeleportUtil.teleport(player, level, flightLanding(flight, flight.initial()), Compass.yaw(Compass.opposite(flight.initial())), 0);
        var tile = flightTile(level, flight);
        if (tile != null)
            TeleportUtil.teleport(player, level, flightLanding(flight, tile.way()), Compass.yaw(Compass.opposite(tile.way())), 0);
        return flight;
    }

    /** A stretch of living Writhing wall with room before it: the wall block at the feet of whoever stands there, and its face toward them. */
    public record LivingWall(BlockPos wall, Direction face)
    {
        /** Where a creature as wide as given stands touching the wall, facing it, in the middle of the block. */
        public Vec3 touching(double width)
        {
            double out = 0.5 + width / 2 + 0.01;
            return new Vec3(wall.getX() + 0.5 + face.getStepX() * out, wall.getY(), wall.getZ() + 0.5 + face.getStepZ() * out);
        }
    }

    /**
     * The living wall nearest the player in the Writhing district they stand in: three blocks wide and two tall of writhing stone, with two blocks of
     * floor and headroom before it.
     *
     * @return null when there is none within reach
     */
    public static @Nullable LivingWall nearestLivingWall(ServerPlayer player)
    {
        var level = player.level();
        var origin = player.blockPosition();
        LivingWall nearest = null;
        double best = Double.MAX_VALUE;
        var cursor = new BlockPos.MutableBlockPos();
        for (int dy = -WALL_SEARCH_HEIGHT; dy <= WALL_SEARCH_HEIGHT; dy++)
        {
            for (int dz = -WALL_SEARCH_RADIUS; dz <= WALL_SEARCH_RADIUS; dz++)
            {
                for (int dx = -WALL_SEARCH_RADIUS; dx <= WALL_SEARCH_RADIUS; dx++)
                {
                    double distance = dx * dx + dy * dy * 4 + dz * dz;
                    if (distance >= best)
                        continue;
                    var wall = origin.offset(dx, dy, dz);
                    for (var face : Direction.Plane.HORIZONTAL)
                    {
                        if (isLivingWall(level, wall, face, cursor))
                        {
                            nearest = new LivingWall(wall.immutable(), face);
                            best = distance;
                            break;
                        }
                    }
                }
            }
        }
        return nearest;
    }

    private static boolean isLivingWall(Level level, BlockPos wall, Direction face, BlockPos.MutableBlockPos cursor)
    {
        var side = face.getClockWise();
        for (int across = -1; across <= 1; across++)
        {
            for (int up = 0; up <= 1; up++)
            {
                if (!level.getBlockState(cursor.set(wall).move(side, across).move(Direction.UP, up)).is(VoidHeartTags.ENGULFING))
                    return false;
                for (int out = 1; out <= 2; out++)
                {
                    if (!level.getBlockState(cursor.set(wall).move(side, across).move(Direction.UP, up).move(face, out)).getCollisionShape(level, cursor).isEmpty())
                        return false;
                }
            }
            for (int out = 1; out <= 2; out++)
            {
                if (!level.getBlockState(cursor.set(wall).move(side, across).move(face, out).move(Direction.DOWN)).isFaceSturdy(level, cursor, Direction.UP))
                    return false;
            }
        }
        return true;
    }

    /**
     * Takes the player to a Writhing district unless they stand in one near a living wall, and stands them before its nearest living wall, facing it.
     *
     * @return null when even the district it took them to has none in reach of where they arrived
     */
    public static @Nullable LivingWall visitLivingWall(ServerPlayer player)
    {
        var level = level(player.level().getServer());
        boolean inWrithing = player.level() == level && player.getBlockY() >= 0 && DistrictPos.isInsideDistrict(player.getBlockX(), player.getBlockZ())
                             && DistrictPlans.get(level.getSeed(), DistrictPos.at(player.getBlockX(), player.getBlockZ())).theme == DaedalusTheme.WRITHING;
        var spot = inWrithing ? nearestLivingWall(player) : null;
        // Above the district's rooms, or too far from any wall, it goes in from the district's way in as from elsewhere
        if (spot == null)
        {
            visit(player, DaedalusTheme.WRITHING);
            spot = nearestLivingWall(player);
        }
        if (spot == null)
            return null;
        var at = new Vec3(spot.wall().getX() + 0.5 + spot.face().getStepX() * WALL_STAND_BACK, spot.wall().getY(),
                spot.wall().getZ() + 0.5 + spot.face().getStepZ() * WALL_STAND_BACK);
        TeleportUtil.teleport(player, level, at, spot.face().getOpposite().toYRot(), 0);
        return spot;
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
