package net.voxelindustry.voidheart.common.content.oculus;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.voxelindustry.voidheart.common.content.conquest.lens.DominionTable;

import java.util.Optional;
import java.util.UUID;

/**
 * What a table projects, shared by every block of the structure.
 *
 * @param zoom   step from the widest view, each one narrowing the world blocks shown per table block
 * @param follow player the projection is centered on, the table itself otherwise
 * @param asleep whether redstone power keeps the table from projecting
 * @param caving whether the hollows inside the land are shown instead of its surface, when no followed player decides
 * @param memory a Deep memoriam set on the table, whose recorded place it shows instead of its own land
 * @param dominion whether a Dominion Lens is set in the table, which then shows other worlds instead of its land
 * @param fronts which of them it is turned to, and the Firstlight in that lens
 * @param grid   whether the current of the network the table sees through is laid over its land
 */
public record OculusView(int zoom, Optional<UUID> follow, boolean leyLines, boolean asleep, boolean caving, Optional<OculusMemory> memory, boolean reckoning,
                         boolean windows, boolean grid, boolean dominion, DominionTable fronts)
{
    /**
     * World blocks per table block at each zoom step, halving every two steps below 1:32 and gentler beyond it.
     */
    private static final int[] SCALES = { 48, 40, 32, 24, 16, 12, 8, 6, 4 };
    public static final int ZOOM_STEPS = SCALES.length;
    public static final int WIDEST_SCALE = SCALES[0];
    /**
     * A new table opens at 1:32, with room to zoom further out.
     */
    public static final int DEFAULT_ZOOM = 2;

    public static final OculusView DEFAULT = new OculusView(DEFAULT_ZOOM, Optional.empty(), false, false, false);

    public static final Codec<OculusView> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(0, ZOOM_STEPS - 1).optionalFieldOf("zoom", DEFAULT_ZOOM).forGetter(OculusView::zoom),
            UUIDUtil.CODEC.optionalFieldOf("follow").forGetter(OculusView::follow),
            Codec.BOOL.optionalFieldOf("ley_lines", false).forGetter(OculusView::leyLines),
            Codec.BOOL.optionalFieldOf("asleep", false).forGetter(OculusView::asleep),
            Codec.BOOL.optionalFieldOf("caving", false).forGetter(OculusView::caving),
            OculusMemory.CODEC.optionalFieldOf("memory").forGetter(OculusView::memory),
            Codec.BOOL.optionalFieldOf("reckoning", false).forGetter(OculusView::reckoning),
            Codec.BOOL.optionalFieldOf("windows", false).forGetter(OculusView::windows),
            Codec.BOOL.optionalFieldOf("grid", false).forGetter(OculusView::grid),
            Codec.BOOL.optionalFieldOf("dominion", false).forGetter(OculusView::dominion),
            DominionTable.CODEC.optionalFieldOf("fronts", DominionTable.PLAIN).forGetter(OculusView::fronts)
    ).apply(instance, OculusView::new));

    public OculusView(int zoom, Optional<UUID> follow, boolean leyLines, boolean asleep, boolean caving)
    {
        this(zoom, follow, leyLines, asleep, caving, Optional.empty(), false, false, false, false, DominionTable.PLAIN);
    }

    /**
     * @return whether the table shows no land of this world: asleep under redstone, or looking through a Memoriam or a Dominion Lens
     */
    public boolean dormant()
    {
        return asleep || reckoning || dominion;
    }

    /**
     * World blocks represented along each axis of a single table block.
     */
    public int scale()
    {
        return SCALES[zoom];
    }

    public OculusView zoomIn()
    {
        return new OculusView(Math.min(zoom + 1, ZOOM_STEPS - 1), follow, leyLines, asleep, caving, memory, reckoning, windows, grid, dominion, fronts);
    }

    public OculusView zoomOut()
    {
        return new OculusView(Math.max(zoom - 1, 0), follow, leyLines, asleep, caving, memory, reckoning, windows, grid, dominion, fronts);
    }

    public OculusView following(Optional<UUID> target)
    {
        return new OculusView(zoom, target, leyLines, asleep, caving, memory, reckoning, windows, grid, dominion, fronts);
    }

    public OculusView toggleLeyLines()
    {
        return new OculusView(zoom, follow, !leyLines, asleep, caving, memory, reckoning, windows, grid, dominion, fronts);
    }

    public OculusView toggleGrid()
    {
        return new OculusView(zoom, follow, leyLines, asleep, caving, memory, reckoning, windows, !grid, dominion, fronts);
    }

    public OculusView toggleCaving()
    {
        return new OculusView(zoom, follow, leyLines, asleep, !caving, memory, reckoning, windows, grid, dominion, fronts);
    }

    public OculusView sleeping(boolean asleep)
    {
        return new OculusView(zoom, follow, leyLines, asleep, caving, memory, reckoning, windows, grid, dominion, fronts);
    }

    public OculusView remembering(Optional<OculusMemory> memory)
    {
        return new OculusView(zoom, follow, leyLines, asleep, caving, memory, reckoning, windows, grid, dominion, fronts);
    }

    /**
     * @param reckoning whether a Memoriam Lens is set in the table, which then plans works instead of showing land
     */
    public OculusView withReckoning(boolean reckoning)
    {
        return new OculusView(zoom, follow, leyLines, asleep, caving, memory, reckoning, windows, grid, dominion, fronts);
    }

    public OculusView withWindows(boolean windows)
    {
        return new OculusView(zoom, follow, leyLines, asleep, caving, memory, reckoning, windows, grid, dominion, fronts);
    }

    /** With its lens set or taken out, and whatever was set in that gone with it. */
    public OculusView withDominion(boolean dominion)
    {
        return new OculusView(zoom, follow, leyLines, asleep, caving, memory, reckoning, windows, grid, dominion, DominionTable.PLAIN);
    }

    public OculusView withFronts(DominionTable fronts)
    {
        return new OculusView(zoom, follow, leyLines, asleep, caving, memory, reckoning, windows, grid, dominion, fronts);
    }
}
