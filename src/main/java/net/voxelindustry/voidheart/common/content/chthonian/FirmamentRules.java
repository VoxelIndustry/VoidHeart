package net.voxelindustry.voidheart.common.content.chthonian;

/**
 * What Firmament armour does, apart from the game: how much it slows corruption and how fast it feeds the runes graved on it.
 */
public final class FirmamentRules
{
    private FirmamentRules()
    {
    }

    /** The factor on every rise of corruption for so many Firmament pieces worn. */
    public static float corruptionFactor(int piecesWorn)
    {
        return 1F - ChthonianBalance.CORRUPTION_SHARE * Math.clamp(piecesWorn, 0, 4);
    }

    /** What a second in the void pours into a piece's rune, never past what it holds and never less than one while it lacks any. */
    public static int runeRefill(int charge, int capacity)
    {
        if (capacity <= 0 || charge >= capacity)
            return 0;
        int step = Math.max(1, Math.ceilDiv(capacity, ChthonianBalance.RUNE_FILL_SECONDS));
        return Math.min(step, capacity - charge);
    }
}
