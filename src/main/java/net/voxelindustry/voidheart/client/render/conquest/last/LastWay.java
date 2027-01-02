package net.voxelindustry.voidheart.client.render.conquest.last;

/** How the last scene goes, by the ticks since its hall came into sight, before 0 on the way there. Pure and unit tested. */
public final class LastWay
{
    /** Ticks the view takes down to the table's top, and the far way to the hall after that. */
    public static final int SINKS = 40, FALLS = 50;
    public static final int FROM = -SINKS - FALLS;
    public static final int GLIDES = 280, SAYS = 400, SAYS_MORE = 455, SAID = 545, DARKENS = 560, ENDS = 640;
    public static final int RISES = 24;
    private static final int[] PANES_OUT = { 560, 572, 584, 578, 566 };
    private static final int   SEAT_OUT = 606, GOES_OUT = 14, COMES_UP = 30;

    private static final double FROM_Z = 1, TO_Z = 88, FROM_Y = 11, TO_Y = 2.9, FROM_PITCH = 3, TO_PITCH = 17.5;
    private static final double SLOWER_TO_STOP = 1.5;
    /** The far way closes as a fall does, each tick a share of what is left, and is over only once the hall has come up. */
    private static final double FAR = 1300, NEARS_BY = 60, EASES = 1.6;
    private static final double LETTER_TICKS = 1.1, LETTER_FADES = 9;

    public record Eye(double y, double z, double pitch)
    {
    }

    private LastWay()
    {
    }

    public static Eye eye(double ticks)
    {
        double share = Math.clamp(ticks / GLIDES, 0, 1);
        double gone = smooth(1 - Math.pow(1 - share, SLOWER_TO_STOP));
        double sinks = smooth(Math.min(1, share * 1.5)), looks = smooth((share - 0.35) / 0.65);
        double still = Math.clamp((COMES_UP - ticks) / (COMES_UP + FALLS), 0, 1);
        double away = NEARS_BY * (Math.exp(Math.log(1 + FAR / NEARS_BY) * Math.pow(still, EASES)) - 1);
        return new Eye(FROM_Y + (TO_Y - FROM_Y) * sinks + Math.sin(ticks / 46) * 0.05, FROM_Z + (TO_Z - FROM_Z) * gone - away,
                (FROM_PITCH + (TO_PITCH - FROM_PITCH) * looks) * (1 - smooth(still)));
    }

    public static float hall(double ticks)
    {
        return (float) smooth(ticks / COMES_UP);
    }

    /** How bright a window is, 2 being the middle one. */
    public static float pane(int pane, double ticks)
    {
        return hall(ticks) * (float) (1 - smooth((ticks - PANES_OUT[pane]) / GOES_OUT));
    }

    public static float seat(double ticks)
    {
        return (float) (1 - smooth((ticks - SEAT_OUT) / (2.0 * GOES_OUT)));
    }

    /** How much of a letter of a sentence is written, once the sentence began at a moment. All of it fades with the first window. */
    public static float letter(int letter, double from, double ticks)
    {
        return (float) (smooth((ticks - from - letter * LETTER_TICKS) / LETTER_FADES) * (1 - smooth((ticks - DARKENS) / (2.0 * GOES_OUT))));
    }

    static double smooth(double share)
    {
        double at = Math.clamp(share, 0, 1);
        return at * at * (3 - 2 * at);
    }
}
