package net.voxelindustry.voidheart.common.world.shores;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusCanvas;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusMaterial;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusTheme;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPlans;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonBlueprint;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonCell;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonLayout;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import net.voxelindustry.voidheart.common.world.dungeon.rooms.DungeonKit;
import net.voxelindustry.voidheart.common.world.dungeon.rooms.RoomCanvas;
import net.voxelindustry.voidheart.common.world.dungeon.rooms.RoomKind;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.function.IntBinaryOperator;

import static net.voxelindustry.voidheart.common.world.shores.ShoresTerrain.NONE;

/**
 * What each kind of wreck is cut from, sized before a place is found for it and then laid into its box: a dungeon hall drawn by its theme's room plans, a
 * tier of a Daedalus district's corner painted by its planner, or overworld land with its house, drawn here. Pure.
 */
final class WreckDrafts
{
    /** How deep a hall or corner sinks: its floor lies this far under the lowest sand round it. */
    private static final int SINK_LEAST = 2;
    private static final int SINK_MOST  = 4;

    // Halls
    private static final int HALL_CELLS      = 5;
    private static final int HALL_CELLS_TIDE = 4;
    private static final int HALL_STOREYS    = 3;
    private static final int HALL_LEAST_STOREYS = 2;
    /** A hall keeping less than this share of what its room built is drawn again, up to this many times. */
    private static final float HALL_KEPT     = 0.7F;
    private static final int   HALL_TRIES    = 8;
    /** A hall must keep a ring of walls from this high over its floor, over the deepest it sinks. */
    private static final int   HALL_STANDS_FROM = SINK_MOST + 2;
    private static final List<DungeonTheme> HALL_THEMES = Arrays.stream(DungeonTheme.values()).filter(theme -> theme != DungeonTheme.SALT_PITS).toList();
    /** What a hall keeps of its room: its masonry and furniture, never its hazards, lights, pools or anything holding a mob. */
    private static final Set<DungeonMaterial> HALL_KEEPS = EnumSet.of(
            DungeonMaterial.WALL, DungeonMaterial.WALL_TRIM, DungeonMaterial.PANEL, DungeonMaterial.MONOLITH, DungeonMaterial.FLOOR,
            DungeonMaterial.FLOOR_TRIM, DungeonMaterial.CEILING, DungeonMaterial.COLUMN, DungeonMaterial.STAIRS, DungeonMaterial.SLAB, DungeonMaterial.FENCE,
            DungeonMaterial.WINDOW, DungeonMaterial.RUNNER, DungeonMaterial.CANDLE, DungeonMaterial.CAMPFIRE, DungeonMaterial.CHAIN, DungeonMaterial.POOL_BED,
            DungeonMaterial.METAL_BLOCK, DungeonMaterial.METAL_CUT, DungeonMaterial.METAL_STAIRS, DungeonMaterial.METAL_SLAB, DungeonMaterial.METAL_WALL,
            DungeonMaterial.SOIL, DungeonMaterial.SUBSOIL, DungeonMaterial.PLANKS, DungeonMaterial.FRAME, DungeonMaterial.ROOF_STAIRS,
            DungeonMaterial.ROOF_SLAB, DungeonMaterial.WOOD_FENCE, DungeonMaterial.LOG, DungeonMaterial.LEAVES, DungeonMaterial.ROOTS, DungeonMaterial.CAP,
            DungeonMaterial.CAP_GILL, DungeonMaterial.STEM, DungeonMaterial.BOOKSHELF, DungeonMaterial.LECTERN, DungeonMaterial.FURNACE,
            DungeonMaterial.ANVIL, DungeonMaterial.CAULDRON, DungeonMaterial.BARREL, DungeonMaterial.HAY, DungeonMaterial.COBWEB, DungeonMaterial.PIPE,
            DungeonMaterial.PIPE_THIN, DungeonMaterial.GRATE, DungeonMaterial.CORAL_BLOCK, DungeonMaterial.WHALE_BONE, DungeonMaterial.VOID_ICE,
            DungeonMaterial.RIME_CRUST, DungeonMaterial.TILE, DungeonMaterial.TILE_CRAZED, DungeonMaterial.GLASS_FLOOR, DungeonMaterial.SAND,
            DungeonMaterial.GEODE_RIND, DungeonMaterial.CANOPY, DungeonMaterial.VELVET, DungeonMaterial.BOARDS, DungeonMaterial.MARBLE,
            DungeonMaterial.MARBLE_INLAY, DungeonMaterial.FRESCO, DungeonMaterial.ICON, DungeonMaterial.SEAT, DungeonMaterial.MUSIC_STAND,
            DungeonMaterial.TRUNK, DungeonMaterial.SANDBAG, DungeonMaterial.DRESSING_TABLE, DungeonMaterial.LITTER);

    /** What a moored hall keeps on top: its lights, still lit. */
    private static final Set<DungeonMaterial> MOORED_KEEPS = mooredKeeps();
    /** A moored hall is drawn from rooms this wide or wider, as many cells as its room allows up to the most. */
    private static final int MOORED_ROOM_LEAST  = 6;
    private static final int MOORED_CELLS_LEAST = 7;
    private static final int MOORED_CELLS_MOST  = 9;
    /** How deep under its floor a moored hall's masonry runs before its world's rock. */
    private static final int MOORED_FOOTING     = 2;

    // Corners
    private static final int CORNER_LEAST    = 22;
    private static final int CORNER_MOST     = 28;
    /** A corner keeps the block under its floor and this many over it. */
    private static final int CORNER_HEIGHT   = 13;
    /** How far from the middle of the Daedalus the district a corner was torn from lies, in districts. */
    private static final int DISTRICT_REACH  = 48;
    private static final int CORNER_TRIES    = 12;
    /** A tier whose floor covers this share of the corner, with this share of the blocks over it open, is worth taking. */
    private static final float CORNER_FLOOR       = 0.6F;
    private static final float CORNER_OPEN_LEAST  = 0.2F;
    private static final float CORNER_OPEN_MOST   = 0.75F;
    private static final int   CORNER_OPEN_UP     = 7;
    private static final long  DAEDALUS_SALT      = 0xDAED_A1L;
    private static final Set<DaedalusMaterial> CORNER_DROPS = EnumSet.of(
            DaedalusMaterial.AIR, DaedalusMaterial.OPENING, DaedalusMaterial.BOUND, DaedalusMaterial.WATER, DaedalusMaterial.LAMP,
            DaedalusMaterial.SHRINE_LAMP, DaedalusMaterial.VENT, DaedalusMaterial.CACHE, DaedalusMaterial.HATCH, DaedalusMaterial.SHROUD);
    /** A moored corner keeps its lamps, still lit. */
    private static final Set<DaedalusMaterial> MOORED_CORNER_DROPS = EnumSet.of(
            DaedalusMaterial.AIR, DaedalusMaterial.OPENING, DaedalusMaterial.BOUND, DaedalusMaterial.WATER, DaedalusMaterial.VENT, DaedalusMaterial.CACHE,
            DaedalusMaterial.HATCH, DaedalusMaterial.SHROUD);
    private static final int MOORED_CORNER_LEAST = 36;
    private static final int MOORED_CORNER_MOST  = 44;

    // Overworld land
    private static final int LAND_RADIUS_LEAST = 12;
    private static final int LAND_RADIUS_MOST  = 14;
    private static final int LAND_RADIUS_TIDE  = 10;
    /** The land falls off over this many blocks round its flat middle, a block for each. */
    private static final int LAND_SLOPE        = 3;
    private static final float LAND_WOBBLE     = 3;
    /** The torn side is where the land breaks off sheer instead of sloping, within this share of straight on. */
    private static final float TORN_ARC        = 0.6F;
    /** How deep the land's mass reaches under the sand it sank into. */
    private static final int LAND_SUNK         = 3;
    private static final int WOODS             = 3;
    private static final int HOUSE_WALL        = 3;
    private static final int PATH_LENGTH       = 6;
    private static final int GARDEN_ACROSS     = 5;
    private static final int GARDEN_ALONG      = 6;
    private static final int TUFT_ONE_IN       = 9;
    private static final int MOORED_RADIUS_LEAST = 24;
    private static final int MOORED_RADIUS_MOST  = 28;
    /** Under a moored piece of land, stone gives way to deepslate this far under its grass. */
    private static final int DEEPSLATE_UNDER     = 10;
    private static final float GRAVEL_SHARE      = 0.12F;
    private static final float TUFF_SHARE        = 0.08F;
    private static final int[][] SIDES = { { 0, -1 }, { 1, 0 }, { 0, 1 }, { -1, 0 } };

    private WreckDrafts()
    {
    }

    /** A wreck of some kind, sized, waiting for a place. */
    sealed interface Draft permits Hall, Corner, Land
    {
        ShoresWreck.Kind kind();

        /** The dungeon or Daedalus theme it was cut from, or its wood. */
        int theme();

        int width();

        int depth();

        /**
         * Lays it into its box, its footprint's north-west corner given.
         *
         * @return per column, the highest block wearing never cuts, or {@link Integer#MAX_VALUE} for a column left whole
         */
        IntBinaryOperator lay(ShoresWreck wreck, int footWest, int footNorth, SplittableRandom random, long seed);

        /** The least share of a column's height over its base that wearing leaves, and how much more noise may leave. */
        float keepLow();

        float keepSpan();

        /** Whether one side of it is broken open down to the sand. */
        boolean breach();

        /**
         * What a moored world is made of under its ground, a block this far under its ground's top, torn out of its world with it; 0 for nothing there.
         *
         * @param footWest  its footprint's west edge, as it was laid
         * @param footNorth its footprint's north edge
         */
        int stratum(int x, int y, int z, int under, int footWest, int footNorth, long seed);

        /** What a moored world's ground is laid of round what it brought, where the world gave nothing. */
        int ground();
    }

    /** A moored world of some kind, sized to about twice a wreck, or null for a Daedalus corner that found no tier worth taking. */
    static @Nullable Draft moored(ShoresWreck.Kind kind, long seed, SplittableRandom random)
    {
        return switch (kind)
        {
            case DUNGEON -> mooredHall(random);
            case DAEDALUS -> mooredCorner(seed, random);
            case OVERWORLD -> mooredLand(random);
        };
    }

    private static Set<DungeonMaterial> mooredKeeps()
    {
        var keeps = EnumSet.copyOf(HALL_KEEPS);
        keeps.addAll(EnumSet.of(DungeonMaterial.LANTERN, DungeonMaterial.GLOW, DungeonMaterial.CAP_GLOW, DungeonMaterial.SCONCE, DungeonMaterial.CANDELABRA,
                DungeonMaterial.CHANDELIER, DungeonMaterial.FOOTLIGHT, DungeonMaterial.LIMELIGHT, DungeonMaterial.FILL_LIGHT));
        return keeps;
    }

    /** A wreck's draft, or null for a Daedalus corner that found no tier worth taking. */
    static @Nullable Draft draft(ShoresWreck.Kind kind, boolean tide, long seed, SplittableRandom random)
    {
        return switch (kind)
        {
            case DUNGEON -> hall(tide, random);
            case DAEDALUS -> corner(seed, random);
            case OVERWORLD -> land(tide, random);
        };
    }

    /** The lowest land top over a wreck's footprint, which a sunk floor is measured from. */
    private static int lowestLand(ShoresWreck wreck, int footWest, int footNorth, int width, int depth)
    {
        int lowest = Integer.MAX_VALUE;
        for (int z = footNorth; z < footNorth + depth; z++)
        {
            for (int x = footWest; x < footWest + width; x++)
                lowest = Math.min(lowest, wreck.land(x, z));
        }
        return lowest;
    }

    private static IntBinaryOperator landBase(ShoresWreck wreck)
    {
        return wreck::land;
    }

    // ---- Dungeon halls ----

    static Hall hall(boolean tide, SplittableRandom random)
    {
        for (int attempt = 0; ; attempt++)
        {
            var hall = drawHall(tide, false, random);
            if (hall.keptShare() >= HALL_KEPT && hall.stands() || attempt >= HALL_TRIES)
                return hall;
        }
    }

    static Hall mooredHall(SplittableRandom random)
    {
        for (int attempt = 0; ; attempt++)
        {
            var hall = drawHall(false, true, random);
            if (hall.keptShare() >= HALL_KEPT && hall.stands() || attempt >= HALL_TRIES)
                return hall;
        }
    }

    private static Hall drawHall(boolean tide, boolean moored, SplittableRandom random)
    {
        var theme = HALL_THEMES.get(random.nextInt(HALL_THEMES.size()));
        var kit = DungeonKit.of(theme);
        var rooms = new ArrayList<RoomKind>();
        for (var room : kit.landmarks())
        {
            if (!room.isLeaf())
                rooms.add(room);
        }
        for (var room : kit.rooms())
        {
            if (!room.isLeaf())
                rooms.add(room);
        }
        if (moored && rooms.stream().anyMatch(room -> room.maxWidth() >= MOORED_ROOM_LEAST))
            rooms.removeIf(room -> room.maxWidth() < MOORED_ROOM_LEAST);
        int total = rooms.stream().mapToInt(RoomKind::weight).sum();
        int pick = random.nextInt(total);
        var room = rooms.getFirst();
        for (var candidate : rooms)
        {
            pick -= candidate.weight();
            if (pick < 0)
            {
                room = candidate;
                break;
            }
        }
        int cap = tide ? HALL_CELLS_TIDE : HALL_CELLS;
        int least = room.minWidth();
        if (moored)
        {
            cap = MOORED_CELLS_MOST;
            least = Math.max(least, Math.min(room.maxWidth(), MOORED_CELLS_LEAST));
        }
        int width = cells(least, room.maxWidth(), cap, random) * DungeonSize.CELL;
        int depth = cells(least, room.maxWidth(), cap, random) * DungeonSize.CELL;
        // A single storey would sink out of sight
        int height = cells(Math.max(HALL_LEAST_STOREYS, room.minHeight()), Math.max(HALL_LEAST_STOREYS, room.maxHeight()), HALL_STOREYS, random)
                     * DungeonSize.CELL;
        long roomSeed = random.nextLong();
        var blueprint = new DungeonBlueprint(DungeonSize.MEDIUM, theme, 2, DungeonLayout.FLOATING, roomSeed);
        var canvas = new RoomCanvas(width, height, depth, RandomSource.create(roomSeed), blueprint, true);
        room.builder().accept(canvas);
        canvas.finish();
        return new Hall(theme, canvas, moored);
    }

    private static int cells(int least, int most, int cap, SplittableRandom random)
    {
        int high = Math.max(least, Math.min(most, cap));
        return least + random.nextInt(high - least + 1);
    }

    /** A hall of one of the dungeons' themes, drawn whole by its room plan, then sunk level into the sand. */
    record Hall(DungeonTheme dungeonTheme, RoomCanvas canvas, boolean moored) implements Draft
    {
        @Override
        public ShoresWreck.Kind kind()
        {
            return ShoresWreck.Kind.DUNGEON;
        }

        @Override
        public int theme()
        {
            return dungeonTheme.ordinal();
        }

        @Override
        public int width()
        {
            return canvas.w + 1;
        }

        @Override
        public int depth()
        {
            return canvas.d + 1;
        }

        /** How much of what the room built a wreck keeps, some themes building theirs mostly of what it leaves out. */
        float keptShare()
        {
            int built = 0;
            int kept = 0;
            for (int y = 0; y <= canvas.h; y++)
            {
                for (int z = 0; z <= canvas.d; z++)
                {
                    for (int x = 0; x <= canvas.w; x++)
                    {
                        var material = canvas.get(x, y, z);
                        if (material.isOpen() || material == DungeonMaterial.FLUID)
                            continue;
                        built++;
                        if (HALL_KEEPS.contains(material))
                            kept++;
                    }
                }
            }
            return built == 0 ? 0 : kept / (float) built;
        }

        /** Whether it has walls standing over the sand once sunk, at least a ring of them, not only a floor open to the sky. */
        boolean stands()
        {
            int standing = 0;
            for (int y = HALL_STANDS_FROM; y <= canvas.h; y++)
            {
                for (int z = 0; z <= canvas.d; z++)
                {
                    for (int x = 0; x <= canvas.w; x++)
                    {
                        if (HALL_KEEPS.contains(canvas.get(x, y, z)))
                            standing++;
                    }
                }
            }
            return standing >= 2 * (canvas.w + canvas.d);
        }

        @Override
        public IntBinaryOperator lay(ShoresWreck wreck, int footWest, int footNorth, SplittableRandom random, long seed)
        {
            int floor = lowestLand(wreck, footWest, footNorth, width(), depth()) - (moored ? 0 : SINK_LEAST + random.nextInt(SINK_MOST - SINK_LEAST + 1));
            var keeps = moored ? MOORED_KEEPS : HALL_KEEPS;
            for (int y = -1; y <= canvas.h; y++)
            {
                for (int z = 0; z <= canvas.d; z++)
                {
                    for (int x = 0; x <= canvas.w; x++)
                    {
                        short cell = canvas.rawCell(x, y + RoomCanvas.BELOW, z);
                        if (keeps.contains(DungeonCell.material(cell)))
                            wreck.set(footWest + x, floor + y, footNorth + z, cell & ShoresWreck.CODE);
                    }
                }
            }
            return landBase(wreck);
        }

        @Override
        public int stratum(int x, int y, int z, int under, int footWest, int footNorth, long seed)
        {
            return DungeonCell.of(under <= MOORED_FOOTING ? DungeonMaterial.WALL
                                  : ShoresNoise.hash(x, y * 31 + z, seed + 83) < GRAVEL_SHARE ? DungeonMaterial.ROCK_NATIVE : DungeonMaterial.ROCK) & ShoresWreck.CODE;
        }

        @Override
        public int ground()
        {
            return DungeonCell.of(DungeonMaterial.FLOOR) & ShoresWreck.CODE;
        }

        @Override
        public float keepLow()
        {
            return 0.3F;
        }

        @Override
        public float keepSpan()
        {
            return 0.8F;
        }

        @Override
        public boolean breach()
        {
            return true;
        }
    }

    // ---- Daedalus corners ----

    static @Nullable Corner corner(long seed, SplittableRandom random)
    {
        return corner(seed, random, false);
    }

    static @Nullable Corner mooredCorner(long seed, SplittableRandom random)
    {
        return corner(seed, random, true);
    }

    private static @Nullable Corner corner(long seed, SplittableRandom random, boolean moored)
    {
        long districtSeed = seed ^ DAEDALUS_SALT;
        int least = moored ? MOORED_CORNER_LEAST : CORNER_LEAST;
        int most = moored ? MOORED_CORNER_MOST : CORNER_MOST;
        for (int attempt = 0; attempt < CORNER_TRIES; attempt++)
        {
            var district = new DistrictPos(random.nextInt(-DISTRICT_REACH, DISTRICT_REACH + 1), random.nextInt(-DISTRICT_REACH, DISTRICT_REACH + 1));
            int width = random.nextInt(least, most + 1);
            int depth = random.nextInt(least, most + 1);
            int corner = random.nextInt(4);
            int minX = district.originX() + ((corner & 1) == 0 ? 0 : DistrictPos.SIZE - width);
            int minZ = district.originZ() + ((corner & 2) == 0 ? 0 : DistrictPos.SIZE - depth);
            var canvas = new DaedalusCanvas(width, depth);
            canvas.reset(minX, minZ);
            DistrictPlans.paint(districtSeed, canvas);
            int tier = tier(canvas, random);
            if (tier >= 0)
                return new Corner(DaedalusTheme.at(district), canvas, tier, moored);
        }
        return null;
    }

    /** Whether a place of the corner was open in its district, a room's or passage's air, as the canvas holds it. */
    private static boolean open(DaedalusCanvas canvas, int x, int y, int z)
    {
        if (x < canvas.minX() || x > canvas.maxX() || z < canvas.minZ() || z > canvas.maxZ() || y < 0 || y > DistrictPos.TOP_Y)
            return false;
        int material = canvas.raw(x, y, z);
        return material < DaedalusCanvas.PROP_BASE && DaedalusMaterial.of(material).isPassable();
    }

    /** A tier of the corner with a floor across it and rooms carved over it, or -1 for none. */
    private static int tier(DaedalusCanvas canvas, SplittableRandom random)
    {
        var fits = new ArrayList<Integer>();
        float area = canvas.width * canvas.depth;
        for (int tier = 1; tier < DistrictPos.TIERS - 2; tier++)
        {
            int floorY = DistrictPos.floorY(tier);
            int floor = 0;
            int open = 0;
            for (int z = canvas.minZ(); z <= canvas.maxZ(); z++)
            {
                for (int x = canvas.minX(); x <= canvas.maxX(); x++)
                {
                    if (!open(canvas, x, floorY, z))
                        floor++;
                    for (int y = floorY + 1; y <= floorY + CORNER_OPEN_UP; y++)
                    {
                        if (open(canvas, x, y, z))
                            open++;
                    }
                }
            }
            float openShare = open / (area * CORNER_OPEN_UP);
            if (floor / area >= CORNER_FLOOR && openShare >= CORNER_OPEN_LEAST && openShare <= CORNER_OPEN_MOST)
                fits.add(tier);
        }
        return fits.isEmpty() ? -1 : fits.get(random.nextInt(fits.size()));
    }

    /** Whether the mass a district is carved from borders a room or passage there, so it stands as that room's wall. */
    private static boolean bordersOpen(DaedalusCanvas canvas, int x, int y, int z)
    {
        for (int dy = -1; dy <= 1; dy++)
        {
            for (int dz = -1; dz <= 1; dz++)
            {
                for (int dx = -1; dx <= 1; dx++)
                {
                    if (open(canvas, x + dx, y + dy, z + dz))
                        return true;
                }
            }
        }
        return false;
    }

    /** A tier of the corner of a district far off in the Daedalus, its rooms' walls standing without the mass round them, its floor sunk level into the sand. */
    record Corner(DaedalusTheme daedalusTheme, DaedalusCanvas canvas, int tier, boolean moored) implements Draft
    {
        @Override
        public ShoresWreck.Kind kind()
        {
            return ShoresWreck.Kind.DAEDALUS;
        }

        @Override
        public int theme()
        {
            return daedalusTheme.ordinal();
        }

        @Override
        public int width()
        {
            return canvas.width;
        }

        @Override
        public int depth()
        {
            return canvas.depth;
        }

        @Override
        public IntBinaryOperator lay(ShoresWreck wreck, int footWest, int footNorth, SplittableRandom random, long seed)
        {
            int floor = lowestLand(wreck, footWest, footNorth, width(), depth()) - (moored ? 0 : SINK_LEAST + random.nextInt(SINK_MOST - SINK_LEAST + 1));
            int from = DistrictPos.floorY(tier);
            var drops = moored ? MOORED_CORNER_DROPS : CORNER_DROPS;
            for (int y = -1; y <= CORNER_HEIGHT; y++)
            {
                for (int z = 0; z < canvas.depth; z++)
                {
                    for (int x = 0; x < canvas.width; x++)
                    {
                        int sourceX = canvas.minX() + x;
                        int sourceZ = canvas.minZ() + z;
                        int material = canvas.raw(sourceX, from + y, sourceZ);
                        if (material < DaedalusCanvas.PROP_BASE && drops.contains(DaedalusMaterial.of(material)))
                            continue;
                        // The mass the district is carved from stands only as the walls of its rooms, so the corner reads as their ruin
                        if (material == DaedalusMaterial.FILL.ordinal() && y > 0 && !bordersOpen(canvas, sourceX, from + y, sourceZ))
                            continue;
                        wreck.set(footWest + x, floor + y, footNorth + z, material);
                    }
                }
            }
            return landBase(wreck);
        }

        /** The tiers under the one it brought, their rooms opening in its torn underside. */
        @Override
        public int stratum(int x, int y, int z, int under, int footWest, int footNorth, long seed)
        {
            int sourceX = canvas.minX() + x - footWest;
            int sourceZ = canvas.minZ() + z - footNorth;
            int sourceY = DistrictPos.floorY(tier) - under;
            if (sourceX < canvas.minX() || sourceX > canvas.maxX() || sourceZ < canvas.minZ() || sourceZ > canvas.maxZ() || sourceY < 0)
                return DaedalusMaterial.FILL.ordinal();
            int material = canvas.raw(sourceX, sourceY, sourceZ);
            if (material >= DaedalusCanvas.PROP_BASE)
                return 0;
            var kind = DaedalusMaterial.of(material);
            return CORNER_DROPS.contains(kind) || kind.isPassable() ? 0 : material;
        }

        @Override
        public int ground()
        {
            return DaedalusMaterial.FLOOR.ordinal();
        }

        @Override
        public float keepLow()
        {
            return 0.35F;
        }

        @Override
        public float keepSpan()
        {
            return 0.75F;
        }

        @Override
        public boolean breach()
        {
            return true;
        }
    }

    // ---- Overworld land ----

    static Land land(boolean tide, SplittableRandom random)
    {
        int radius = tide ? LAND_RADIUS_TIDE : random.nextInt(LAND_RADIUS_LEAST, LAND_RADIUS_MOST + 1);
        int across = tide || random.nextBoolean() ? 5 : 7;
        int along = tide || random.nextBoolean() ? 7 : 9;
        return new Land(radius, random.nextInt(WOODS), across, along, random.nextInt(4), random.nextInt(4), random.nextBoolean(), false);
    }

    /** A wider piece of land torn off sheer all round, its farmstead's lanterns still lit. */
    static Land mooredLand(SplittableRandom random)
    {
        int radius = random.nextInt(MOORED_RADIUS_LEAST, MOORED_RADIUS_MOST + 1);
        return new Land(radius, random.nextInt(WOODS), 7, 9, random.nextInt(4), random.nextInt(4), random.nextBoolean(), true);
    }

    /**
     * A round of overworld land torn from its world: flat in the middle round a house, sloping into the sand on all sides but the one where it broke off
     * sheer, with a path to the door, a fenced garden of wheat and a tree.
     *
     * @param wood 0 oak, 1 spruce, 2 birch
     * @param across along the house's width and length, walls included
     * @param door the side its door faces, north, east, south or west
     * @param torn the side the land broke off on
     * @param gardenLeft which side of the house its garden lies on
     * @param moored whether it is a moored world's, torn off sheer all round and lit
     */
    record Land(int radius, int wood, int across, int along, int door, int torn, boolean gardenLeft, boolean moored) implements Draft
    {
        @Override
        public ShoresWreck.Kind kind()
        {
            return ShoresWreck.Kind.OVERWORLD;
        }

        @Override
        public int theme()
        {
            return wood;
        }

        @Override
        public int width()
        {
            return radius * 2 + 1;
        }

        @Override
        public int depth()
        {
            return radius * 2 + 1;
        }

        @Override
        public int stratum(int x, int y, int z, int under, int footWest, int footNorth, long seed)
        {
            float grain = ShoresNoise.hash(x, y * 31 + z, seed + 89);
            if (under >= DEEPSLATE_UNDER)
                return (grain < TUFF_SHARE ? WreckBlock.TUFF : WreckBlock.DEEPSLATE).code();
            return (grain < GRAVEL_SHARE ? WreckBlock.GRAVEL : WreckBlock.STONE).code();
        }

        @Override
        public int ground()
        {
            return WreckBlock.GRASS.code();
        }

        @Override
        public float keepLow()
        {
            return 0.45F;
        }

        @Override
        public float keepSpan()
        {
            return 0.7F;
        }

        @Override
        public boolean breach()
        {
            return false;
        }

        @Override
        public IntBinaryOperator lay(ShoresWreck wreck, int footWest, int footNorth, SplittableRandom random, long seed)
        {
            int middleX = footWest + radius;
            int middleZ = footNorth + radius;
            int flat = radius - LAND_SLOPE;
            int highest = Integer.MIN_VALUE;
            for (int dz = -flat; dz <= flat; dz++)
            {
                for (int dx = -flat; dx <= flat; dx++)
                {
                    if (dx * dx + dz * dz <= flat * flat)
                        highest = Math.max(highest, wreck.land(middleX + dx, middleZ + dz));
                }
            }
            // The flat lies a block over the highest sand under it, so none of it is buried; a moored world's is the ground it was given
            int ground = moored ? highest : highest + 1;

            int size = width();
            var surface = new int[size * size];
            Arrays.fill(surface, NONE);
            for (int z = footNorth; z < footNorth + size; z++)
            {
                for (int x = footWest; x < footWest + size; x++)
                {
                    int dx = x - middleX;
                    int dz = z - middleZ;
                    float dist = (float) Math.sqrt(dx * dx + dz * dz) + (ShoresNoise.smooth(x / 4F, z / 4F, seed + 71) - 0.5F) * LAND_WOBBLE;
                    if (dist > radius)
                        continue;
                    boolean sheer = moored || dist > flat && dx * SIDES[torn][0] + dz * SIDES[torn][1] > dist * TORN_ARC;
                    int top = dist <= flat || sheer ? ground : ground - (int) Math.ceil((dist - flat) * LAND_SLOPE / (radius - flat));
                    surface[(z - footNorth) * size + x - footWest] = top;
                    int land = wreck.land(x, z);
                    if (land == NONE)
                        continue;
                    for (int y = Math.min(land, top) - LAND_SUNK; y <= top; y++)
                    {
                        int under = top - y;
                        float grain = ShoresNoise.hash(x, y * 31 + z, seed + 73);
                        var block = under == 0 && top >= land ? grain < 0.1F ? WreckBlock.COARSE_DIRT : WreckBlock.GRASS
                                    : under <= 3 ? WreckBlock.DIRT
                                    : grain < 0.15F ? WreckBlock.GRAVEL : WreckBlock.STONE;
                        wreck.set(x, y, z, block.code());
                    }
                }
            }

            var house = new House(middleX, middleZ, door, across, along);
            house.build(wreck, ground);
            path(wreck, house, surface, footWest, footNorth, ground);
            if (!garden(wreck, house, surface, footWest, footNorth, ground))
                hay(wreck, house, surface, footWest, footNorth, ground);
            tree(wreck, house, surface, footWest, footNorth, ground, random);
            if (moored)
                lanterns(wreck, house, surface, footWest, footNorth, ground);
            tufts(wreck, surface, footWest, footNorth, seed);

            return (x, z) -> house.under(x, z, 1) ? ground + 1 : Integer.MAX_VALUE;
        }

        private int surfaceAt(int[] surface, int footWest, int footNorth, int x, int z)
        {
            int size = width();
            int dx = x - footWest;
            int dz = z - footNorth;
            return dx < 0 || dz < 0 || dx >= size || dz >= size ? NONE : surface[dz * size + dx];
        }

        private void path(ShoresWreck wreck, House house, int[] surface, int footWest, int footNorth, int ground)
        {
            for (int step = 1; step <= PATH_LENGTH; step++)
            {
                int x = house.x(across / 2, -step);
                int z = house.z(across / 2, -step);
                if (surfaceAt(surface, footWest, footNorth, x, z) != ground)
                    return;
                wreck.set(x, ground, z, WreckBlock.PATH.code());
            }
        }

        /** A fenced plot of wheat beside the house, where the flat land has room for it. */
        private boolean garden(ShoresWreck wreck, House house, int[] surface, int footWest, int footNorth, int ground)
        {
            int nearA = gardenLeft ? -2 : across + 1;
            int step = gardenLeft ? -1 : 1;
            for (int u = 0; u < GARDEN_ACROSS; u++)
            {
                for (int l = 0; l < GARDEN_ALONG; l++)
                {
                    int a = nearA + u * step;
                    if (surfaceAt(surface, footWest, footNorth, house.x(a, l), house.z(a, l)) != ground)
                        return false;
                }
            }
            for (int u = 0; u < GARDEN_ACROSS; u++)
            {
                for (int l = 0; l < GARDEN_ALONG; l++)
                {
                    int x = house.x(nearA + u * step, l);
                    int z = house.z(nearA + u * step, l);
                    boolean rim = u == 0 || u == GARDEN_ACROSS - 1 || l == 0 || l == GARDEN_ALONG - 1;
                    // A gap in the rim facing the house lets the gardener in
                    boolean gate = u == 0 && l == GARDEN_ALONG / 2;
                    if (rim)
                    {
                        if (!gate)
                            wreck.set(x, ground + 1, z, WreckBlock.FENCE.code());
                    }
                    else
                    {
                        wreck.set(x, ground, z, WreckBlock.FARMLAND.code());
                        wreck.set(x, ground + 1, z, WreckBlock.WHEAT.code());
                    }
                }
            }
            return true;
        }

        /** A lantern on a post at the path's end and one on the floor inside by the door, still lit. */
        private void lanterns(ShoresWreck wreck, House house, int[] surface, int footWest, int footNorth, int ground)
        {
            int x = house.x(across / 2 + 1, -PATH_LENGTH);
            int z = house.z(across / 2 + 1, -PATH_LENGTH);
            if (surfaceAt(surface, footWest, footNorth, x, z) == ground && wreck.code(x, ground + 1, z) == 0)
            {
                wreck.set(x, ground + 1, z, WreckBlock.FENCE.code());
                wreck.set(x, ground + 2, z, WreckBlock.LANTERN.code());
            }
            int inX = house.x(1, 1);
            int inZ = house.z(1, 1);
            if (wreck.code(inX, ground + 1, inZ) == 0)
                wreck.set(inX, ground + 1, inZ, WreckBlock.LANTERN.code());
        }

        private void hay(ShoresWreck wreck, House house, int[] surface, int footWest, int footNorth, int ground)
        {
            int a = gardenLeft ? -2 : across + 1;
            for (int l = 2; l <= 3; l++)
            {
                int x = house.x(a, l);
                int z = house.z(a, l);
                if (surfaceAt(surface, footWest, footNorth, x, z) == ground && wreck.code(x, ground + 1, z) == 0)
                    wreck.set(x, ground + 1, z, WreckBlock.HAY.code());
            }
        }

        private void tree(ShoresWreck wreck, House house, int[] surface, int footWest, int footNorth, int ground, SplittableRandom random)
        {
            int a = across / 2 + random.nextInt(-1, 2);
            int l = along + 2;
            int x = house.x(a, l);
            int z = house.z(a, l);
            if (surfaceAt(surface, footWest, footNorth, x, z) != ground)
                return;
            int trunk = 4 + random.nextInt(2);
            for (int y = ground + 1; y <= ground + trunk; y++)
                wreck.set(x, y, z, WreckBlock.LOG.code());
            int crown = ground + trunk;
            for (int y = crown - 1; y <= crown + 2; y++)
            {
                int reach = y <= crown ? 2 : 1;
                for (int dz = -reach; dz <= reach; dz++)
                {
                    for (int dx = -reach; dx <= reach; dx++)
                    {
                        boolean corner = Math.abs(dx) == reach && Math.abs(dz) == reach;
                        if (corner && (reach == 1 && y == crown + 2 || random.nextInt(3) != 0))
                            continue;
                        if (wreck.covers(x + dx, z + dz) && wreck.code(x + dx, y, z + dz) == 0)
                            wreck.set(x + dx, y, z + dz, WreckBlock.LEAVES.code());
                    }
                }
            }
        }

        /** Grass and the odd flower over the land's open top. */
        private void tufts(ShoresWreck wreck, int[] surface, int footWest, int footNorth, long seed)
        {
            int size = width();
            for (int z = footNorth; z < footNorth + size; z++)
            {
                for (int x = footWest; x < footWest + size; x++)
                {
                    int top = surfaceAt(surface, footWest, footNorth, x, z);
                    if (top == NONE || top >= wreck.maxY() || WreckBlock.of(wreck.code(x, top, z)) != WreckBlock.GRASS || wreck.code(x, top + 1, z) != 0)
                        continue;
                    float roll = ShoresNoise.hash(x, z, seed + 79);
                    if (roll * TUFT_ONE_IN >= 1)
                        continue;
                    var tuft = roll * TUFT_ONE_IN < 0.15F ? WreckBlock.POPPY : roll * TUFT_ONE_IN < 0.3F ? WreckBlock.DANDELION : WreckBlock.SHORT_GRASS;
                    wreck.set(x, top + 1, z, tuft.code());
                }
            }
        }
    }

    /**
     * A house on overworld land, worked out in its own frame: across its width and along its length from the door's wall at 0 to the back wall, which
     * turns to the world by the side the door faces.
     */
    static final class House
    {
        private static final Direction[] FACINGS = { Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST };

        private final int originX;
        private final int originZ;
        private final int alongX;
        private final int alongZ;
        private final int acrossX;
        private final int acrossZ;
        private final int across;
        private final int along;
        private final Direction front;
        private final Direction rightward;

        House(int middleX, int middleZ, int door, int across, int along)
        {
            this.across = across;
            this.along = along;
            front = FACINGS[door];
            // From the door's wall toward the back, then a quarter turn for the width
            alongX = -SIDES[door][0];
            alongZ = -SIDES[door][1];
            acrossX = -alongZ;
            acrossZ = alongX;
            rightward = direction(acrossX, acrossZ);
            originX = middleX - across / 2 * acrossX - along / 2 * alongX;
            originZ = middleZ - across / 2 * acrossZ - along / 2 * alongZ;
        }

        private static Direction direction(int x, int z)
        {
            return x > 0 ? Direction.EAST : x < 0 ? Direction.WEST : z > 0 ? Direction.SOUTH : Direction.NORTH;
        }

        int x(int a, int l)
        {
            return originX + a * acrossX + l * alongX;
        }

        int z(int a, int l)
        {
            return originZ + a * acrossZ + l * alongZ;
        }

        /** Whether a column lies under the house, its eaves reaching this far past its walls. */
        boolean under(int x, int z, int eaves)
        {
            int dx = x - originX;
            int dz = z - originZ;
            int a = dx * acrossX + dz * acrossZ;
            int l = dx * alongX + dz * alongZ;
            return a >= -eaves && a < across + eaves && l >= -eaves && l < along + eaves;
        }

        void build(ShoresWreck wreck, int ground)
        {
            int plate = ground + HOUSE_WALL + 1;
            for (int l = 0; l < along; l++)
            {
                for (int a = 0; a < across; a++)
                {
                    int x = x(a, l);
                    int z = z(a, l);
                    boolean side = a == 0 || a == across - 1;
                    boolean end = l == 0 || l == along - 1;
                    wreck.set(x, ground, z, (side || end ? WreckBlock.COBBLE : WreckBlock.PLANKS).code());
                    if (!side && !end)
                        continue;
                    for (int y = ground + 1; y < plate; y++)
                    {
                        if (l == 0 && a == across / 2 && y <= ground + 2)
                            continue;
                        var block = side && end ? WreckBlock.LOG : y == ground + 2 && window(a, l) ? WreckBlock.PANE : WreckBlock.PLANKS;
                        wreck.set(x, y, z, block.code());
                    }
                    var beam = side && end ? Direction.UP : end ? rightward : front;
                    wreck.set(x, plate, z, WreckBlock.LOG.code(beam, false));
                }
            }
            roof(wreck, plate);
            furnish(wreck, ground);
        }

        private boolean window(int a, int l)
        {
            boolean side = a == 0 || a == across - 1;
            if (side)
                return l == 2 || l == along - 3;
            return l == along - 1 && a == across / 2;
        }

        /** A gable roof of stairs over eaves a block out, its ridge along the house, the gables filled with planks. */
        private void roof(ShoresWreck wreck, int plate)
        {
            for (int course = 0; ; course++)
            {
                int y = plate + course;
                int left = course - 1;
                int right = across - course;
                if (left > right)
                    return;
                for (int l = -1; l <= along; l++)
                {
                    if (left == right)
                    {
                        wreck.set(x(left, l), y, z(left, l), WreckBlock.SLAB.code());
                        continue;
                    }
                    wreck.set(x(left, l), y, z(left, l), WreckBlock.STAIRS.code(rightward, false));
                    wreck.set(x(right, l), y, z(right, l), WreckBlock.STAIRS.code(rightward.getOpposite(), false));
                    if (course > 0 && (l == 0 || l == along - 1))
                    {
                        for (int a = left + 1; a < right; a++)
                            wreck.set(x(a, l), y, z(a, l), WreckBlock.PLANKS.code());
                    }
                }
                if (left == right)
                    return;
            }
        }

        private void furnish(ShoresWreck wreck, int ground)
        {
            int y = ground + 1;
            int back = along - 2;
            wreck.set(x(1, back), y, z(1, back), WreckBlock.CRAFTING_TABLE.code());
            wreck.set(x(2, back), y, z(2, back), WreckBlock.FURNACE.code(front, false));
            wreck.set(x(across - 2, back), y, z(across - 2, back), (across > 5 ? WreckBlock.BOOKSHELF : WreckBlock.BARREL).code());
        }
    }
}
