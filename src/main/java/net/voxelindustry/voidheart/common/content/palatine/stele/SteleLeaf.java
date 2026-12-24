package net.voxelindustry.voidheart.common.content.palatine.stele;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What the halls' high steles hold, told by the court that wrote them. No stele holds a leaf of its own: each one a player reads gives them the next they
 * lack, so the telling keeps its order wherever they walk. Saved by name. Pure.
 */
public enum SteleLeaf implements StringRepresentable
{
    OFFICES,
    AUDIENCE,
    DRINKERS,
    FORGE,
    BALANCE,
    BREATH,
    ENTRY,
    VIGIL;

    public static final Codec<SteleLeaf> CODEC = StringRepresentable.fromEnum(SteleLeaf::values);

    /** How many lines the other steles have between them, and how wide the squares they stand in, one to each. */
    public static final int LINES = 24;
    private static final int SQUARE = 14;

    /** The lang key its text is under. */
    public String leaf()
    {
        return MODID + ".leaf.stele." + getSerializedName();
    }

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The next leaf for whoever has read these, or none once they have read them all. */
    public static Optional<SteleLeaf> next(Collection<SteleLeaf> read)
    {
        return List.of(values()).stream().filter(leaf -> !read.contains(leaf)).findFirst();
    }

    /** The leaf a stele shows to whoever has read them all. */
    public static SteleLeaf again(int x, int z)
    {
        return values()[Math.floorMod(square(x) * 3 + square(z) * 5, values().length)];
    }

    /** The line a block of a stele shows whoever looks at it, the same over the whole stele and another on every stele beside it. */
    public static String line(int x, int z)
    {
        return MODID + ".stele.line." + Math.floorMod(square(x) * 7 + square(z) * 11, LINES);
    }

    private static int square(int along)
    {
        return Math.floorDiv(along, SQUARE);
    }
}
