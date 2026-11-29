package net.voxelindustry.voidheart.common.world.atelier;

import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;

import java.util.List;
import java.util.Random;

import static net.voxelindustry.voidheart.common.world.atelier.AtelierPlan.*;
import static net.voxelindustry.voidheart.common.world.atelier.AtelierProp.*;
import static net.voxelindustry.voidheart.common.world.daedalus.Compass.EAST;
import static net.voxelindustry.voidheart.common.world.daedalus.Compass.NORTH;
import static net.voxelindustry.voidheart.common.world.daedalus.Compass.SOUTH;
import static net.voxelindustry.voidheart.common.world.daedalus.Compass.WEST;

/**
 * Dresses every bay of the plan, the same in every atelier: the instruments of the astronomer's side, the factory's machines, the cradles the
 * Dragoons were built in, the study, and the lamps. A prop only stands where all of it fits and what it hangs on is there, and nothing stands
 * in a doorway, so every room stays reached.
 */
final class AtelierFurnisher
{
    private static final long SEED = 0x4B45524EL;
    private static final int GALLERY = GALLERY_FLOOR + 1;
    private static final int FOUNDRY = FOUNDRY_FLOOR + 1;
    private static final int OBSERVATORY = OBSERVATORY_FLOOR + 1;
    /** Wall lamps hang this high over a floor, out of a head's way. */
    private static final int LAMP_RISE = 3;

    private final AtelierPlan plan;
    private final Random random = new Random(SEED);

    private AtelierFurnisher(AtelierPlan plan)
    {
        this.plan = plan;
    }

    static void furnish(AtelierPlan plan)
    {
        var furnisher = new AtelierFurnisher(plan);
        furnisher.forecourt();
        furnisher.hallOfInstruments();
        furnisher.orreryHall();
        furnisher.grandStair();
        furnisher.opticsGrindery();
        furnisher.archive();
        furnisher.draftingHall();
        furnisher.foundry();
        furnisher.boilerHall();
        furnisher.assemblyBay();
        furnisher.stores();
        furnisher.vault();
        furnisher.calculatingEngine();
        furnisher.starChartRoom();
        furnisher.study();
        furnisher.spiralLamps(29, 82, FOUNDRY_FLOOR, OBSERVATORY_FLOOR + 3);
        furnisher.spiralLamps(mirrorX(33), 82, FOUNDRY_FLOOR, OBSERVATORY_FLOOR + 3);
        furnisher.spiralLamps(62, 6, FOUNDRY_FLOOR, OBSERVATORY_FLOOR + 3);
    }

    private static int mirrorX(int x)
    {
        return 2 * CENTRE_X - x;
    }

    private void forecourt()
    {
        put(LAMP_STANDARD, 47, GALLERY, 113, SOUTH);
        put(LAMP_STANDARD, 65, GALLERY, 113, SOUTH);
        put(WALL_LAMP, 49, GALLERY + LAMP_RISE, 117, NORTH);
        put(WALL_LAMP, 63, GALLERY + LAMP_RISE, 117, NORTH);
    }

    /** Cases along the walls, and down the middle the instruments in procession from the door to the balcony, leaving the crossing to the side bays clear. */
    private void hallOfInstruments()
    {
        var room = plan.room(AtelierRoomKind.HALL_OF_INSTRUMENTS);
        for (int z : new int[] { 90, 92, 94, 105, 107 })
            backed(INSTRUMENT_CASE, room, WEST, z, GALLERY);
        put(MURAL_QUADRANT, room.x0(), GALLERY, 101, EAST);
        for (int z : new int[] { 90, 101, 103, 105, 107 })
            backed(INSTRUMENT_CASE, room, EAST, z, GALLERY);
        backed(ASTRONOMICAL_CLOCK, room, EAST, 93, GALLERY);
        put(CELESTIAL_GLOBE, 53, GALLERY, 106, SOUTH);
        put(CELESTIAL_GLOBE, 59, GALLERY, 106, SOUTH);
        put(ARMILLARY_SPHERE, 55, GALLERY, 102, SOUTH);
        put(STANDING_ASTROLABE, 53, GALLERY, 94, SOUTH);
        put(STANDING_ASTROLABE, 59, GALLERY, 94, SOUTH);
        put(VITRINE, 54, GALLERY, 91, SOUTH);
        put(VITRINE, 58, GALLERY, 91, SOUTH);
        wallLamps(room, GALLERY + LAMP_RISE, 4);
        for (int z = 92; z <= 104; z += 6)
            chandelier(CENTRE_X, room.floorY() + room.height(), z, room.height() - 6);
    }

    /** Lamps round the drum over the star chart and round the balcony's wall, set between the piers and the arches. */
    private void orreryHall()
    {
        lampsRound(ARENA_RADIUS - 0.5, FOUNDRY + LAMP_RISE);
        lampsRound(BALCONY_RADIUS - 0.5, GALLERY + LAMP_RISE);
        // The ways off the balcony to the Drafting Hall and to the ledge over the Assembly Bay
        for (int z = 31; z <= 35; z += 4)
        {
            put(WALL_LAMP, 76, GALLERY + LAMP_RISE, z, EAST);
            put(WALL_LAMP, mirrorX(76), GALLERY + LAMP_RISE, z, WEST);
        }
    }

    /** Wall lamps down both flights, above the heads of those going down. */
    private void grandStair()
    {
        for (int x : new int[] { 45, 49, 53 })
        {
            int surface = Math.max(FOUNDRY, Math.min(GALLERY, GALLERY - (x - 43)));
            put(WALL_LAMP, x, surface + LAMP_RISE, 84, NORTH);
            put(WALL_LAMP, mirrorX(x), surface + LAMP_RISE, 84, NORTH);
        }
    }

    /** Lathes, wheels and benches along the south wall, lens tables along the north, and telescopes on tripods either side of the way through. */
    private void opticsGrindery()
    {
        var room = plan.room(AtelierRoomKind.OPTICS_GRINDERY);
        var benches = List.of(LENS_LATHE, POLISHING_BENCH, GRINDING_WHEEL, LENS_LATHE, POLISHING_BENCH, WORK_TABLE, GRINDING_WHEEL, LENS_LATHE, WORK_TABLE, POLISHING_BENCH);
        int x = room.x0() + 2;
        for (var bench : benches)
        {
            if (backed(bench, room, SOUTH, x, GALLERY))
            {
                if (bench == WORK_TABLE)
                    put(random.nextBoolean() ? LENS_TRAY : PRISM_STAND, x, GALLERY + 1, room.z1(), NORTH);
                else if (bench != GRINDING_WHEEL)
                    put(STOOL, x, GALLERY, room.z1() - 1, NORTH);
            }
            x += bench.width() + 2;
        }
        for (x = room.x0() + 2; x < room.x1() - 1; x += 3)
        {
            if (x >= 36 && x <= 41)
                continue;
            if (backed(WORK_TABLE, room, NORTH, x, GALLERY))
            {
                var top = switch (random.nextInt(3))
                {
                    case 0 -> LEY_LENS;
                    case 1 -> LENS_TRAY;
                    default -> PRISM_STAND;
                };
                put(top, x, GALLERY + 1, room.z0(), SOUTH);
            }
            hang(LENS_RACK, x, GALLERY + 3, room.z0(), SOUTH);
        }
        for (int z : new int[] { 93, 102 })
            backed(INSTRUMENT_CASE, room, WEST, z, GALLERY);
        for (x = 14; x <= 38; x += 8)
        {
            put(TELESCOPE_TRIPOD, x, GALLERY, 94, NORTH);
            put(TELESCOPE_TRIPOD, x + 4, GALLERY, 101, SOUTH);
        }
        wallLamps(room, GALLERY + LAMP_RISE, 6);
        ceilingLamps(room, 8, 9);
    }

    /** Folio shelves round the walls and in stacks, with ladders, and lecterns, desks and chart cabinets by the way in. */
    private void archive()
    {
        var room = plan.room(AtelierRoomKind.ARCHIVE);
        for (int x = 78; x <= room.x1(); x++)
            backed(FOLIO_SHELF, room, NORTH, x, GALLERY);
        for (int x = room.x0() + 4; x <= room.x1(); x++)
            backed(FOLIO_SHELF, room, SOUTH, x, GALLERY);
        for (int z = room.z0() + 1; z < room.z1(); z++)
            backed(FOLIO_SHELF, room, EAST, z, GALLERY);
        for (int stack = 79; stack <= 97; stack += 6)
        {
            for (int z = 93; z <= 103; z++)
            {
                if (z >= 97 && z <= 99)
                    continue;
                put(FOLIO_SHELF, stack, GALLERY, z, WEST);
                put(FOLIO_SHELF, stack + 1, GALLERY, z, EAST);
            }
        }
        for (int x : new int[] { 84, 96 })
            put(LIBRARY_LADDER, x, GALLERY, room.z0() + 1, SOUTH);
        put(LIBRARY_LADDER, 90, GALLERY, room.z1() - 1, NORTH);
        put(CHART_CABINET, 66, GALLERY, room.z0(), SOUTH);
        put(CHART_CABINET, 69, GALLERY, room.z0(), SOUTH);
        put(MAP_TUBE_RACK, room.x0(), GALLERY, room.z1(), NORTH);
        put(MAP_TUBE_RACK, room.x0() + 1, GALLERY, room.z1(), NORTH);
        put(CHAINED_LECTERN, 69, GALLERY, 93, EAST);
        put(CHAINED_LECTERN, 69, GALLERY, 103, EAST);
        put(READING_DESK, 72, GALLERY, 94, SOUTH);
        put(STOOL, 72, GALLERY, 95, SOUTH);
        put(READING_DESK, 72, GALLERY, 102, NORTH);
        put(STOOL, 73, GALLERY, 101, NORTH);
        wallLamps(room, GALLERY + LAMP_RISE, 6);
        ceilingLamps(room, 6, 7);
    }

    /** Rows of drafting tables with a stool before each, plan presses and racks along the walls, and armatures of automata on the east wall. */
    private void draftingHall()
    {
        var room = plan.room(AtelierRoomKind.DRAFTING_HALL);
        for (int z = 7; z <= 22; z += 5)
        {
            for (int x = 82; x <= 102; x += 5)
            {
                if (put(random.nextInt(3) == 0 ? DRAFTING_TABLE_AUTOMATON : DRAFTING_TABLE, x, GALLERY, z, NORTH))
                    put(STOOL, x + random.nextInt(2), GALLERY, z - 1, SOUTH);
            }
        }
        for (int x = room.x0() + 4; x <= room.x1(); x++)
        {
            var piece = x % 3 == 0 ? PLAN_RACK : PLAN_PRESS;
            backed(piece, room, NORTH, x, GALLERY);
            if (x % 4 == 0)
                hang(x % 8 == 0 ? T_SQUARE : PINNED_SKETCHES, x, GALLERY + 2, room.z0(), SOUTH);
        }
        for (int z = room.z0() + 3, i = 0; z <= room.z1() - 2; z += 3, i++)
        {
            if (i % 2 == 0)
                backed(MODEL_ARMATURE, room, EAST, z, GALLERY);
            else if (backed(WORK_TABLE, room, EAST, z, GALLERY))
                put(List.of(ARM_MODELS, COMPASSES, INK_AND_QUILLS).get(i / 2 % 3), room.x1(), GALLERY + 1, z, WEST);
            hang(PINNED_SKETCHES, room.x1(), GALLERY + 2, z + 1, WEST);
        }
        for (int z = room.z0() + 2; z <= room.z1() - 3; z += 4)
        {
            if (backed(WORK_TABLE, room, WEST, z, GALLERY))
                put(INK_AND_QUILLS, room.x0(), GALLERY + 1, z, EAST);
            backed(PLAN_BIN, room, WEST, z + 2, GALLERY);
        }
        wallLamps(room, GALLERY + LAMP_RISE, 6);
        ceilingLamps(room, 10, 5);
    }

    /** Crucibles on their gantries along the west wall with moulds before them, drop hammers along the east, and the smiths' floor between. */
    private void foundry()
    {
        var room = plan.room(AtelierRoomKind.FOUNDRY);
        for (int z : new int[] { 34, 44, 70, 78 })
        {
            if (put(CRUCIBLE_GANTRY, room.x0(), FOUNDRY, z, EAST))
            {
                put(CASTING_MOULD_BLADE, room.x0() + 3, FOUNDRY, z, EAST);
                put(CASTING_MOULD_HAMMER, room.x0() + 3, FOUNDRY, z + 1, EAST);
                put(CASTING_MOULD_PLATE, room.x0() + 4, FOUNDRY, z, EAST);
            }
        }
        for (int z : new int[] { 34, 38, 42, 66, 70, 74 })
            backed(DROP_HAMMER, room, EAST, z, FOUNDRY);
        put(QUENCH_TROUGH, 10, FOUNDRY, 40, NORTH);
        put(QUENCH_TROUGH, 10, FOUNDRY, 72, NORTH);
        put(ANVIL, 15, FOUNDRY, 38, WEST);
        put(ANVIL, 15, FOUNDRY, 76, WEST);
        put(ANVIL, 8, FOUNDRY, 50, EAST);
        put(RIVET_FORGE, 16, FOUNDRY, 48, SOUTH);
        put(RIVET_FORGE, 16, FOUNDRY, 66, NORTH);
        for (int x : new int[] { 4, 7, 10, 17, 20, 23 })
            put(x % 2 == 0 ? INGOT_STACK : PLATE_STACK, x, FOUNDRY, room.z0(), SOUTH);
        standards(13, 33, 83);
        put(SLAG_CART, 11, FOUNDRY, 46, EAST);
        put(SLAG_CART, 12, FOUNDRY, 64, WEST);
        for (int z = room.z0() + 4; z <= room.z1(); z += 8)
            hang(TONGS_RACK, room.x1(), FOUNDRY + 3, z, WEST);
        wallLamps(room, FOUNDRY + LAMP_RISE, 6);
    }

    /** Three great boilers on the east wall with their cell bunkers, the flywheel by the arch, and pipes, gauges and valves along the walls. */
    private void boilerHall()
    {
        var room = plan.room(AtelierRoomKind.BOILER_HALL);
        for (int z : new int[] { 34, 44, 72 })
        {
            if (put(GREAT_BOILER, room.x1() - 2, FOUNDRY, z, WEST))
            {
                put(CELL_BUNKER, room.x1(), FOUNDRY, z + 4, WEST);
                hang(UnderwayProp.PRESSURE_GAUGE, room.x1(), FOUNDRY + 2, z + 7, WEST);
                hang(STOKER_TOOLS, room.x1(), FOUNDRY + 3, z + 6, WEST);
            }
        }
        put(FLYWHEEL, 96, FOUNDRY, 63, NORTH);
        standards(mirrorX(13), 33, 83);
        for (int z : new int[] { 40, 50, 68, 78 })
        {
            hang(STEAM_MANIFOLD, room.x0(), FOUNDRY + 4, z, EAST);
            hang(UnderwayProp.VALVE, room.x0(), FOUNDRY + 1, z + 3, EAST);
        }
        for (int x = room.x0(); x <= room.x1(); x++)
        {
            hang(UnderwayProp.PIPES, x, FOUNDRY + 6, room.z0(), SOUTH);
            hang(UnderwayProp.PIPES, x, FOUNDRY + 6, room.z1(), NORTH);
        }
        for (int z = room.z0() + 3; z <= room.z1(); z += 10)
            hang(UnderwayProp.PRESSURE_GAUGE, room.x0(), FOUNDRY + 2, z, EAST);
        wallLamps(room, FOUNDRY + LAMP_RISE, 6);
    }

    /** Dragoons half built in their cradles along the north wall and down the middle, racks of spare arms on the west, and parts and benches. */
    private void assemblyBay()
    {
        var room = plan.room(AtelierRoomKind.ASSEMBLY_BAY);
        var stages = List.of(DRAGOON_CRADLE_FRAME, DRAGOON_CRADLE_LIMBED, DRAGOON_CRADLE_PLATED, DRAGOON_CRADLE_LIMBED, DRAGOON_CRADLE_FRAME, DRAGOON_CRADLE_PLATED,
                DRAGOON_CRADLE_LIMBED);
        for (int i = 0; i < stages.size(); i++)
            put(stages.get(i), 5 + 5 * i, FOUNDRY, room.z0(), SOUTH);
        put(DRAGOON_CRADLE_PLATED, 20, FOUNDRY, 12, SOUTH);
        put(DRAGOON_CRADLE_FRAME, 30, FOUNDRY, 12, SOUTH);
        var racks = List.of(ARM_RACK_SWORDS, ARM_RACK_HAMMERS, ARM_RACK_ARBALESTS);
        for (int z = room.z0() + 5; z <= room.z1() - 1; z++)
            backed(racks.get(z % racks.size()), room, WEST, z, FOUNDRY);
        for (int z = room.z0() + 6; z <= room.z1() - 2; z += 4)
        {
            hang(FACEPLATE_SHELF, room.x1(), FOUNDRY + 1, z, WEST);
            hang(FACEPLATE_SHELF, room.x1(), FOUNDRY + 3, z + 1, WEST);
        }
        backed(VICE_BENCH, room, EAST, 13, FOUNDRY);
        backed(VICE_BENCH, room, EAST, 21, FOUNDRY);
        for (int z : new int[] { 10, 18, 24 })
            backed(z == 18 ? GEAR_CRATE : PARTS_BIN, room, EAST, z, FOUNDRY);
        put(TORSO_TRESTLE, 6, FOUNDRY, 21, NORTH);
        put(TORSO_TRESTLE, 22, FOUNDRY, 22, NORTH);
        put(SPRING_COILS, 9, FOUNDRY, 18, NORTH);
        put(UnderwayProp.CABLE_REEL, 18, FOUNDRY, 24, EAST);
        put(UnderwayProp.CABLE_REEL, 27, FOUNDRY, 20, NORTH);
        put(GEAR_CRATE, 26, FOUNDRY, 24, NORTH);
        put(PARTS_BIN, 30, FOUNDRY, 24, NORTH);
        put(STOOL, 34, FOUNDRY, 19, NORTH);
        for (int x : new int[] { 9, 19, 29, 37 })
            put(LAMP_STANDARD, x, FOUNDRY, 8, SOUTH);
        for (int x : new int[] { 16, 26, 36 })
            put(LAMP_STANDARD, x, FOUNDRY, 18, SOUTH);
        wallLamps(room, FOUNDRY + LAMP_RISE, 6);
    }

    /** Rows of shelving and crates under a line shaft, lit from the ceiling. */
    private void stores()
    {
        var room = plan.room(AtelierRoomKind.STORES);
        var goods = List.of(UnderwayProp.SHELVING, UnderwayProp.CRATE_STACK, UnderwayProp.CRATE, UnderwayProp.DRUM, UnderwayProp.CANISTERS, UnderwayProp.CELL_CASES,
                UnderwayProp.CARBOYS, UnderwayProp.SHELVING);
        for (int x = 83; x <= 107; x += 6)
        {
            for (int z = room.z0() + 2; z <= room.z1() - 3; z++)
            {
                if (z == 14 || z == 15)
                    continue;
                put(goods.get(random.nextInt(goods.size())), x, FOUNDRY, z, WEST);
                put(goods.get(random.nextInt(goods.size())), x + 1, FOUNDRY, z, EAST);
            }
        }
        int top = room.floorY() + room.height();
        for (int x = room.x0() + 1; x < room.x1(); x++)
        {
            for (int z : new int[] { 8, 20 })
                put(x % 4 == 0 ? LINE_SHAFT_HANGER : LINE_SHAFT, x, top, z, NORTH);
        }
        for (int x = 86; x <= 104; x += 6)
            for (int z : new int[] { 4, 11, 18, 25 })
                chandelier(x, top, z, 3);
        for (int x : new int[] { 97, 101 })
            put(GANTRY_HOOK, x, top, 26, SOUTH);
        wallLamps(room, FOUNDRY + LAMP_RISE, 6);
    }

    /** Racks of Kernacian weapons round the walls, and lamps beside where the reward stands. */
    private void vault()
    {
        var room = plan.room(AtelierRoomKind.VAULT);
        for (int z = room.z0() + 2; z <= room.z1() - 2; z += 2)
        {
            backed(WEAPON_RACK, room, EAST, z, FOUNDRY);
            backed(WEAPON_RACK, room, WEST, z, FOUNDRY);
        }
        put(LAMP_STANDARD, REWARD_X - 3, FOUNDRY, REWARD_Z, SOUTH);
        put(LAMP_STANDARD, REWARD_X + 3, FOUNDRY, REWARD_Z, SOUTH);
        wallLamps(room, FOUNDRY + LAMP_RISE, 4);
    }

    /** A wall of the calculating engine's gear drums on each long side, tally boards, and the clerks' tables. */
    private void calculatingEngine()
    {
        var room = plan.room(AtelierRoomKind.CALCULATING_ENGINE);
        for (int x = room.x0() + 1; x + 2 < room.x1(); x += 4)
        {
            put(CALCULATING_ENGINE, x, OBSERVATORY, room.z1(), NORTH);
            put(CALCULATING_ENGINE, x, OBSERVATORY, room.z0(), SOUTH);
        }
        for (int z = room.z0() + 3; z <= room.z1() - 3; z += 3)
            hang(TALLY_BOARD, room.x0(), OBSERVATORY + 1, z, EAST);
        for (int x = 22; x <= 40; x += 6)
        {
            if (put(WORK_TABLE, x, OBSERVATORY, 95, NORTH))
            {
                put(INK_AND_QUILLS, x, OBSERVATORY + 1, 95, NORTH);
                put(STOOL, x, OBSERVATORY, 94, NORTH);
            }
            if (put(WORK_TABLE, x, OBSERVATORY, 99, SOUTH))
                put(STOOL, x, OBSERVATORY, 100, SOUTH);
        }
        ceilingLamps(room, 6, 5);
        // The corridor behind the Hall of Instruments, over to the star chart room
        for (int x = 49; x <= 63; x += 4)
            put(HANGING_LAMP, x, OBSERVATORY + 3, 97, SOUTH);
    }

    /** The great telescope trained on the scrying glass, chart tables, a quadrant and a clock. */
    private void starChartRoom()
    {
        var room = plan.room(AtelierRoomKind.STAR_CHART_ROOM);
        hang(SCRYING_GLASS, room.x1(), OBSERVATORY + 1, 95, WEST);
        put(GREAT_TELESCOPE, room.x1() - 5, OBSERVATORY, 96, EAST);
        for (int x : new int[] { 71, 79 })
        {
            put(STAR_CHART_TABLE, x, OBSERVATORY, 93, NORTH);
            put(STAR_CHART_TABLE, x, OBSERVATORY, 100, SOUTH);
        }
        hang(MURAL_QUADRANT, 78, OBSERVATORY + 1, room.z1(), NORTH);
        backed(ASTRONOMICAL_CLOCK, room, SOUTH, 70, OBSERVATORY);
        put(CELESTIAL_GLOBE, 88, OBSERVATORY, 101, SOUTH);
        put(STOOL, 72, OBSERVATORY, 92, SOUTH);
        put(STOOL, 80, OBSERVATORY, 101, NORTH);
        ceilingLamps(room, 6, 5);
    }

    /**
     * Where Kernacien lived for decades: the desk the diary lies on with his chair before it, the bed in its corner, the cold hearth, shelves
     * of his own folios and a portrait turned to the wall. The place a reader stands at the desk stays clear.
     */
    private void study()
    {
        var room = plan.room(AtelierRoomKind.STUDY);
        put(WRITING_DESK, DIARY_X - 1, OBSERVATORY, DIARY_Z - 1, SOUTH);
        put(HIGH_CHAIR, DIARY_X - 1, OBSERVATORY, DIARY_Z, NORTH);
        put(CANDLESTICK, DIARY_X - 1, OBSERVATORY + 1, DIARY_Z - 1, SOUTH);
        put(HEARTH, room.x0(), OBSERVATORY, 14, EAST);
        put(BED, room.x0(), OBSERVATORY, room.z1() - 1, NORTH);
        put(STUDY_CHEST, room.x0(), OBSERVATORY, room.z1() - 2, NORTH);
        for (int x = 50; x <= 58; x++)
            backed(FOLIO_SHELF, room, SOUTH, x, OBSERVATORY);
        for (int z = 13; z <= room.z1(); z++)
            backed(FOLIO_SHELF, room, EAST, z, OBSERVATORY);
        hang(PORTRAIT_TURNED, 50, OBSERVATORY + 1, room.z0(), SOUTH);
        if (put(WORK_TABLE, 57, OBSERVATORY, 16, NORTH))
            put(SMALL_GLOBE, 57, OBSERVATORY + 1, 16, NORTH);
        if (put(WORK_TABLE, 58, OBSERVATORY, 16, NORTH))
            put(HOURGLASS, 58, OBSERVATORY + 1, 16, NORTH);
        put(STOOL, 57, OBSERVATORY, 17, NORTH);
        chandelier(56, room.floorY() + room.height(), 16, 3);
        wallLamps(room, OBSERVATORY + LAMP_RISE, 6);
        put(WALL_LAMP, room.x0(), OBSERVATORY + LAMP_RISE, 10, EAST);
        put(WALL_LAMP, 56, OBSERVATORY + LAMP_RISE, room.z0(), SOUTH);
        put(WALL_LAMP, 60, OBSERVATORY + LAMP_RISE, room.z1(), NORTH);
    }

    /**
     * Wall lamps on the outer walls of a spiral stair's well, at each turn of the stair passing a lamp's column, high enough over that step to
     * stay out of a climber's way and under the next.
     */
    private void spiralLamps(int x0, int z0, int bottom, int top)
    {
        int last = 4;
        int[][] columns = { { 1, 0, SOUTH }, { last, 1, WEST }, { last - 1, last, NORTH }, { 0, last - 1, EAST } };
        for (int[] column : columns)
        {
            int x = x0 + column[0], z = z0 + column[1];
            for (int y = bottom; y < top; y++)
            {
                if (plan.material(x, y, z) == AtelierMaterial.AIR || !plan.isFree(x, y + 1, z))
                    continue;
                int lamp = y + 1 + LAMP_RISE;
                boolean clear = true;
                for (int above = y + 1; above <= lamp + 1; above++)
                    clear &= plan.isFree(x, above, z);
                if (clear)
                    put(WALL_LAMP, x, lamp, z, column[2]);
            }
        }
    }

    /** Lamps round the hall at a radius, between the piers and clear of the arches, each hung on the wall behind it. */
    private void lampsRound(double radius, int y)
    {
        for (int step = 0; step < 16; step++)
        {
            double angle = Math.toRadians(11.25 + 22.5 * step);
            double dx = Math.sin(angle), dz = -Math.cos(angle);
            int x = (int) Math.round(CENTRE_X + radius * dx), z = (int) Math.round(CENTRE_Z + radius * dz);
            int first = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? WEST : EAST) : (dz > 0 ? NORTH : SOUTH);
            int second = Math.abs(dx) > Math.abs(dz) ? (dz > 0 ? NORTH : SOUTH) : (dx > 0 ? WEST : EAST);
            // Inward first, then a little outward where an arch leaves no wall behind the nearer places
            for (double inward : new double[] { 0, 0.5, 1, 1.5, -0.5, -1 })
            {
                x = (int) Math.round(CENTRE_X + (radius - inward) * dx);
                z = (int) Math.round(CENTRE_Z + (radius - inward) * dz);
                if (put(WALL_LAMP, x, y, z, first) || put(WALL_LAMP, x, y, z, second))
                    break;
            }
        }
    }

    /** Lamp standards down the middle of a two-tier hall, which its wall lamps don't light. */
    private void standards(int x, int fromZ, int toZ)
    {
        for (int z = fromZ; z <= toZ; z += 8)
        {
            if (!put(LAMP_STANDARD, x, FOUNDRY, z, SOUTH))
                put(LAMP_STANDARD, x + 1, FOUNDRY, z + 1, SOUTH);
        }
    }

    /** Wall lamps along every wall of a room at a height, one every {@code spacing} blocks, on whatever wall is there. */
    private void wallLamps(AtelierRoom room, int y, int spacing)
    {
        for (int x = room.x0() + spacing / 2; x <= room.x1(); x += spacing)
        {
            put(WALL_LAMP, x, y, room.z0(), SOUTH);
            put(WALL_LAMP, x, y, room.z1(), NORTH);
        }
        for (int z = room.z0() + spacing / 2; z <= room.z1(); z += spacing)
        {
            put(WALL_LAMP, room.x0(), y, z, EAST);
            put(WALL_LAMP, room.x1(), y, z, WEST);
        }
    }

    /** Chandeliers hung over a room on chains, low enough to light its floor. */
    private void ceilingLamps(AtelierRoom room, int spacingX, int spacingZ)
    {
        int top = room.floorY() + room.height();
        for (int z = room.z0() + spacingZ / 2; z <= room.z1(); z += spacingZ)
            for (int x = room.x0() + spacingX / 2; x <= room.x1(); x += spacingX)
                chandelier(x, top, z, room.height() - 6);
    }

    /** Hangs a chandelier from the ceiling over a place, {@code drop} lengths of chain down, or as low as the chain reaches before something is in the way. */
    private void chandelier(int x, int top, int z, int drop)
    {
        int y = top;
        while (y > top - drop && plan.isFree(x, y - 1, z) && put(LAMP_CHAIN, x, y, z, SOUTH))
            y--;
        put(CHANDELIER, x, y, z, SOUTH);
    }

    /**
     * Stands a floor prop with its back to one of a room's walls, at a place along it, only where that wall is whole behind all of it, so it
     * never stands in a doorway.
     *
     * @param wall which of the room's walls: the way it lies from the room
     */
    private boolean backed(AtelierProp prop, AtelierRoom room, int wall, int along, int y)
    {
        int facing = Compass.opposite(wall);
        int x0 = switch (wall)
        {
            case WEST -> room.x0();
            case EAST -> room.x1() - prop.spanX(facing) + 1;
            default -> along;
        };
        int z0 = switch (wall)
        {
            case NORTH -> room.z0();
            case SOUTH -> room.z1() - prop.spanZ(facing) + 1;
            default -> along;
        };
        for (int across = 0; across < (wall == NORTH || wall == SOUTH ? prop.spanX(facing) : prop.spanZ(facing)); across++)
        {
            for (int up = 0; up < Math.max(2, prop.height()); up++)
            {
                int x = wall == NORTH || wall == SOUTH ? x0 + across : (wall == WEST ? room.x0() - 1 : room.x1() + 1);
                int z = wall == WEST || wall == EAST ? z0 + across : (wall == NORTH ? room.z0() - 1 : room.z1() + 1);
                if (plan.material(x, y + up, z) == AtelierMaterial.AIR)
                    return false;
            }
        }
        return put(prop, x0, y, z0, facing);
    }

    private boolean put(AtelierProp prop, int x0, int y, int z0, int facing)
    {
        return plan.place(prop, x0, y, z0, facing);
    }

    private boolean put(UnderwayProp prop, int x, int y, int z, int facing)
    {
        return plan.place(prop, x, y, z, facing);
    }

    /** Hangs a wall prop on the wall of the block it is set in, the side away from where it faces. */
    private boolean hang(AtelierProp prop, int x0, int y, int z0, int facing)
    {
        return put(prop, x0, y, z0, facing);
    }

    private boolean hang(UnderwayProp prop, int x, int y, int z, int facing)
    {
        return put(prop, x, y, z, facing);
    }
}
