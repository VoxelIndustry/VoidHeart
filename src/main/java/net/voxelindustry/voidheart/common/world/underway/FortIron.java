package net.voxelindustry.voidheart.common.world.underway;

import net.voxelindustry.voidheart.common.content.underway.RicochetPath;

/**
 * What a banked round meets in a painted fort, block by block, as the chunk writer will write it: the ribs in the shell, armour plate, columns, hazard
 * pillars, blast gates, shutters and armoured doors are iron, open air lets it by, and everything else swallows it. A prop is taken for stone, as most
 * of them stand solid.
 */
public final class FortIron
{
    private FortIron()
    {
    }

    /** @param doorsOpen whether its armoured doors stand open, as players leave them, or shut as the fort was built */
    public static RicochetPath.Grid of(UnderwayCanvas canvas, boolean doorsOpen)
    {
        return (x, y, z) -> kind(canvas, x, y, z, doorsOpen);
    }

    public static RicochetPath.Kind kind(UnderwayCanvas canvas, int x, int y, int z, boolean doorsOpen)
    {
        var material = canvas.get(x, y, z);
        if (material == UnderwayMaterial.DOOR && doorsOpen)
            return RicochetPath.Kind.OPEN;
        return switch (material)
        {
            case AIR -> canvas.propAt(x, y, z) != null ? RicochetPath.Kind.STONE : RicochetPath.Kind.OPEN;
            case WATER, TRUNK_RAIL_X, TRUNK_RAIL_Z, FEEDER_RAIL_X, FEEDER_RAIL_Z -> RicochetPath.Kind.OPEN;
            case SHELL -> UnderwayChunkWriter.rib(canvas, x, y, z) ? RicochetPath.Kind.IRON : RicochetPath.Kind.STONE;
            case STEEL, COLUMN, HAZARD, HAZARD_X, HAZARD_Z, GATE, SHUTTER, DOOR, SURGE_DOOR -> RicochetPath.Kind.IRON;
            default -> RicochetPath.Kind.STONE;
        };
    }
}
