package net.voxelindustry.voidheart.common.content.star;

/**
 * What stands of a kindling lance's beam between its nozzle and the seed, by how long it has been up or gone: it grows from the lance down, and once cut
 * it sputters, then lets go from the lance down, so that what is left still falls into the seed. Pure, so it is unit tested.
 *
 * @param from where it starts and ends, as shares of the way from the nozzle to the seed
 */
public record KindlingBeam(float from, float to)
{
    public static final KindlingBeam NONE = new KindlingBeam(1, 1);

    public static final int FORMS    = 20;
    public static final int SPUTTERS = 5;
    public static final int LETS_GO  = 10;

    public static KindlingBeam up(double age)
    {
        float share = (float) Math.clamp(age / FORMS, 0, 1);
        return new KindlingBeam(0, share * share);
    }

    /**
     * @param reached  how far down it had come when it was cut
     * @param sputters whether it was starved, rather than done with
     */
    public static KindlingBeam cut(double age, float reached, boolean sputters)
    {
        double going = sputters ? age - SPUTTERS : age;
        // Every other tick of its sputter it is out
        if (going < 0 && (int) age % 2 == 1)
            return NONE;
        float from = (float) Math.clamp(going / LETS_GO, 0, 1);
        return from >= reached ? NONE : new KindlingBeam(from, reached);
    }

    public boolean stands()
    {
        return from < to;
    }

    /** How wide its core is, in whole pixels: wider with the seed further kindled. */
    public static int width(float kindled)
    {
        return 2 + 2 * Math.clamp((int) (kindled * 3), 0, 2);
    }
}
