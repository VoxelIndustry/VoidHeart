package net.voxelindustry.voidheart.client.render.conquest;

import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Where the globes of a table's wars stand along the top of the screen, in GUI units, with room after them for the plate that turns it to the worlds adrift. */
public record FrontRow(List<Long> wars, boolean drift, int middle, int width, int height)
{
    public static final int RADIUS = 13;
    public static final int DOWN   = 24;
    private static final int MOST_APART = 104;

    public static final FrontRow NONE = new FrontRow(List.of(), false, 0, 1, 1);

    /** Blocks before the eye, nearer than the land ever comes. */
    private static final double AWAY = 0.15;

    interface Visitor
    {
        void at(long war, Vec3 ahead, double radius);
    }

    /** @param middle of the room left for the row, across the screen */
    public static FrontRow of(List<Long> wars, boolean drift, int middle, int width, int height)
    {
        return new FrontRow(wars.size() > 1 ? new ArrayList<>(wars) : List.of(), drift, middle, width, height);
    }

    private int all()
    {
        return wars.size() + (drift ? 1 : 0);
    }

    public int apart()
    {
        return Math.min(MOST_APART, 2 * middle / Math.max(1, all()));
    }

    private int across(int index)
    {
        return middle + index * apart() - (all() - 1) * apart() / 2;
    }

    public int across(long war)
    {
        return across(wars.indexOf(war));
    }

    public int driftAcross()
    {
        return across(wars.size());
    }

    public long at(double x, double y, int deep, long none)
    {
        if (y < DOWN - RADIUS || y >= DOWN + RADIUS + deep)
            return none;
        return wars.stream().filter(war -> Math.abs(x - across(war)) < apart() / 2D).findFirst().orElse(none);
    }

    void each(LeanView view, Visitor visitor)
    {
        for (long war : wars)
            visitor.at(war, view.way(across(war) * 2D / width - 1, 1 - DOWN * 2D / height).scale(AWAY), view.high(RADIUS * 2D / height, AWAY));
    }
}
