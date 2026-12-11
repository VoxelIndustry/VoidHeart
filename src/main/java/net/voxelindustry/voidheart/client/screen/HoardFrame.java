package net.voxelindustry.voidheart.client.screen;

/**
 * How large the hoard screen's slab is cut for the screen it opens on: as many columns and rows of plates as fit, between the old nine by four and a
 * cap that keeps the plates within a glance, the inventory centred under them. The works and the covenant's log share the same hole, so they grow with
 * it. Pure, so it is unit tested.
 */
public final class HoardFrame
{
    public static final int PAD         = 8;
    public static final int CELL        = 18;
    public static final int WELL_Y      = 35;
    public static final int MIN_COLUMNS = 9;
    public static final int MAX_COLUMNS = 13;
    public static final int MIN_ROWS    = 4;
    public static final int MAX_ROWS    = 10;
    /** Room kept clear round the slab on every side. */
    public static final int MARGIN      = 4;
    /** The scroll track beside the plates. */
    public static final int TRACK       = 6;
    /** Under the plates: the whisper, the inventory's three rows, the gap and the hotbar, and the slab's lip. */
    static final int        BELOW       = 5 + 9 + 5 + 4 * CELL + 4 + PAD;
    /** The works' controls and whisper under their hole. */
    static final int        WORKS_BELOW = 44;
    /** The slab is never shorter than it was before it grew, so the works' hole keeps its four rows of orders on the smallest screens. */
    static final int        LEAST_H     = 225;
    static final int        INVENTORY_W = 9 * CELL;

    private int columns = MIN_COLUMNS;
    private int rows    = MIN_ROWS;

    /**
     * Fits the slab to a screen.
     *
     * @param besides width the slab must leave free in all, such as for the slab of orders beside a Reckoning and its match on the other side
     */
    public HoardFrame fit(int screenWidth, int screenHeight, int besides)
    {
        columns = Math.clamp((screenWidth - besides - 2 * MARGIN - 2 * PAD - TRACK) / CELL, MIN_COLUMNS, MAX_COLUMNS);
        rows = Math.clamp((screenHeight - 2 * MARGIN - WELL_Y - BELOW) / CELL, MIN_ROWS, MAX_ROWS);
        return this;
    }

    public int columns()
    {
        return columns;
    }

    public int rows()
    {
        return rows;
    }

    public int panelWidth()
    {
        return columns * CELL + 2 * PAD + TRACK;
    }

    public int panelHeight()
    {
        return Math.max(LEAST_H, WELL_Y + rows * CELL + BELOW);
    }

    public int wellWidth()
    {
        return columns * CELL;
    }

    public int wellHeight()
    {
        return rows * CELL;
    }

    /** Where the first inventory slot's item sits in the slab, centred under the plates. */
    public int inventoryX()
    {
        return PAD + (wellWidth() - INVENTORY_W) / 2 + 1;
    }

    public int inventoryY()
    {
        return panelHeight() - PAD - 4 * CELL - 4;
    }

    public int whisperY()
    {
        return WELL_Y + wellHeight() + 5;
    }

    // The works' and the log's hole

    public int regionWidth()
    {
        return columns * CELL + TRACK;
    }

    public int regionHeight()
    {
        return panelHeight() - WELL_Y - WORKS_BELOW;
    }

    public int controlsY()
    {
        return WELL_Y + regionHeight() + 3;
    }

    public int worksWhisperY()
    {
        return controlsY() + 18;
    }
}
