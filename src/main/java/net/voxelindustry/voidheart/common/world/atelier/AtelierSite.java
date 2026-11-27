package net.voxelindustry.voidheart.common.world.atelier;

import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusHash;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.underway.UnderwayNetwork;

/**
 * Where a hub's atelier lies: under a district diagonal to the hub, from the seed alone. The plan, laid out with its door to the south, sits in
 * the district's middle and turns about it so the door looks out {@code doorFacing}, towards the hub's row or column.
 */
public record AtelierSite(DistrictPos hub, DistrictPos district, int doorFacing)
{
    private static final long SALT_CORNER = 0x4154454C43L;
    private static final long SALT_DOOR   = 0x4154454C44L;
    private static final int  LAST        = DistrictPos.SIZE - 1;
    private static final int  OFFSET_X    = (DistrictPos.SIZE - AtelierPlan.WIDTH) / 2;
    private static final int  OFFSET_Z    = (DistrictPos.SIZE - AtelierPlan.LENGTH) / 2;

    /** @return the atelier of the hub of a square of districts, as {@link UnderwayNetwork#REGION} counts them */
    public static AtelierSite ofRegion(long seed, int regionX, int regionZ)
    {
        int x = regionX * UnderwayNetwork.REGION;
        while (!UnderwayNetwork.isLineColumn(seed, x))
            x++;
        int z = regionZ * UnderwayNetwork.REGION;
        while (!UnderwayNetwork.isLineRow(seed, z))
            z++;
        return ofHub(seed, new DistrictPos(x, z));
    }

    /** @return the atelier of a hub, which must stand where two lines cross */
    public static AtelierSite ofHub(long seed, DistrictPos hub)
    {
        long hash = DaedalusHash.mix(seed, hub.x(), hub.z(), SALT_CORNER);
        int corner = DaedalusHash.pick(hash, 4);
        int stepX = (corner & 1) == 0 ? 1 : -1;
        int stepZ = (corner & 2) == 0 ? 1 : -1;
        boolean towardsRow = DaedalusHash.pick(DaedalusHash.mix(seed, hub.x(), hub.z(), SALT_DOOR), 2) == 0;
        int facing = towardsRow ? (stepZ > 0 ? Compass.NORTH : Compass.SOUTH) : (stepX > 0 ? Compass.WEST : Compass.EAST);
        return new AtelierSite(hub, new DistrictPos(hub.x() + stepX, hub.z() + stepZ), facing);
    }

    /** @return the atelier under a district, or null when it has none */
    public static AtelierSite at(long seed, DistrictPos pos)
    {
        for (int corner = 0; corner < 4; corner++)
        {
            var hub = new DistrictPos(pos.x() - ((corner & 1) == 0 ? 1 : -1), pos.z() - ((corner & 2) == 0 ? 1 : -1));
            if (!UnderwayNetwork.isLineColumn(seed, hub.x()) || !UnderwayNetwork.isLineRow(seed, hub.z()))
                continue;
            var site = ofHub(seed, hub);
            if (site.district.equals(pos))
                return site;
        }
        return null;
    }

    public int worldX(int planX, int planZ)
    {
        int x = planX + OFFSET_X;
        int z = planZ + OFFSET_Z;
        return district.originX() + switch (doorFacing)
        {
            case Compass.NORTH -> LAST - x;
            case Compass.EAST -> z;
            case Compass.WEST -> LAST - z;
            default -> x;
        };
    }

    public int worldZ(int planX, int planZ)
    {
        int x = planX + OFFSET_X;
        int z = planZ + OFFSET_Z;
        return district.originZ() + switch (doorFacing)
        {
            case Compass.NORTH -> LAST - z;
            case Compass.EAST -> LAST - x;
            case Compass.WEST -> x;
            default -> z;
        };
    }

    /** @return the plan's x of a world place, which may fall outside the plan, as {@link #planZ} its z */
    public int planX(int worldX, int worldZ)
    {
        int x = worldX - district.originX();
        int z = worldZ - district.originZ();
        return switch (doorFacing)
        {
            case Compass.NORTH -> LAST - x;
            case Compass.EAST -> LAST - z;
            case Compass.WEST -> z;
            default -> x;
        } - OFFSET_X;
    }

    public int planZ(int worldX, int worldZ)
    {
        int x = worldX - district.originX();
        int z = worldZ - district.originZ();
        return switch (doorFacing)
        {
            case Compass.NORTH -> LAST - z;
            case Compass.EAST -> x;
            case Compass.WEST -> LAST - x;
            default -> z;
        } - OFFSET_Z;
    }

    /** @return the world direction of a direction of the plan */
    public int toWorld(int planDirection)
    {
        return Math.floorMod(planDirection + doorFacing - Compass.SOUTH, Compass.COUNT);
    }
}
