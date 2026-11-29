package net.voxelindustry.voidheart.common.world.atelier;

/** A room's inside in the plan: {@code height} blocks of air over the floor block at {@code floorY}. */
public record AtelierRoom(AtelierRoomKind kind, int x0, int z0, int x1, int z1, int floorY, int height)
{
    public int centreX()
    {
        return (x0 + x1) / 2;
    }

    public int centreZ()
    {
        return (z0 + z1) / 2;
    }

    public boolean contains(int x, int y, int z)
    {
        return x >= x0 && x <= x1 && z >= z0 && z <= z1 && y > floorY && y <= floorY + height;
    }
}
