package net.voxelindustry.voidheart.client.render.energy.grid;

import net.minecraft.util.RandomSource;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * What an overloaded pylon spills, advanced once per client tick: sparks spat sideways off its crystals' tips that arc out and fall, and a stutter in
 * its glow. Only a pylon at its cap spills; once under it, no new sparks come and those out finish within half a second. Pure apart from its random
 * source, so it is unit tested.
 */
public final class PylonSpill
{
    static final int   SPARK_EVERY_MIN  = 3;
    static final int   SPARK_EVERY_MAX  = 8;
    /** Chance a spit throws two sparks rather than one. */
    static final float PAIR_CHANCE      = 0.3F;
    static final int   SPARK_TICKS_MIN  = 6;
    static final int   SPARK_TICKS_MAX  = 10;
    /** How far round the tip the sparks leave, in blocks: the crystals' crown. */
    static final float CROWN_MIN        = 0.1F;
    static final float CROWN_MAX        = 0.28F;
    static final float CROWN_DROP       = 0.15F;
    /** Blocks a tick outward, and up, as a spark leaves. */
    static final float SPEED_MIN        = 0.06F;
    static final float SPEED_MAX        = 0.11F;
    static final float RISE_MIN         = 0.02F;
    static final float RISE_MAX         = 0.06F;
    /** How far off straight outward a spark may leave, in radians. */
    static final float SPREAD           = 0.5F;
    static final float GRAVITY          = 0.02F;
    /** How many ticks of its path a spark trails. */
    static final float TRAIL_TICKS      = 2.5F;
    static final int   JOINTS           = 4;
    static final float JAG              = 0.05F;
    static final int   JAG_TICKS        = 2;

    static final int   DROPOUT_EVERY_MIN = 20;
    static final int   DROPOUT_EVERY_MAX = 60;
    static final int   DROPOUT_TICKS_MIN = 1;
    static final int   DROPOUT_TICKS_MAX = 2;

    /**
     * One spark, in the frame of the tip it left: where it left, how it left, and its jag across its path.
     */
    public static final class Spark
    {
        final Vector3f origin;
        final Vector3f velocity;
        final int      life;
        final float[]  jag = new float[(JOINTS - 1) * 2];
        int            age;

        Spark(Vector3f origin, Vector3f velocity, int life)
        {
            this.origin = origin;
            this.velocity = velocity;
            this.life = life;
        }

        /**
         * Where the spark was after this many ticks, relative to the tip.
         */
        public Vector3f at(float ticks)
        {
            return new Vector3f(origin).add(velocity.x * ticks, velocity.y * ticks - GRAVITY * ticks * ticks / 2, velocity.z * ticks);
        }

        public float age(float partialTicks)
        {
            return Math.min(life, age + partialTicks);
        }

        /** 1 as it leaves, 0 at its end. */
        public float fade(float partialTicks)
        {
            return 1 - age(partialTicks) / life;
        }

        public int life()
        {
            return life;
        }

        public float[] jag()
        {
            return jag;
        }
    }

    private final RandomSource random;
    final List<Spark> sparks = new ArrayList<>();

    private int untilSpark;
    private int untilDropout;
    private int dropout;
    private int untilJag;

    public PylonSpill(long seed)
    {
        random = RandomSource.create(seed);
        untilSpark = 1 + random.nextInt(SPARK_EVERY_MAX);
        untilDropout = DROPOUT_EVERY_MIN + random.nextInt(DROPOUT_EVERY_MAX - DROPOUT_EVERY_MIN + 1);
    }

    /**
     * @param overloaded whether the pylon passes all its cap allows
     */
    public void tick(boolean overloaded)
    {
        sparks.removeIf(spark -> ++spark.age >= spark.life);
        if (--untilJag <= 0)
        {
            for (var spark : sparks)
                rejag(spark);
            untilJag = JAG_TICKS;
        }

        if (dropout > 0)
            dropout--;
        if (!overloaded)
        {
            dropout = 0;
            return;
        }

        if (--untilSpark <= 0)
        {
            sparks.add(spark());
            if (random.nextFloat() < PAIR_CHANCE)
                sparks.add(spark());
            untilSpark = SPARK_EVERY_MIN + random.nextInt(SPARK_EVERY_MAX - SPARK_EVERY_MIN + 1);
        }
        if (--untilDropout <= 0)
        {
            dropout = DROPOUT_TICKS_MIN + random.nextInt(DROPOUT_TICKS_MAX - DROPOUT_TICKS_MIN + 1);
            untilDropout = DROPOUT_EVERY_MIN + random.nextInt(DROPOUT_EVERY_MAX - DROPOUT_EVERY_MIN + 1);
        }
    }

    /**
     * Whether the glow has dropped out this tick.
     */
    public boolean droppedOut()
    {
        return dropout > 0;
    }

    /**
     * Whether it has nothing left to draw or wait on, so it can be forgotten.
     */
    public boolean spent()
    {
        return sparks.isEmpty() && dropout == 0;
    }

    public List<Spark> sparks()
    {
        return sparks;
    }

    private Spark spark()
    {
        float angle = random.nextFloat() * (float) (Math.PI * 2);
        float crown = CROWN_MIN + random.nextFloat() * (CROWN_MAX - CROWN_MIN);
        var origin = new Vector3f((float) Math.cos(angle) * crown, -random.nextFloat() * CROWN_DROP, (float) Math.sin(angle) * crown);

        float heading = angle + (random.nextFloat() * 2 - 1) * SPREAD;
        float speed = SPEED_MIN + random.nextFloat() * (SPEED_MAX - SPEED_MIN);
        var velocity = new Vector3f((float) Math.cos(heading) * speed, RISE_MIN + random.nextFloat() * (RISE_MAX - RISE_MIN), (float) Math.sin(heading) * speed);

        var spark = new Spark(origin, velocity, SPARK_TICKS_MIN + random.nextInt(SPARK_TICKS_MAX - SPARK_TICKS_MIN + 1));
        rejag(spark);
        return spark;
    }

    private void rejag(Spark spark)
    {
        for (int i = 0; i < spark.jag.length; i++)
            spark.jag[i] = (random.nextFloat() * 2 - 1) * JAG;
    }
}
