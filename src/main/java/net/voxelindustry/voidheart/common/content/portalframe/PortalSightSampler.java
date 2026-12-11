package net.voxelindustry.voidheart.common.content.portalframe;

import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Takes the grid of blocks in front of a portal, as {@link PortalSight} lays it out, for the portal it pairs with to show. Each cell is the block's map
 * colour, its alpha the light in front of it plus one, or clear when nothing is there to see. A sight is kept and only taken again once it is stale
 * and its land is loaded, so asking never keeps a far chunk loaded.
 */
public final class PortalSightSampler
{
    /** How long a sight is kept before it is taken again, in ticks. */
    public static final int STALE_TICKS = 200;

    private static final Map<GlobalPos, Sight> SIGHTS = new HashMap<>();

    public record Sight(int width, int height, int depth, int[] cells, long takenAt)
    {
    }

    private PortalSightSampler()
    {
    }

    /**
     * What the portal whose core this is opens onto, kept or taken now. Only loads the far side when nothing of it is kept yet.
     */
    public static Optional<Sight> sightThrough(PortalFrameCoreTile near)
    {
        var link = near.getLink();
        if (link == null || near.getLevel() == null || near.getLevel().getServer() == null)
            return Optional.empty();
        var level = near.getLevel().getServer().getLevel(link.world());
        if (level == null)
            return Optional.empty();
        var key = GlobalPos.of(link.world(), link.pos());
        var kept = SIGHTS.get(key);
        long age = kept == null ? -1 : level.getGameTime() - kept.takenAt();
        // A sight from ahead of this level's clock was taken in another world, so it is never kept
        if (kept != null && age >= 0 && (age < STALE_TICKS || !level.isLoaded(link.pos())))
            return Optional.of(kept);
        return near.findLinkedPortal().map(far -> take(level, far, key));
    }

    private static Sight take(ServerLevel level, PortalFrameCoreTile far, GlobalPos key)
    {
        var shape = far.getPortalState();
        int width = PortalSight.gridWidth(shape), height = PortalSight.gridHeight(shape);
        var cells = sample(level, PortalSight.middle(shape), shape.getFacing(), width, height);
        var sight = new Sight(width, height, PortalSight.DEPTH, cells, level.getGameTime());
        SIGHTS.put(key, sight);
        return sight;
    }

    /**
     * The grid of blocks in front of an opening, as {@link PortalSight#cell(net.minecraft.world.phys.Vec3, Direction, int, int, int, int, int)} lays
     * it out, {@link PortalSight#DEPTH} layers deep. Blocks in chunks not loaded show as nothing.
     *
     * @param facing the way someone comes out of the opening
     */
    public static int[] sample(ServerLevel level, Vec3 middle, Direction facing, int width, int height)
    {
        int depth = PortalSight.DEPTH;
        var cells = new int[width * height * depth];
        for (int z = 0; z < depth; z++)
            for (int y = 0; y < height; y++)
                for (int x = 0; x < width; x++)
                {
                    var pos = PortalSight.cell(middle, facing, width, height, x, y, z);
                    if (!level.isLoaded(pos))
                        continue;
                    var state = level.getBlockState(pos);
                    var color = state.getFluidState().isEmpty() ? state.getMapColor(level, pos) : state.getFluidState().createLegacyBlock().getMapColor(level, pos);
                    if (color == MapColor.NONE)
                        continue;
                    // Lit from the side the traveller comes from
                    var lit = pos.relative(facing.getOpposite());
                    int light = Math.max(level.getBrightness(LightLayer.BLOCK, lit), level.getBrightness(LightLayer.SKY, lit));
                    cells[(z * height + y) * width + x] = ARGB.color(1 + light * 16, color.col);
                }
        return cells;
    }

    /**
     * Forgets every sight, when the server stops, so none carries over into the next world opened.
     */
    public static void clear()
    {
        SIGHTS.clear();
    }
}
