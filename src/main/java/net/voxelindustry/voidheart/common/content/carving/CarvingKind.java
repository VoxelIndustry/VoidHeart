package net.voxelindustry.voidheart.common.content.carving;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/**
 * A mural that, read whole, shows the way to one of the void's places. The harder the place, the more fragments its carving breaks into.
 */
public enum CarvingKind implements StringRepresentable
{
    DAEDALUS("daedalus", 3, 4, 32, 0x0DAEDA1C5L),
    /** The Shores mosaic, laid in tesserae, whose fragments only harvests give. */
    SHORES("shores", 3, 4, 32, 0x5404E5L);

    public static final Codec<CarvingKind> CODEC = StringRepresentable.fromEnum(CarvingKind::values);

    private final String name;
    private final int blocksWide;
    private final int blocksTall;
    private final int pieces;
    private final long seed;
    private CarvingPattern pattern;

    CarvingKind(String name, int blocksWide, int blocksTall, int pieces, long seed)
    {
        this.name = name;
        this.blocksWide = blocksWide;
        this.blocksTall = blocksTall;
        this.pieces = pieces;
        this.seed = seed;
    }

    public int blocksWide()
    {
        return blocksWide;
    }

    public int blocksTall()
    {
        return blocksTall;
    }

    public int pieces()
    {
        return pieces;
    }

    public synchronized CarvingPattern pattern()
    {
        if (pattern == null)
            pattern = CarvingPattern.of(blocksWide, blocksTall, pieces, seed);
        return pattern;
    }

    @Override
    public String getSerializedName()
    {
        return name;
    }
}
