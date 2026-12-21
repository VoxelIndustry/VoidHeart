package net.voxelindustry.voidheart.common.world.underway;

import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusHash;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.underway.UnderwayLevels.BALLAST;
import static net.voxelindustry.voidheart.common.world.underway.UnderwayLevels.ENTRY_FLOOR;
import static net.voxelindustry.voidheart.common.world.underway.UnderwayLevels.ENTRY_HEIGHT;
import static net.voxelindustry.voidheart.common.world.underway.UnderwayLevels.HATCH_FLOOR;
import static net.voxelindustry.voidheart.common.world.underway.UnderwayLevels.LIVING_FLOOR;
import static net.voxelindustry.voidheart.common.world.underway.UnderwayLevels.LIVING_HEIGHT;
import static net.voxelindustry.voidheart.common.world.underway.UnderwayLevels.PLATFORM_FLOOR;

/**
 * Gathers a fort's rooms as its planner lays them out, and holds what every kind of fort shares: rows of bays, the defended way in from the hatch, rails and lamps.
 */
final class FortBuilder
{
    static final int DOOR_HEIGHT = 3;
    static final int BAY_DEPTH = 12;

    private static final int CELL = DistrictPos.CELL;
    private static final int GRID = DistrictPos.CELLS;
    private static final int CELL_END = CELL - 1;
    private static final int LAST_CELL = GRID - 2;
    private static final int PASSAGE_LOW = 3;
    private static final int PASSAGE_MIDDLE = 4;
    private static final int PASSAGE_HIGH = 5;
    private static final int HATCH_REACH = 6;
    private static final int HATCH_TRIES = 64;
    private static final int MIN_WALK = 3;
    private static final int PIT_DEPTH = 2;
    private static final int TRIPWIRE_PAST_DOOR = 2;
    private static final int MAX_SIDE_ROOMS = 4;
    private static final int SIDE_ROOM_PERCENT = 50;
    private static final int TALL_BAY = 7;
    private static final int PERCENT = 100;
    private static final int CAVED_IN_PERCENT = 30;
    private static final int BREACH_AMONG = 8;
    private static final int BREACH_SPILL = 4;
    private static final int LAMP_EVERY = 16;
    /** How many forts in a hundred hold a temple. */
    private static final int TEMPLE_PERCENT = 33;
    private static final long TEMPLE_SALT = 0x54454D504C45L;
    private static final long ARMED_SALT = 0x41524D4544L;
    private static final long REFIT_SALT = 0x5245464954L;
    private static final long WAVE_SALT = 0x5741564553L;
    private static final long SURGE_SALT = 0x5355524745L;
    /** Where the dais starts, a step up from the aisle, across the back of a temple. */
    static final int DAIS_FROM = 8;
    /** Patches of a temple's mosaic that fell in any fort, and how many more where the region shook. */
    private static final int FALLEN_PATCHES = 1;
    private static final int SHAKEN_PATCHES = 2;
    private static final int FALLEN_PERCENT = 75;
    private static final int CHIPPED_PERCENT = 10;
    private static final int UNREACHED = Integer.MAX_VALUE;
    /** Rooms worth locking, whose doorway is a shutter that only rises on power. */
    static final EnumSet<UnderwayRoomKind> SHUTTERED =EnumSet.of(UnderwayRoomKind.ARMOURY, UnderwayRoomKind.STORES, UnderwayRoomKind.COMMAND_POST, UnderwayRoomKind.ARCHIVE,
            UnderwayRoomKind.LABORATORY);
    private static final UnderwayRoomKind[] SIDE_ROOMS = { UnderwayRoomKind.ARMOURY, UnderwayRoomKind.QUARTERS, UnderwayRoomKind.DECONTAMINATION, UnderwayRoomKind.STORES };

    final long seed;
    final DistrictPos pos;
    final UnderwayFrame frame;
    final UnderwayRuin ruin;
    /** Whether it gets what armed forts do, see {@link ArmedForts}. */
    final boolean armed;

    private final boolean rubble;
    private final UnderwayRoomKind[] program;
    private final int breachedBay;
    private final List<UnderwayRoom> rooms = new ArrayList<>();
    private final List<UnderwayOpening> openings = new ArrayList<>();
    private final List<UnderwayShaft> shafts = new ArrayList<>();
    private final List<UnderwayStroke> strokes = new ArrayList<>();
    private final List<UnderwayUnit> units = new ArrayList<>();
    private final List<UnderwayPropSpot> fixtures = new ArrayList<>();
    /** Every bay's doorway the water could have risen behind, the way it would sweep left to work out. */
    private final List<UnderwaySurge> doorways = new ArrayList<>();
    private long hash;
    /** Rolls of an armed fort's own, apart from the fort's, so the fort as it was is laid out the same. */
    private long armedHash;
    private int nextBay;
    private int bayCount;
    private UnderwayShaft hatch;
    private UnderwayTemple temple;
    /** Whether the programme's temple was laid out already, or lost to a cave-in or the void. */
    private boolean templeLaid;

    FortBuilder(long seed, DistrictPos pos, boolean alongX, long salt, UnderwayRoomKind[] program)
    {
        this.seed = seed;
        this.pos = pos;
        hash = DaedalusHash.mix(seed, pos.x(), pos.z(), salt);
        armed = ArmedForts.isArmed(pos);
        armedHash = DaedalusHash.mix(seed, pos.x(), pos.z(), ARMED_SALT);
        frame = new UnderwayFrame(pos.originX(), pos.originZ(), alongX, roll(2) == 0, roll(2) == 0);
        ruin = UnderwayNetwork.ruinAt(seed, pos);
        rubble = UnderwayNetwork.regionRuin(seed, pos) == UnderwayRuin.COLLAPSED;
        breachedBay = ruin == UnderwayRuin.BREACHED ? roll(BREACH_AMONG) : -1;
        var shuffled = program.clone();
        for (int last = program.length - 1; last > 0; last--)
        {
            int swap = roll(last + 1);
            var kind = shuffled[last];
            shuffled[last] = shuffled[swap];
            shuffled[swap] = kind;
        }
        // Chosen apart from the fort's other rolls, so forts without a temple are laid out as they always were
        long templeHash = DaedalusHash.mix(seed, pos.x(), pos.z(), TEMPLE_SALT);
        if (DaedalusHash.pick(templeHash, PERCENT) < TEMPLE_PERCENT)
        {
            int at = DaedalusHash.pick(DaedalusHash.mix(templeHash), shuffled.length + 1);
            var withTemple = new UnderwayRoomKind[shuffled.length + 1];
            System.arraycopy(shuffled, 0, withTemple, 0, at);
            withTemple[at] = UnderwayRoomKind.TEMPLE;
            System.arraycopy(shuffled, at, withTemple, at + 1, shuffled.length - at);
            shuffled = withTemple;
        }
        this.program = shuffled;
    }

    /** @return the next of this fort's own random numbers, below {@code count} */
    int roll(int count)
    {
        hash = DaedalusHash.mix(hash);
        return DaedalusHash.pick(hash, count);
    }

    /** @return the next of the random numbers only an armed fort draws, below {@code count} */
    int armedRoll(int count)
    {
        armedHash = DaedalusHash.mix(armedHash);
        return DaedalusHash.pick(armedHash, count);
    }

    UnderwayFort build(UnderwayNode node)
    {
        var furnisher = new FortFurnisher(this, node, rooms, openings, shafts, strokes);
        var props = furnisher.furnish();
        units.addAll(furnisher.units());
        // A bulkhead, a lamp or rubble drawn over a room afterwards takes the place of what the furnisher put there
        units.removeIf(this::isCovered);
        // In an armed flooded fort the water rose into some bays, still held behind their doors; nothing guards them. A fort a world made before
        // armed forts keeps holds none, so the units its written chunks posted keep their places in the list
        var surges = armed && ruin == UnderwayRuin.FLOODED ? held(props) : List.<UnderwaySurge>of();
        units.removeIf(unit -> isHeld(surges, unit));
        // A head unit whose place was held or drawn over stands elsewhere, and one on a drowned rail level on the living level
        var head = furnisher.headUnit();
        boolean drowned = ruin == UnderwayRuin.FLOODED;
        if (head != null && (!units.contains(head) || !isClear(head) || drowned && head.section() == UnderwaySection.RAIL))
        {
            units.remove(head);
            var moved = furnisher.moveHead(room -> surges.stream().noneMatch(surge -> surge.bay().equals(room)) && !(drowned && UnderwaySection.at(room.floorY() + 1) == UnderwaySection.RAIL),
                    (along, y, across) -> after(along, y, across) == UnderwayMaterial.AIR);
            if (moved != null)
                units.add(moved);
        }
        // The void burnt out what guarded the fort it broke into, and water shorted what stood on a drowned rail level
        if (ruin == UnderwayRuin.BREACHED)
            units.clear();
        else if (ruin == UnderwayRuin.FLOODED)
            units.removeIf(unit -> unit.section() == UnderwaySection.RAIL);
        var caches = new ArrayList<>(furnisher.caches());
        caches.removeIf(cache -> after(cache.along(), cache.y(), cache.across()) != UnderwayMaterial.AIR);
        if (armed)
            UnderwayRefits.assign(units, UnderwayBalance.REFIT_SHARE, new java.util.SplittableRandom(DaedalusHash.mix(seed, pos.x(), pos.z(), REFIT_SALT)));
        var waves = waves(furnisher.waves(), surges);
        return new UnderwayFort(pos, node, frame, ruin, hatch.a0(), hatch.c0(), hatch.landingAlong(), hatch.landingAcross(),
                List.copyOf(rooms), List.copyOf(openings), List.copyOf(shafts), List.copyOf(strokes), List.copyOf(props), List.copyOf(units), temple, List.copyOf(caches),
                waves, surges);
    }

    /**
     * Picks the bays of a flooded fort the water still holds, about one in four of those it could, at least one, each sweeping toward the nearest shaft down along its
     * gallery. Never the bay its level's breaker cabinet hangs in, nor one whose doorway something was drawn over.
     */
    private List<UnderwaySurge> held(List<UnderwayPropSpot> props)
    {
        var candidates = new ArrayList<UnderwaySurge>();
        for (var doorway : doorways)
        {
            boolean cabinet = props.stream().anyMatch(spot -> spot.prop() == UnderwayProp.BREAKER_CABINET && doorway.holds(spot.along(), spot.y(), spot.across()));
            boolean clear = true;
            for (int leaf = 0; leaf < UnderwaySurge.LEAVES; leaf++)
            {
                for (int y = LIVING_FLOOR + 1; y <= LIVING_FLOOR + DOOR_HEIGHT; y++)
                {
                    int along = doorway.leafAlong(leaf);
                    int across = doorway.leafAcross(leaf);
                    clear &= after(along, y, across) == UnderwayMaterial.AIR && after(along + doorway.faceAlong(), y, across + doorway.faceAcross()) == UnderwayMaterial.AIR;
                }
            }
            var gallery = gallery(doorway);
            if (!cabinet && clear && gallery != null)
                candidates.add(new UnderwaySurge(doorway.bay(), doorway.doorAlong(), doorway.doorAcross(), doorway.runsAlong(), doorway.faceAlong(), doorway.faceAcross(),
                        sweep(doorway, gallery)));
        }
        if (candidates.isEmpty())
            return List.of();
        var random = new java.util.SplittableRandom(DaedalusHash.mix(seed, pos.x(), pos.z(), SURGE_SALT));
        for (int last = candidates.size() - 1; last > 0; last--)
            java.util.Collections.swap(candidates, last, random.nextInt(last + 1));
        int count = Math.max(1, Math.round(candidates.size() * UnderwayBalance.SURGE_SHARE));
        return List.copyOf(candidates.subList(0, count));
    }

    /** @return the gallery a bay's doorway opens onto, or null */
    private UnderwayRoom gallery(UnderwaySurge doorway)
    {
        int along = doorway.doorAlong() + doorway.faceAlong();
        int across = doorway.doorAcross() + doorway.faceAcross();
        for (var room : rooms)
        {
            if (room.floorY() == LIVING_FLOOR && room.kind().bayWidth() == 0 && along >= room.a0() && along <= room.a1() && across >= room.c0() && across <= room.c1())
                return room;
        }
        return null;
    }

    /** @return the way along its gallery a surge runs: toward the nearest shaft down from its level beside the gallery, or failing one, the longer way */
    private int sweep(UnderwaySurge doorway, UnderwayRoom gallery)
    {
        boolean line = doorway.runsAlong();
        int first = line ? gallery.a0() : gallery.c0();
        int last = line ? gallery.a1() : gallery.c1();
        int crossFirst = line ? gallery.c0() : gallery.a0();
        int crossLast = line ? gallery.c1() : gallery.a1();
        // Twice the door's middle, so a shaft's middle compares without fractions
        int middle = 2 * (line ? doorway.doorAlong() : doorway.doorAcross()) + 1;
        int nearest = Integer.MAX_VALUE;
        int toward = 0;
        for (var shaft : shafts)
        {
            if (shaft.bottomFloor() > LIVING_FLOOR || shaft.topFloor() < LIVING_FLOOR)
                continue;
            int at = line ? shaft.a0() : shaft.c0();
            int beside = line ? shaft.c0() : shaft.a0();
            if (at + StairShaft.SIZE <= first - StairShaft.SIZE || at > last + StairShaft.SIZE || beside + StairShaft.SIZE < crossFirst - 2 || beside > crossLast + 2)
                continue;
            int shaftMiddle = 2 * at + StairShaft.SIZE;
            int distance = Math.abs(shaftMiddle - middle);
            if (distance < nearest)
            {
                nearest = distance;
                toward = shaftMiddle >= middle ? 1 : -1;
            }
        }
        if (toward != 0)
            return toward;
        int door = line ? doorway.doorAlong() : doorway.doorAcross();
        return last - (door + 1) >= door - first ? 1 : -1;
    }

    private static boolean isHeld(List<UnderwaySurge> surges, UnderwayUnit unit)
    {
        for (var surge : surges)
        {
            if (surge.holds(unit.along(), unit.y(), unit.across()))
                return true;
        }
        return false;
    }

    /** @return whether nothing was drawn over the floor a head unit stands on, all round it and as high as it stands */
    private boolean isClear(UnderwayUnit head)
    {
        int reach = head.kind().headReach();
        for (int along = head.along() - reach; along <= head.along() + reach; along++)
            for (int across = head.across() - reach; across <= head.across() + reach; across++)
                for (int up = 0; up < UnderwayUnitKind.HEAD_CLEAR; up++)
                    if (after(along, head.y() + up, across) != UnderwayMaterial.AIR)
                        return false;
        return true;
    }

    /** @return whether something drawn over a unit's post afterwards, a bulkhead, a lamp or rubble, took its place */
    private boolean isCovered(UnderwayUnit unit)
    {
        var stands = after(unit.along(), unit.y(), unit.across());
        return (unit.kind() == UnderwayUnitKind.RAM_CART ? !stands.isRail() : stands != UnderwayMaterial.AIR)
                || unit.kind().isTall() && after(unit.along(), unit.y() + 1, unit.across()) != UnderwayMaterial.AIR;
    }

    /**
     * Keeps what can still come of each section's waves: none for a section left with nothing to guard it, nor where its posts were drawn over. Their
     * refits are drawn apart from the fort's, so waves never change what the fort itself holds.
     */
    private List<UnderwayWave> waves(List<UnderwayWave> planned, List<UnderwaySurge> surges)
    {
        var random = new java.util.SplittableRandom(DaedalusHash.mix(seed, pos.x(), pos.z(), WAVE_SALT));
        var kept = new ArrayList<UnderwayWave>();
        var numbers = new int[UnderwaySection.values().length];
        for (var wave : planned)
        {
            if (units.stream().noneMatch(unit -> unit.section() == wave.section()))
                continue;
            var stood = new ArrayList<>(wave.units());
            stood.removeIf(unit -> isCovered(unit) || isHeld(surges, unit));
            // A section that lost some of its guard to the water calls smaller waves, as it was planned against what stands
            long walkers = units.stream().filter(unit -> unit.section() == wave.section() && !unit.kind().isMounted() && !unit.kind().isHead()).count();
            int size = Math.max(UnderwayBalance.WAVE_MIN, (int) Math.round(walkers * UnderwayBalance.WAVE_SHARE));
            for (int machines = 0, at = 0; at < stood.size(); )
            {
                if (stood.get(at).kind() != UnderwayUnitKind.FITTER && ++machines > size)
                    stood.remove(at);
                else
                    at++;
            }
            if (stood.isEmpty())
                continue;
            UnderwayRefits.assign(stood, UnderwayBalance.REFIT_SHARE, random);
            kept.add(new UnderwayWave(wave.section(), numbers[wave.section().ordinal()]++, List.copyOf(stood)));
        }
        return List.copyOf(kept);
    }

    /** @return what a block of a room's air is once every stroke is drawn */
    private UnderwayMaterial after(int along, int y, int across)
    {
        var material = UnderwayMaterial.AIR;
        for (var stroke : strokes)
        {
            if (along >= stroke.a0() && along <= stroke.a1() && y >= stroke.y0() && y <= stroke.y1() && across >= stroke.c0() && across <= stroke.c1()
                    && (stroke.over() == null || stroke.over() == material))
                material = stroke.material();
        }
        return material;
    }

    /** @return what the fort itself hangs on its walls, before anything else is furnished */
    List<UnderwayPropSpot> fixtures()
    {
        return fixtures;
    }

    /** @return the bay its cult took, once it is laid out, or null */
    UnderwayTemple temple()
    {
        return temple;
    }

    /** @return the shaft under the hatch, once the entry level is laid out */
    UnderwayShaft hatch()
    {
        return hatch;
    }

    UnderwayRoom room(UnderwayRoomKind kind, int a0, int c0, int a1, int c1, int floorY, int height)
    {
        var room = new UnderwayRoom(kind, Math.min(a0, a1), Math.min(c0, c1), Math.max(a0, a1), Math.max(c0, c1), floorY, height);
        rooms.add(room);
        return room;
    }

    void opening(int a0, int c0, int a1, int c1, int floorY, int height)
    {
        openings.add(new UnderwayOpening(Math.min(a0, a1), Math.min(c0, c1), Math.max(a0, a1), Math.max(c0, c1), floorY, height));
    }

    UnderwayShaft shaft(int a0, int c0, int bottomFloor, int topFloor, boolean highAlong, boolean highAcross, boolean lift, int carFloor)
    {
        var shaft = new UnderwayShaft(a0, c0, bottomFloor, topFloor, highAlong, highAcross, lift, carFloor);
        shafts.add(shaft);
        return shaft;
    }

    void fill(UnderwayMaterial material, int a0, int y0, int c0, int a1, int y1, int c1)
    {
        swap(null, material, a0, y0, c0, a1, y1, c1);
    }

    void inAir(UnderwayMaterial material, int a0, int y0, int c0, int a1, int y1, int c1)
    {
        swap(UnderwayMaterial.AIR, material, a0, y0, c0, a1, y1, c1);
    }

    void swap(UnderwayMaterial over, UnderwayMaterial material, int a0, int y0, int c0, int a1, int y1, int c1)
    {
        strokes.add(new UnderwayStroke(material, over, Math.min(a0, a1), Math.min(y0, y1), Math.min(c0, c1), Math.max(a0, a1), Math.max(y0, y1), Math.max(c0, c1)));
    }

    /**
     * @param runsAlong whether the track runs along the frame, from {@code from} to {@code to} at {@code at} across it
     */
    void rail(boolean trunk, boolean runsAlong, int from, int to, int at, int floorY)
    {
        boolean alongX = runsAlong == frame.alongX();
        var material = trunk
                ? (alongX ? UnderwayMaterial.TRUNK_RAIL_X : UnderwayMaterial.TRUNK_RAIL_Z)
                : (alongX ? UnderwayMaterial.FEEDER_RAIL_X : UnderwayMaterial.FEEDER_RAIL_Z);
        if (runsAlong)
            inAir(material, from, floorY + 1, at, to, floorY + 1, at);
        else
            inAir(material, at, floorY + 1, from, at, floorY + 1, to);
    }

    /** Hangs lamps along a ceiling: every one lit in a sealed fort, otherwise half as many on emergency power. */
    void lamps(boolean runsAlong, int from, int to, int at, int y)
    {
        var lamp = ruin == UnderwayRuin.SEALED ? UnderwayMaterial.LAMP : UnderwayMaterial.EMERGENCY_LAMP;
        int every = ruin == UnderwayRuin.SEALED ? LAMP_EVERY : LAMP_EVERY * 2;
        for (int run = from + LAMP_EVERY / 2; run <= to; run += every)
        {
            if (runsAlong)
                inAir(lamp, run, y, at, run, y, at);
            else
                inAir(lamp, at, y, run, at, y, run);
        }
    }

    /** Two steps from a platform's height down to the track bed, in the trunk's margin beside the platform. */
    void steps(int top, int across, int climb)
    {
        fill(UnderwayMaterial.STEEL, top, BALLAST + 1, across, top, BALLAST + 1, across);
        var stairs = UnderwayMaterial.stairs(frame.compass(climb, 0));
        fill(stairs, top, PLATFORM_FLOOR, across, top, PLATFORM_FLOOR, across);
        fill(stairs, top - climb, BALLAST + 1, across, top - climb, BALLAST + 1, across);
    }

    /** Cuts a door two blocks wide from a shaft's landing through the wall on one side of it. */
    void door(UnderwayShaft shaft, int stepAlong, int stepAcross, int floorY, boolean armoured)
    {
        int a0 = shaft.landingAlong();
        int a1 = a0 + 1;
        int c0 = shaft.landingAcross();
        int c1 = c0 + 1;
        if (stepAlong != 0)
            a0 = a1 = stepAlong > 0 ? shaft.a0() + StairShaft.SIZE : shaft.a0() - 1;
        else
            c0 = c1 = stepAcross > 0 ? shaft.c0() + StairShaft.SIZE : shaft.c0() - 1;
        opening(a0, c0, a1, c1, floorY, armoured ? 2 : DOOR_HEIGHT);
        if (armoured)
            fill(UnderwayMaterial.DOOR, a0, floorY + 1, c0, a1, floorY + 2, c1);
    }

    /**
     * Lines one side of a living gallery with bays, taken in turn from this fort's programme.
     *
     * @param transposed whether the gallery runs across the frame rather than along it
     * @param from       where the row may start along the gallery
     * @param to         where it must end
     * @param wall       the gallery's wall on that side
     * @param outward    1 or -1, the way the bays reach back from the wall
     */
    void bays(boolean transposed, int from, int to, int wall, int outward)
    {
        int run = from;
        while (true)
        {
            var kind = program[nextBay % program.length];
            // A programme read round again would raise a second temple
            if (kind == UnderwayRoomKind.TEMPLE && templeLaid)
                kind = UnderwayRoomKind.SHELTER;
            if (run + kind.bayWidth() - 1 > to)
                kind = UnderwayRoomKind.STORES;
            else
                nextBay++;
            int end = run + kind.bayWidth() - 1;
            if (end > to)
                return;

            boolean templeBay = kind == UnderwayRoomKind.TEMPLE;
            int height = kind == UnderwayRoomKind.POWER_PLANT ? TALL_BAY : templeBay ? UnderwayTemple.HEIGHT : LIVING_HEIGHT;
            if (bayCount == breachedBay)
                kind = UnderwayRoomKind.BREACH;
            else if (rubble && roll(PERCENT) < CAVED_IN_PERCENT)
                kind = UnderwayRoomKind.CAVED_IN;
            templeLaid |= templeBay;
            int near = wall + outward;
            int far = wall + outward * (templeBay ? UnderwayTemple.DEPTH : BAY_DEPTH);
            int door = (run + end) / 2;
            var bay = transposed ? room(kind, near, run, far, end, LIVING_FLOOR, height) : room(kind, run, near, end, far, LIVING_FLOOR, height);

            if (kind == UnderwayRoomKind.CAVED_IN)
            {
                turned(transposed, null, UnderwayMaterial.RUBBLE, run, LIVING_FLOOR + 1, near, end, LIVING_FLOOR + height, far);
                turned(transposed, UnderwayMaterial.AIR, UnderwayMaterial.RUBBLE, door - 2, LIVING_FLOOR + 1, wall - outward, door + 2, LIVING_FLOOR + 1, wall - outward * 2);
            }
            else if (kind == UnderwayRoomKind.TEMPLE)
            {
                // A doorway three wide, in line with the aisle
                if (transposed)
                    opening(wall, door - 1, wall, door + 1, LIVING_FLOOR, DOOR_HEIGHT);
                else
                    opening(door - 1, wall, door + 1, wall, LIVING_FLOOR, DOOR_HEIGHT);
                this.temple = temple(bay, transposed ? outward : 0, transposed ? 0 : outward);
            }
            else if (transposed)
                opening(wall, door, wall, door + 1, LIVING_FLOOR, DOOR_HEIGHT);
            else
                opening(door, wall, door + 1, wall, LIVING_FLOOR, DOOR_HEIGHT);
            if (kind != UnderwayRoomKind.TEMPLE && kind != UnderwayRoomKind.CAVED_IN && kind != UnderwayRoomKind.BREACH && !SHUTTERED.contains(kind))
                doorways.add(transposed ? new UnderwaySurge(bay, wall, door, false, -outward, 0, 0) : new UnderwaySurge(bay, door, wall, true, 0, -outward, 0));
            if (SHUTTERED.contains(kind))
                turned(transposed, null, UnderwayMaterial.SHUTTER, door, LIVING_FLOOR + 1, wall, door + 1, LIVING_FLOOR + DOOR_HEIGHT, wall);
            if (kind == UnderwayRoomKind.BREACH)
            {
                turned(transposed, null, UnderwayMaterial.VOID, run + 1, LIVING_FLOOR + 1, far + outward, end - 1, LIVING_FLOOR + height - 1, far + outward * 2);
                turned(transposed, UnderwayMaterial.AIR, UnderwayMaterial.VOID, run, LIVING_FLOOR + 1, near, end, LIVING_FLOOR + 2, far);
                turned(transposed, UnderwayMaterial.AIR, UnderwayMaterial.VOID, door - BREACH_SPILL, LIVING_FLOOR + 1, wall - outward, door + BREACH_SPILL, LIVING_FLOOR + 1, wall - outward * BREACH_SPILL);
            }
            run = end + 2;
            bayCount++;
        }
    }

    /** Raises a temple's dais across the back of its bay, a step up from the aisle, and decides what fell from its mosaic. */
    private UnderwayTemple temple(UnderwayRoom bay, int inAlong, int inAcross)
    {
        var temple = new UnderwayTemple(bay, inAlong, inAcross, mosaicWear());
        int last = UnderwayTemple.WIDTH - 1;
        int back = UnderwayTemple.DEPTH - 1;
        inAir(UnderwayMaterial.FLOOR, temple.along(0, DAIS_FROM), LIVING_FLOOR + 1, temple.across(0, DAIS_FROM), temple.along(last, back), LIVING_FLOOR + 1, temple.across(last, back));
        inAir(UnderwayMaterial.stairs(frame.compass(inAlong, inAcross)), temple.along(0, DAIS_FROM - 1), LIVING_FLOOR + 1, temple.across(0, DAIS_FROM - 1),
                temple.along(last, DAIS_FROM - 1), LIVING_FLOOR + 1, temple.across(last, DAIS_FROM - 1));
        return temple;
    }

    /** @return what time did to each tile of a mosaic: a few patches fell, more where the region shook, with chipped tiles around them and here and there. A sealed fort kept it whole. */
    private List<UnderwayTemple.Wear> mosaicWear()
    {
        var wear = new UnderwayTemple.Wear[UnderwayTemple.COLUMNS * UnderwayTemple.ROWS];
        Arrays.fill(wear, UnderwayTemple.Wear.WHOLE);
        if (ruin == UnderwayRuin.SEALED)
            return List.of(wear);
        int patches = FALLEN_PATCHES + (rubble || ruin == UnderwayRuin.BREACHED ? SHAKEN_PATCHES : 0) + roll(2);
        for (int patch = 0; patch < patches; patch++)
        {
            int column = roll(UnderwayTemple.COLUMNS);
            int row = roll(UnderwayTemple.ROWS);
            int reach = 1 + roll(2);
            for (int at = 0; at < wear.length; at++)
            {
                int dc = at % UnderwayTemple.COLUMNS - column;
                int dr = at / UnderwayTemple.COLUMNS - row;
                int distance = dc * dc + dr * dr;
                if (distance < reach && roll(PERCENT) < FALLEN_PERCENT)
                    wear[at] = UnderwayTemple.Wear.FALLEN;
                else if (distance <= (reach + 1) * (reach + 1) && wear[at] == UnderwayTemple.Wear.WHOLE)
                    wear[at] = UnderwayTemple.Wear.CHIPPED;
            }
        }
        for (int at = 0; at < wear.length; at++)
        {
            if (wear[at] == UnderwayTemple.Wear.WHOLE && roll(PERCENT) < CHIPPED_PERCENT)
                wear[at] = UnderwayTemple.Wear.CHIPPED;
        }
        return List.of(wear);
    }

    private void turned(boolean transposed, UnderwayMaterial over, UnderwayMaterial material, int run0, int y0, int deep0, int run1, int y1, int deep1)
    {
        if (transposed)
            swap(over, material, deep0, y0, run0, deep1, y1, run1);
        else
            swap(over, material, run0, y0, deep0, run1, y1, deep1);
    }

    /**
     * Lines a side of a gallery with bays wherever nothing else stands.
     *
     * @param reserved the stretches along the gallery kept clear, each as its first and last block, in rising order
     */
    void bays(boolean transposed, int from, int to, int wall, int outward, int[]... reserved)
    {
        int start = from;
        for (int[] stretch : reserved)
        {
            if (stretch == null)
                continue;
            bays(transposed, start, stretch[0] - 1, wall, outward);
            start = stretch[1] + 1;
        }
        bays(transposed, start, to, wall, outward);
    }

    /**
     * Opens a hatch somewhere over the fort and builds the entry level between the foot of its stairs and the core. The gallery is routed over the districts' lattice of cells, so it bends: every bend is watched by a guard room's embrasure, straight stretches hide pits, and blast doors close both ends.
     *
     * @param core       the shaft the gallery leads to, standing on the lattice
     * @param exitAlong  the side of the core its vestibule lies on, as a step along the frame
     * @param exitAcross the same, as a step across the frame
     */
    void entry(UnderwayShaft core, int exitAlong, int exitAcross)
    {
        int coreI = core.a0() / CELL;
        int coreJ = core.c0() / CELL;
        int vestibule = cell(coreI + exitAlong, coreJ + exitAcross);
        boolean[] taken = new boolean[GRID * GRID];
        taken[cell(coreI, coreJ)] = true;
        taken[vestibule] = true;

        int hatchI;
        int hatchJ;
        int tries = 0;
        do
        {
            if (tries++ == HATCH_TRIES)
                throw new IllegalStateException("No place for a hatch over " + pos);
            hatchI = coreI - HATCH_REACH + roll(HATCH_REACH * 2 + 1);
            hatchJ = coreJ - HATCH_REACH + roll(HATCH_REACH * 2 + 1);
        } while (isOffGrid(hatchI, hatchJ) || isOffGrid(hatchI - 1, hatchJ - 1) || isOffGrid(hatchI + 1, hatchJ + 1) || Math.max(Math.abs(hatchI - coreI), Math.abs(hatchJ - coreJ)) < 2
                || Math.abs(hatchI - vestibule / GRID) + Math.abs(hatchJ - vestibule % GRID) < MIN_WALK);
        taken[cell(hatchI, hatchJ)] = true;

        int[] cost = new int[GRID * GRID];
        int[] towardsCore = new int[GRID * GRID];
        route(taken, vestibule, cost, towardsCore);
        int lobby = -1;
        for (int direction = 0; direction < Compass.COUNT; direction++)
        {
            int i = hatchI + Compass.dx(direction);
            int j = hatchJ + Compass.dz(direction);
            if (!isOffGrid(i, j) && cost[cell(i, j)] != UNREACHED && (lobby < 0 || cost[cell(i, j)] < cost[lobby]))
                lobby = cell(i, j);
        }
        var path = new ArrayList<Integer>();
        for (int at = lobby; at != vestibule; at = towardsCore[at])
            path.add(at);
        path.add(vestibule);
        for (int at : path)
            taken[at] = true;

        int stepAlong = lobby / GRID - hatchI;
        int stepAcross = lobby % GRID - hatchJ;
        hatch = shaft(hatchI * CELL, hatchJ * CELL, ENTRY_FLOOR, HATCH_FLOOR, stepAlong != 0 ? stepAlong > 0 : roll(2) == 0, stepAcross != 0 ? stepAcross > 0 : roll(2) == 0, true, ENTRY_FLOOR);
        endRoom(UnderwayRoomKind.HATCH_LOBBY, lobby, stepAlong);
        door(hatch, stepAlong, stepAcross, ENTRY_FLOOR, true);
        endRoom(UnderwayRoomKind.VESTIBULE, vestibule, exitAlong);
        door(core, exitAlong, exitAcross, ENTRY_FLOOR, true);

        int last = path.size() - 1;
        for (int step = 0; step < last; step++)
            link(path.get(step), path.get(step + 1));
        lock(path.get(0), path.get(1), path.get(1));
        if (last > 1)
            lock(path.get(last - 1), path.get(last), path.get(last - 1));

        for (int step = 1; step < last; step++)
        {
            int in = path.get(step) - path.get(step - 1);
            if (in != path.get(step + 1) - path.get(step))
                guard(path.get(step), in, taken);
        }
        boolean[] hasDoor = new boolean[GRID * GRID];
        int sideRooms = 0;
        for (int step = 1; step < last; step++)
        {
            for (int direction = 0; direction < Compass.COUNT && sideRooms < MAX_SIDE_ROOMS; direction++)
            {
                int i = path.get(step) / GRID + Compass.dx(direction);
                int j = path.get(step) % GRID + Compass.dz(direction);
                if (isOffGrid(i, j) || taken[cell(i, j)] || roll(PERCENT) >= SIDE_ROOM_PERCENT)
                    continue;
                taken[cell(i, j)] = true;
                hasDoor[path.get(step)] = true;
                sideRoom(SIDE_ROOMS[sideRooms++ % SIDE_ROOMS.length], path.get(step), cell(i, j));
            }
        }
        for (int step = 1; step < last; step++)
        {
            int in = path.get(step) - path.get(step - 1);
            if (in == path.get(step + 1) - path.get(step) && !hasDoor[path.get(step)])
                pit(path.get(step), in);
        }
    }

    private static int cell(int i, int j)
    {
        return i * GRID + j;
    }

    private static boolean isOffGrid(int i, int j)
    {
        return i < 1 || i > LAST_CELL || j < 1 || j > LAST_CELL;
    }

    /** Finds the cheapest way to every free cell from one, over cells that each cost a little more or less so the way wanders. */
    private void route(boolean[] taken, int start, int[] cost, int[] back)
    {
        long jitter = hash;
        Arrays.fill(cost, UNREACHED);
        cost[start] = 0;
        boolean[] settled = new boolean[cost.length];
        while (true)
        {
            int at = -1;
            for (int candidate = 0; candidate < cost.length; candidate++)
            {
                if (!settled[candidate] && cost[candidate] != UNREACHED && (at < 0 || cost[candidate] < cost[at]))
                    at = candidate;
            }
            if (at < 0)
                return;
            settled[at] = true;
            for (int direction = 0; direction < Compass.COUNT; direction++)
            {
                int i = at / GRID + Compass.dx(direction);
                int j = at % GRID + Compass.dz(direction);
                if (isOffGrid(i, j) || taken[cell(i, j)])
                    continue;
                int reached = cost[at] + 1 + DaedalusHash.pick(DaedalusHash.mix(jitter + cell(i, j)), 3);
                if (reached < cost[cell(i, j)])
                {
                    cost[cell(i, j)] = reached;
                    back[cell(i, j)] = at;
                }
            }
        }
    }

    /** A room at an end of the entry gallery, as wide as the shaft it stands against. */
    private void endRoom(UnderwayRoomKind kind, int cell, int stepAlong)
    {
        int a = cell / GRID * CELL;
        int c = cell % GRID * CELL;
        if (stepAlong != 0)
            room(kind, a + 1, c, a + CELL_END - 1, c + CELL_END, ENTRY_FLOOR, ENTRY_HEIGHT);
        else
            room(kind, a, c + 1, a + CELL_END, c + CELL_END - 1, ENTRY_FLOOR, ENTRY_HEIGHT);
    }

    private void link(int from, int to)
    {
        int a = Math.min(from / GRID, to / GRID) * CELL;
        int c = Math.min(from % GRID, to % GRID) * CELL;
        boolean along = from / GRID != to / GRID;
        room(UnderwayRoomKind.ENTRY_GALLERY, a + PASSAGE_LOW, c + PASSAGE_LOW, a + PASSAGE_HIGH + (along ? CELL : 0), c + PASSAGE_HIGH + (along ? 0 : CELL), ENTRY_FLOOR, ENTRY_HEIGHT);
    }

    /**
     * A steel bulkhead with a double armoured door, where the gallery passes from a cell to the next: two leaves, so a Void Armor's frame fits between them open. A tripwire crosses the gallery two steps past it.
     *
     * @param inside the cell of the two that lies deeper in the gallery
     */
    private void lock(int from, int to, int inside)
    {
        int a = Math.min(from / GRID, to / GRID) * CELL;
        int c = Math.min(from % GRID, to % GRID) * CELL;
        boolean along = from / GRID != to / GRID;
        turned(!along, null, UnderwayMaterial.STEEL, (along ? a : c) + CELL_END, ENTRY_FLOOR + 1, (along ? c : a) + PASSAGE_LOW, (along ? a : c) + CELL_END, ENTRY_FLOOR + ENTRY_HEIGHT, (along ? c : a) + PASSAGE_HIGH);
        turned(!along, null, UnderwayMaterial.DOOR, (along ? a : c) + CELL_END, ENTRY_FLOOR + 1, (along ? c : a) + PASSAGE_MIDDLE, (along ? a : c) + CELL_END, ENTRY_FLOOR + 2, (along ? c : a) + PASSAGE_HIGH);
        int wire = (along ? a : c) + CELL_END + (inside == Math.max(from, to) ? TRIPWIRE_PAST_DOOR : -TRIPWIRE_PAST_DOOR);
        if (along)
            fixtures.add(new UnderwayPropSpot(UnderwayProp.TRIPWIRE_EMITTER, wire, ENTRY_FLOOR + 1, c + PASSAGE_LOW, 0, 1));
        else
            fixtures.add(new UnderwayPropSpot(UnderwayProp.TRIPWIRE_EMITTER, a + PASSAGE_LOW, ENTRY_FLOOR + 1, wire, 1, 0));
    }

    /** Where the gallery bends, a guard room straight ahead watches whoever comes through a slit, with its own double door beside it. */
    private void guard(int cell, int in, boolean[] taken)
    {
        boolean along = Math.abs(in) == GRID;
        int step = Integer.signum(in);
        int i = cell / GRID + (along ? step : 0);
        int j = cell % GRID + (along ? 0 : step);
        if (isOffGrid(i, j) || taken[cell(i, j)])
            return;
        taken[cell(i, j)] = true;

        int run = (along ? cell / GRID : cell % GRID) * CELL;
        int side = (along ? cell % GRID : cell / GRID) * CELL;
        int near = step > 0 ? run + CELL_END : run + 1;
        int far = step > 0 ? run + CELL + CELL_END - 1 : run - CELL + 1;
        int wall = step > 0 ? run + CELL_END - 1 : run + 2;
        if (along)
            room(UnderwayRoomKind.GUARD_ROOM, near, side + 1, far, side + CELL_END - 1, ENTRY_FLOOR, ENTRY_HEIGHT);
        else
            room(UnderwayRoomKind.GUARD_ROOM, side + 1, near, side + CELL_END - 1, far, ENTRY_FLOOR, ENTRY_HEIGHT);
        turned(!along, null, UnderwayMaterial.DOOR, wall, ENTRY_FLOOR + 1, side + PASSAGE_LOW, wall, ENTRY_FLOOR + 2, side + PASSAGE_MIDDLE);
        turned(!along, null, UnderwayMaterial.EMBRASURE, wall, ENTRY_FLOOR + 2, side + PASSAGE_HIGH, wall, ENTRY_FLOOR + 2, side + PASSAGE_HIGH);
        // The gun stands inside the room, right behind its slit, and looks back down the gallery
        if (along)
            units.add(new UnderwayUnit(UnderwayUnitKind.EMBRASURE_GUN, wall + step, ENTRY_FLOOR + 2, side + PASSAGE_HIGH, -step, 0, true));
        else
            units.add(new UnderwayUnit(UnderwayUnitKind.EMBRASURE_GUN, side + PASSAGE_HIGH, ENTRY_FLOOR + 2, wall + step, 0, -step, true));
    }

    private void pit(int cell, int in)
    {
        int a = cell / GRID * CELL;
        int c = cell % GRID * CELL;
        room(UnderwayRoomKind.PIT, a + PASSAGE_LOW, c + PASSAGE_LOW, a + PASSAGE_HIGH, c + PASSAGE_HIGH, ENTRY_FLOOR - PIT_DEPTH, ENTRY_HEIGHT + PIT_DEPTH);
        if (Math.abs(in) == GRID)
            inAir(UnderwayMaterial.GRATING, a + PASSAGE_LOW, ENTRY_FLOOR, c + PASSAGE_MIDDLE, a + PASSAGE_HIGH, ENTRY_FLOOR, c + PASSAGE_MIDDLE);
        else
            inAir(UnderwayMaterial.GRATING, a + PASSAGE_MIDDLE, ENTRY_FLOOR, c + PASSAGE_LOW, a + PASSAGE_MIDDLE, ENTRY_FLOOR, c + PASSAGE_HIGH);
        // A beam crosses the middle of the grating, and drops it under whoever breaks it
        if (Math.abs(in) == GRID)
            fixtures.add(new UnderwayPropSpot(UnderwayProp.TRIPWIRE_EMITTER, a + PASSAGE_MIDDLE, ENTRY_FLOOR + 1, c + PASSAGE_LOW, 0, 1));
        else
            fixtures.add(new UnderwayPropSpot(UnderwayProp.TRIPWIRE_EMITTER, a + PASSAGE_LOW, ENTRY_FLOOR + 1, c + PASSAGE_MIDDLE, 1, 0));
    }

    private void sideRoom(UnderwayRoomKind kind, int from, int to)
    {
        int a = to / GRID * CELL;
        int c = to % GRID * CELL;
        room(kind, a + 1, c + 1, a + CELL_END - 1, c + CELL_END - 1, ENTRY_FLOOR, ENTRY_HEIGHT);
        int low = Math.min(from, to);
        int lowA = low / GRID * CELL;
        int lowC = low % GRID * CELL;
        boolean leavesLow = from == low;
        boolean along = from / GRID != to / GRID;
        int first = (along ? lowA : lowC) + (leavesLow ? PASSAGE_HIGH + 1 : CELL_END);
        int last = (along ? lowA : lowC) + (leavesLow ? CELL : CELL + PASSAGE_LOW - 1);
        int side = (along ? lowC : lowA) + PASSAGE_LOW;
        if (along)
            opening(first, side, last, side + 1, ENTRY_FLOOR, DOOR_HEIGHT);
        else
            opening(side, first, side + 1, last, ENTRY_FLOOR, DOOR_HEIGHT);
        // The shutter closes the doorway flush with the gallery's wall
        if (SHUTTERED.contains(kind))
        {
            int flush = leavesLow ? first : last;
            turned(!along, null, UnderwayMaterial.SHUTTER, flush, ENTRY_FLOOR + 1, side, flush, ENTRY_FLOOR + DOOR_HEIGHT, side + 1);
        }
    }
}
