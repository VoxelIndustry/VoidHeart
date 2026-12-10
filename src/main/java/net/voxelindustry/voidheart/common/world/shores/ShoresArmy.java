package net.voxelindustry.voidheart.common.world.shores;

import net.voxelindustry.voidheart.common.content.shores.army.TakenOrigin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/**
 * Where a muster stands its army when the camp generates: Taken before some of every barrack's niches, facing across the hall, and two companies drawn up in
 * ranks on the drill yard either side of the road, facing the way to the citadel. Each is drawn an origin by weight. They are placed once and never come
 * back, so a camp fought through stays thinned; the kilns' waves are what replaces them. Pure, so it can be tested without a world.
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

    /** Facing north, inland, toward the way and the citadel; vanilla's yaw 180 looks toward -z. */
    public static final float FACING_INLAND  = 180;
    public static final float FACING_SEAWARD = 0;

    private static final long ARMY_SALT = 0xA2_3170L;

    public enum Kind
    {
        BARRACK,
        YARD
    }

    /** One of the army at its post, in world coordinates, feet on the floor. */
    public record Post(int x, int y, int z, float yaw, TakenOrigin origin, boolean secondWeapon, Kind kind)
    {
        public boolean inChunk(int chunkX, int chunkZ)
        {
            return x >> 4 == chunkX && z >> 4 == chunkZ;
        }
    }

    private final List<Post> posts = new ArrayList<>();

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
        }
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
