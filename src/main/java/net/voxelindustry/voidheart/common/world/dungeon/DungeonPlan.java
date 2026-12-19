package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;
import net.voxelindustry.voidheart.common.world.dungeon.rooms.DepthsRooms;
import net.voxelindustry.voidheart.common.world.dungeon.rooms.DungeonKit;
import net.voxelindustry.voidheart.common.world.dungeon.rooms.RoomCanvas;
import net.voxelindustry.voidheart.common.world.dungeon.rooms.RoomKind;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;
import static net.voxelindustry.voidheart.common.world.dungeon.DungeonSize.CELL;
import static net.voxelindustry.voidheart.common.world.dungeon.DungeonSize.plane;

/**
 * Everything a dungeon holds, as a pure function of its blueprint. Rooms are drawn on their own, warped and stamped over rock, then the void
 * mangles the result. Cells on the way between doors are protected from all of it, which keeps every room reachable.
 */
public final class DungeonPlan
{
    public static final int SHELL = 2;

    private static final int STAMP_AIR = 0;
    private static final int STAMP_SOLID = 1;
    private static final int STAMP_WALKWAY = 2;
    private static final double WARP_FLOATING = 2.0;
    private static final double WARP_BURIED = 1.3;
    private static final double WARP_SCALE = 34;
    private static final double WARP_FADE_DISTANCE = 7;
    private static final double[] WARP_STRENGTHS = { 0, 0.5, 1, 1, 1.5 };
    private static final int FILL_LIGHT_SPACING = 7;
    private static final int RETURN_RIFT_DISTANCE = 2;
    private static final int CAVITY_LIGHT_SPACING = 9;
    private static final int LIGHT_EVERY_CELLS = 3;
    private static final double ENCLOSED_BRIDGE_CHANCE = 0.25;
    private static final int[] FRAGMENTS = { 2, 5, 14 };
    private static final int[] CRYSTAL_CLUSTERS = { 9, 28, 85 };
    private static final int[] CHESTS = { 1, 3, 8 };
    private static final double MEMORIAM_SHARE = 0.12;
    private static final double VEIN_SCALE = 30;
    private static final double VEIN_WIDTH = 0.022;
    private static final double BURIED_ROCK_LIMIT = 0.75;
    private static final double BURIED_CAVERNOUS_ROCK_LIMIT = 0.42;
    // The reliquary's rock is nearly whole: what is open in it was built or split open by its geodes
    private static final double BURIED_SEALED_ROCK_LIMIT = 1.15;
    private static final double FLOATING_MASS_LIMIT = 0.78;
    private static final double FLOATING_SEAMOUNT_LIMIT = 0.5;
    private static final int TUNNEL_BITE_ONE_IN = 2;
    // Glass floors are rarer than rock, so a nest looks longer for one
    private static final int GLASS_NEST_ATTEMPTS = 160;
    private static final long ELITE_SALT = 0x5E1E7EL;
    // A Windward Monastery's pillars: a cap as wide as the terrace, narrowing a block every few down to a waist, a talus spreading at the foot
    private static final int PILLAR_CAP = 3;
    private static final int PILLAR_TAPER = 3;
    private static final double PILLAR_WAIST = 0.55;
    private static final int PILLAR_TALUS = 8;
    private static final int PILLAR_SHEER_ONE_IN = 4;
    // Most of a monastery's roofs and domes still stand
    private static final int MONASTERY_ROOF_COLLAPSE_ONE_IN = 4;
    // A share of a monastery's ways are covered galleries and stairwells, whitewashed and windowed, the rest open timber bridges and flights
    private static final double MONASTERY_COVERED_CHANCE = 0.4;
    private static final long REINFORCEMENT_SALT = 0x2E1F0BCEL;

    private final DungeonBlueprint blueprint;
    private final RandomSource random;
    private final int edge;
    private final DungeonGrid grid;
    private final BitSet safe;
    private final BitSet walkwayFloors;
    private final DungeonPlanner layout;
    private final List<DungeonTemplate.Placement> templates = new ArrayList<>();
    private final List<int[]> chests = new ArrayList<>();
    private final List<DungeonMobTable.Placement> mobs = new ArrayList<>();
    private final List<int[]> treants;
    private final List<RimeHazards.Effigy> effigies;
    private final List<MonasteryHazards.Yoke> yokes;
    private final List<SaltPitsHazards.Pocket> firedamp;
    private final List<int[]> chandeliers;
    private final List<int[]> presses;
    private final List<PalaceHazards.Trap> traps;
    private final List<PalaceHazards.GatedRoom> gatedRooms;
    private final CathedralHazards.Laid cathedral;
    private final TempleHazards.Laid temple;
    private final ForestHazards.Laid forest;
    private final MycosisHazards.Laid mycosis;
    private final Map<Integer, List<DungeonMobTable.Placement>> reinforcements = new ConcurrentHashMap<>();
    private final SimplexNoise warpX;
    private final SimplexNoise warpY;
    private final SimplexNoise warpZ;
    private int[] entry;
    private int[] returnRift;

    private DungeonPlan(DungeonBlueprint blueprint)
    {
        this.blueprint = blueprint;
        random = RandomSource.create(blueprint.seed());
        edge = blueprint.size().edge();
        grid = new DungeonGrid(edge, edge, edge);
        safe = new BitSet(edge * edge * edge);
        walkwayFloors = new BitSet(edge * edge * edge);
        warpX = new SimplexNoise(random);
        warpY = new SimplexNoise(random);
        warpZ = new SimplexNoise(random);

        layout = new DungeonPlanner(blueprint, random);

        fillRock();
        layout.rooms.forEach(this::stampUnderRoomRock);
        layout.rooms.forEach(this::stampRoom);
        layout.flats.values().forEach(this::stampCorridor);
        layout.stairs.forEach(this::stampStair);
        layout.rooms.forEach(this::stampDoorFrames);
        scatterFragments();
        layout.rooms.forEach(this::erode);
        growVeins();
        settleEntry();
        growCrystals();
        placeChests();
        // Grown before the hazards and mobs, which then keep clear of it as of any other growth
        if (DungeonWeeds.growthOf(blueprint.theme()) != null)
            new DungeonWeeds(blueprint, grid, layout.rooms.stream().filter(room -> room != layout.entry).toList(), this::isSafe, entry).grow();
        if (isNatural())
            new DepthsReef(blueprint, grid, layout.rooms, this::isSafe, entry, random).grow();
        if (blueprint.theme() == DungeonTheme.RIME)
            new RimeFrost(grid, layout.rooms, this::isSafe, entry, random).grow();
        if (isGlassed())
            new GlassedDunes(blueprint, grid, layout.rooms, this::isSafe, entry, random).grow();
        if (blueprint.theme() == DungeonTheme.GEODE)
            new GeodeGrowth(blueprint, grid, layout.rooms, layout.flats.values(), this::isSafe, entry).grow();
        // Before the nests, gas, mobs and hazards take the air, so a lamp's new chain is in their way as any other block
        LanternSupport.settle(grid, LanternSupport.CHAIN_REACH, this::isSafe);
        placeNests();
        spreadFillLight();
        firedamp = isSaltPits()
                   ? new SaltPitsHazards(blueprint, grid, layout.rooms, layout.entry, this::isSafe, entry).lay()
                   : List.of();
        sealShell();
        placeMobs();
        if (isGlassed())
        {
            GlassedDunes.burrowCrabs(grid, mobs, this::isSafe);
            GlassedDunes.standSandclads(blueprint, grid, layout.rooms.stream().filter(room -> room != layout.entry).toList(), entry, mobs);
        }
        treants = new TreantTrunks(blueprint, grid, layout.rooms.stream().filter(room -> room != layout.entry).toList(), this::isSafe, entry, mobs).grow();
        chandeliers = blueprint.theme() == DungeonTheme.THEATRE
                      ? new TheatreHazards(blueprint, grid, layout.rooms.stream().filter(room -> room != layout.entry).toList(), this::isSafe, entry, mobs).hang()
                      : List.of();
        presses = blueprint.theme() == DungeonTheme.FOUNDRY
                  ? new FoundryHazards(blueprint, grid, layout.rooms.stream().filter(room -> room != layout.entry).toList(), this::isSafe, entry, mobs).build()
                  : List.of();
        effigies = blueprint.theme() == DungeonTheme.RIME
                   ? new RimeHazards(blueprint, grid, layout.rooms.stream().filter(room -> room != layout.entry).toList(), this::isSafe, entry, mobs).lay()
                   : List.of();
        if (blueprint.theme() == DungeonTheme.PALACE)
        {
            var palace = new PalaceHazards(blueprint, grid, layout.rooms.stream().filter(room -> room != layout.entry).toList(), this::isSafe,
                    (x, y, z) -> grid.isInside(x, y, z) && walkwayFloors.get(index(x, y, z)), entry, mobs, chests);
            traps = palace.lay();
            gatedRooms = palace.gatedRooms();
        }
        else
        {
            traps = List.of();
            gatedRooms = List.of();
        }
        cathedral = blueprint.theme() == DungeonTheme.CATHEDRAL
                    ? new CathedralHazards(blueprint, grid, layout.rooms.stream().filter(room -> room != layout.entry).toList(), this::isSafe, entry, mobs).lay()
                    : CathedralHazards.Laid.NONE;
        temple = blueprint.theme() == DungeonTheme.TEMPLE
                 ? new TempleHazards(blueprint, grid, layout.rooms.stream().filter(room -> room != layout.entry).toList(), this::isSafe,
                                     (x, y, z) -> grid.isInside(x, y, z) && walkwayFloors.get(index(x, y, z)), entry, mobs).lay()
                 : TempleHazards.Laid.NONE;
        forest = blueprint.theme() == DungeonTheme.FOREST
                 ? new ForestHazards(blueprint, grid, layout.rooms.stream().filter(room -> room != layout.entry).toList(), entry, mobs).lay()
                 : ForestHazards.Laid.NONE;
        mycosis = blueprint.theme() == DungeonTheme.MYCOSIS
                  ? new MycosisHazards(blueprint, grid, layout.rooms.stream().filter(room -> room != layout.entry).toList(), this::isSafe, entry, mobs).lay()
                  : MycosisHazards.Laid.NONE;
        yokes = isMonastery()
                ? new MonasteryHazards(blueprint, grid, layout.rooms.stream().filter(room -> room != layout.entry).toList(), this::isSafe, entry, mobs).lay()
                : List.of();
        if (isSaltPits())
            SaltPitsHazards.standPenitents(blueprint, grid, firedamp, mobs);
        if (blueprint.theme() == DungeonTheme.GEODE)
            GeodeGrowth.standPeacocks(blueprint, grid, layout.rooms.stream().filter(room -> room != layout.entry).toList(), entry, mobs);
        if (blueprint.theme() == DungeonTheme.THEATRE)
            TheatreHazards.standUnderstudies(blueprint, grid, layout.rooms.stream().filter(room -> room != layout.entry).toList(), entry, mobs);
        if (blueprint.theme() == DungeonTheme.CATHEDRAL)
            CathedralHazards.standCantors(blueprint, grid, layout.rooms.stream().filter(room -> room != layout.entry).toList(), entry, mobs);
        if (blueprint.theme() == DungeonTheme.TEMPLE)
            TempleHazards.standUndertows(blueprint, grid, layout.rooms.stream().filter(room -> room != layout.entry).toList(), entry, mobs, temple);
        if (blueprint.theme() == DungeonTheme.MYCOSIS)
            MycosisHazards.standCapMothers(blueprint, grid, layout.rooms.stream().filter(room -> room != layout.entry).toList(), entry, mobs, mycosis);
        if (isNatural())
            DepthsReef.standColonies(blueprint, grid, layout.rooms.stream().filter(room -> room != layout.entry).toList(), entry, mobs);
        if (isMonastery())
            MonasteryHazards.standLammergeiers(blueprint, grid, layout.rooms.stream().filter(room -> room != layout.entry).toList(), entry, mobs, yokes);
        // Again once nothing more is carved, chaining nothing new through the air they have claimed
        LanternSupport.settle(grid, 0);
        // Elites draw from a random of their own so that choosing them leaves the rest of the plan as it was
        DungeonElites.assign(mobs, blueprint.difficulty(), RandomSource.create(blueprint.seed() ^ ELITE_SALT));
    }

    /**
     * The mobs a newcomer brings into a dungeon not yet cleared: a share of its base count spread over the rooms as the first ones were,
     * never where players arrive, with elites in the same share. Each wave is its own, so a fourth player brings different mobs than a second.
     */
    public List<DungeonMobTable.Placement> reinforcements(int wave)
    {
        return reinforcements.computeIfAbsent(wave, this::planReinforcements);
    }

    private List<DungeonMobTable.Placement> planReinforcements(int wave)
    {
        var placed = new ArrayList<DungeonMobTable.Placement>();
        var waveRandom = RandomSource.create(blueprint.seed() * 31 + wave * REINFORCEMENT_SALT);
        int budget = (int) Math.round(DungeonMobTable.budget(blueprint.size(), blueprint.difficulty()) * DungeonBalance.REINFORCEMENT_SHARE);
        new DungeonMobPlacer(blueprint, grid, waveRandom, placed, entry).place(layout.rooms, layout.entry, layout.flats.values(), budget, false);
        DungeonElites.assign(placed, blueprint.difficulty(), waveRandom);
        return List.copyOf(placed);
    }

    public static DungeonPlan generate(DungeonBlueprint blueprint)
    {
        return new DungeonPlan(blueprint);
    }

    public DungeonBlueprint blueprint()
    {
        return blueprint;
    }

    public DungeonGrid grid()
    {
        return grid;
    }

    public List<DungeonRoom> rooms()
    {
        return layout.rooms;
    }

    /**
     * Where each corridor flight's top step lies, across its width, level with the floor it climbs to.
     */
    public List<StairTop> stairTops()
    {
        var tops = new ArrayList<StairTop>();
        for (var stair : layout.stairs)
        {
            var up = stair.ascending();
            boolean alongX = up.getAxis() == Direction.Axis.X;
            int along = up.getAxisDirection() == Direction.AxisDirection.POSITIVE ? CELL : 0;
            for (int lateral = 1; lateral < CELL; lateral++)
                tops.add(new StairTop(plane(stair.i()) + (alongX ? along : lateral), plane(stair.j()) + CELL, plane(stair.k()) + (alongX ? lateral : along), up));
        }
        return tops;
    }

    public record StairTop(int x, int y, int z, Direction up)
    {
    }

    public List<DungeonTemplate.Placement> templates()
    {
        return templates;
    }

    public List<int[]> chests()
    {
        return chests;
    }

    /**
     * How many carving fragments the chest at these grid coordinates holds: the dungeon's fixed count, dealt round its own chests in the order they were placed.
     */
    public int fragmentsAt(int x, int y, int z)
    {
        int total = DungeonBalance.carvingFragments(blueprint.size(), blueprint.difficulty());
        int count = chests.size();
        for (int i = 0; i < count; i++)
        {
            var chest = chests.get(i);
            if (chest[0] == x && chest[1] == y && chest[2] == z)
                return total / count + (i < total % count ? 1 : 0);
        }
        return 0;
    }

    /**
     * Where each Treant waits in the foot of its trunk.
     */
    public List<int[]> treants()
    {
        return treants;
    }

    /**
     * Where each of a Grand Theatre's chandeliers hangs, as its hub's x, y and z.
     */
    public List<int[]> chandeliers()
    {
        return chandeliers;
    }

    /**
     * Where each of a Foundry's drop presses hangs, as its housing's x, y and z.
     */
    public List<int[]> presses()
    {
        return presses;
    }

    /**
     * The mobs frozen into a Rime Bastion's walls, each at its effigy's lower half. They are not among {@link #mobs()}.
     */
    public List<RimeHazards.Effigy> effigies()
    {
        return effigies;
    }

    /**
     * The bell yokes keeping a Windward Monastery's terrace winds, each with the way its wind blows.
     */
    public List<MonasteryHazards.Yoke> yokes()
    {
        return yokes;
    }

    public DungeonMob effigyAt(int x, int y, int z)
    {
        for (var effigy : effigies)
        {
            if (effigy.x() == x && effigy.y() == y && effigy.z() == z)
                return effigy.mob();
        }
        return null;
    }

    /**
     * Each of a Cathedral's censers, as its anchor's x, y and z and the ordinal of the way it swings.
     */
    public List<int[]> censers()
    {
        return cathedral.censers();
    }

    /**
     * Each of a Cathedral's broken lancets, as its x, y and z and the ordinal of the way it faces into its room.
     */
    public List<int[]> brokenLancets()
    {
        return cathedral.lancets();
    }

    /**
     * Each of a Cathedral's votive racks, as its x, y and z.
     */
    public List<int[]> votiveRacks()
    {
        return cathedral.racks();
    }

    /**
     * A Void Temple's watching monoliths, breathing veins and phasing masonry.
     */
    public TempleHazards.Laid templeHazards()
    {
        return temple;
    }

    /**
     * Each spring under a Corrupted Forest pool that floods, as its x, y and z.
     */
    public List<int[]> tideSprings()
    {
        return forest.springs();
    }

    /**
     * Each of a Corrupted Forest's snare roots, as its x, y and z.
     */
    public List<int[]> snareRoots()
    {
        return forest.snares();
    }

    /**
     * A Mycosis Hell's spore puffballs and ember mycelium.
     */
    public MycosisHazards.Laid mycosisHazards()
    {
        return mycosis;
    }

    /** A Palace's trapped rooms, which its Seneschals walk and seal. */
    public List<PalaceHazards.GatedRoom> gatedRooms()
    {
        return gatedRooms;
    }

    /**
     * A Palace's trap tiles, under its floors and its trapped coffers, each with the housings over its room's doorways that it drops.
     */
    public List<PalaceHazards.Trap> traps()
    {
        return traps;
    }

    /**
     * @return the grid coordinates of the housings the trap tile at these grid coordinates drops, or none if it is no trap tile
     */
    public List<int[]> trapAt(int x, int y, int z)
    {
        for (var trap : traps)
        {
            if (trap.x() == x && trap.y() == y && trap.z() == z)
                return trap.housings();
        }
        return List.of();
    }

    /**
     * The Salt Pits' firedamp pockets, each held by the seep in its floor.
     */
    public List<SaltPitsHazards.Pocket> firedamp()
    {
        return firedamp;
    }

    /**
     * The cells of the pocket whose seep lies here, local to the dungeon's corner, or null.
     */
    public List<int[]> firedampAt(int x, int y, int z)
    {
        for (var pocket : firedamp)
        {
            if (pocket.x() == x && pocket.y() == y && pocket.z() == z)
                return pocket.cells();
        }
        return null;
    }

    public List<DungeonMobTable.Placement> mobs()
    {
        return mobs;
    }

    /**
     * Where players arrive: x, y, z of the air cell they stand in, local to the dungeon's corner.
     */
    public int[] entry()
    {
        return entry;
    }

    DungeonPlanner layout()
    {
        return layout;
    }

    /**
     * Where the way back floats: x, y, z of its cell, local to the dungeon's corner.
     */
    public int[] returnRift()
    {
        return returnRift;
    }

    public DungeonRoom entryRoom()
    {
        return layout.entry;
    }

    /**
     * Every block a hazard stands on, springs from or drops, local to the dungeon's corner, for what must keep clear of them all.
     */
    public List<int[]> hazardPoints()
    {
        var points = new ArrayList<int[]>();
        points.addAll(treants);
        points.addAll(chandeliers);
        points.addAll(presses);
        points.addAll(censers());
        points.addAll(brokenLancets());
        points.addAll(votiveRacks());
        points.addAll(tideSprings());
        points.addAll(snareRoots());
        effigies.forEach(effigy -> points.add(new int[] { effigy.x(), effigy.y(), effigy.z() }));
        yokes.forEach(yoke -> points.add(new int[] { yoke.x(), yoke.y(), yoke.z() }));
        for (var trap : traps)
        {
            points.add(new int[] { trap.x(), trap.y(), trap.z() });
            points.addAll(trap.housings());
        }
        for (var pocket : firedamp)
        {
            points.add(new int[] { pocket.x(), pocket.y(), pocket.z() });
            points.addAll(pocket.cells());
        }
        var temple = templeHazards();
        points.addAll(temple.monoliths());
        points.addAll(temple.veins());
        points.addAll(temple.tiles());
        var mycosis = mycosisHazards();
        points.addAll(mycosis.puffballs());
        points.addAll(mycosis.embers());
        return points;
    }

    /**
     * Rock with life in it rather than a building: corridors are tunnels, and nothing stands on columns or bridges.
     */
    private boolean isNatural()
    {
        return blueprint.theme() == DungeonTheme.DEPTHS;
    }

    private boolean isGlassed()
    {
        return blueprint.theme() == DungeonTheme.GLASSED;
    }

    private boolean isMonastery()
    {
        return blueprint.theme() == DungeonTheme.MONASTERY;
    }

    /**
     * A mine: corridors are tunnels through the pit rock between the salt halls, held up by timber sets.
     */
    private boolean isSaltPits()
    {
        return blueprint.theme() == DungeonTheme.SALT_PITS;
    }

    private DungeonMaterial built(DungeonMaterial material)
    {
        return isNatural() ? ROCK_NATIVE : material;
    }

    private int index(int x, int y, int z)
    {
        return (y * edge + z) * edge + x;
    }

    private boolean isSafe(int x, int y, int z)
    {
        return safe.get(index(x, y, z));
    }

    private void markSafe(int x, int y, int z)
    {
        if (grid.isInside(x, y, z))
            safe.set(index(x, y, z));
    }

    private void setUnlessSafe(int x, int y, int z, DungeonMaterial material)
    {
        if (isInner(x, y, z) && !isSafe(x, y, z))
            grid.set(x, y, z, material);
    }

    /**
     * The floor of a room above can sag into a corridor, and must stay when the corridor is carved.
     * A pool dug that deep keeps its top layer of water over a new bottom, at the cost of a block of headroom.
     */
    private void carveCorridor(int x, int y, int z, boolean topLayer)
    {
        if (walkwayFloors.get(index(x, y, z)))
            return;

        boolean underWater = topLayer && grid.material(x, y + 1, z) == FLUID;
        grid.set(x, y, z, underWater ? POOL_BED : AIR);
    }

    private boolean isInner(int x, int y, int z)
    {
        return x >= SHELL && y >= SHELL && z >= SHELL && x < edge - SHELL && y < edge - SHELL && z < edge - SHELL;
    }

    private void fillRock()
    {
        var large = new SimplexNoise(random);
        var fine = new SimplexNoise(random);
        double scale = Math.sqrt(edge / 64.0);
        for (int y = SHELL; y < edge - SHELL; y++)
        {
            for (int z = SHELL; z < edge - SHELL; z++)
            {
                for (int x = SHELL; x < edge - SHELL; x++)
                {
                    double low = large.get(x / 16.0, y / 16.0, z / 16.0);
                    double detail = fine.get(x / 6.0, y / 6.0, z / 6.0);
                    // A mine is dug, never found: no caverns open in the rock between its workings
                    boolean rock = isSaltPits()
                                   || (blueprint.isBuried()
                                       ? low + detail * 0.4 < buriedRockLimit()
                                       : isCrust(x, y, z, low, detail, scale));
                    if (rock)
                        grid.set(x, y, z, ROCK);
                }
            }
        }
    }

    private double buriedRockLimit()
    {
        if (isNatural())
            return BURIED_CAVERNOUS_ROCK_LIMIT;
        return blueprint.theme() == DungeonTheme.GEODE ? BURIED_SEALED_ROCK_LIMIT : BURIED_ROCK_LIMIT;
    }

    private boolean isCrust(int x, int y, int z, double low, double detail, double scale)
    {
        double thickness = (low * 0.5 + 0.5 + detail * 0.2) * scale;
        int fromWall = Math.min(Math.min(x, edge - 1 - x), Math.min(z, edge - 1 - z)) - SHELL;
        int fromFloor = y - SHELL;
        int fromCeiling = edge - 1 - SHELL - y;
        // Pillars stand in open cloud: only a thin floor far below catches what falls between them
        if (isMonastery())
            return fromFloor < 1 + thickness;
        return fromFloor < 3 + thickness * 5
               || fromCeiling < 1 + thickness * 7
               || fromWall < 1 + thickness * 6
               || low > (isNatural() ? FLOATING_SEAMOUNT_LIMIT : FLOATING_MASS_LIMIT) && detail > -0.2;
    }

    /**
     * Each ruin keeps a piece of the ground it was torn from: an inverted hill when floating, a collar of native rock when buried.
     */
    private void stampUnderRoomRock(DungeonRoom room)
    {
        if (blueprint.isBuried())
        {
            stampNativeCollar(room);
            return;
        }
        if (isMonastery())
        {
            stampPillar(room);
            return;
        }

        boolean onPilotis = hasPilotis(room);
        int plate = onPilotis ? room.minY() - CELL : room.minY();
        var noise = new SimplexNoise(random);
        for (int z = room.minZ(); z <= room.maxZ(); z++)
        {
            for (int x = room.minX(); x <= room.maxX(); x++)
            {
                if (onPilotis)
                    stampPiloti(room, x, z, plate);

                int fromEdge = Math.min(Math.min(x - room.minX(), room.maxX() - x), Math.min(z - room.minZ(), room.maxZ() - z));
                double depth = Math.min(fromEdge * 0.9, 18) * (0.65 + 0.35 * noise.get(x / 7.0, z / 7.0));
                for (int down = 1; down <= depth + 1; down++)
                {
                    int y = plate - down;
                    if (isInner(x, y, z))
                        grid.set(x, y, z, down <= 3 ? ROCK_NATIVE : ROCK);
                }
            }
        }
    }

    /**
     * Built rooms stand on columns over a plate of their own, the way the keep floats in massive_pocket.
     */
    private boolean hasPilotis(DungeonRoom room)
    {
        return room.kind.template() == null && room.j0 > 0 && blueprint.theme() != DungeonTheme.FOREST && blueprint.theme() != DungeonTheme.MYCOSIS && !isNatural()
               && !isMonastery();
    }

    private void stampPiloti(DungeonRoom room, int x, int z, int plate)
    {
        if (!isInner(x, plate, z))
            return;

        grid.set(x, plate, z, x % CELL == 0 || z % CELL == 0 ? FLOOR_TRIM : FLOOR);
        if ((x - room.minX()) % (CELL * 2) == 0 && (z - room.minZ()) % (CELL * 2) == 0)
        {
            for (int y = plate + 1; y < room.minY(); y++)
                grid.set(x, y, z, COLUMN, Direction.UP);
        }
    }

    /**
     * A pillar of rock under the room down to the floor of the cube. Under a cap as wide as the terrace it narrows to a waist, so the pillars stand apart
     * in the cloud, then spreads into a talus at its foot. A side in a few is left sheer, dropping straight from the terrace's edge.
     */
    private void stampPillar(DungeonRoom room)
    {
        boolean[] sheer = new boolean[4];
        for (int side = 0; side < 4; side++)
            sheer[side] = random.nextInt(PILLAR_SHEER_ONE_IN) == 0;
        var noise = new SimplexNoise(random);
        int top = room.minY() - 1;
        int narrowest = Math.min(room.maxX() - room.minX(), room.maxZ() - room.minZ()) / 2;
        int waist = Math.max(1, (int) (narrowest * PILLAR_WAIST));
        for (int y = top; y >= SHELL; y--)
        {
            int depth = top - y;
            int inset = depth < PILLAR_CAP ? 0 : Math.min(waist, 1 + (depth - PILLAR_CAP) / PILLAR_TAPER);
            int talus = Math.max(0, PILLAR_TALUS - (y - SHELL)) / 2;
            int west = (sheer[0] ? 0 : inset) - talus;
            int east = (sheer[1] ? 0 : inset) - talus;
            int north = (sheer[2] ? 0 : inset) - talus;
            int south = (sheer[3] ? 0 : inset) - talus;
            for (int z = room.minZ() + Math.min(0, north) - 1; z <= room.maxZ() - Math.min(0, south) + 1; z++)
            {
                for (int x = room.minX() + Math.min(0, west) - 1; x <= room.maxX() - Math.min(0, east) + 1; x++)
                {
                    if (!isInner(x, y, z) || !grid.material(x, y, z).isOpen())
                        continue;
                    // Weathered: under its cap the face wanders a block in and out
                    int wander = depth < PILLAR_CAP ? 0 : (int) Math.round(noise.get(x / 5.0, y / 7.0, z / 5.0) * 1.3);
                    int across = Math.min(x - (room.minX() + west), room.maxX() - east - x) + wander;
                    int along = Math.min(z - (room.minZ() + north), room.maxZ() - south - z) + wander;
                    if (across < 0 || along < 0 || depth >= PILLAR_CAP && across + along < 1)
                        continue;
                    grid.set(x, y, z, ROCK);
                }
            }
        }
    }

    private void stampNativeCollar(DungeonRoom room)
    {
        int reach = 3 + random.nextInt(3);
        for (int y = room.minY() - reach; y <= room.maxY() + reach; y++)
        {
            for (int z = room.minZ() - reach; z <= room.maxZ() + reach; z++)
            {
                for (int x = room.minX() - reach; x <= room.maxX() + reach; x++)
                {
                    if (grid.material(x, y, z) == ROCK && random.nextInt(4) != 0)
                        grid.set(x, y, z, ROCK_NATIVE);
                }
            }
        }
    }

    private void stampRoom(DungeonRoom room)
    {
        var canvas = new RoomCanvas(room.maxX() - room.minX(), room.maxY() - room.minY(), room.maxZ() - room.minZ(), RandomSource.create(random.nextLong()), blueprint, false);
        canvas.underTaken = (x0, z0, x1, z1) -> isTakenUnder(room, x0, z0, x1, z1);
        room.kind.builder().accept(canvas);

        for (var door : room.doors)
        {
            int doorX = door.x() - room.minX();
            int doorZ = door.z() - room.minZ();
            if (room.kind.isLeaf())
                canvas.carveDoorway(doorX, doorZ, door.into());
            else
                canvas.carveWalkway(doorX, doorZ);
        }
        if (room == layout.entry)
            canvas.carveWalkway(canvas.w / 2, canvas.d / 2);
        canvas.finish();
        if (blueprint.theme() == DungeonTheme.FOREST)
            canvas.ensurePool();

        canvas.templates.forEach(placement -> templates.add(new DungeonTemplate.Placement(placement.template(),
                room.minX() + placement.x(), room.minY() + placement.y(), room.minZ() + placement.z())));

        stampWarped(canvas, room);
    }

    /**
     * Every doorway is framed: posts of the theme's stone under a lintel of its metal, which reads as a gate even where the walls have gone.
     */
    private void stampDoorFrames(DungeonRoom room)
    {
        if (DepthsRooms.isCave(room.kind.name()))
            return;

        for (var door : room.doors)
        {
            for (int lateral = -2; lateral <= 2; lateral++)
            {
                int x = door.x() + (door.into().getAxis() == Direction.Axis.Z ? lateral : 0);
                int z = door.z() + (door.into().getAxis() == Direction.Axis.X ? lateral : 0);
                if (Math.abs(lateral) == 2)
                {
                    for (int y = 1; y < CELL; y++)
                        setUnlessSafe(x, door.y() + y, z, WALL_TRIM);
                }
                setUnlessSafe(x, door.y() + CELL, z, Math.abs(lateral) == 2 ? WALL_TRIM : METAL_CUT);
            }
        }
    }

    private void stampWarped(RoomCanvas canvas, DungeonRoom room)
    {
        // The pits' halls are cut true into the salt
        boolean rigid = canvas.rigid || room.kind.template() != null || canvas.h <= CELL || isSaltPits();
        double amplitude = rigid ? 0 : (blueprint.isBuried() ? WARP_BURIED : WARP_FLOATING) * WARP_STRENGTHS[random.nextInt(WARP_STRENGTHS.length)];
        double[][] fade = warpFade(canvas);
        int rawHeight = canvas.h + 1 + RoomCanvas.BELOW;

        // Air first so that displaced solids never leave holes in walls, then walkways last so that displaced solids never block them
        for (int pass = STAMP_AIR; pass <= STAMP_WALKWAY; pass++)
        {
            for (int rawY = 0; rawY < rawHeight; rawY++)
            {
                int y = rawY - RoomCanvas.BELOW;
                int worldY = room.minY() + y;
                for (int z = 0; z <= canvas.d; z++)
                {
                    int worldZ = room.minZ() + z;
                    for (int x = 0; x <= canvas.w; x++)
                    {
                        short cell = canvas.rawCell(x, rawY, z);
                        var material = DungeonCell.material(cell);
                        if (material == UNSET || pass != stampPass(canvas, x, y, z, material))
                            continue;

                        int worldX = room.minX() + x;
                        double strength = amplitude * fade[x][z];
                        // Walkways only ever move up and down, since any sideways shear could open a gap in them
                        boolean shears = pass != STAMP_WALKWAY;
                        int targetX = worldX + (shears ? (int) Math.round(strength * warpX.get(worldY / WARP_SCALE, worldZ / WARP_SCALE)) : 0);
                        int shiftY = (int) Math.round(strength * warpY.get(worldX / WARP_SCALE, worldZ / WARP_SCALE));
                        // Corridors run a cell away from a room's floor: more than a block of sag would close their headroom
                        int targetY = worldY + (shears ? shiftY : Math.clamp(shiftY, -1, 1));
                        int targetZ = worldZ + (shears ? (int) Math.round(strength * warpZ.get(worldY / WARP_SCALE, worldX / WARP_SCALE)) : 0);
                        if (!isInner(targetX, targetY, targetZ) || pass != STAMP_WALKWAY && isSafe(targetX, targetY, targetZ))
                            continue;

                        grid.setCell(targetX, targetY, targetZ, cell);
                        if (pass == STAMP_WALKWAY && y == 0)
                            walkwayFloors.set(index(targetX, targetY, targetZ));
                        if (pass == STAMP_WALKWAY || canvas.isKept(x, y, z) || material == FLUID || material == POOL_BED)
                            markSafe(targetX, targetY, targetZ);
                        if (material == FLUID)
                            protectAround(targetX, targetY, targetZ);
                    }
                }
            }
        }
    }

    private static int stampPass(RoomCanvas canvas, int x, int y, int z, DungeonMaterial material)
    {
        if (canvas.isWalkway(x, y, z))
            return STAMP_WALKWAY;
        return material == AIR ? STAMP_AIR : STAMP_SOLID;
    }

    private void protectAround(int x, int y, int z)
    {
        for (var side : Direction.values())
        {
            if (side != Direction.UP)
                markSafe(x + side.getStepX(), y + side.getStepY(), z + side.getStepZ());
        }
    }

    private double[][] warpFade(RoomCanvas canvas)
    {
        double[][] fade = new double[canvas.w + 1][canvas.d + 1];
        for (int x = 0; x <= canvas.w; x++)
        {
            for (int z = 0; z <= canvas.d; z++)
            {
                double strength = 1;
                for (var spot : canvas.calmSpots)
                {
                    double distance = Math.max(0, Math.hypot(x - spot[0], z - spot[1]) - spot[2]);
                    strength = Math.min(strength, Math.min(1, distance / WARP_FADE_DISTANCE));
                }
                fade[x][z] = strength;
            }
        }
        return fade;
    }

    /**
     * Whether a corridor or stair runs through the cell under a room's floor anywhere near this box, given in the room's own blocks. Corridors are
     * stamped after rooms and carve whatever stands in their way, so anything cut into that cell would be cut through.
     */
    private boolean isTakenUnder(DungeonRoom room, int x0, int z0, int x1, int z1)
    {
        int j = room.j0 - 1;
        // A cell's walls and a flight's ends lie on its bounding planes, shared with its neighbours
        int i0 = room.i0 + Math.floorDiv(x0 - 1, CELL);
        int i1 = room.i0 + Math.floorDiv(x1 + 1, CELL);
        int k0 = room.k0 + Math.floorDiv(z0 - 1, CELL);
        int k1 = room.k0 + Math.floorDiv(z1 + 1, CELL);
        for (var flat : layout.flats.values())
        {
            if (flat.j == j && flat.i >= i0 && flat.i <= i1 && flat.k >= k0 && flat.k <= k1)
                return true;
        }
        for (var stair : layout.stairs)
        {
            // A flight rises through the cell above its own
            if ((stair.j() == j || stair.j() == j - 1) && stair.i() >= i0 && stair.i() <= i1 && stair.k() >= k0 && stair.k() <= k1)
                return true;
        }
        return false;
    }

    private void stampCorridor(DungeonPlanner.Flat flat)
    {
        int x0 = plane(flat.i);
        int y0 = plane(flat.j);
        int z0 = plane(flat.k);
        boolean enclosed = isMonastery()
                ? random.nextDouble() < MONASTERY_COVERED_CHANCE
                : blueprint.isBuried() || isNatural() || random.nextDouble() < ENCLOSED_BRIDGE_CHANCE;

        for (int z = z0; z <= z0 + CELL; z++)
        {
            for (int x = x0; x <= x0 + CELL; x++)
            {
                boolean gridLine = x == x0 || x == x0 + CELL || z == z0 || z == z0 + CELL;
                if (!isSafe(x, y0, z))
                    grid.set(x, y0, z, isMonastery() ? (gridLine ? FRAME : PLANKS) : gridLine ? FLOOR_TRIM : FLOOR);
                // A covered gallery wears the tiled roof of the buildings it joins, where nothing stands on its ceiling, such as a room's floor
                boolean underSky = grid.material(x, y0 + CELL, z).isOpen();
                if (enclosed)
                    setUnlessSafe(x, y0 + CELL, z, isSaltPits() ? ROCK : built(CEILING));
                if (enclosed && isMonastery() && underSky)
                    setUnlessSafe(x, y0 + CELL + 1, z, ROOF_SLAB);
            }
        }

        for (var side : Direction.Plane.HORIZONTAL)
        {
            if (flat.openings.contains(side))
                continue;

            for (int along = 0; along <= CELL; along++)
            {
                int x = side.getAxis() == Direction.Axis.X ? (side == Direction.EAST ? x0 + CELL : x0) : x0 + along;
                int z = side.getAxis() == Direction.Axis.Z ? (side == Direction.SOUTH ? z0 + CELL : z0) : z0 + along;
                if (enclosed)
                {
                    boolean pilaster = along == 0 || along == CELL;
                    for (int y = 1; y < CELL; y++)
                    {
                        if (isSaltPits())
                            setUnlessSafe(x, y0 + y, z, along == CELL / 2 ? FRAME : ROCK);
                        else
                            setUnlessSafe(x, y0 + y, z, built(pilaster ? WALL_TRIM : WALL));
                    }
                    if (isMonastery() && along == CELL / 2)
                        setUnlessSafe(x, y0 + 2, z, WINDOW);
                }
                else
                    setUnlessSafe(x, y0 + 1, z, FENCE);
            }
        }

        for (int y = 1; y < CELL; y++)
        {
            for (int z = 1; z < CELL; z++)
            {
                for (int x = 1; x < CELL; x++)
                {
                    carveCorridor(x0 + x, y0 + y, z0 + z, y == CELL - 1);
                    markSafe(x0 + x, y0 + y, z0 + z);
                }
            }
        }
        for (int z = 1; z < CELL; z++)
        {
            for (int x = 1; x < CELL; x++)
                markSafe(x0 + x, y0, z0 + z);
        }
        flat.openings.forEach(side -> openThreshold(x0, y0, z0, side));
        if (isNatural())
        {
            biteTunnel(x0, y0, z0);
            return;
        }
        if (isSaltPits())
            stampMineSet(flat, x0, y0, z0);
        else if (enclosed)
            stampCorridorRib(flat, x0, y0, z0);

        if ((flat.i + flat.j + flat.k) % LIGHT_EVERY_CELLS == 0)
        {
            if (enclosed)
                grid.set(x0 + 1, y0 + CELL - 1, z0 + 1, LANTERN, Direction.DOWN, true);
            else
                cornerLamp(flat, x0, y0, z0);
        }
    }

    private void biteTunnel(int x0, int y0, int z0)
    {
        if (random.nextInt(TUNNEL_BITE_ONE_IN) == 0)
            biteAt(x0 + CELL / 2 + random.nextInt(3) - 1, y0 + CELL - 1, z0 + CELL / 2 + random.nextInt(3) - 1, 3 + random.nextInt(2), AIR, warpX, null);
    }

    /**
     * The stairs and slab arching over the temple's passages, on straight stretches where they cannot catch a turning player's head.
     */
    private void stampCorridorRib(DungeonPlanner.Flat flat, int x0, int y0, int z0)
    {
        boolean alongX = flat.openings.equals(java.util.Set.of(Direction.EAST, Direction.WEST));
        boolean alongZ = flat.openings.equals(java.util.Set.of(Direction.NORTH, Direction.SOUTH));
        if (!alongX && !alongZ)
            return;

        int y = y0 + CELL - 1;
        var firstSide = alongX ? Direction.NORTH : Direction.WEST;
        for (int lateral = 1; lateral < CELL; lateral++)
        {
            int x = x0 + (alongX ? CELL / 2 : lateral);
            int z = z0 + (alongX ? lateral : CELL / 2);
            if (lateral == 1)
                grid.set(x, y, z, STAIRS, firstSide, true);
            else if (lateral == CELL - 1)
                grid.set(x, y, z, STAIRS, firstSide.getOpposite(), true);
            else
                grid.set(x, y, z, SLAB, Direction.DOWN, true);
        }
    }

    /**
     * A timber cap across a straight tunnel's roof between the posts in its walls, in the room the roof leaves over a walkway's headroom.
     */
    private void stampMineSet(DungeonPlanner.Flat flat, int x0, int y0, int z0)
    {
        boolean alongX = flat.openings.equals(java.util.Set.of(Direction.EAST, Direction.WEST));
        boolean alongZ = flat.openings.equals(java.util.Set.of(Direction.NORTH, Direction.SOUTH));
        if (!alongX && !alongZ)
            return;
        var across = alongX ? Direction.SOUTH : Direction.EAST;
        for (int lateral = 1; lateral < CELL; lateral++)
        {
            int x = x0 + (alongX ? CELL / 2 : lateral);
            int z = z0 + (alongX ? lateral : CELL / 2);
            if (isInner(x, y0 + CELL, z) && !isSafe(x, y0 + CELL, z))
                grid.set(x, y0 + CELL, z, LOG, across);
        }
    }

    private void cornerLamp(DungeonPlanner.Flat flat, int x0, int y0, int z0)
    {
        if (!flat.openings.contains(Direction.NORTH) && !flat.openings.contains(Direction.WEST))
        {
            grid.set(x0, y0 + 1, z0, FENCE);
            grid.set(x0, y0 + 2, z0, LANTERN);
        }
    }

    private void openThreshold(int x0, int y0, int z0, Direction side)
    {
        for (int lateral = 1; lateral < CELL; lateral++)
        {
            int x = side.getAxis() == Direction.Axis.X ? (side == Direction.EAST ? x0 + CELL : x0) : x0 + lateral;
            int z = side.getAxis() == Direction.Axis.Z ? (side == Direction.SOUTH ? z0 + CELL : z0) : z0 + lateral;
            grid.set(x, y0, z, FLOOR);
            markSafe(x, y0, z);
            for (int y = 1; y < CELL; y++)
            {
                grid.set(x, y0 + y, z, AIR);
                markSafe(x, y0 + y, z);
            }
        }
    }

    private void stampStair(DungeonPlanner.Stair stair)
    {
        int x0 = plane(stair.i());
        int y0 = plane(stair.j());
        int z0 = plane(stair.k());
        var up = stair.ascending();
        boolean alongX = up.getAxis() == Direction.Axis.X;
        boolean enclosed = isMonastery() ? random.nextDouble() < MONASTERY_COVERED_CHANCE : blueprint.isBuried() || isNatural() || random.nextBoolean();
        int top = CELL * 2;

        for (int along = 0; along <= CELL; along++)
        {
            int offset = up.getAxisDirection() == Direction.AxisDirection.POSITIVE ? along : CELL - along;
            for (int lateral = 0; lateral <= CELL; lateral++)
            {
                int x = x0 + (alongX ? offset : lateral);
                int z = z0 + (alongX ? lateral : offset);
                boolean wall = lateral == 0 || lateral == CELL;
                stampStairColumn(x, y0, z, along, wall, enclosed, top, up);
            }
        }
    }

    private void stampStairColumn(int x, int y0, int z, int along, boolean wall, boolean enclosed, int top, Direction up)
    {
        if (wall)
        {
            if (enclosed)
            {
                for (int y = 0; y <= top; y++)
                    setUnlessSafe(x, y0 + y, z, built(WALL));
            }
            else
            {
                for (int y = 0; y <= along; y++)
                    setUnlessSafe(x, y0 + y, z, WALL);
                setUnlessSafe(x, y0 + along + 1, z, FENCE);
            }
            return;
        }

        for (int y = 0; y < along; y++)
            grid.set(x, y0 + y, z, y == 0 ? FLOOR : built(WALL));

        // The top step is level with the upper floor, so the flight is walked onto it rather than jumped
        if (along == 0)
            grid.set(x, y0 + along, z, FLOOR);
        else
            grid.set(x, y0 + along, z, STAIRS, up);
        markSafe(x, y0 + along, z);

        for (int y = along + 1; y < top; y++)
        {
            boolean endWall = along == 0 && y >= CELL || along == CELL && y < CELL;
            if (endWall)
            {
                if (enclosed)
                    setUnlessSafe(x, y0 + y, z, built(WALL));
                continue;
            }
            carveCorridor(x, y0 + y, z, y == top - 1);
            if (y <= along + RoomCanvas.WALKWAY_HEIGHT)
                markSafe(x, y0 + y, z);
        }
        if (enclosed)
            setUnlessSafe(x, y0 + top, z, built(CEILING));
    }

    /**
     * Whole pieces of the ruined world, tilted or upside down, torn from whatever they were attached to.
     */
    private void scatterFragments()
    {
        // Nothing was torn loose into a mine's rock
        if (isSaltPits())
            return;
        var kinds = DungeonKit.of(blueprint.theme()).rooms().stream().filter(kind -> !kind.isLeaf()).toList();
        int count = FRAGMENTS[blueprint.size().ordinal()] / (blueprint.isBuried() ? 2 : 1);
        for (int fragment = 0; fragment < count; fragment++)
            scatterFragment(kinds.get(random.nextInt(kinds.size())));
    }

    private void scatterFragment(RoomKind kind)
    {
        int width = CELL * (2 + random.nextInt(2));
        int height = CELL * (1 + random.nextInt(2));
        int depth = CELL * (2 + random.nextInt(2));
        var canvas = new RoomCanvas(width, height, depth, RandomSource.create(random.nextLong()), blueprint, true);
        kind.builder().accept(canvas);

        double radius = Math.sqrt(width * width + height * height + depth * depth) / 2 + 1;
        int reach = (int) Math.ceil(radius);
        if (edge - SHELL * 2 <= reach * 2)
            return;

        for (int attempt = 0; attempt < 24; attempt++)
        {
            int cx = SHELL + reach + random.nextInt(edge - SHELL * 2 - reach * 2);
            int cy = SHELL + reach + random.nextInt(edge - SHELL * 2 - reach * 2);
            int cz = SHELL + reach + random.nextInt(edge - SHELL * 2 - reach * 2);
            if (blueprint.isBuried() || isClear(cx, cy, cz, reach))
            {
                stampTilted(canvas, cx, cy, cz, reach);
                return;
            }
        }
    }

    private boolean isClear(int cx, int cy, int cz, int reach)
    {
        for (int y = cy - reach; y <= cy + reach; y += 2)
        {
            for (int z = cz - reach; z <= cz + reach; z += 2)
            {
                for (int x = cx - reach; x <= cx + reach; x += 2)
                {
                    if (isSafe(x, y, z) || isBuilt(grid.material(x, y, z)))
                        return false;
                }
            }
        }
        return true;
    }

    private static boolean isBuilt(DungeonMaterial material)
    {
        return !material.isOpen() && material != ROCK && material != ROCK_NATIVE;
    }

    private void stampTilted(RoomCanvas canvas, int cx, int cy, int cz, int reach)
    {
        boolean upsideDown = random.nextInt(3) == 0;
        double angle = upsideDown ? 0 : Math.toRadians(14 + random.nextInt(32)) * (random.nextBoolean() ? 1 : -1);
        double heading = random.nextDouble() * Math.PI * 2;
        double axisX = Math.cos(heading);
        double axisZ = Math.sin(heading);
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        double halfW = canvas.w / 2.0;
        double halfH = canvas.h / 2.0;
        double halfD = canvas.d / 2.0;

        for (int y = -reach; y <= reach; y++)
        {
            for (int z = -reach; z <= reach; z++)
            {
                for (int x = -reach; x <= reach; x++)
                {
                    double along = x * axisX + z * axisZ;
                    double acrossX = x - along * axisX;
                    double acrossZ = z - along * axisZ;
                    double sx = along * axisX + acrossX * cos - y * sin * -axisZ;
                    double sy = y * cos + (acrossX * -axisZ + acrossZ * axisX) * sin;
                    double sz = along * axisZ + acrossZ * cos - y * sin * axisX;

                    int fromX = (int) Math.round(sx + halfW);
                    int fromY = (int) Math.round((upsideDown ? -sy : sy) + halfH);
                    int fromZ = (int) Math.round(sz + halfD);
                    if (fromX < 0 || fromZ < 0 || fromY < 0 || fromX > canvas.w || fromY > canvas.h || fromZ > canvas.d)
                        continue;

                    short cell = canvas.rawCell(fromX, fromY + RoomCanvas.BELOW, fromZ);
                    var material = DungeonCell.material(cell);
                    if (material == UNSET)
                        continue;

                    int tx = cx + x;
                    int ty = cy + y;
                    int tz = cz + z;
                    if (!isInner(tx, ty, tz) || isSafe(tx, ty, tz))
                        continue;
                    if (upsideDown)
                        grid.setCell(tx, ty, tz, DungeonCell.upsideDown(cell));
                    else if (material.isCube() || material == AIR)
                        grid.setCell(tx, ty, tz, cell);
                    else if (material != FLUID)
                        grid.set(tx, ty, tz, AIR);
                }
            }
        }
    }

    /**
     * Floating ruins lose their walls and roofs to the void. Buried ones are slowly swallowed, rock pushing in.
     */
    private void erode(DungeonRoom room)
    {
        var bite = blueprint.isBuried() ? ROCK : AIR;
        int bites = 2 + random.nextInt(3) + room.width() + room.depth();
        var noise = new SimplexNoise(random);
        for (int i = 0; i < bites; i++)
        {
            int x = pickEdge(room.minX(), room.maxX());
            int z = pickEdge(room.minZ(), room.maxZ());
            int y = room.minY() + random.nextInt(room.maxY() - room.minY() + 1);
            int radius = 2 + random.nextInt(2 + room.width());
            biteAt(x, y, z, Math.min(radius, 8), bite, noise, blueprint.isBuried() ? AIR : null);
        }

        if (!blueprint.isBuried() && random.nextInt(isMonastery() ? MONASTERY_ROOF_COLLAPSE_ONE_IN : 2) == 0)
            collapseRoof(room, noise);
    }

    private int pickEdge(int min, int max)
    {
        return random.nextInt(3) == 0 ? min + random.nextInt(max - min + 1) : random.nextBoolean() ? min : max;
    }

    private void biteAt(int cx, int cy, int cz, int radius, DungeonMaterial material, SimplexNoise noise, DungeonMaterial only)
    {
        for (int y = cy - radius; y <= cy + radius; y++)
        {
            for (int z = cz - radius; z <= cz + radius; z++)
            {
                for (int x = cx - radius; x <= cx + radius; x++)
                {
                    double distance = Math.sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy) + (z - cz) * (z - cz));
                    if (distance > radius * (0.7 + 0.4 * noise.get(x / 4.0, y / 4.0, z / 4.0)))
                        continue;
                    if (!isInner(x, y, z) || isSafe(x, y, z) || grid.material(x, y, z) == UNSET)
                        continue;
                    if (material == AIR || grid.material(x, y, z) != TEMPLATE)
                        grid.set(x, y, z, material);
                }
            }
        }
    }

    private void collapseRoof(DungeonRoom room, SimplexNoise noise)
    {
        for (int z = room.minZ(); z <= room.maxZ(); z++)
        {
            for (int x = room.minX(); x <= room.maxX(); x++)
            {
                if (noise.get(x / 6.0, z / 6.0) < 0.1)
                    continue;
                for (int y = room.maxY() - 3; y <= room.maxY() + 3; y++)
                {
                    if (isInner(x, y, z) && !isSafe(x, y, z) && grid.material(x, y, z) != UNSET)
                        grid.set(x, y, z, AIR);
                }
            }
        }
    }

    /**
     * Tubes of corrupted rock running through everything, where two noise fields both cross zero.
     */
    private void growVeins()
    {
        var first = new SimplexNoise(random);
        var second = new SimplexNoise(random);
        for (int y = SHELL; y < edge - SHELL; y++)
        {
            for (int z = SHELL; z < edge - SHELL; z++)
            {
                for (int x = SHELL; x < edge - SHELL; x++)
                {
                    double a = first.get(x / VEIN_SCALE, y / VEIN_SCALE, z / VEIN_SCALE);
                    if (Math.abs(a) > VEIN_WIDTH)
                        continue;
                    double b = second.get(x / VEIN_SCALE, y / VEIN_SCALE, z / VEIN_SCALE);
                    if (Math.abs(b) > VEIN_WIDTH || isSafe(x, y, z) || grid.material(x, y, z) == TEMPLATE)
                        continue;

                    double closeness = (Math.abs(a) + Math.abs(b)) / (VEIN_WIDTH * 2);
                    grid.set(x, y, z, veinMaterial(closeness));
                }
            }
        }
    }

    private DungeonMaterial veinMaterial(double closeness)
    {
        if (closeness > 0.7)
        {
            int roll = random.nextInt(24);
            if (roll == 0)
                return VEIN_MAW;
            if (roll < 3)
                return VEIN_BLOSSOM;
            return VEIN_WRITHING;
        }
        return VEIN;
    }

    private void settleEntry()
    {
        var room = layout.entry;
        int x = (room.minX() + room.maxX()) / 2;
        int z = (room.minZ() + room.maxZ()) / 2;
        int y = room.minY() + 1;
        for (int candidate = room.minY() + 3; candidate >= room.minY() - 3; candidate--)
        {
            if (!grid.material(x, candidate - 1, z).isPassable())
            {
                y = candidate;
                break;
            }
        }
        for (int up = 0; up < RoomCanvas.WALKWAY_HEIGHT; up++)
        {
            grid.set(x, y + up, z, AIR);
            markSafe(x, y + up, z);
        }
        entry = new int[] { x, y, z };
        placeReturnRift(x, y, z);
    }

    /**
     * Beside the arrival spot, floating at head height over walkable floor. Above the spot itself if nothing nearby will do.
     */
    private void placeReturnRift(int x, int y, int z)
    {
        returnRift = new int[] { x, y + 1, z };
        for (var direction : Direction.Plane.HORIZONTAL)
        {
            int riftX = x + direction.getStepX() * RETURN_RIFT_DISTANCE;
            int riftZ = z + direction.getStepZ() * RETURN_RIFT_DISTANCE;
            if (canHoldRift(riftX, y, riftZ))
            {
                returnRift = new int[] { riftX, y + 1, riftZ };
                break;
            }
        }
        grid.set(returnRift[0], returnRift[1], returnRift[2], RETURN_RIFT);
        markSafe(returnRift[0], returnRift[1], returnRift[2]);
    }

    private boolean canHoldRift(int x, int y, int z)
    {
        if (x < SHELL || z < SHELL || x >= edge - SHELL || z >= edge - SHELL)
            return false;
        if (grid.material(x, y - 1, z).isPassable())
            return false;
        for (int up = 0; up < RoomCanvas.WALKWAY_HEIGHT; up++)
        {
            if (!grid.material(x, y + up, z).isOpen())
                return false;
        }
        return true;
    }

    private void growCrystals()
    {
        var spots = new ArrayList<int[]>();
        for (int y = SHELL; y < edge - SHELL; y++)
        {
            for (int z = SHELL; z < edge - SHELL; z++)
            {
                for (int x = SHELL; x < edge - SHELL; x++)
                {
                    if (grid.material(x, y, z).isOpen() && !isSafe(x, y, z))
                        collectSpot(spots, x, y, z);
                }
            }
        }
        if (spots.isEmpty())
            return;

        int clusters = (int) (CRYSTAL_CLUSTERS[blueprint.size().ordinal()] * (0.8 + blueprint.difficulty() * 0.1));
        int placedMemoriam = 0;
        for (int cluster = 0; cluster < clusters; cluster++)
        {
            boolean mustBeMemoriam = placedMemoriam == 0 && cluster == clusters - 1;
            var kind = mustBeMemoriam || random.nextDouble() < MEMORIAM_SHARE
                       ? DungeonCrystal.MEMORIAM
                       : random.nextBoolean() ? DungeonCrystal.AZURIUM : DungeonCrystal.RUBRUM;
            int grown = growCluster(spots.get(random.nextInt(spots.size())), kind);
            if (kind == DungeonCrystal.MEMORIAM)
                placedMemoriam += grown;
        }
        // A spot can already be taken by an earlier cluster, and Memoriam is found nowhere else
        for (var spot : spots)
        {
            if (placedMemoriam > 0)
                return;
            placedMemoriam += growCluster(spot, DungeonCrystal.MEMORIAM);
        }
    }

    private void collectSpot(List<int[]> spots, int x, int y, int z)
    {
        for (var side : Direction.values())
        {
            if (grid.material(x - side.getStepX(), y - side.getStepY(), z - side.getStepZ()).isAnchor())
            {
                spots.add(new int[] { x, y, z, side.ordinal() });
                return;
            }
        }
    }

    private int growCluster(int[] spot, DungeonCrystal kind)
    {
        int grown = 0;
        var facing = Direction.values()[spot[3]];
        int count = 1 + random.nextInt(4);
        for (int crystal = 0; crystal < count; crystal++)
        {
            int x = spot[0] + (crystal == 0 || facing.getAxis() == Direction.Axis.X ? 0 : random.nextInt(5) - 2);
            int y = spot[1] + (crystal == 0 || facing.getAxis() == Direction.Axis.Y ? 0 : random.nextInt(5) - 2);
            int z = spot[2] + (crystal == 0 || facing.getAxis() == Direction.Axis.Z ? 0 : random.nextInt(5) - 2);
            boolean anchored = grid.material(x - facing.getStepX(), y - facing.getStepY(), z - facing.getStepZ()).isAnchor();
            if (isInner(x, y, z) && grid.material(x, y, z).isOpen() && !isSafe(x, y, z) && anchored)
            {
                grid.set(x, y, z, DungeonMaterial.crystal(kind, random.nextInt(3)), facing);
                grown++;
            }
        }
        return grown;
    }

    /**
     * Fleshy growths on the rock of the rooms pests live in, on top of the mobs placed afterwards.
     */
    private void placeNests()
    {
        int wanted = DungeonMobTable.nests(blueprint.theme(), blueprint.size(), blueprint.difficulty());
        var rooms = layout.rooms.stream().filter(room -> room != layout.entry).toList();
        if (rooms.isEmpty())
            return;

        for (int nest = 0; nest < wanted; nest++)
        {
            var room = rooms.get(random.nextInt(rooms.size()));
            for (int attempt = 0; attempt < (isGlassed() ? GLASS_NEST_ATTEMPTS : 40); attempt++)
            {
                int x = room.minX() + random.nextInt(room.maxX() - room.minX() + 1);
                int y = room.minY() + random.nextInt(room.maxY() - room.minY() + 1);
                int z = room.minZ() + random.nextInt(room.maxZ() - room.minZ() + 1);
                var facing = isGlassed() ? Direction.UP : Direction.values()[random.nextInt(Direction.values().length)];
                var anchor = grid.material(x - facing.getStepX(), y - facing.getStepY(), z - facing.getStepZ());
                // In the Glassed Wastes, barnacles only take to the glass
                boolean holds = isGlassed() ? anchor == GLASS_FLOOR : anchor.isAnchor();
                if (isInner(x, y, z) && !isSafe(x, y, z) && grid.material(x, y, z).isOpen() && !isOverVent(x, y, z) && holds)
                {
                    grid.set(x, y, z, NEST, facing);
                    break;
                }
            }
        }
    }

    /** A smoker's jet needs the blocks over it open, so nothing grows there after the reef. */
    private boolean isOverVent(int x, int y, int z)
    {
        for (int down = 1; down <= DepthsReef.JET_HEADROOM; down++)
            if (grid.material(x, y - down, z) == SMOKER_VENT)
                return true;
        return false;
    }

    private void placeMobs()
    {
        new DungeonMobPlacer(blueprint, grid, random, mobs, entry).place(layout.rooms, layout.entry, layout.flats.values());
    }

    private void placeChests()
    {
        int wanted = CHESTS[blueprint.size().ordinal()] + blueprint.difficulty() / 2;
        var candidates = new ArrayList<>(layout.rooms.stream().filter(room -> !room.kind.isLeaf() && room != layout.entry).toList());
        for (int i = candidates.size() - 1; i > 0; i--)
            java.util.Collections.swap(candidates, i, random.nextInt(i + 1));

        for (var room : candidates)
        {
            if (chests.size() >= wanted)
                return;
            placeChestIn(room);
        }
        if (chests.size() < wanted)
            placeChestIn(layout.entry);
    }

    private void placeChestIn(DungeonRoom room)
    {
        for (int attempt = 0; attempt < 80; attempt++)
        {
            int x = room.minX() + 1 + random.nextInt(room.maxX() - room.minX() - 1);
            int z = room.minZ() + 1 + random.nextInt(room.maxZ() - room.minZ() - 1);
            for (int y = room.minY() - 2; y <= room.minY() + 3; y++)
            {
                if (isChestSpot(x, y, z))
                {
                    grid.set(x, y, z, CHEST, facingAwayFromWall(x, y, z));
                    chests.add(new int[] { x, y, z });
                    return;
                }
            }
        }
    }

    private boolean isChestSpot(int x, int y, int z)
    {
        if (isSafe(x, y, z) || !grid.material(x, y, z).isOpen() || !grid.material(x, y + 1, z).isOpen())
            return false;

        var below = grid.material(x, y - 1, z);
        return below.isCube() && !below.isOpen() && below != TEMPLATE;
    }

    private Direction facingAwayFromWall(int x, int y, int z)
    {
        for (var side : Direction.Plane.HORIZONTAL)
        {
            if (grid.material(x + side.getStepX(), y, z + side.getStepZ()).isCube() && !grid.material(x + side.getStepX(), y, z + side.getStepZ()).isOpen())
                return side.getOpposite();
        }
        return Direction.NORTH;
    }

    /**
     * The harder the dungeon, the less of it can be seen.
     */
    private void spreadFillLight()
    {
        int spacing = FILL_LIGHT_SPACING + blueprint.difficulty() / 2;
        for (var room : layout.rooms)
        {
            for (int y = room.minY() + 2; y < room.maxY(); y += spacing)
            {
                for (int z = room.minZ() + spacing / 2; z < room.maxZ(); z += spacing)
                {
                    for (int x = room.minX() + spacing / 2; x < room.maxX(); x += spacing)
                    {
                        if (grid.material(x, y, z).isOpen())
                            grid.set(x, y, z, FILL_LIGHT);
                    }
                }
            }
        }
        for (var flat : layout.flats.values())
        {
            int x = plane(flat.i) + CELL / 2;
            int y = plane(flat.j) + 2;
            int z = plane(flat.k) + CELL / 2;
            if ((flat.i + flat.k) % 2 == 0 && grid.material(x, y, z).isOpen())
                grid.set(x, y, z, FILL_LIGHT);
        }
        if (!blueprint.isBuried())
            lightCavity();
    }

    /**
     * Enough to make out the ruins across the cavity, which their own lights would not show from outside.
     */
    private void lightCavity()
    {
        for (int y = SHELL; y < edge - SHELL; y += CAVITY_LIGHT_SPACING)
        {
            for (int z = SHELL; z < edge - SHELL; z += CAVITY_LIGHT_SPACING)
            {
                for (int x = SHELL; x < edge - SHELL; x += CAVITY_LIGHT_SPACING)
                {
                    if (grid.material(x, y, z).isOpen())
                        grid.set(x, y, z, FILL_LIGHT);
                }
            }
        }
    }

    private void sealShell()
    {
        for (int y = 0; y < edge; y++)
        {
            for (int z = 0; z < edge; z++)
            {
                for (int x = 0; x < edge; x++)
                {
                    int depth = Math.min(Math.min(Math.min(x, edge - 1 - x), Math.min(y, edge - 1 - y)), Math.min(z, edge - 1 - z));
                    if (depth == 0)
                        grid.set(x, y, z, POCKET_WALL);
                    else if (depth < SHELL)
                        grid.set(x, y, z, ROCK);
                    else
                        x = edge - SHELL - 1;
                }
            }
        }
    }
}
