package net.voxelindustry.voidheart.common.content.trawler;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonPlan;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.stream.IntStream;

/**
 * A hauled bubble's dungeon in small, as the harvest's bubble shows it: a cube of {@link #SIDE} voxels a side, each what most of its blocks are made of and
 * when it breaks away. Only what is built stands: the rock and loose ground round the rooms, which would hide them, are left out. Pure: made from the plan alone, on the server, since clients don't know the seed a plan comes from.
 * <p>
 * It breaks up as the bubble itself was torn, see {@link HaulTear}: from the anchor's room outward, the entry room last. The voxels go at an even pace
 * whatever the dungeon's shape, so their order is kept as ranks rather than ticks.
 */
public final class HarvestMiniature
{
    public static final int SIDE   = 32;
    /** Voxels go one rank after another, from 1 to this. */
    public static final int RANKS  = 254;
    private static final int VOXELS = SIDE * SIDE * SIDE;
    /** The bytes one is saved in: a material and a rank for each voxel. */
    private static final int SAVED = VOXELS * 2;
    /** The share of a voxel's blocks that must be solid for it to stand: a wall one block thick keeps a voxel of four. */
    private static final int SOLID_ONE_IN = 4;

    /** Fewer voxels than this hanging together, touching nothing else, are rubble and left out. */
    private static final int RUBBLE = 24;

    public static final Codec<HarvestMiniature> CODEC = Codec.BYTE_BUFFER.comapFlatMap(buffer ->
    {
        var bytes = new byte[buffer.remaining()];
        buffer.duplicate().get(bytes);
        if (bytes.length != SAVED)
            return DataResult.error(() -> "A harvest's miniature takes " + SAVED + " bytes, not " + bytes.length);
        return DataResult.success(new HarvestMiniature(Arrays.copyOf(bytes, VOXELS), Arrays.copyOfRange(bytes, VOXELS, SAVED)));
    }, miniature -> ByteBuffer.allocate(SAVED).put(miniature.materials).put(miniature.ranks).flip());

    private static final DungeonMaterial[] MATERIALS = DungeonMaterial.values();

    private final byte[] materials;
    /** When each voxel goes, or 0 where there is none. */
    private final byte[] ranks;
    private HarvestMiniature(byte[] materials, byte[] ranks)
    {
        this.materials = materials;
        this.ranks = ranks;
    }

    public static HarvestMiniature of(DungeonPlan plan)
    {
        int scale = plan.blueprint().size().edge() / SIDE;
        var found = new DungeonMaterial[VOXELS];
        for (int y = 0; y < SIDE; y++)
        {
            for (int z = 0; z < SIDE; z++)
            {
                for (int x = 0; x < SIDE; x++)
                    found[index(x, y, z)] = mostOf(plan, x * scale, y * scale, z * scale, scale);
            }
        }

        var materials = new byte[VOXELS];
        clearGround(plan, found, scale);
        clearRubble(found);
        var filled = IntStream.range(0, VOXELS).filter(voxel -> found[voxel] != null).toArray();
        for (int voxel : filled)
            materials[voxel] = (byte) found[voxel].ordinal();

        var tear = HaulTear.of(plan, AnchorSite.of(plan));
        int middle = scale / 2;
        var order = IntStream.of(filled).mapToObj(voxel ->
        {
            int x = x(voxel) * scale + middle, y = y(voxel) * scale + middle, z = z(voxel) * scale + middle;
            // The entry room stands to the end of the haul, so in here it goes last, its voxels in no order
            return new long[] { voxel, tear.removalAt(x, y, z), HaulTear.jitter(x, y, z, Integer.MAX_VALUE) };
        }).sorted((a, b) -> a[1] != b[1] ? Long.compare(a[1], b[1]) : Long.compare(a[2], b[2])).toList();
        var ranks = new byte[VOXELS];
        for (int position = 0; position < order.size(); position++)
            ranks[(int) order.get(position)[0]] = (byte) (1 + (long) position * RANKS / order.size());
        return new HarvestMiniature(materials, ranks);
    }

    /** Leaves out the rock and loose ground the rooms are sunk in or hang between. */
    private static void clearGround(DungeonPlan plan, DungeonMaterial[] found, int scale)
    {
        var inRoom = new boolean[VOXELS];
        for (var room : plan.rooms())
        {
            for (int y = room.minY() / scale; y <= room.maxY() / scale; y++)
            {
                for (int z = room.minZ() / scale; z <= room.maxZ() / scale; z++)
                {
                    for (int x = room.minX() / scale; x <= room.maxX() / scale; x++)
                        inRoom[index(x, y, z)] = true;
                }
            }
        }
        var theme = plan.blueprint().theme();
        // A monastery's rock is the pillars it stands on in the open, all but the bubble's own shell
        boolean onPillars = theme == DungeonTheme.MONASTERY && !plan.blueprint().isBuried();
        int shell = Math.ceilDiv(DungeonPlan.SHELL, scale);
        for (int voxel = 0; voxel < VOXELS; voxel++)
        {
            if (found[voxel] == null || inRoom[voxel])
                continue;
            boolean inShell = Math.min(Math.min(x(voxel), y(voxel)), z(voxel)) < shell || Math.max(Math.max(x(voxel), y(voxel)), z(voxel)) >= SIDE - shell;
            if (isRock(found[voxel]) ? !onPillars || inShell : isGround(found[voxel], theme))
                found[voxel] = null;
        }
    }

    private static boolean isGround(DungeonMaterial material, DungeonTheme theme)
    {
        return switch (material)
        {
            case SAND, VOID_ICE, CORAL_BLOCK -> true;
            // The seabed is laid as floor all over the trench
            case FLOOR -> theme == DungeonTheme.DEPTHS;
            default -> false;
        };
    }

    private static void clearRubble(DungeonMaterial[] found)
    {
        var seen = new boolean[VOXELS];
        var piece = new int[VOXELS];
        for (int start = 0; start < VOXELS; start++)
        {
            if (found[start] == null || seen[start])
                continue;
            int size = 1;
            piece[0] = start;
            seen[start] = true;
            for (int at = 0; at < size; at++)
            {
                int x = x(piece[at]), y = y(piece[at]), z = z(piece[at]);
                for (var side : Direction.values())
                {
                    int nextX = x + side.getStepX(), nextY = y + side.getStepY(), nextZ = z + side.getStepZ();
                    if (nextX < 0 || nextY < 0 || nextZ < 0 || nextX >= SIDE || nextY >= SIDE || nextZ >= SIDE)
                        continue;
                    int next = index(nextX, nextY, nextZ);
                    if (found[next] == null || seen[next])
                        continue;
                    seen[next] = true;
                    piece[size++] = next;
                }
            }
            for (int at = 0; size < RUBBLE && at < size; at++)
                found[piece[at]] = null;
        }
    }

    /** What most of the solid blocks of a voxel are made of, whatever is built before bare rock, or null where too few are solid. */
    private static DungeonMaterial mostOf(DungeonPlan plan, int x0, int y0, int z0, int scale)
    {
        var counts = new int[MATERIALS.length];
        int solid = 0;
        for (int y = y0; y < y0 + scale; y++)
        {
            for (int z = z0; z < z0 + scale; z++)
            {
                for (int x = x0; x < x0 + scale; x++)
                {
                    var material = plan.grid().material(x, y, z);
                    if (material == DungeonMaterial.POCKET_WALL || material.isPassable() && material != DungeonMaterial.FLUID)
                        continue;
                    solid++;
                    // A template's blocks are placed apart from the plan, which only knows their space
                    counts[(material == DungeonMaterial.TEMPLATE ? DungeonMaterial.WALL : material).ordinal()]++;
                }
            }
        }
        if (solid == 0 || solid * SOLID_ONE_IN < scale * scale * scale)
            return null;
        DungeonMaterial most = null;
        for (var material : MATERIALS)
        {
            int count = counts[material.ordinal()];
            if (count > 0 && (most == null || isRock(most) && !isRock(material) || isRock(most) == isRock(material) && count > counts[most.ordinal()]))
                most = material;
        }
        return most;
    }

    /** The void's own rock, which rooms are sunk in or hang between. Natural themes line their rooms with it too. */
    static boolean isRock(DungeonMaterial material)
    {
        return switch (material)
        {
            case ROCK, ROCK_NATIVE, VEIN, VEIN_WRITHING, VEIN_BLOSSOM, VEIN_MAW -> true;
            default -> false;
        };
    }

    public static int index(int x, int y, int z)
    {
        return x + z * SIDE + y * SIDE * SIDE;
    }

    public static int x(int voxel)
    {
        return voxel % SIDE;
    }

    public static int y(int voxel)
    {
        return voxel / (SIDE * SIDE);
    }

    public static int z(int voxel)
    {
        return voxel / SIDE % SIDE;
    }

    /** @return the rank a voxel goes at, from 1 to {@link #RANKS}, or 0 where there is none */
    public int rank(int voxel)
    {
        return ranks[voxel] & 0xFF;
    }

    public int rank(int x, int y, int z)
    {
        return x < 0 || y < 0 || z < 0 || x >= SIDE || y >= SIDE || z >= SIDE ? 0 : rank(index(x, y, z));
    }

    /** What a standing voxel is made of. */
    public DungeonMaterial material(int voxel)
    {
        return MATERIALS[Math.min(materials[voxel] & 0xFF, MATERIALS.length - 1)];
    }

    /** Whether both show the same dungeon, so what was built from one stands for the other. */
    public boolean matches(HarvestMiniature other)
    {
        return Arrays.equals(materials, other.materials) && Arrays.equals(ranks, other.ranks);
    }
}
