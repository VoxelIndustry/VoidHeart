package net.voxelindustry.voidheart.common.world.pocket;

// A block of ore set into a pocket's rock. Coordinates are relative to the heart.
public record PocketDeposit(int x, int y, int z, Mineral mineral)
{
    public enum Mineral
    {
        // Broken into quicksilver in the Shatter Forge
        CINNABAR,
        SULFUR
    }
}
