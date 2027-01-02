package net.voxelindustry.voidheart.client.render.conquest.portal;

import net.voxelindustry.voidheart.common.content.conquest.world.People;

/** Builds a people's town on the hill beyond a landing, so that each people's is told from afar by its roofs. */
final class FarTown
{
    private enum Roof
    {
        GABLE,
        STEEP,
        FLAT,
        SPIRE
    }

    private final FarGrid  grid;
    private final FarNoise noise;
    private final int      middleX, middleZ, floor;

    /** Where smoke rises from. */
    final java.util.List<float[]> smokes = new java.util.ArrayList<>();

    FarTown(FarGrid grid, FarNoise noise, int middleX, int middleZ, int floor)
    {
        this.grid = grid;
        this.noise = noise;
        this.middleX = middleX;
        this.middleZ = middleZ;
        this.floor = floor;
    }

    void build(People people)
    {
        switch (people)
        {
            case FEUDAL ->
            {
                street(9, 3, 2, FarStuff.PLASTER, FarStuff.BEAM, FarStuff.TILE, Roof.GABLE);
                house(1, -7, 2, 2, 11, FarStuff.BRICK, FarStuff.BRICK, FarStuff.TILE, Roof.SPIRE);
                wall(FarStuff.BRICK);
            }
            case WILDS ->
            {
                street(8, 2, 1, FarStuff.SPRUCE, FarStuff.PLANK, FarStuff.THATCH, Roof.STEEP);
                house(0, -5, 4, 3, 3, FarStuff.SPRUCE, FarStuff.PLANK, FarStuff.THATCH, Roof.STEEP);
                for (int pole = -1; pole <= 1; pole += 2)
                    grid.fill(middleX + pole * 6, floor, middleZ + 8, middleX + pole * 6, floor + 6, middleZ + 8, FarStuff.OAK);
            }
            case MACHINES ->
            {
                street(7, 3, 2, FarStuff.SLAB, FarStuff.IRON, FarStuff.COPPER, Roof.FLAT);
                for (int stack = -1; stack <= 1; stack++)
                {
                    int x = middleX + stack * 6, z = middleZ - 6 - Math.abs(stack) * 2, high = 13 + stack * 2;
                    grid.fill(x, floor, z, x + 1, floor + high, z + 1, FarStuff.TILE);
                    smokes.add(new float[] { x + 1, floor + high + 1.5F, z + 1 });
                }
            }
            case HOLY ->
            {
                street(8, 2, 2, FarStuff.QUARTZ, FarStuff.QUARTZ, FarStuff.GOLD, Roof.FLAT);
                house(0, -6, 4, 3, 7, FarStuff.QUARTZ, FarStuff.QUARTZ, FarStuff.QUARTZ, Roof.GABLE);
                house(0, -3, 2, 2, 13, FarStuff.QUARTZ, FarStuff.GOLD, FarStuff.GOLD, Roof.SPIRE);
            }
            case GIANTS ->
            {
                house(-8, 1, 4, 4, 9, FarStuff.DEEPSLATE, FarStuff.COBBLE, FarStuff.DEEPSLATE, Roof.GABLE);
                house(7, -1, 5, 4, 11, FarStuff.COBBLE, FarStuff.DEEPSLATE, FarStuff.DEEPSLATE, Roof.GABLE);
                house(-1, -10, 5, 4, 15, FarStuff.DEEPSLATE, FarStuff.COBBLE, FarStuff.DEEPSLATE, Roof.GABLE);
            }
        }
    }

    /** Houses in two rows climbing away from the landing. */
    private void street(int houses, int half, int storeys, FarStuff wall, FarStuff beam, FarStuff tile, Roof roof)
    {
        for (int house = 0; house < houses; house++)
        {
            int row = house % 3, column = house / 3 - houses / 6;
            int across = column * (half * 2 + 4) + Math.round((noise.grain(house, 401) - 0.5F) * 3), back = 6 - row * (half * 2 + 3) + Math.round((noise.grain(house, 402) - 0.5F) * 2);
            int tall = 3 * storeys - (noise.grain(house, 403) < 0.35F ? 2 : 0) + (noise.grain(house, 404) < 0.25F ? 2 : 0);
            house(across, back, half, half - (noise.grain(house, 405) < 0.4F ? 1 : 0), Math.max(2, tall), wall, beam, tile, roof);
            if (house % 3 == 1)
                smokes.add(new float[] { middleX + across + 0.5F, floor + tall + half + 2.5F, middleZ + back });
        }
    }

    private void house(int across, int back, int halfX, int halfZ, int tall, FarStuff wall, FarStuff beam, FarStuff tile, Roof roof)
    {
        int x = middleX + across, z = middleZ + back, top = floor + tall;
        grid.fill(x - halfX, floor, z - halfZ, x + halfX, top - 1, z + halfZ, wall);
        for (int cornerX = -1; cornerX <= 1; cornerX += 2)
            for (int cornerZ = -1; cornerZ <= 1; cornerZ += 2)
                grid.fill(x + cornerX * halfX, floor, z + cornerZ * halfZ, x + cornerX * halfX, top - 1, z + cornerZ * halfZ, beam);
        for (int y = floor + 1; y < top - 1; y += 3)
        {
            for (int at = -halfX + 1; at < halfX; at += 2)
                grid.set(x + at, y, z + halfZ, FarStuff.WINDOW);
            for (int at = -halfZ + 1; at < halfZ; at += 2)
                for (int flank = -1; flank <= 1; flank += 2)
                    grid.set(x + flank * halfX, y, z + at, FarStuff.WINDOW);
        }
        grid.fill(x, floor, z + halfZ, x, floor + 1, z + halfZ, beam);
        roof(x, z, halfX, halfZ, top, tile, roof, noise.grain(x, z) < 0.5F);
    }

    private void roof(int x, int z, int halfX, int halfZ, int top, FarStuff tile, Roof roof, boolean across)
    {
        switch (roof)
        {
            case FLAT -> grid.fill(x - halfX, top, z - halfZ, x + halfX, top, z + halfZ, tile);
            case GABLE ->
            {
                // Its ridge runs across the view or along it, its eaves a block out
                int half = across ? halfZ : halfX;
                for (int step = 0; step <= half + 1; step++)
                    if (across)
                        grid.fill(x - halfX - 1, top + step - 1, z - half - 1 + step, x + halfX + 1, top + step - 1, z + half + 1 - step, tile);
                    else
                        grid.fill(x - half - 1 + step, top + step - 1, z - halfZ - 1, x + half + 1 - step, top + step - 1, z + halfZ + 1, tile);
            }
            case STEEP ->
            {
                for (int step = 0; step <= halfX * 2 + 2; step++)
                {
                    int in = (step + 1) / 2;
                    if (in <= halfX + 1)
                        grid.fill(x - halfX - 1 + in, top + step - 1, z - halfZ - 1 + Math.min(in, halfZ + 1), x + halfX + 1 - in, top + step - 1,
                                z + halfZ + 1 - Math.min(in, halfZ + 1), tile);
                }
            }
            case SPIRE ->
            {
                for (int step = 0; step <= halfX * 3 + 2; step++)
                {
                    int half = halfX + 1 - (step + 2) / 3;
                    if (half >= 0)
                        grid.fill(x - half, top + step, z - half, x + half, top + step, z + half, tile);
                }
            }
        }
    }

    /** A low wall before the town, open at its gate. */
    private void wall(FarStuff stuff)
    {
        for (int across = -13; across <= 13; across++)
            if (Math.abs(across) > 2)
                grid.fill(middleX + across, floor - 1, middleZ + 12, middleX + across, floor + (Math.floorMod(across, 2) == 0 ? 2 : 1), middleZ + 12, stuff);
    }
}
