package net.voxelindustry.voidheart.common.content.stainedglass;

import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * The stained glass windows, each one picture filling an opening of its own size. A window's blocks are counted by tile from its lower left corner as its
 * front is looked at, along each row and then up.
 */
public enum StainedGlass
{
    HEART(5, 5),
    PALE_RIDER(4, 5),
    ARMILLARY(3, 4),
    WATCHER(3, 3),
    KINDLED_STAR(3, 3),
    THISTLE(2, 4),
    WORLD_TREE(5, 7),
    ATHANOR(2, 6),
    TRIA_PRIMA(2, 6),
    WEEPER(2, 4),
    FERRYMAN(2, 4),
    LAMPLIGHTER(2, 4),
    TALLYMAN(2, 4),
    ALMONER(2, 4),
    THURIFER(2, 4),
    PRECENTOR(2, 4);

    public static final List<StainedGlass> ALL = List.of(values());

    private final int width;
    private final int height;

    StainedGlass(int width, int height)
    {
        this.width = width;
        this.height = height;
    }

    /** The window of a pilgrim, or null for the sealed one, whom none shows. */
    public static @Nullable StainedGlass of(ShoresPilgrim pilgrim)
    {
        return pilgrim == ShoresPilgrim.SEALED ? null : valueOf(pilgrim.name());
    }

    /** Its name in textures and models. */
    public String id()
    {
        return name().toLowerCase(Locale.ROOT);
    }

    public String blockId()
    {
        return id() + "_window";
    }

    /** In blocks. */
    public int width()
    {
        return width;
    }

    /** In blocks. */
    public int height()
    {
        return height;
    }

    public int tiles()
    {
        return width * height;
    }

    public int tile(int column, int row)
    {
        return row * width + column;
    }

    public int column(int tile)
    {
        return tile % width;
    }

    public int row(int tile)
    {
        return tile / width;
    }

    /** Whether a step across and up from a tile stays within the window. */
    public boolean holds(int tile, int across, int up)
    {
        int column = column(tile) + across, row = row(tile) + up;
        return column >= 0 && column < width && row >= 0 && row < height;
    }

    /** The tile at the same place in the window seen in a mirror, so that a mirrored window stays whole. */
    public int mirrored(int tile)
    {
        return tile(width - 1 - column(tile), row(tile));
    }
}
