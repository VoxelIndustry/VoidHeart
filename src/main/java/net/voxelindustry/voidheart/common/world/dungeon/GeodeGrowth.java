package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Collection;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;

/**
 * The geodes that split the Geode Reliquary open, grown once the city is mangled: hollow shells of rind cut into the rooms' walls, lined with
 * clusters, with resonant points and spikes on their floors and singing crystals in the largest. Some passages ran through a geode and are
 * walled and roofed in its rind, set with clusters and resonant points. Walkways, stairs, chests and the way in are never touched, and a geode's
 * hollow stays level with the floor of the room it breaks into.
 */
final class GeodeGrowth
{
    @FunctionalInterface
    interface CellTest
    {
        boolean test(int x, int y, int z);
    }

    static final long SALT = 0x6E0DE5L;

    private static final int[] GEODES_BY_SIZE = { 2, 5, 12 };
    private static final double GEODES_PER_DIFFICULTY = 0.1;
    private static final int[] MAX_RADIUS_BY_SIZE = { 4, 6, 8 };
    private static final int MIN_RADIUS = 3;
    /** A geode at least this wide in its narrowest radius is one of the largest: some of its clusters are habited, and it may sing. */
    static final int LARGE_RADIUS = 5;
    private static final double SHELL_THICKNESS = 1.6;
    private static final int ATTEMPTS_EACH = 12;
    private static final int ENTRY_CLEARING = 6;

    private static final double LINING_CHANCE = 0.45;
    static final int HABITED_ONE_IN = 6;
    private static final double RESONANT_CHANCE = 0.06;
    private static final double RESONANT_PER_DIFFICULTY = 0.015;
    private static final double SPIKES_CHANCE = 0.08;
    private static final int SINGING_BASE = 1;
    private static final int SINGING_PER_DIFFICULTY = 3;
    private static final double AZURIUM_SHARE = 0.6;

    private static final double TUNNEL_CHANCE = 0.3;
    private static final int TUNNEL_SWING_HEIGHT = 2;
    private static final double TUNNEL_RESONANT_CHANCE = 0.12;
    private static final double TUNNEL_CLUSTER_CHANCE = 0.3;

    private static final long PEACOCK_SALT = 0x9EAC0CL;
    public static final int[] PEACOCKS_PER_SIZE = { 1, 2, 3 };
    public static final int PEACOCK_HEADROOM = 3;
    public static final int PEACOCK_FROM_ENTRY = 12;
    public static final int PEACOCK_MOB_CLEARANCE = 2;
    /** A Peacock stands within this of a cluster to graze where any room has one. */
    public static final int PEACOCK_CLUSTER_REACH = 8;
    private static final int PEACOCK_ATTEMPTS = 40;
    private static final int PEACOCK_FLOOR_REACH = 2;

    private final DungeonBlueprint blueprint;
    private final DungeonGrid grid;
    private final List<DungeonRoom> rooms;
    private final Collection<DungeonPlanner.Flat> flats;
    private final CellTest safe;
    private final int[] entry;
    private final RandomSource random;
    private final int edge;

    GeodeGrowth(DungeonBlueprint blueprint, DungeonGrid grid, List<DungeonRoom> rooms, Collection<DungeonPlanner.Flat> flats, CellTest safe, int[] entry)
    {
        this.blueprint = blueprint;
        this.grid = grid;
        this.rooms = rooms;
        this.flats = flats;
        this.safe = safe;
        this.entry = entry;
        // A random of its own, so that growing geodes leaves the rest of the plan as it was
        random = RandomSource.create(blueprint.seed() ^ SALT);
        edge = blueprint.size().edge();
    }

    record Geode(int x, int y, int z, int rx, int ry, int rz, int floor, boolean azurium)
    {
        boolean isLarge()
        {
            return Math.min(rx, Math.min(ry, rz)) >= LARGE_RADIUS;
        }

        // 0 at the centre, 1 on the outer face of the rind
        double reach(int px, int py, int pz)
        {
            double dx = (px - x) / (double) rx;
            double dy = (py - y) / (double) ry;
            double dz = (pz - z) / (double) rz;
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }

        double hollow()
        {
            return 1 - SHELL_THICKNESS / Math.min(rx, Math.min(ry, rz));
        }
    }

    void grow()
    {
        var hosts = rooms.stream().filter(room -> room.width() > 0 && room.depth() > 0).toList();
        if (!hosts.isEmpty())
        {
            int wanted = (int) Math.round(GEODES_BY_SIZE[blueprint.size().ordinal()] * (1 + blueprint.difficulty() * GEODES_PER_DIFFICULTY));
            var grown = new ArrayList<Geode>();
            for (int geode = 0; geode < wanted; geode++)
            {
                for (int attempt = 0; attempt < ATTEMPTS_EACH; attempt++)
                {
                    var planned = plan(hosts.get(random.nextInt(hosts.size())));
                    if (planned != null)
                    {
                        carve(planned);
                        line(planned);
                        grown.add(planned);
                        break;
                    }
                }
            }
            // Singing crystals stand in the large geodes, or where none is large or none had room, in the biggest that has, so almost every
            // reliquary has a song
            boolean sang = false;
            for (var geode : grown)
                sang |= geode.isLarge() && sing(geode);
            if (!sang)
            {
                grown.sort(Comparator.comparingInt((Geode geode) -> Math.min(geode.rx(), Math.min(geode.ry(), geode.rz()))).reversed());
                for (var geode : grown)
                {
                    if (sing(geode))
                        break;
                }
            }
        }
        if (blueprint.isBuried())
            flats.forEach(this::crystalTunnel);
        mend(grid, edge);
    }

    /**
     * Mangling a room can tear a crystal from what it grew on, or one half of a singing crystal from the other: what is left hanging is taken out,
     * as it would break at the first block update.
     */
    static void mend(DungeonGrid grid, int edge)
    {
        for (int y = 1; y < edge - 1; y++)
        {
            for (int z = 0; z < edge; z++)
            {
                for (int x = 0; x < edge; x++)
                {
                    var material = grid.material(x, y, z);
                    switch (material)
                    {
                        case CLUSTER_AZURIUM, CLUSTER_RUBRUM, CLUSTER_AZURIUM_HABITED, CLUSTER_RUBRUM_HABITED, RESONANT_AZURIUM, RESONANT_RUBRUM ->
                        {
                            var facing = DungeonCell.facing(grid.cell(x, y, z));
                            if (grid.material(x - facing.getStepX(), y - facing.getStepY(), z - facing.getStepZ()).isOpen())
                                grid.set(x, y, z, AIR);
                            continue;
                        }
                        case SPIKES_AZURIUM, SPIKES_RUBRUM ->
                        {
                            if (!grid.material(x, y - 1, z).isCube())
                                grid.set(x, y, z, AIR);
                            continue;
                        }
                        case SINGING_AZURIUM, SINGING_RUBRUM ->
                        {
                        }
                        default ->
                        {
                            continue;
                        }
                    }
                    boolean top = DungeonCell.flipped(grid.cell(x, y, z));
                    int partnerY = top ? y - 1 : y + 1;
                    var partner = grid.material(x, partnerY, z);
                    boolean paired = partner == material && DungeonCell.flipped(grid.cell(x, partnerY, z)) != top;
                    boolean standing = top || grid.material(x, y - 1, z).isCube();
                    if (!paired || !standing)
                        grid.set(x, y, z, AIR);
                }
            }
        }
    }

    /**
     * A geode centred in one of the room's side walls, at a height that leaves its hollow's floor level with the room's.
     */
    private Geode plan(DungeonRoom room)
    {
        int maxRadius = MAX_RADIUS_BY_SIZE[blueprint.size().ordinal()];
        int rx = MIN_RADIUS + random.nextInt(maxRadius - MIN_RADIUS + 1);
        int rz = MIN_RADIUS + random.nextInt(maxRadius - MIN_RADIUS + 1);
        int ry = Math.max(MIN_RADIUS, Math.min(Math.max(rx, rz), room.maxY() - room.minY()));
        int floor = room.minY();
        int y = floor + ry - 1;

        int x;
        int z;
        switch (random.nextInt(4))
        {
            case 0 ->
            {
                x = room.minX();
                z = room.minZ() + random.nextInt(Math.max(1, room.maxZ() - room.minZ()));
            }
            case 1 ->
            {
                x = room.maxX();
                z = room.minZ() + random.nextInt(Math.max(1, room.maxZ() - room.minZ()));
            }
            case 2 ->
            {
                z = room.minZ();
                x = room.minX() + random.nextInt(Math.max(1, room.maxX() - room.minX()));
            }
            default ->
            {
                z = room.maxZ();
                x = room.minX() + random.nextInt(Math.max(1, room.maxX() - room.minX()));
            }
        }

        int margin = DungeonPlan.SHELL + 1;
        if (x - rx < margin || y - ry < margin || z - rz < margin || x + rx >= edge - margin || y + ry >= edge - margin || z + rz >= edge - margin)
            return null;
        int clearing = Math.max(rx, Math.max(ry, rz)) + ENTRY_CLEARING;
        if (entry != null && Math.abs(entry[0] - x) < clearing && Math.abs(entry[1] - y) < clearing && Math.abs(entry[2] - z) < clearing)
            return null;
        return new Geode(x, y, z, rx, ry, rz, floor, random.nextDouble() < AZURIUM_SHARE);
    }

    /**
     * Rind where the shell crosses masonry, rock or nothing, never a room's open air; inside, masonry and rock are hollowed out down to the
     * room's floor, and filled with rind under it, so the geode opens the room without sinking a pit into it.
     */
    private void carve(Geode geode)
    {
        double hollow = geode.hollow();
        forEachIn(geode, (x, y, z, reach) ->
        {
            var material = grid.material(x, y, z);
            if (!canReshape(x, y, z, material))
                return;
            boolean solid = !material.isOpen() || material == UNSET;
            if (reach > hollow || y <= geode.floor())
            {
                if (solid)
                    grid.set(x, y, z, GEODE_RIND);
            }
            else if (solid)
                grid.set(x, y, z, AIR);
        });
    }

    /**
     * Clusters on the rind facing into the hollow, then resonant points, spikes and, in the largest geodes, singing crystals on its floor.
     */
    private void line(Geode geode)
    {
        var cluster = geode.azurium() ? CLUSTER_AZURIUM : CLUSTER_RUBRUM;
        var habited = geode.azurium() ? CLUSTER_AZURIUM_HABITED : CLUSTER_RUBRUM_HABITED;
        var resonant = geode.azurium() ? RESONANT_AZURIUM : RESONANT_RUBRUM;
        var spikes = geode.azurium() ? SPIKES_AZURIUM : SPIKES_RUBRUM;
        double resonantChance = RESONANT_CHANCE + blueprint.difficulty() * RESONANT_PER_DIFFICULTY;

        forEachIn(geode, (x, y, z, reach) ->
        {
            if (reach > geode.hollow() + 0.1 || !isFree(x, y, z))
                return;
            var below = grid.material(x, y - 1, z);
            if (below == GEODE_RIND && grid.material(x, y + 1, z).isOpen())
            {
                double roll = random.nextDouble();
                if (roll < resonantChance)
                {
                    grid.set(x, y, z, resonant, Direction.UP);
                    return;
                }
                if (roll < resonantChance + SPIKES_CHANCE)
                {
                    grid.set(x, y, z, spikes);
                    return;
                }
            }
            var facing = awayFromRind(x, y, z);
            if (facing != null && random.nextDouble() < LINING_CHANCE)
            {
                boolean isHabited = geode.isLarge() && random.nextInt(HABITED_ONE_IN) == 0;
                grid.set(x, y, z, isHabited ? habited : cluster, facing);
            }
        });

    }

    /**
     * @return whether any singing crystal found room
     */
    private boolean sing(Geode geode)
    {
        int wanted = SINGING_BASE + blueprint.difficulty() / SINGING_PER_DIFFICULTY;
        int singers = wanted;
        var singing = geode.azurium() ? SINGING_AZURIUM : SINGING_RUBRUM;
        for (int attempt = 0; attempt < singers * ATTEMPTS_EACH && singers > 0; attempt++)
        {
            int x = geode.x() + random.nextInt(geode.rx() * 2 + 1) - geode.rx();
            int z = geode.z() + random.nextInt(geode.rz() * 2 + 1) - geode.rz();
            int y = geode.floor() + 1;
            if (geode.reach(x, y + 1, z) > geode.hollow() || grid.material(x, y - 1, z) != GEODE_RIND || !isFree(x, y, z) || !isFree(x, y + 1, z))
                continue;
            grid.set(x, y, z, singing, Direction.UP);
            grid.set(x, y + 1, z, singing, Direction.UP, true);
            singers--;
        }
        return singers < wanted;
    }

    /**
     * Some of the city's passages ran through a geode: their walls and ceiling are its rind, between the pilasters, set with clusters and now and
     * then a resonant point at the height of a swing, so a fight there sets them off.
     */
    private void crystalTunnel(DungeonPlanner.Flat flat)
    {
        int x0 = DungeonSize.plane(flat.i);
        int y0 = DungeonSize.plane(flat.j);
        int z0 = DungeonSize.plane(flat.k);
        if (random.nextDouble() >= TUNNEL_CHANCE || nearEntry(x0, y0, z0))
            return;
        boolean azurium = random.nextDouble() < AZURIUM_SHARE;
        var cluster = azurium ? CLUSTER_AZURIUM : CLUSTER_RUBRUM;
        var resonant = azurium ? RESONANT_AZURIUM : RESONANT_RUBRUM;
        int cell = DungeonSize.CELL;
        for (int y = y0 + 1; y <= y0 + cell; y++)
        {
            for (int z = z0; z <= z0 + cell; z++)
            {
                for (int x = x0; x <= x0 + cell; x++)
                {
                    boolean inside = x > x0 && x < x0 + cell && z > z0 && z < z0 + cell && y < y0 + cell;
                    var material = grid.material(x, y, z);
                    if (inside || !(material == WALL || material == CEILING) || !canReshape(x, y, z, material))
                        continue;
                    var facing = towardPassage(x, y, z, x0, y0, z0);
                    if (facing == null)
                        continue;
                    grid.set(x, y, z, GEODE_RIND);
                    var front = grid.material(x + facing.getStepX(), y + facing.getStepY(), z + facing.getStepZ());
                    var back = grid.material(x - facing.getStepX(), y - facing.getStepY(), z - facing.getStepZ());
                    if (front != AIR || !back.isCube() || back.isCrystal())
                        continue;
                    double roll = random.nextDouble();
                    if (facing.getAxis().isHorizontal() && y == y0 + TUNNEL_SWING_HEIGHT && roll < TUNNEL_RESONANT_CHANCE)
                        grid.set(x, y, z, resonant, facing);
                    else if (roll < TUNNEL_CLUSTER_CHANCE)
                        grid.set(x, y, z, cluster, facing);
                }
            }
        }
    }

    // The side of a wall or ceiling cell that faces the passage's open middle, if it borders it
    private static @Nullable Direction towardPassage(int x, int y, int z, int x0, int y0, int z0)
    {
        int cell = DungeonSize.CELL;
        for (var side : Direction.values())
        {
            int nx = x + side.getStepX();
            int ny = y + side.getStepY();
            int nz = z + side.getStepZ();
            if (nx > x0 && nx < x0 + cell && nz > z0 && nz < z0 + cell && ny > y0 && ny < y0 + cell)
                return side;
        }
        return null;
    }

    private boolean nearEntry(int x0, int y0, int z0)
    {
        return entry != null && Math.abs(entry[0] - x0) < ENTRY_CLEARING + DungeonSize.CELL && Math.abs(entry[1] - y0) < ENTRY_CLEARING
               && Math.abs(entry[2] - z0) < ENTRY_CLEARING + DungeonSize.CELL;
    }

    private Direction awayFromRind(int x, int y, int z)
    {
        for (var side : Direction.values())
        {
            if (grid.material(x - side.getStepX(), y - side.getStepY(), z - side.getStepZ()) == GEODE_RIND)
                return side;
        }
        return null;
    }

    private boolean isFree(int x, int y, int z)
    {
        return isInner(x, y, z) && grid.material(x, y, z) == AIR && !safe.test(x, y, z);
    }

    private boolean canReshape(int x, int y, int z, DungeonMaterial material)
    {
        if (!isInner(x, y, z) || safe.test(x, y, z))
            return false;
        return switch (material)
        {
            case TEMPLATE, CHEST, RETURN_RIFT, STAIRS, METAL_STAIRS, LANTERN, CHAIN, GLOW, FILL_LIGHT, CANDLE, FLUID, NEST, DOOR,
                 CLUSTER_AZURIUM, CLUSTER_RUBRUM, CLUSTER_AZURIUM_HABITED, CLUSTER_RUBRUM_HABITED, RESONANT_AZURIUM, RESONANT_RUBRUM,
                 SINGING_AZURIUM, SINGING_RUBRUM, SPIKES_AZURIUM, SPIKES_RUBRUM -> false;
            default -> !material.isCrystal();
        };
    }

    private boolean isInner(int x, int y, int z)
    {
        int margin = DungeonPlan.SHELL;
        return x >= margin && y >= margin && z >= margin && x < edge - margin && y < edge - margin && z < edge - margin;
    }

    @FunctionalInterface
    private interface CellVisitor
    {
        void visit(int x, int y, int z, double reach);
    }

    private void forEachIn(Geode geode, CellVisitor visitor)
    {
        for (int y = geode.y() - geode.ry(); y <= geode.y() + geode.ry(); y++)
        {
            for (int z = geode.z() - geode.rz(); z <= geode.z() + geode.rz(); z++)
            {
                for (int x = geode.x() - geode.rx(); x <= geode.x() + geode.rx(); x++)
                {
                    double reach = geode.reach(x, y, z);
                    if (reach <= 1)
                        visitor.visit(x, y, z, reach);
                }
            }
        }
    }

    /**
     * Stands the Geode Reliquary's Peacocks once the mobs are placed, on a random of their own: more in larger and harder reliquaries and never none,
     * one to a room, on open floor wide enough for it (no spikes underfoot) away from the way in and the other mobs, near clusters to graze where any
     * room has some.
     */
    static void standPeacocks(DungeonBlueprint blueprint, DungeonGrid grid, List<DungeonRoom> rooms, int[] entry, List<DungeonMobTable.Placement> mobs)
    {
        var random = RandomSource.create(blueprint.seed() ^ PEACOCK_SALT);
        int difficulty = Math.max(DungeonAddress.MIN_DIFFICULTY, blueprint.difficulty());
        int wanted = Math.max(1, PEACOCKS_PER_SIZE[blueprint.size().ordinal()] * (1 + difficulty) / (1 + DungeonAddress.MAX_DIFFICULTY));
        var order = new ArrayList<>(rooms);
        for (int i = order.size() - 1; i > 0; i--)
            java.util.Collections.swap(order, i, random.nextInt(i + 1));

        int stood = 0;
        for (boolean nearClusters : new boolean[] { true, false })
        {
            for (var room : order)
            {
                if (stood >= wanted)
                    return;
                if (mobs.stream().anyMatch(mob -> mob.mob() == DungeonMob.PEACOCK && inside(room, mob.x(), mob.y(), mob.z())))
                    continue;
                int[] at = peacockSite(grid, room, entry, mobs, nearClusters, random);
                if (at == null)
                    continue;
                mobs.add(new DungeonMobTable.Placement(DungeonMob.PEACOCK, at[0], at[1], at[2], Direction.UP, 0));
                stood++;
            }
        }
        // A small reliquary may be a single street with no room but the way in: it still gets one, on any open floor far enough from it
        if (stood == 0)
        {
            var at = anySite(grid, blueprint.size().edge(), entry, mobs, random);
            if (at != null)
                mobs.add(new DungeonMobTable.Placement(DungeonMob.PEACOCK, at[0], at[1], at[2], Direction.UP, 0));
        }
    }

    /** One open floor in the whole reliquary away from the way in, near clusters where any is. */
    private static int @Nullable [] anySite(DungeonGrid grid, int edge, int[] entry, List<DungeonMobTable.Placement> mobs, RandomSource random)
    {
        var near = new ArrayList<int[]>();
        var far = new ArrayList<int[]>();
        for (int y = 1; y < edge - PEACOCK_HEADROOM; y++)
        {
            for (int z = 1; z < edge - 1; z++)
            {
                for (int x = 1; x < edge - 1; x++)
                {
                    if (Math.abs(x - entry[0]) < PEACOCK_FROM_ENTRY && Math.abs(y - entry[1]) < PEACOCK_FROM_ENTRY && Math.abs(z - entry[2]) < PEACOCK_FROM_ENTRY)
                        continue;
                    if (!standsPeacock(grid, x, y, z) || !clearOfMobs(mobs, x, y, z))
                        continue;
                    (clusterNear(grid, x, y, z) ? near : far).add(new int[] { x, y, z });
                }
            }
        }
        var pool = near.isEmpty() ? far : near;
        return pool.isEmpty() ? null : pool.get(random.nextInt(pool.size()));
    }

    private static int @Nullable [] peacockSite(DungeonGrid grid, DungeonRoom room, int[] entry, List<DungeonMobTable.Placement> mobs, boolean nearClusters,
                                                RandomSource random)
    {
        for (int attempt = 0; attempt < PEACOCK_ATTEMPTS; attempt++)
        {
            int x = room.minX() + random.nextInt(room.maxX() - room.minX() + 1);
            int z = room.minZ() + random.nextInt(room.maxZ() - room.minZ() + 1);
            for (int y = room.minY() - PEACOCK_FLOOR_REACH; y <= room.minY() + PEACOCK_FLOOR_REACH + 1; y++)
            {
                if (!standsPeacock(grid, x, y, z) || Math.abs(x - entry[0]) < PEACOCK_FROM_ENTRY && Math.abs(y - entry[1]) < PEACOCK_FROM_ENTRY
                                                     && Math.abs(z - entry[2]) < PEACOCK_FROM_ENTRY)
                    continue;
                if (!clearOfMobs(mobs, x, y, z) || nearClusters && !clusterNear(grid, x, y, z))
                    continue;
                return new int[] { x, y, z };
            }
        }
        return null;
    }

    /** Whole floor under the three by three it stands on, no spikes, and open air its whole height over it. */
    static boolean standsPeacock(DungeonGrid grid, int x, int y, int z)
    {
        for (int dz = -1; dz <= 1; dz++)
        {
            for (int dx = -1; dx <= 1; dx++)
            {
                if (!grid.isInside(x + dx, y - 1, z + dz))
                    return false;
                var floor = grid.material(x + dx, y - 1, z + dz);
                if (floor.isOpen() || !floor.isCube() || !floor.isAnchor())
                    return false;
                for (int up = 0; up < PEACOCK_HEADROOM; up++)
                {
                    if (!grid.isInside(x + dx, y + up, z + dz) || !grid.material(x + dx, y + up, z + dz).isOpen())
                        return false;
                }
            }
        }
        return true;
    }

    private static boolean clusterNear(DungeonGrid grid, int x, int y, int z)
    {
        int reach = PEACOCK_CLUSTER_REACH;
        for (int dy = -2; dy <= 3; dy++)
        {
            for (int dz = -reach; dz <= reach; dz++)
            {
                for (int dx = -reach; dx <= reach; dx++)
                {
                    if (!grid.isInside(x + dx, y + dy, z + dz))
                        continue;
                    var material = grid.material(x + dx, y + dy, z + dz);
                    if (material == CLUSTER_AZURIUM || material == CLUSTER_RUBRUM || material == CLUSTER_AZURIUM_HABITED || material == CLUSTER_RUBRUM_HABITED)
                        return true;
                }
            }
        }
        return false;
    }

    private static boolean clearOfMobs(List<DungeonMobTable.Placement> mobs, int x, int y, int z)
    {
        for (var mob : mobs)
        {
            int reach = mob.mob().halfWidth + 1 + PEACOCK_MOB_CLEARANCE;
            if (Math.abs(mob.x() - x) <= reach && Math.abs(mob.z() - z) <= reach && Math.abs(mob.y() - y) <= Math.max(mob.mob().height, PEACOCK_HEADROOM))
                return false;
        }
        return true;
    }

    private static boolean inside(DungeonRoom room, int x, int y, int z)
    {
        return x >= room.minX() && x <= room.maxX() && z >= room.minZ() && z <= room.maxZ() && y >= room.minY() - PEACOCK_FLOOR_REACH && y <= room.maxY();
    }
}
