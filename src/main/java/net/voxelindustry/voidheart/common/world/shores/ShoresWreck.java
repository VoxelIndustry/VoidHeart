package net.voxelindustry.voidheart.common.world.shores;

import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusCanvas;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusMaterial;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonCell;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;
import java.util.function.IntBinaryOperator;

import static net.voxelindustry.voidheart.common.world.shores.ShoresTerrain.NONE;

/**
 * A wreck washed up on the strand: a box of blocks over the land, each a code its kind reads, cut from a dungeon hall, the corner of a Daedalus district or
 * a piece of overworld land. A cell of 0 leaves the land as it is, so whatever air the wreck held under the land's top stays sand and it reads as sunk.
 * Round the wreck's own footprint lies a ring its loose blocks fell on. Pure.
 */
public final class ShoresWreck
{
    public enum Kind
    {
        /** A hall of one of the dungeons' themes, in its palette. */
        DUNGEON,
        /** The corner of a Daedalus district, one tier of it. */
        DAEDALUS,
        /** Overworld land with its house, garden and tree. */
        OVERWORLD
    }

    /** The bits of a cell its kind reads. */
    public static final int CODE  = 0xFFF;
    /** A chest of the wreck, which the writer fills from the wreck's loot. */
    public static final int CHEST = 1 << 12;
    /** Bone sand blown against the wreck. */
    public static final int DRIFT = 1 << 13;

    /** The skyline left over a column, as a share of what stood over the sand, from a noise of this scale in blocks. */
    private static final float SKYLINE_SCALE = 6;
    /** A breach is a notch this many blocks either side of its middle, and this deep at its edges. */
    private static final int   BREACH_LOW    = 3;
    private static final int   BREACH_HIGH   = 5;
    private static final int   BREACH_DEEP   = 4;
    private static final int   HOLE_ONE_IN   = 14;
    /** Sand drifts against the wreck where a noise of this scale passes the first value, and lies two deep past the second. */
    private static final float DRIFT_SCALE   = 3;
    private static final float DRIFT_AT      = 0.5F;
    private static final float DRIFT_HIGH    = 0.72F;
    /** How far feet may drop from one block to the next. */
    static final int           FALL          = 3;
    /** How far a chest looks for walls round it, and how far apart two chests stand. */
    private static final int   ENCLOSE_REACH = 12;
    private static final int   CHEST_APART   = 4;
    private static final int   CHEST_TRIES   = 6;
    /** A stair keeps this much air over it, which neither a drift nor a chest may take. */
    private static final int   HEADROOM      = 3;
    private static final int[][] SIDES = { { 0, -1 }, { 1, 0 }, { 0, 1 }, { -1, 0 } };
    private static final Direction[] SIDE_FACING = { Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST };

    private final Kind      kind;
    private final int       theme;
    private final boolean   tide;
    private final boolean   moored;
    private final int       minX;
    private final int       minY;
    private final int       minZ;
    private final int       sizeX;
    private final int       sizeY;
    private final int       sizeZ;
    private final int       ring;
    private final int[]     lands;
    private final short[]   cells;
    private final int[]     low;
    private final int[]     high;
    private final List<int[]> chests = new ArrayList<>();
    /** Where feet come onto it, which every walk through it starts from, or null to start from any edge of its box. */
    private int[]           entry;

    /**
     * @param theme the dungeon theme or Daedalus theme it was cut from, or the wood of overworld land
     * @param lands the land's own top over each column of the box, x fastest
     */
    ShoresWreck(Kind kind, int theme, boolean tide, int minX, int minY, int minZ, int sizeX, int sizeY, int sizeZ, int ring, int[] lands)
    {
        this(kind, theme, tide, false, minX, minY, minZ, sizeX, sizeY, sizeZ, ring, lands);
    }

    /**
     * @param moored whether it is a whole world moored offshore rather than washed up: unworn, its lights still lit, its chests the richest
     */
    ShoresWreck(Kind kind, int theme, boolean tide, boolean moored, int minX, int minY, int minZ, int sizeX, int sizeY, int sizeZ, int ring, int[] lands)
    {
        this.kind = kind;
        this.theme = theme;
        this.tide = tide;
        this.moored = moored;
        this.minX = minX;
        this.minY = minY;
        this.minZ = minZ;
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
        this.ring = ring;
        this.lands = lands;
        cells = new short[sizeX * sizeY * sizeZ];
        low = new int[sizeX * sizeZ];
        high = new int[sizeX * sizeZ];
    }

    public Kind kind()
    {
        return kind;
    }

    public int theme()
    {
        return theme;
    }

    /** Whether it lies in the tide zone, its chests holding the richer loot. */
    public boolean tide()
    {
        return tide;
    }

    /** Whether it is a world moored offshore, unworn and still lit, rather than a wreck washed up. */
    public boolean moored()
    {
        return moored;
    }

    /** Where feet come onto a moored world, or null for a wreck, which is walked into from any side. */
    public int[] entry()
    {
        return entry == null ? null : entry.clone();
    }

    void setEntry(int x, int y, int z)
    {
        entry = new int[] { x, y, z };
    }

    /** Forgets the land it was laid on, once its own blocks hold everything feet stand on: a moored world's ground is its own, over the void. */
    void forgetLand()
    {
        java.util.Arrays.fill(lands, NONE);
    }

    /** Its chests, each a world x, y and z. */
    public List<int[]> chests()
    {
        return Collections.unmodifiableList(chests);
    }

    public int minX()
    {
        return minX;
    }

    public int minZ()
    {
        return minZ;
    }

    public int maxX()
    {
        return minX + sizeX - 1;
    }

    public int maxZ()
    {
        return minZ + sizeZ - 1;
    }

    public int minY()
    {
        return minY;
    }

    public int maxY()
    {
        return minY + sizeY - 1;
    }

    /** The westmost, northmost, eastmost and southmost blocks of the wreck itself, inside the ring its loose blocks fell on. */
    public int[] footprint()
    {
        return new int[] { minX + ring, minZ + ring, maxX() - ring, maxZ() - ring };
    }

    public boolean covers(int x, int z)
    {
        return x >= minX && z >= minZ && x < minX + sizeX && z < minZ + sizeZ;
    }

    public boolean inFootprint(int x, int z)
    {
        return x >= minX + ring && z >= minZ + ring && x <= maxX() - ring && z <= maxZ() - ring;
    }

    /** The land's own top under a column of the box. */
    public int land(int x, int z)
    {
        return lands[(z - minZ) * sizeX + x - minX];
    }

    /** What the wreck holds at a block, or 0 where it leaves the land as it is. */
    public int code(int x, int y, int z)
    {
        if (!covers(x, z) || y < minY || y >= minY + sizeY)
            return 0;
        return cells[index(x, y, z)] & 0xFFFF;
    }

    /** The heights a column holds blocks of the wreck in, low and high inclusive, or null for none. */
    public int[] span(int x, int z)
    {
        if (!covers(x, z))
            return null;
        int column = (z - minZ) * sizeX + x - minX;
        return high[column] < low[column] ? null : new int[] { low[column], high[column] };
    }

    void set(int x, int y, int z, int code)
    {
        if (!covers(x, z) || y < minY || y >= minY + sizeY)
            throw new IllegalArgumentException("Wreck block out of its box at " + x + " " + y + " " + z);
        cells[index(x, y, z)] = (short) code;
    }

    private int index(int x, int y, int z)
    {
        return ((y - minY) * sizeZ + z - minZ) * sizeX + x - minX;
    }

    /** A walkable stair or step, which the wreck keeps whole with the air over it. */
    public boolean isStair(int code)
    {
        if (code == 0 || (code & (CHEST | DRIFT)) != 0)
            return false;
        int raw = code & CODE;
        return switch (kind)
        {
            case DUNGEON ->
            {
                var material = DungeonCell.material((short) raw);
                yield (material == DungeonMaterial.STAIRS || material == DungeonMaterial.METAL_STAIRS) && !DungeonCell.flipped((short) raw);
            }
            case DAEDALUS -> raw < DaedalusCanvas.PROP_BASE && DaedalusMaterial.of(raw).isStep();
            case OVERWORLD -> false;
        };
    }

    /** Whether feet can't stand on it, a fence or rail standing taller than a block. */
    public boolean isTall(int code)
    {
        if (code == 0 || (code & (CHEST | DRIFT)) != 0)
            return false;
        int raw = code & CODE;
        return switch (kind)
        {
            case DUNGEON ->
            {
                var material = DungeonCell.material((short) raw);
                yield material == DungeonMaterial.FENCE || material == DungeonMaterial.WOOD_FENCE || material == DungeonMaterial.METAL_WALL;
            }
            case DAEDALUS -> raw == DaedalusMaterial.RAIL_X.ordinal() || raw == DaedalusMaterial.RAIL_Z.ordinal() || raw == DaedalusMaterial.RAIL_POST.ordinal();
            case OVERWORLD -> WreckBlock.of(raw).tall();
        };
    }

    /** What may lie loose round the wreck, fallen from it: its stone, wood and steps, not its fittings. */
    private boolean isDebris(int code)
    {
        if (code == 0 || (code & (CHEST | DRIFT)) != 0)
            return false;
        int raw = code & CODE;
        return switch (kind)
        {
            case DUNGEON -> switch (DungeonCell.material((short) raw))
            {
                case WALL, WALL_TRIM, PANEL, FLOOR, FLOOR_TRIM, CEILING, COLUMN, STAIRS, SLAB, METAL_BLOCK, METAL_CUT, METAL_STAIRS, METAL_SLAB, PLANKS,
                     FRAME, ROOF_STAIRS, ROOF_SLAB, LOG, MARBLE, BOARDS, TILE, TILE_CRAZED, WHALE_BONE, GEODE_RIND -> true;
                default -> false;
            };
            case DAEDALUS -> raw < DaedalusCanvas.PROP_BASE && switch (DaedalusMaterial.of(raw))
            {
                case FILL, WALL, PANEL, TRIM, FLOOR, FLOOR_TRIM, FLOOR_INLAY, COLUMN, FACADE, FACADE_TRIM, SLAB, SLAB_TOP, STAIRS_NORTH, STAIRS_EAST,
                     STAIRS_SOUTH, STAIRS_WEST, ARCH_NORTH, ARCH_EAST, ARCH_SOUTH, ARCH_WEST, COPPER, COPPER_SLAB -> true;
                default -> false;
            };
            case OVERWORLD -> WreckBlock.of(raw).debris();
        };
    }

    /** A block of the wreck as it lies once fallen: a stair turned any way, a column on its side, a slab either way up. */
    private int askew(int code, SplittableRandom random)
    {
        int raw = code & CODE;
        var lying = SIDE_FACING[random.nextInt(SIDE_FACING.length)];
        boolean flip = random.nextBoolean();
        return switch (kind)
        {
            case DUNGEON ->
            {
                var material = DungeonCell.material((short) raw);
                yield switch (material)
                {
                    case STAIRS, METAL_STAIRS, ROOF_STAIRS -> DungeonCell.of(material, lying, flip);
                    case SLAB, METAL_SLAB, ROOF_SLAB -> DungeonCell.of(material, DungeonCell.facing((short) raw), flip);
                    case COLUMN, LOG, WHALE_BONE -> DungeonCell.of(material, lying, false);
                    default -> raw;
                };
            }
            case DAEDALUS ->
            {
                var material = DaedalusMaterial.of(raw);
                boolean stairs = material.ordinal() >= DaedalusMaterial.STAIRS_NORTH.ordinal() && material.ordinal() <= DaedalusMaterial.ARCH_WEST.ordinal();
                if (stairs)
                    yield (flip ? DaedalusMaterial.arch(random.nextInt(4)) : DaedalusMaterial.stairs(random.nextInt(4))).ordinal();
                if (material == DaedalusMaterial.SLAB || material == DaedalusMaterial.SLAB_TOP)
                    yield (flip ? DaedalusMaterial.SLAB_TOP : DaedalusMaterial.SLAB).ordinal();
                yield raw;
            }
            case OVERWORLD -> switch (WreckBlock.of(raw))
            {
                case LOG, HAY -> WreckBlock.of(raw).code(lying, false);
                case STAIRS -> WreckBlock.STAIRS.code(lying, flip);
                case SLAB -> WreckBlock.SLAB.code(Direction.UP, flip);
                default -> raw;
            };
        };
    }

    private int chestCode(Direction facing)
    {
        return CHEST | switch (kind)
        {
            case DUNGEON -> DungeonCell.of(DungeonMaterial.CHEST, facing);
            case DAEDALUS -> DaedalusMaterial.CACHE.ordinal();
            case OVERWORLD -> WreckBlock.CHEST.code(facing, false);
        };
    }

    /** Whether a block stops feet: the wreck's own, or the land under its top. */
    boolean solidAt(int x, int y, int z)
    {
        if (code(x, y, z) != 0)
            return true;
        if (!covers(x, z))
            return false;
        int land = land(x, z);
        return land != NONE && y <= land;
    }

    /** Whether feet can stand at a place of the box: on something they can stand on, with room for a player. */
    boolean standsAt(int x, int y, int z)
    {
        if (!covers(x, z) || y - 1 < minY || y + 1 >= minY + sizeY)
            return false;
        return solidAt(x, y - 1, z) && !isTall(code(x, y - 1, z)) && !solidAt(x, y, z) && !solidAt(x, y + 1, z);
    }

    /**
     * Every place feet can stand in the box that can be walked to from its edge, stepping level, jumping up a block or dropping up to {@link #FALL}, as box
     * cell indexes.
     */
    boolean[] reach()
    {
        var seen = new boolean[cells.length];
        var queue = new ArrayDeque<int[]>();
        if (entry != null && standsAt(entry[0], entry[1], entry[2]))
        {
            seen[index(entry[0], entry[1], entry[2])] = true;
            queue.add(entry.clone());
        }
        for (int z = minZ; z <= maxZ() && entry == null; z++)
        {
            for (int x = minX; x <= maxX(); x++)
            {
                if (x != minX && x != maxX() && z != minZ && z != maxZ())
                    continue;
                for (int y = minY + 1; y < minY + sizeY - 1; y++)
                {
                    if (standsAt(x, y, z) && !seen[index(x, y, z)])
                    {
                        seen[index(x, y, z)] = true;
                        queue.add(new int[] { x, y, z });
                    }
                }
            }
        }
        while (!queue.isEmpty())
        {
            int[] at = queue.poll();
            for (int[] side : SIDES)
            {
                int nx = at[0] + side[0];
                int nz = at[2] + side[1];
                int y = at[1];
                if (!covers(nx, nz))
                    continue;
                int to = Integer.MIN_VALUE;
                if (standsAt(nx, y, nz))
                    to = y;
                else if (standsAt(nx, y + 1, nz) && !solidAt(at[0], y + 2, at[2]))
                    to = y + 1;
                else if (!solidAt(nx, y, nz) && !solidAt(nx, y + 1, nz))
                {
                    for (int drop = 1; drop <= FALL; drop++)
                    {
                        if (solidAt(nx, y - drop, nz))
                            break;
                        if (standsAt(nx, y - drop, nz))
                        {
                            to = y - drop;
                            break;
                        }
                    }
                }
                if (to == Integer.MIN_VALUE || seen[index(nx, to, nz)])
                    continue;
                seen[index(nx, to, nz)] = true;
                queue.add(new int[] { nx, to, nz });
            }
        }
        return seen;
    }

    /** Whether feet that can be walked to stand at a place, given what {@link #reach()} found. */
    boolean reached(boolean[] reach, int x, int y, int z)
    {
        return covers(x, z) && y >= minY && y < minY + sizeY && reach[index(x, y, z)];
    }

    /** Whether a block is a stair, or holds one up, or lies in the air a stair keeps over it. */
    private boolean keptForStairs(int x, int y, int z)
    {
        if (isStair(code(x, y, z)) || isStair(code(x, y + 1, z)))
            return true;
        for (int under = 1; under <= HEADROOM; under++)
        {
            if (isStair(code(x, y - under, z)))
                return true;
        }
        return false;
    }

    /** Clears what lies under the land's underside, over the void, and every column over nothing. */
    void clip(long seed)
    {
        for (int z = minZ; z <= maxZ(); z++)
        {
            for (int x = minX; x <= maxX(); x++)
            {
                int land = land(x, z);
                int bottom = land == NONE ? Integer.MAX_VALUE : ShoresTerrain.bottom(seed, x, z, land);
                for (int y = minY; y < Math.min(bottom, minY + sizeY); y++)
                    cells[index(x, y, z)] = 0;
            }
        }
    }

    /**
     * Breaks the wreck down from the top: a ragged skyline over each column, cut to the sand at a breach in one side of its footprint, and holes. Stairs and
     * what holds them up are kept whole, so a flight still climbs where it stands.
     *
     * @param base per column, the highest block the skyline never cuts, or {@link Integer#MAX_VALUE} for a column left whole
     * @param keepLow the least share of what stood over the base a column keeps
     * @param keepSpan how much more the noise lets it keep
     */
    void erode(SplittableRandom random, long seed, IntBinaryOperator base, float keepLow, float keepSpan, boolean breach)
    {
        int[] foot = footprint();
        int side = random.nextInt(4);
        int length = side % 2 == 0 ? foot[2] - foot[0] + 1 : foot[3] - foot[1] + 1;
        int middle = length / 4 + random.nextInt(Math.max(1, length / 2));
        int half = BREACH_LOW + random.nextInt(BREACH_HIGH - BREACH_LOW + 1);
        for (int z = foot[1]; z <= foot[3]; z++)
        {
            for (int x = foot[0]; x <= foot[2]; x++)
            {
                int floor = base.applyAsInt(x, z);
                if (floor == Integer.MAX_VALUE)
                    continue;
                int top = topOf(x, z);
                if (top <= floor)
                    continue;
                int keep;
                if (breach && inBreach(foot, side, middle, half, x, z))
                    keep = floor;
                else
                {
                    float noise = ShoresNoise.smooth(x / SKYLINE_SCALE, z / SKYLINE_SCALE, seed);
                    keep = floor + 1 + Math.round((top - floor) * (keepLow + keepSpan * noise));
                }
                for (int y = top; y > floor; y--)
                {
                    if (cells[index(x, y, z)] == 0 || keptForStairs(x, y, z))
                        continue;
                    if (y > keep || y > floor + 1 && random.nextInt(HOLE_ONE_IN) == 0)
                        cells[index(x, y, z)] = 0;
                }
            }
        }
    }

    private static boolean inBreach(int[] foot, int side, int middle, int half, int x, int z)
    {
        int along = side % 2 == 0 ? x - foot[0] : z - foot[1];
        int in = switch (side)
        {
            case 0 -> z - foot[1];
            case 1 -> foot[2] - x;
            case 2 -> foot[3] - z;
            default -> x - foot[0];
        };
        int off = Math.abs(along - middle);
        return off <= half && in <= BREACH_DEEP + half - off;
    }

    private int topOf(int x, int z)
    {
        for (int y = minY + sizeY - 1; y >= minY; y--)
        {
            if (cells[index(x, y, z)] != 0)
                return y;
        }
        return Integer.MIN_VALUE;
    }

    /** Drops what the breaking left hanging alone in the air, with nothing under it or beside it. */
    void settle()
    {
        for (int pass = 0; pass < 2; pass++)
        {
            for (int y = minY + sizeY - 1; y > minY; y--)
            {
                for (int z = minZ; z <= maxZ(); z++)
                {
                    for (int x = minX; x <= maxX(); x++)
                    {
                        if (cells[index(x, y, z)] == 0 || solidAt(x, y - 1, z) || keptForStairs(x, y, z))
                            continue;
                        boolean held = false;
                        for (int[] side : SIDES)
                            held |= code(x + side[0], y, z + side[1]) != 0;
                        if (!held)
                            cells[index(x, y, z)] = 0;
                    }
                }
            }
        }
    }

    /** Piles bone sand against the wreck's walls, inside and out, one or two blocks deep over the land. */
    void drift(long seed)
    {
        for (int z = minZ; z <= maxZ(); z++)
        {
            for (int x = minX; x <= maxX(); x++)
            {
                int land = land(x, z);
                if (land == NONE)
                    continue;
                float noise = ShoresNoise.smooth(x / DRIFT_SCALE, z / DRIFT_SCALE, seed);
                if (noise <= DRIFT_AT)
                    continue;
                int depth = noise > DRIFT_HIGH ? 2 : 1;
                for (int y = land + 1; y <= land + depth && y < minY + sizeY - 1; y++)
                {
                    if (code(x, y, z) != 0 || keptForStairs(x, y, z) || !besideWreck(x, y, z) || !solidAt(x, y - 1, z))
                        break;
                    set(x, y, z, DRIFT);
                }
            }
        }
    }

    private boolean besideWreck(int x, int y, int z)
    {
        for (int[] side : SIDES)
        {
            int code = code(x + side[0], y, z + side[1]);
            if (code != 0 && code != DRIFT)
                return true;
        }
        return false;
    }

    /** Lays blocks fallen from the wreck askew on the land of its ring. */
    void scatter(SplittableRandom random, int count)
    {
        var sources = new ArrayList<Integer>();
        for (int y = minY; y < minY + sizeY; y++)
        {
            for (int z = minZ + ring; z <= maxZ() - ring; z++)
            {
                for (int x = minX + ring; x <= maxX() - ring; x++)
                {
                    int code = code(x, y, z);
                    if (y > land(x, z) && isDebris(code))
                        sources.add(code);
                }
            }
        }
        if (sources.isEmpty())
            return;
        int placed = 0;
        for (int attempt = 0; attempt < count * 8 && placed < count; attempt++)
        {
            int x = minX + random.nextInt(sizeX);
            int z = minZ + random.nextInt(sizeZ);
            int land = land(x, z);
            if (inFootprint(x, z) || land == NONE || land + 2 >= minY + sizeY || code(x, land + 1, z) != 0)
                continue;
            set(x, land + 1, z, askew(sources.get(random.nextInt(sources.size())), random));
            placed++;
        }
    }

    /**
     * Sets chests in the footprint where feet walked in from the ring can open them, each as deep inside the wreck's walls as can be found.
     *
     * @param inTide whether they must lie in the tide zone
     */
    void placeChests(SplittableRandom random, int count, boolean inTide)
    {
        var refused = new ArrayList<int[]>();
        for (int tries = 0; tries < CHEST_TRIES && chests.size() < count; tries++)
        {
            var reach = reach();
            int[] best = null;
            int bestScore = -1;
            for (int z = minZ + ring; z <= maxZ() - ring; z++)
            {
                if (inTide && -z >= ShoresTerrain.TIDE)
                    continue;
                for (int x = minX + ring; x <= maxX() - ring; x++)
                {
                    for (int y = Math.max(minY + 1, land(x, z) + 1); y < minY + sizeY - 1; y++)
                    {
                        int score = chestScore(reach, refused, x, y, z, random);
                        if (score > bestScore)
                        {
                            bestScore = score;
                            best = new int[] { x, y, z };
                        }
                    }
                }
            }
            if (best == null)
                return;
            set(best[0], best[1], best[2], chestCode(accessFacing(reach, best[0], best[1], best[2])));
            chests.add(best);
            if (!allChestsReached())
            {
                cells[index(best[0], best[1], best[2])] = 0;
                chests.removeLast();
                refused.add(best);
            }
        }
    }

    /** How well a chest sits at a place, or -1 where it can't: on something, under air, beside feet that can reach it, out of every stair's way. */
    private int chestScore(boolean[] reach, List<int[]> refused, int x, int y, int z, SplittableRandom random)
    {
        if (code(x, y, z) != 0 || code(x, y + 1, z) != 0 || !solidAt(x, y - 1, z) || isTall(code(x, y - 1, z)) || keptForStairs(x, y, z))
            return -1;
        if (accessFacing(reach, x, y, z) == null)
            return -1;
        for (int[] chest : chests)
        {
            if (Math.abs(chest[0] - x) + Math.abs(chest[2] - z) < CHEST_APART)
                return -1;
        }
        for (int[] no : refused)
        {
            if (no[0] == x && no[1] == y && no[2] == z)
                return -1;
        }
        int enclosed = 0;
        boolean againstWall = false;
        for (int[] side : SIDES)
        {
            for (int step = 1; step <= ENCLOSE_REACH; step++)
            {
                int code = code(x + side[0] * step, y, z + side[1] * step);
                if (code != 0 && code != DRIFT)
                {
                    enclosed++;
                    againstWall |= step == 1;
                    break;
                }
            }
        }
        return enclosed * 4 + (againstWall ? 2 : 0) + random.nextInt(2);
    }

    /** The side a chest's front faces, toward feet that can reach it, or null where none can. */
    private Direction accessFacing(boolean[] reach, int x, int y, int z)
    {
        for (int side = 0; side < SIDES.length; side++)
        {
            if (reached(reach, x + SIDES[side][0], y, z + SIDES[side][1]))
                return SIDE_FACING[side];
        }
        return null;
    }

    private boolean allChestsReached()
    {
        var reach = reach();
        for (int[] chest : chests)
        {
            boolean open = false;
            for (int[] side : SIDES)
                open |= reached(reach, chest[0] + side[0], chest[1], chest[2] + side[1]);
            if (!open)
                return false;
        }
        return true;
    }

    /** Works out each column's span once the wreck is laid. */
    void seal()
    {
        for (int z = minZ; z <= maxZ(); z++)
        {
            for (int x = minX; x <= maxX(); x++)
            {
                int column = (z - minZ) * sizeX + x - minX;
                low[column] = Integer.MAX_VALUE;
                high[column] = Integer.MIN_VALUE;
                for (int y = minY; y < minY + sizeY; y++)
                {
                    if (cells[index(x, y, z)] != 0)
                    {
                        low[column] = Math.min(low[column], y);
                        high[column] = Math.max(high[column], y);
                    }
                }
            }
        }
    }
}
