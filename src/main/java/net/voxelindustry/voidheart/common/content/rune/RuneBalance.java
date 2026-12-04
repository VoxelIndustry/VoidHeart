package net.voxelindustry.voidheart.common.content.rune;

/**
 * The numbers of the rune system, all guesses to tune from play.
 */
public final class RuneBalance
{
    public static final int ELEMENT_WEIGHT = 5;

    private RuneBalance()
    {
    }

    public static int weight(Glyph glyph)
    {
        return switch (glyph)
        {
            case FIERY, STILLNESS, SUFFERING, CONTRAVOID, VOID, OFFERING -> ELEMENT_WEIGHT;

            case TOUCH -> 0;
            case BOLT -> 5;
            case CHAIN, BEAM -> 10;
            case BURST, WARD -> 15;

            case CAST, STRIKE, WOUND, TREAD, SIGNAL, ANSWER -> 0;
            case KILL, FALL, APPROACH, HARM, TIDE, REST, CHANGE -> 2;
            case BRINK, HEARTBREAK, GAZE, CONCORD -> 5;

            case SEARING, STILL, SCOURED -> 5;
            case WRUNG, DEEP -> 10;
            case CLEAR -> 15;
            // Paid in corruption on each use instead
            case FOULED -> 0;

            case BLOCK, ITEM -> 5;
        };
    }
}
