package net.voxelindustry.voidheart.common.world.shores;

import net.voxelindustry.voidheart.common.content.shores.army.TakenOrigin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/**
 * Where a muster stands its army when the camp generates: Taken before some of every barrack's niches, facing across the hall, two companies drawn up in
 * ranks on the drill yard either side of the road, facing the way to the citadel, each with a standard bearer before its front rank and a novice behind
 * its rear one, a Wreck-engine either side of the road at the yard's seaward edge, and heralds on the seaward wall watching the strand; and the captives its kilns make them of, one to three in each pen. Each is
 * drawn an origin by weight. They are placed once and never come back, so a camp fought through stays thinned; the kilns' waves are what replaces them, and
 * each Taken a wave brings is a captive gone from the pens. Pure, so it can be tested without a world.
 */
public final class ShoresArmy
{
    /** The share of a barrack's niches a Taken stands before. */
    static final double NICHE_SHARE = 0.45;

    static final int COMPANY_U      = 16;
    static final int COMPANY_FILES  = 5;
    static final int COMPANY_RANKS  = 3;
    static final int FILE_SPACING   = 2;
    static final int RANK_SPACING   = 3;
    /** How far before its company's front rank a standard bearer stands. */
    static final int STANDARD_BEFORE = 2;
    /** How far behind its company's rear rank a novice stands. */
    static final int NOVICE_BEHIND = 3;
    /** How far off the road's kerb a Wreck-engine stands, and how far in from the drill yard's seaward edge. */
    static final int ENGINE_OFF_KERB = 5;
    static final int ENGINE_IN       = 6;

    /** Facing north, inland, toward the way and the citadel; vanilla's yaw 180 looks toward -z. */
    public static final float FACING_INLAND  = 180;
    public static final float FACING_SEAWARD = 0;

    /** How many captives a pen holds, at least and at most. */
    static final int CAPTIVES_LEAST = 1, CAPTIVES_MOST = 3;
    /** How many Taken a wave brings with every kiln standing; each broken kiln thins it by a third. */
    public static final int WAVE = 12;

    private static final long ARMY_SALT    = 0xA2_3170L;
    private static final long CAPTIVE_SALT = 0xCA_9714L;

    /** Across from the axis, where heralds stand on the seaward wall's walk either side of the gatehouse. */
    static final int[] HERALD_U = { 12, 40 };

    public enum Kind
    {
        BARRACK,
        YARD,
        /** A company's standard bearer, before its front rank. */
        STANDARD,
        /** A novice behind a company's rear rank, mending it. */
        NOVICE,
        /** A Wreck-engine at the drill yard's seaward edge, beside the road, facing down it. */
        ENGINE,
        /** A herald on the seaward wall, watching the strand. */
        WALL
    }

    /** One of the army at its post, in world coordinates, feet on the floor. */
    public record Post(int x, int y, int z, float yaw, TakenOrigin origin, boolean secondWeapon, Kind kind)
    {
        public boolean inChunk(int chunkX, int chunkZ)
        {
            return x >> 4 == chunkX && z >> 4 == chunkZ;
        }
    }

    /**
     * One of the people of a taken world held in a pen, in world coordinates, feet on the pit's floor. Its place in {@link #captives()} is its number, by
     * which the muster's state remembers it once it is freed, killed or taken to a kiln.
     */
    public record Captive(int x, int y, int z, float yaw, TakenOrigin origin, int pit)
    {
        public boolean inChunk(int chunkX, int chunkZ)
        {
            return x >> 4 == chunkX && z >> 4 == chunkZ;
        }
    }

    private final List<Post>    posts    = new ArrayList<>();
    private final List<Captive> captives = new ArrayList<>();

    ShoresArmy(ShoresPlan plan, ShoresMuster muster)
    {
        var random = new SplittableRandom(plan.seed() ^ ARMY_SALT ^ muster.dominion() * 0x9E37_79B9L);
        for (var niche : muster.niches())
        {
            if (random.nextDouble() >= NICHE_SHARE)
                continue;
            float yaw = niche.facingInland() ? FACING_INLAND : FACING_SEAWARD;
            posts.add(post(random, niche.x(), niche.y(), niche.z(), yaw, Kind.BARRACK));
        }

        var yard = muster.terraces().getLast();
        int middle = (yard.south() + yard.north()) / 2;
        int front = middle + (COMPANY_RANKS - 1) * RANK_SPACING / 2;
        for (int sign = -1; sign <= 1; sign += 2)
        {
            for (int rank = 0; rank < COMPANY_RANKS; rank++)
            {
                int inland = front - rank * RANK_SPACING;
                for (int file = 0; file < COMPANY_FILES; file++)
                {
                    int u = sign * (COMPANY_U + (file - COMPANY_FILES / 2) * FILE_SPACING);
                    posts.add(post(random, muster.axis() + u, yard.level(), -inland, FACING_INLAND, Kind.YARD));
                }
            }
            posts.add(post(random, muster.axis() + sign * COMPANY_U, yard.level(), -(front + STANDARD_BEFORE), FACING_INLAND, Kind.STANDARD));
            int rear = front - (COMPANY_RANKS - 1) * RANK_SPACING;
            posts.add(post(random, muster.axis() + sign * COMPANY_U, yard.level(), -(rear - NOVICE_BEHIND), FACING_INLAND, Kind.NOVICE));
        }
        for (int sign = -1; sign <= 1; sign += 2)
            posts.add(post(random, muster.axis() + sign * (ShoresMuster.KERB + ENGINE_OFF_KERB), yard.level(), -(yard.south() + ENGINE_IN), FACING_SEAWARD,
                    Kind.ENGINE));

        // The heralds stand on the wall's inner row, behind its merlons, looking out to sea
        int walk = ShoresMuster.CAMP_START + ShoresMuster.WALL - 1;
        for (int u : HERALD_U)
        {
            for (int sign = -1; sign <= 1; sign += 2)
                posts.add(new Post(muster.axis() + sign * u, muster.levelAt(walk) + ShoresMuster.WALL_TOP + 1, -walk, FACING_SEAWARD, TakenOrigin.OVERWORLD,
                        false, Kind.WALL));
        }

        var held = new SplittableRandom(plan.seed() ^ CAPTIVE_SALT ^ muster.dominion() * 0x9E37_79B9L);
        var pits = muster.pits();
        for (int pit = 0; pit < pits.size(); pit++)
            pen(held, muster.axis(), pits.get(pit), pit);
    }

    /**
     * One to three captives about a pen's floor, seven across, off the stair down its side nearest the road. Across the pen from the road is {@code d}
     * 3, and the stair runs up {@code d} -3.
     */
    private void pen(SplittableRandom random, int axis, int[] middle, int pit)
    {
        int sign = Integer.signum(middle[0] - axis);
        int count = CAPTIVES_LEAST + random.nextInt(CAPTIVES_MOST - CAPTIVES_LEAST + 1);
        var taken = new java.util.HashSet<Integer>();
        while (taken.size() < count)
        {
            int d = -2 + random.nextInt(6);
            int dz = -3 + random.nextInt(7);
            if (!taken.add(d * 16 + dz))
                continue;
            float yaw = random.nextInt(8) * 45;
            captives.add(new Captive(middle[0] + sign * d, middle[1], middle[2] + dz, yaw, TakenOrigin.draw(random.nextDouble()), pit));
        }
    }

    /** How many Taken a wave brings with so many kilns standing and so many captives left in the pens to make them of. */
    public static int waveSize(int kilnsStanding, int captivesLeft)
    {
        int size = Math.round(WAVE * Math.clamp(kilnsStanding, 0, ShoresMuster.KILNS) / (float) ShoresMuster.KILNS);
        return Math.max(0, Math.min(size, captivesLeft));
    }

    private static Post post(SplittableRandom random, int x, int y, int z, float yaw, Kind kind)
    {
        var origin = TakenOrigin.draw(random.nextDouble());
        return new Post(x, y, z, yaw, origin, random.nextBoolean(), kind);
    }

    public List<Post> posts()
    {
        return Collections.unmodifiableList(posts);
    }

    /** Every captive in the pens, numbered by their place in the list. */
    public List<Captive> captives()
    {
        return Collections.unmodifiableList(captives);
    }

    public List<Post> inChunk(int chunkX, int chunkZ)
    {
        var found = new ArrayList<Post>();
        for (var post : posts)
        {
            if (post.inChunk(chunkX, chunkZ))
                found.add(post);
        }
        return found;
    }
}
