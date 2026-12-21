package net.voxelindustry.voidheart.common.world.shores;

import net.voxelindustry.voidheart.common.content.shores.army.TakenOrigin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/**
 * Where a muster stands its army when the camp generates: Taken before some of every barrack's niches, facing across the hall, two companies drawn up in
 * ranks on the drill yard either side of the road, facing the way to the citadel, each with a standard bearer before its front rank and a novice behind
 * its rear one, a Wreck-engine either side of the road at the yard's seaward edge, heralds on the seaward wall watching the strand, two or three Taken
 * carrying a sack or a crate between a barrack's door and a kiln's yard, a Novice before every kiln's mouth to stoke it; and the captives its kilns make
 * them of, one to three in each pen. Each is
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

    /** How many of the kilns have a Taken carrying to them from a barrack, at least and at most. */
    static final int CARRIERS_LEAST = 2, CARRIERS_MOST = 3;
    /** How far short of a kiln's dome its stoker stands before the mouth, and where a carrier sets its burden down: further out and to one side. */
    public static final int STOKER_BEFORE = 1;
    static final int SET_DOWN_BEFORE = 2, SET_DOWN_ASIDE = 2;

    private static final long ARMY_SALT    = 0xA2_3170L;
    private static final long CHORE_SALT   = 0xC4_0E5AL;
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
        WALL,
        /** A Taken carrying between a barrack's door, where it stands, and a kiln's yard. */
        CARRIER,
        /** A Novice before a kiln's mouth, stoking it. */
        STOKER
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

    /**
     * A Taken's round between a barrack and a kiln: its post just inside the barrack's street door, facing into the hall, where it takes up its burden,
     * and the place in the kiln's yard before the mouth where it sets it down, facing the kiln, in world coordinates. It carries a crate or a sack.
     */
    public record Carry(Post store, int kilnX, int kilnY, int kilnZ, float kilnYaw, boolean crate)
    {
    }

    private final List<Post>    posts    = new ArrayList<>();
    private final List<Captive> captives = new ArrayList<>();
    private final List<Carry>   carries  = new ArrayList<>();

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

        chores(new SplittableRandom(plan.seed() ^ CHORE_SALT ^ muster.dominion() * 0x9E37_79B9L), muster);

        var held = new SplittableRandom(plan.seed() ^ CAPTIVE_SALT ^ muster.dominion() * 0x9E37_79B9L);
        var pits = muster.pits();
        for (int pit = 0; pit < pits.size(); pit++)
            pen(held, muster.axis(), pits.get(pit), pit);
    }

    /**
     * A stoker before every kiln's mouth, and a carrier for two or three of them, each from the nearest barrack door no other carrier stands at. Drawn from a
     * random of their own after the rest, so the rest stand as they did before there were any.
     */
    private void chores(SplittableRandom random, ShoresMuster muster)
    {
        var kilns = muster.kilns();
        for (var kiln : kilns)
        {
            int sign = Integer.signum(kiln[0] - muster.axis());
            posts.add(post(random, kiln[0] - sign * (mouthOff() + STOKER_BEFORE), kiln[1], kiln[2], awayFromRoad(sign), Kind.STOKER));
        }
        var order = new ArrayList<Integer>();
        for (int index = 0; index < kilns.size(); index++)
            order.add(index);
        for (int index = order.size() - 1; index > 0; index--)
            Collections.swap(order, index, random.nextInt(index + 1));
        int count = Math.min(kilns.size(), CARRIERS_LEAST + random.nextInt(CARRIERS_MOST - CARRIERS_LEAST + 1));
        var taken = new java.util.HashSet<Integer>();
        for (int each = 0; each < count; each++)
        {
            var kiln = kilns.get(order.get(each));
            int sign = Integer.signum(kiln[0] - muster.axis());
            int setX = kiln[0] - sign * (mouthOff() + SET_DOWN_BEFORE);
            int setZ = kiln[2] + SET_DOWN_ASIDE;
            int best = -1;
            int nearest = Integer.MAX_VALUE;
            var barracks = muster.barracks();
            for (int index = 0; index < barracks.size(); index++)
            {
                if (taken.contains(index))
                    continue;
                int[] door = barrackDoor(muster, barracks.get(index));
                int away = Math.abs(door[0] - setX) + Math.abs(door[2] - setZ) + 4 * Math.abs(door[1] - kiln[1]);
                if (away < nearest)
                {
                    nearest = away;
                    best = index;
                }
            }
            if (best < 0)
                break;
            taken.add(best);
            int[] door = barrackDoor(muster, barracks.get(best));
            int doorSign = Integer.signum(door[0] - muster.axis());
            var store = post(random, door[0], door[1], door[2], awayFromRoad(doorSign), Kind.CARRIER);
            posts.add(store);
            carries.add(new Carry(store, setX, kiln[1], setZ, awayFromRoad(sign), random.nextBoolean()));
        }
    }

    /** How far from a kiln's hearth toward the road the outside of its dome's mouth lies. */
    private static int mouthOff()
    {
        return ShoresMuster.KILN_MOUTH;
    }

    /** Just inside a barrack's street door, on its floor. */
    private static int[] barrackDoor(ShoresMuster muster, int[] barrack)
    {
        int sign = Integer.signum(barrack[0] - muster.axis());
        return new int[] { muster.axis() + sign * (ShoresMuster.LOT_NEAR + 1), barrack[1], barrack[2] };
    }

    /** Facing away from the road, toward a lot on one side of it: east for a lot east of it. */
    private static float awayFromRoad(int sign)
    {
        return sign > 0 ? 270 : 90;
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

    /** The middle of each of a muster's two yard companies, in world coordinates: x, feet y, z. */
    public static List<int[]> companies(ShoresMuster muster)
    {
        var yard = muster.terraces().getLast();
        int middle = (yard.south() + yard.north()) / 2;
        return List.of(new int[] { muster.axis() - COMPANY_U, yard.level(), -middle }, new int[] { muster.axis() + COMPANY_U, yard.level(), -middle });
    }

    /** Every carrier's round between its barrack and its kiln. */
    public List<Carry> carries()
    {
        return Collections.unmodifiableList(carries);
    }

    /** The round of the carrier standing at a post, or null if none does. */
    public @org.jspecify.annotations.Nullable Carry carry(int x, int y, int z)
    {
        for (var carry : carries)
        {
            var store = carry.store();
            if (store.x() == x && store.y() == y && store.z() == z)
                return carry;
        }
        return null;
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
