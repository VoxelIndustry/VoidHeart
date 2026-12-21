package net.voxelindustry.voidheart.common.world.shores;

import net.minecraft.core.Direction;

/**
 * What a wreck of overworld land is built of, before the chunk writer turns it into vanilla blocks of the wreck's wood. A code packs one with a facing and
 * a flip, laid out as a dungeon cell is. Pure.
 */
public enum WreckBlock
{
    /** Never written, so no code is 0. */
    NONE,
    GRASS,
    DIRT,
    COARSE_DIRT,
    STONE,
    GRAVEL,
    COBBLE,
    MOSSY_COBBLE,
    PATH,
    FARMLAND,
    WHEAT,
    SHORT_GRASS,
    POPPY,
    DANDELION,
    LOG,
    PLANKS,
    STAIRS,
    SLAB,
    FENCE,
    PANE,
    LEAVES,
    CRAFTING_TABLE,
    FURNACE,
    BARREL,
    BOOKSHELF,
    HAY,
    CHEST,
    /** A moored world's, still lit. */
    LANTERN,
    DEEPSLATE,
    TUFF;

    private static final WreckBlock[] VALUES     = values();
    private static final Direction[]  DIRECTIONS = Direction.values();
    private static final int          FACING_SHIFT = 8;
    private static final int          FACING_MASK  = 0x7;
    private static final int          FLIPPED      = 1 << 11;

    public static WreckBlock of(int code)
    {
        return VALUES[code & 0xFF];
    }

    public static Direction facing(int code)
    {
        return DIRECTIONS[code >> FACING_SHIFT & FACING_MASK];
    }

    public static boolean flipped(int code)
    {
        return (code & FLIPPED) != 0;
    }

    /** Standing upright: a log's axis is then Y. */
    public int code()
    {
        return code(Direction.UP, false);
    }

    /**
     * @param facing where a stair's back, a furnace's front or a chest's front faces, or a log's axis
     * @param flipped a stair or slab in the upper half of its block
     */
    public int code(Direction facing, boolean flipped)
    {
        return ordinal() | facing.ordinal() << FACING_SHIFT | (flipped ? FLIPPED : 0);
    }

    /** Whether nothing can stand on it, as on a fence. */
    public boolean tall()
    {
        return this == FENCE;
    }

    /** What may lie loose round the wreck, fallen from it. */
    public boolean debris()
    {
        return this == LOG || this == PLANKS || this == STAIRS || this == SLAB || this == COBBLE || this == MOSSY_COBBLE || this == HAY;
    }
}
