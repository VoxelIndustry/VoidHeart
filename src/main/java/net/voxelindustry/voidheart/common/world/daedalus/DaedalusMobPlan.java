package net.voxelindustry.voidheart.common.world.daedalus;

import net.voxelindustry.voidheart.common.world.dungeon.DungeonBalance;
import net.voxelindustry.voidheart.common.world.dungeon.EliteAffix;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.SplittableRandom;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Where a district's mobs stand when it generates, by lattice cell: the spot inside a cell is only found once the chunk is painted, see {@link DaedalusMobSpots}.
 * A district holds one Kernacian Dragoon on guard in a large room far from the bridges, garrisons of four to six in a few of its many rooms
 * ({@link DaedalusGarrisons}), some walkers along corridors and, where its roster flies, flyers over its open drops. A quarter of them are elites
 * ({@link DaedalusElites}). They are placed once and never come back, so a cleared district stays cleared; only a newcomer to a district not yet
 * cleared brings more, planned by {@link #reinforcements} as dungeons plan theirs, scattered over the rooms rather than garrisoned.
 */
public final class DaedalusMobPlan
{
    public static final int BUDGET = DaedalusBalance.MOBS;
    static final int NESTS = 6;
    static final double CORRIDOR_SHARE = DaedalusBalance.CORRIDOR_SHARE;
    public static final int NO_GARRISON = -1;
    // In cells, counting tiers as cells too
    static final double LANDING_CLEARANCE = 3;
    static final double DRAGOON_CLEARANCE = 5;
    static final int ANYWHERE = -1;

    private static final long SALT = 0x6461656D6F6273L;
    private static final long REINFORCEMENT_SALT = 0x7265696E666F7263L;
    private static final double SECOND_GROUP_CHANCE = 0.35;
    private static final int CELLS_PER_EXTRA_GROUP = 4;
    private static final int VAULT_BONUS = 6;
    private static final int DRAGOON_ROOMS_TRIED = 12;
    private static final int WARDEN_ROOMS_TRIED = 4;

    /**
     * @param group     placements made together share it, as the two halves of a Legionary pair do
     * @param facing    a {@link Compass} direction, or {@link #ANYWHERE} to face anywhere
     * @param localX    where in the cell it would rather stand, or {@link #ANYWHERE}
     * @param garrison  the garrison it belongs to, by its index in {@link DistrictPlan#garrisons()}, or {@link #NO_GARRISON}
     */
    public record Placement(DaedalusMob mob, int i, int k, int j, int group, int facing, int localX, int localZ, long salt, int garrison, @Nullable EliteAffix elite)
    {
        public Placement(DaedalusMob mob, int i, int k, int j, int group, int facing, int localX, int localZ, long salt)
        {
            this(mob, i, k, j, group, facing, localX, localZ, salt, NO_GARRISON, null);
        }

        public Placement asElite(EliteAffix affix)
        {
            return new Placement(mob, i, k, j, group, facing, localX, localZ, salt, garrison, affix);
        }

        Placement inGarrison(int index)
        {
            return new Placement(mob, i, k, j, group, facing, localX, localZ, salt, index, elite);
        }

        public int chunkX(DistrictPos pos)
        {
            return Math.floorDiv(pos.originX() + i * DistrictPos.CELL, 16);
        }

        public int chunkZ(DistrictPos pos)
        {
            return Math.floorDiv(pos.originZ() + j * DistrictPos.CELL, 16);
        }
    }

    private final DistrictPlan district;
    private final DistrictPos pos;
    private final List<Placement> placements;
    private final int mobCount;
    private final int[] garrisonSizes;
    private final Map<Long, List<Placement>> byChunk = new HashMap<>();
    private final Map<Integer, List<Placement>> reinforcements = new ConcurrentHashMap<>();

    private DaedalusMobPlan(DistrictPlan district, List<Placement> placements)
    {
        this.district = district;
        this.pos = district.pos;
        this.placements = List.copyOf(placements);
        mobCount = (int) this.placements.stream().filter(placement -> placement.mob().isMob()).count();
        garrisonSizes = new int[district.garrisons().rooms().size()];
        for (var placement : this.placements)
        {
            if (placement.garrison() != NO_GARRISON && placement.mob().isMob())
                garrisonSizes[placement.garrison()]++;
        }
        for (var placement : this.placements)
            byChunk.computeIfAbsent(chunkKey(placement.chunkX(pos), placement.chunkZ(pos)), key -> new ArrayList<>()).add(placement);
    }

    public List<Placement> placements()
    {
        return placements;
    }

    /**
     * The mobs among the placements, leaving out nests: what the district holds as it generates.
     */
    public int mobCount()
    {
        return mobCount;
    }

    /**
     * The mobs a newcomer brings into a district not yet cleared: a share of its budget spread over its rooms and corridors as the first ones were,
     * with no Dragoon and no nests. Each wave is its own, so a fourth player brings different mobs than a second.
     */
    public List<Placement> reinforcements(int wave)
    {
        return reinforcements.computeIfAbsent(wave, this::planReinforcements);
    }

    private List<Placement> planReinforcements(int wave)
    {
        long seed = DaedalusHash.mix(district.worldSeed, pos.x(), pos.z(), REINFORCEMENT_SALT + wave);
        int budget = (int) Math.round(BUDGET * DungeonBalance.REINFORCEMENT_SHARE);
        return List.copyOf(new Planner(district, seed, budget, false).plan().placements);
    }

    /**
     * @return how many mobs hold that garrison, the Dragoon counting for the one whose room it guards
     */
    public int garrisonSize(int garrison)
    {
        return garrison >= 0 && garrison < garrisonSizes.length ? garrisonSizes[garrison] : 0;
    }

    public List<Placement> inChunk(int chunkX, int chunkZ)
    {
        return byChunk.getOrDefault(chunkKey(chunkX, chunkZ), List.of());
    }

    public DistrictPos pos()
    {
        return pos;
    }

    private static long chunkKey(int chunkX, int chunkZ)
    {
        return (long) chunkX << 32 | (chunkZ & 0xFFFFFFFFL);
    }

    /**
     * How far a cell is from the nearest bridge landing, in cells and counting tiers as cells.
     */
    static double distanceToLanding(DistrictPlan plan, int i, int k, int j)
    {
        double nearest = Double.MAX_VALUE;
        for (var landing : plan.landings())
            nearest = Math.min(nearest, Math.sqrt(square(landing.i() - i) + square(landing.k() - k) + square(landing.j() - j)));
        return nearest;
    }

    private static double square(int value)
    {
        return value * (double) value;
    }

    static DaedalusMobPlan of(DistrictPlan plan)
    {
        return new Planner(plan, DaedalusHash.mix(plan.worldSeed, plan.pos.x(), plan.pos.z(), SALT), BUDGET, true).plan();
    }

    private static final class Planner
    {
        private final DistrictPlan plan;
        private final DaedalusRoster roster;
        private final SplittableRandom random;
        private final int budget;
        // The district's own mobs, with its Dragoon and nests, rather than a wave of reinforcements
        private final boolean founding;
        private final List<Placement> placed = new ArrayList<>();
        private int mobs;
        private int familyMobs;
        private int groups;

        private Planner(DistrictPlan plan, long seed, int budget, boolean founding)
        {
            this.plan = plan;
            this.budget = budget;
            this.founding = founding;
            roster = DaedalusRoster.of(plan.theme);
            random = new SplittableRandom(seed);
        }

        private DaedalusMobPlan plan()
        {
            var dragoonRoom = founding ? placeDragoon() : null;
            var rooms = new ArrayList<Room>();
            for (var room : plan.rooms())
            {
                if (room != dragoonRoom)
                    rooms.add(room);
            }
            Collections.shuffle(rooms, new Random(random.nextLong()));

            placeInCorridors((int) (budget * CORRIDOR_SHARE));
            if (founding)
            {
                if (roster.hasFlyers())
                    placeInOpenAir((int) (budget * DaedalusBalance.OPEN_AIR_SHARE));
                // The warden picks its spot before its garrison gathers round it, as the Dragoon does
                var warden = DaedalusWardens.of(plan.theme);
                if (warden == DaedalusMob.PENDULUM)
                    placePendulum();
                else if (warden != null)
                    placeWarden(warden, dragoonRoom);
                var garrisons = plan.garrisons().rooms();
                for (int index = 0; index < garrisons.size(); index++)
                {
                    // The Dragoon alone holds the room it guards
                    if (garrisons.get(index).equals(dragoonRoom))
                        keepWithDragoon(index);
                    else
                        garrison(garrisons.get(index), index);
                }
                if (roster.hasNests())
                    placeNests(rooms);
            }
            else
            {
                for (var room : rooms)
                {
                    if (mobs >= budget)
                        break;
                    placeInRoom(room);
                }
            }
            DaedalusElites.assign(placed, DaedalusBalance.ELITE_SHARE, random);
            return new DaedalusMobPlan(plan, placed);
        }

        private void keepWithDragoon(int garrison)
        {
            for (int index = 0; index < placed.size(); index++)
            {
                if (placed.get(index).mob() == DaedalusMob.KERNACIAN_DRAGOON)
                    placed.set(index, placed.get(index).inGarrison(garrison));
            }
        }

        /**
         * Four to six mobs that stand together in the room, any flyer among the picks going out over the open drops instead.
         */
        private void garrison(Room room, int index)
        {
            var floors = floorCells(room);
            if (floors.isEmpty())
                return;
            int wanted = DaedalusBalance.GARRISON_MIN + random.nextInt(DaedalusBalance.GARRISON_MAX - DaedalusBalance.GARRISON_MIN + 1);
            int held = 0;
            while (held < wanted)
            {
                var mob = roster.pick(random, share(), candidate -> candidate.placing == DaedalusMob.Placing.FLOOR);
                if (mob == null)
                    return;
                int[] cell = floors.get(random.nextInt(floors.size()));
                held += addGroup(mob, cell[0], cell[1], cell[2], index);
            }
        }

        private void placeInOpenAir(int wanted)
        {
            int start = mobs;
            while (mobs - start < wanted)
            {
                var mob = roster.pick(random, share(), candidate -> candidate.placing == DaedalusMob.Placing.AIR);
                if (mob == null)
                    return;
                int[] air = openCell();
                if (air == null)
                    return;
                addGroup(mob, air[0], air[1], air[2], NO_GARRISON);
            }
        }

        /**
         * A cell over a pit or vault away from the bridges, or a room's when the district has no open drop far enough from them.
         */
        private int @Nullable [] openCell()
        {
            var open = openCells();
            if (!open.isEmpty())
                return open.get(random.nextInt(open.size()));
            var rooms = plan.rooms();
            for (int attempt = 0; attempt < rooms.length; attempt++)
            {
                var room = rooms[random.nextInt(rooms.length)];
                // The cell itself must clear the landings, not only the room's corner
                int i = room.minI() + random.nextInt(room.cellsWide());
                int k = room.minK() + random.nextInt(room.maxK() - room.minK() + 1);
                int j = room.minJ() + random.nextInt(room.cellsDeep());
                if (distanceToLanding(i, k, j) >= LANDING_CLEARANCE)
                    return new int[] { i, k, j };
            }
            return null;
        }

        /**
         * The Pendulum keeps no garrison room but the atrium its plan gives it, hung over the middle of its well at its middle walkway.
         */
        private void placePendulum()
        {
            var well = plan.pendulum();
            if (well == null)
                return;
            int k = (well.floors().get(DaedalusPendulum.startFloor(plan, well)) - 1) / DistrictPos.CELL;
            int x = well.minX() + (well.maxX() - well.minX() + 1) / 2;
            int z = well.minZ() + (well.maxZ() - well.minZ() + 1) / 2;
            int i = Math.floorDiv(x - plan.pos.originX(), DistrictPos.CELL);
            int j = Math.floorDiv(z - plan.pos.originZ(), DistrictPos.CELL);
            add(new Placement(DaedalusMob.PENDULUM, i, k, j, groups++, ANYWHERE, x - plan.pos.originX() - i * DistrictPos.CELL, z - plan.pos.originZ() - j * DistrictPos.CELL,
                    random.nextLong()));
        }

        /**
         * Painting is the only way to know where furniture leaves room to stand, so the dragoon's spot is tried on the cells of the best rooms in turn until one fits.
         */
        private Room placeDragoon()
        {
            var candidates = new ArrayList<Room>();
            var scores = new HashMap<Room, Integer>();
            for (var room : plan.rooms())
            {
                if (!room.shape().hasDoorsAt(room.minK(), room) || distanceToLanding(centreI(room), room.minK(), centreJ(room)) < DRAGOON_CLEARANCE)
                    continue;
                candidates.add(room);
                scores.put(room, room.cellsWide() * room.cellsDeep() * 2 + (isVaultFloor(room) ? VAULT_BONUS : 0) + random.nextInt(4));
            }
            candidates.sort((a, b) -> scores.get(b) - scores.get(a));

            var canvas = new DaedalusCanvas(16, 16);
            for (int index = 0; index < Math.min(DRAGOON_ROOMS_TRIED, candidates.size()); index++)
            {
                var room = candidates.get(index);
                var placement = fitInMiddle(DaedalusMob.KERNACIAN_DRAGOON, room, canvas, 0);
                if (placement == null)
                    continue;
                groups++;
                add(placement);
                return room;
            }
            return null;
        }

        /**
         * The theme's warden keeps the garrison room it suits best and joins its garrison, so the room's strongbox waits for it too. The Dragoon's room is
         * left to the Dragoon.
         */
        private void placeWarden(DaedalusMob warden, @Nullable Room dragoonRoom)
        {
            var garrisons = plan.garrisons().rooms();
            var candidates = new ArrayList<Integer>();
            for (int index = 0; index < garrisons.size(); index++)
            {
                if (!garrisons.get(index).equals(dragoonRoom))
                    candidates.add(index);
            }
            // Scored once each, as a score may walk the whole district's hazard
            var scores = new int[garrisons.size()];
            for (int index : candidates)
                scores[index] = DaedalusWardens.score(warden, plan, garrisons.get(index));
            candidates.sort((a, b) -> Integer.compare(scores[b], scores[a]));

            var canvas = new DaedalusCanvas(16, 16);
            for (int index = 0; index < Math.min(WARDEN_ROOMS_TRIED, candidates.size()); index++)
            {
                int garrison = candidates.get(index);
                var placement = fitInMiddle(warden, garrisons.get(garrison), canvas, LANDING_CLEARANCE);
                if (placement == null)
                    continue;
                groups++;
                add(placement.inGarrison(garrison));
                return;
            }
        }

        /**
         * Painting is the only way to know where furniture leaves room to stand, so the spot is tried on each floor cell of the room from the nearest to its
         * middle until one fits, facing a door of the room's. Cells nearer a bridge's landing than the clearance are passed over.
         */
        private @Nullable Placement fitInMiddle(DaedalusMob mob, Room room, DaedalusCanvas canvas, double clearance)
        {
            int facing = doorSide(room);
            long salt = random.nextLong();
            // The middle of the room in blocks, then each of its floor cells from the nearest
            int middleX = room.minI() * DistrictPos.CELL + room.cellsWide() * DistrictPos.CELL / 2;
            int middleZ = room.minJ() * DistrictPos.CELL + room.cellsDeep() * DistrictPos.CELL / 2;
            var cells = new ArrayList<int[]>();
            for (int j = room.minJ(); j <= room.maxJ(); j++)
            {
                for (int i = room.minI(); i <= room.maxI(); i++)
                    cells.add(new int[] { i, j });
            }
            cells.sort(java.util.Comparator.comparingInt(cell -> Math.abs(cell[0] * DistrictPos.CELL + 4 - middleX) + Math.abs(cell[1] * DistrictPos.CELL + 4 - middleZ)));

            for (int[] cell : cells)
            {
                if (clearance > 0 && distanceToLanding(cell[0], room.minK(), cell[1]) < clearance)
                    continue;
                int localX = Math.clamp(middleX - cell[0] * DistrictPos.CELL, 0, DistrictPos.CELL - 1);
                int localZ = Math.clamp(middleZ - cell[1] * DistrictPos.CELL, 0, DistrictPos.CELL - 1);
                var placement = new Placement(mob, cell[0], room.minK(), cell[1], groups, facing, localX, localZ, salt);
                canvas.reset(placement.chunkX(plan.pos) * 16, placement.chunkZ(plan.pos) * 16);
                DistrictPainter.paint(plan, canvas);
                if (DaedalusMobSpots.find(canvas, plan.pos, placement, new HashSet<>()) != null)
                    return placement;
            }
            return null;
        }

        /**
         * The side a door of the room's floor opens on, so that the dragoon watches the way in.
         */
        private int doorSide(Room room)
        {
            var doors = new ArrayList<Integer>();
            int k = room.minK();
            for (int j = room.minJ(); j <= room.maxJ(); j++)
            {
                for (int i = room.minI(); i <= room.maxI(); i++)
                {
                    for (int direction = 0; direction < Compass.COUNT; direction++)
                    {
                        int ni = i + Compass.dx(direction);
                        int nj = j + Compass.dz(direction);
                        boolean outside = ni < room.minI() || ni > room.maxI() || nj < room.minJ() || nj > room.maxJ();
                        if (outside && plan.isOpen(i, k, j, direction))
                            doors.add(direction);
                    }
                }
            }
            return doors.isEmpty() ? random.nextInt(Compass.COUNT) : doors.get(random.nextInt(doors.size()));
        }

        private boolean isVaultFloor(Room room)
        {
            for (var open : plan.voids())
            {
                if (open.minK() == room.minK() && open.minI() <= room.maxI() && open.maxI() >= room.minI() && open.minJ() <= room.maxJ() && open.maxJ() >= room.minJ())
                    return true;
            }
            return false;
        }

        private void placeInCorridors(int wanted)
        {
            var corridors = new ArrayList<Integer>();
            for (int cell = 0; cell < DistrictPlan.CELL_COUNT; cell++)
            {
                int i = cell % DistrictPos.CELLS;
                int j = cell / DistrictPos.CELLS % DistrictPos.CELLS;
                int k = cell / (DistrictPos.CELLS * DistrictPos.CELLS);
                if (plan.kind(i, k, j) == DistrictPlan.CORRIDOR && distanceToLanding(i, k, j) >= LANDING_CLEARANCE)
                    corridors.add(cell);
            }
            Collections.shuffle(corridors, new Random(random.nextLong()));

            for (int index = 0; index < corridors.size() && mobs < wanted; index++)
            {
                int cell = corridors.get(index);
                var mob = pickWalker();
                if (mob != null)
                    addGroup(mob, cell % DistrictPos.CELLS, cell / (DistrictPos.CELLS * DistrictPos.CELLS), cell / DistrictPos.CELLS % DistrictPos.CELLS, NO_GARRISON);
            }
        }

        private DaedalusMob pickWalker()
        {
            return roster.pick(random, share(), mob -> mob.placing == DaedalusMob.Placing.FLOOR && mob.halfWidth == 0);
        }

        private void placeInRoom(Room room)
        {
            var floors = floorCells(room);
            if (floors.isEmpty())
                return;

            int wanted = 1 + (random.nextDouble() < SECOND_GROUP_CHANCE ? 1 : 0) + room.cellsWide() * room.cellsDeep() / CELLS_PER_EXTRA_GROUP;
            for (int group = 0; group < wanted && mobs < budget; group++)
            {
                var mob = roster.pick(random, share());
                if (mob.placing == DaedalusMob.Placing.AIR)
                {
                    int[] air = airCell(room);
                    addGroup(mob, air[0], air[1], air[2], NO_GARRISON);
                }
                else
                {
                    int[] cell = floors.get(random.nextInt(floors.size()));
                    addGroup(mob, cell[0], cell[1], cell[2], NO_GARRISON);
                }
            }
        }

        /**
         * Flyers keep to the open: a pit or vault when the district has one, otherwise the room they were picked for.
         */
        private int[] airCell(Room room)
        {
            var open = openCells();
            if (!open.isEmpty())
                return open.get(random.nextInt(open.size()));

            int k = room.minK() + random.nextInt(room.maxK() - room.minK() + 1);
            return new int[] { room.minI() + random.nextInt(room.cellsWide()), k, room.minJ() + random.nextInt(room.cellsDeep()) };
        }

        private List<int[]> openCells()
        {
            var open = new ArrayList<int[]>();
            for (var volume : plan.voids())
            {
                for (int k = volume.minK(); k <= volume.maxK(); k++)
                {
                    for (int j = volume.minJ(); j <= volume.maxJ(); j++)
                    {
                        for (int i = volume.minI(); i <= volume.maxI(); i++)
                        {
                            if (distanceToLanding(i, k, j) >= LANDING_CLEARANCE)
                                open.add(new int[] { i, k, j });
                        }
                    }
                }
            }
            return open;
        }

        private List<int[]> floorCells(Room room)
        {
            var cells = new ArrayList<int[]>();
            for (int k = room.minK(); k <= room.maxK(); k++)
            {
                if (!room.shape().hasDoorsAt(k, room))
                    continue;
                for (int j = room.minJ(); j <= room.maxJ(); j++)
                {
                    for (int i = room.minI(); i <= room.maxI(); i++)
                    {
                        if (distanceToLanding(i, k, j) >= LANDING_CLEARANCE)
                            cells.add(new int[] { i, k, j });
                    }
                }
            }
            return cells;
        }

        private void placeNests(List<Room> rooms)
        {
            int nests = 0;
            for (var room : rooms)
            {
                if (nests >= NESTS)
                    return;
                var floors = floorCells(room);
                if (floors.isEmpty())
                    continue;
                int[] cell = floors.get(random.nextInt(floors.size()));
                placed.add(new Placement(DaedalusMob.BARNACLE_NEST, cell[0], cell[1], cell[2], groups++, ANYWHERE, ANYWHERE, ANYWHERE, random.nextLong()));
                nests++;
            }
        }

        /**
         * @return how many mobs the group holds
         */
        private int addGroup(DaedalusMob mob, int i, int k, int j, int garrison)
        {
            int group = groups++;
            int size = mob == DaedalusMob.EYE_MAW ? mob.groupSize - 1 + random.nextInt(3) : mob.groupSize;
            for (int member = 0; member < size; member++)
                add(new Placement(mob, i, k, j, group, ANYWHERE, ANYWHERE, ANYWHERE, random.nextLong(), garrison, null));
            return size;
        }

        private void add(Placement placement)
        {
            placed.add(placement);
            mobs++;
            if (roster.isFamily(placement.mob()))
                familyMobs++;
        }

        private double share()
        {
            return mobs == 0 ? 0 : familyMobs / (double) mobs;
        }

        private double distanceToLanding(int i, int k, int j)
        {
            return DaedalusMobPlan.distanceToLanding(plan, i, k, j);
        }

        private static int centreI(Room room)
        {
            return (room.minI() + room.maxI()) / 2;
        }

        private static int centreJ(Room room)
        {
            return (room.minJ() + room.maxJ()) / 2;
        }
    }
}
