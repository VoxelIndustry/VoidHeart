package net.voxelindustry.voidheart.client.glebe;

import net.voxelindustry.voidheart.common.content.glebe.Leaning;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.List;

/**
 * A glebe cell's faces moved as its plant bows ({@link Leaning}), in pixels of its block. Leaves comb over the way it bows, from where they are held on:
 * those already lying that way hardly move, those lying against it fold over the plant. What it bears and its marks keep their shape, each moved and turned
 * as one, and a head turns whole. What lies on the ground, on a wall or on a roof stays where it is.
 */
final class BowedPlant
{
    /** How far, at most, a bed's leaves and whatever stands on the ground lie over, in degrees, and a stalk's tuft and a head do. */
    private static final float BED = 44, TUFT = 34, HEAD = 26;
    /** How steeply a bed's leaves on the side it bows from rise to lie over it, as so much up for each pixel out, and how high over the ground they are combed in full. */
    private static final float RISE = 0.45F, LOOSE = 4;
    /** How far a leaf's tip is swept, in pixels, about a stem or a hub, how far out it has to be for all of that, and how much of it lifts one folded over. */
    private static final float SWEEP = 6, SWEEP_FROM = 1.5F, SWEEP_FULL = 9, SWEEP_LIFT = 0.45F;
    /** How far a stalk as tall as they grow has its top bent, in pixels, and how its bend gathers up it. */
    private static final float STEM = 5, STEM_TALL = 64;
    private static final double STEM_GATHERS = 1.1;
    /** How far what hangs is drawn aside for each pixel it hangs, and at most. */
    private static final float PULL = 0.42F, PULL_MOST = 6;
    /** How far a leaf off a wall is combed along it, in pixels, from how far out of it on and where in full. */
    private static final float WALL = 6, WALL_FROM = 2, WALL_FULL = 7;
    /** The furthest any leaf goes over the ground, in pixels, apart from where its stem bends. */
    private static final float FURTHEST = 8;
    /** What lies no higher than this is on the ground. */
    private static final float GROUND = 0.5F;
    /** A box longer than this is a stretch of stem that goes on in the next block, and bends with it. */
    private static final float PIECE = 12;
    /** How near two corners are to be one. */
    private static final float SAME = 0.02F;

    private static final Vector3fc NO_WALL = new Vector3f();

    /** What a plant is held by, which is what its leaves are combed from. */
    enum Hold
    {
        GROUND, SOIL, STEM, ROOF, WALL, CEILING
    }

    /**
     * How a cell stands.
     *
     * @param foot where its growth starts to move, in pixels up its block
     * @param under how much of its stalk stands under its block, in pixels
     * @param top   where a stalk's crown opens, past the block for a segment with none
     * @param head  whether it is a thistle or a great flower, turned whole
     * @param out   the way out of the wall that holds it, for one on a wall
     */
    record Stand(Hold hold, float foot, float under, float top, boolean head, Vector3fc out)
    {
        static Stand on(Hold hold, float foot)
        {
            return new Stand(hold, foot, 0, 0, false, NO_WALL);
        }
    }

    /** One face: its corners, whether it is a leaf's or a stem's, to be bent, or a piece of something that keeps its shape. */
    record Quad(Vector3f[] corners, boolean leaf)
    {
    }

    private final Leaning leaning;
    private final Stand   stand;
    /** The way it bows over the ground, one long, and how much of the way there is over it. */
    private final float   x, z, flat;

    BowedPlant(Leaning leaning, Stand stand)
    {
        this.leaning = leaning;
        this.stand = stand;
        flat = (float) Math.sqrt(leaning.x() * leaning.x() + leaning.z() * leaning.z());
        x = flat < 1E-4F ? 0 : leaning.x() / flat;
        z = flat < 1E-4F ? 0 : leaning.z() / flat;
    }

    /** Moves faces where they are, given in the order they are drawn, those of one piece one after another. */
    void bow(List<Quad> quads)
    {
        var piece = new ArrayList<Quad>();
        for (var quad : quads)
        {
            if (!piece.isEmpty() && !joins(piece, quad))
            {
                move(piece);
                piece.clear();
            }
            piece.add(quad);
        }
        if (!piece.isEmpty())
            move(piece);
    }

    /** Moves a box of its own as one piece: where a plant with nothing soft to look out of has its eye. */
    LidSeat bow(LidSeat seat)
    {
        var turn = turn(seat.middle());
        var axes = new Vector3f[3];
        for (int i = 0; i < 3; i++)
            axes[i] = turned(new Vector3f(seat.axes()[i]), turn);
        return new LidSeat(moved(seat.middle()), axes, seat.size(), seat.faces());
    }

    private static boolean joins(List<Quad> piece, Quad quad)
    {
        for (var of : piece)
        {
            int shared = 0;
            for (var a : of.corners)
                for (var b : quad.corners)
                    if (a.distanceSquared(b) < SAME * SAME)
                        shared++;
            if (shared >= 2)
                return true;
        }
        return false;
    }

    private void move(List<Quad> piece)
    {
        var low = new Vector3f(Float.MAX_VALUE);
        var high = new Vector3f(-Float.MAX_VALUE);
        for (var quad : piece)
            for (var corner : quad.corners)
            {
                low.min(corner);
                high.max(corner);
            }
        // Its litter, its moss or its roof
        if (lies(low, high))
            return;
        if (piece.getFirst().leaf && !(solid(piece) && low.distance(high) < PIECE))
        {
            for (var quad : piece)
                for (var corner : quad.corners)
                    corner.set(moved(corner));
            return;
        }
        var middle = new Vector3f(low).add(high).mul(0.5F);
        var to = moved(middle);
        float turn = turn(middle);
        for (var quad : piece)
            for (var corner : quad.corners)
                turned(corner.sub(middle), turn).add(to);
    }

    private boolean lies(Vector3f low, Vector3f high)
    {
        return switch (stand.hold)
        {
            case GROUND, SOIL, STEM -> high.y <= stand.foot + GROUND && high.y - low.y < GROUND;
            case ROOF -> high.y - low.y < SAME;
            case WALL, CEILING -> Math.min(high.x - low.x, Math.min(high.y - low.y, high.z - low.z)) < SAME
                    && Math.max(high.x - low.x, Math.max(high.y - low.y, high.z - low.z)) > 15.9F;
        };
    }

    /** Whether a piece is a box: some two of its faces stand square to each other, which no leaf's two halves do. */
    private static boolean solid(List<Quad> piece)
    {
        for (int i = 0; i < piece.size(); i++)
            for (int j = i + 1; j < piece.size(); j++)
                if (Math.abs(normal(piece.get(i)).dot(normal(piece.get(j)))) < 0.01F)
                    return true;
        return false;
    }

    private static Vector3f normal(Quad quad)
    {
        var from = quad.corners[0];
        var normal = new Vector3f(quad.corners[1]).sub(from).cross(new Vector3f(quad.corners[2]).sub(from));
        return normal.lengthSquared() < 1E-8F ? normal : normal.normalize();
    }

    /** Where a point of the plant goes. */
    Vector3f moved(Vector3f at)
    {
        float amount = leaning.amount();
        return switch (stand.hold)
        {
            case GROUND, SOIL -> stand.head ? whole(at, stand.foot) : combed(at);
            case STEM ->
            {
                float up = stand.under + Math.max(at.y, 0);
                float bend = STEM * amount * (float) Math.pow(up / STEM_TALL, STEM_GATHERS);
                var to = stand.head && at.y > stand.top ? whole(at, stand.top) : kept(swept(at.y > stand.top ? over(at, stand.top, TUFT) : new Vector3f(at), at), at);
                yield to.add(x * bend, 0, z * bend);
            }
            case ROOF -> at.y < 14 - SAME ? pulled(at, 14) : stand.head ? new Vector3f(at) : swept(new Vector3f(at), at);
            case CEILING -> pulled(at, 15.7F);
            case WALL -> along(at);
        };
    }

    /** How far a piece about a point is turned toward the way it bows, in radians. */
    private float turn(Vector3f at)
    {
        float amount = leaning.amount();
        return (float) Math.toRadians(switch (stand.hold)
        {
            case GROUND, SOIL -> at.y > stand.foot ? (stand.head ? HEAD : BED) * amount : 0;
            case STEM -> at.y > stand.top ? (stand.head ? HEAD : TUFT) * amount : 0;
            // What hangs does so straight down
            case ROOF, CEILING, WALL -> 0;
        });
    }

    /** Lays over what stands up from a height, keeping as long as it was what stands straight up. */
    private Vector3f over(Vector3f at, float foot, float most)
    {
        float up = at.y - foot;
        if (up <= 0)
            return new Vector3f(at);
        double lies = Math.toRadians(most * leaning.amount());
        float aside = up * (float) Math.sin(lies);
        return new Vector3f(at.x + x * aside, foot + up * (float) Math.cos(lies), at.z + z * aside);
    }

    /** Turns a point about where a head stands. */
    private Vector3f whole(Vector3f at, float foot)
    {
        var from = new Vector3f(8, foot, 8);
        return turned(new Vector3f(at).sub(from), (float) Math.toRadians(HEAD * leaning.amount())).add(from);
    }

    /** Turns a way from upright toward the one it bows. */
    private Vector3f turned(Vector3f way, float by)
    {
        return by == 0 ? way : way.rotateAxis(by, z, 0, -x);
    }

    /** Combs what spreads out from the middle round to the way it bows, given where it lay before it was moved otherwise. */
    private Vector3f swept(Vector3f to, Vector3f lay)
    {
        float ox = lay.x - 8, oz = lay.z - 8, out = (float) Math.sqrt(ox * ox + oz * oz);
        if (out < SWEEP_FROM)
            return to;
        float against = (1 - (ox * x + oz * z) / out) / 2;
        float by = SWEEP * leaning.amount() * against * Math.min(1, (out - SWEEP_FROM) / (SWEEP_FULL - SWEEP_FROM));
        return to.add(x * by, by * against * SWEEP_LIFT, z * by);
    }

    /**
     * Combs a bed's leaves: laid over the way it bows, swept round to it, and those on the side it bows from raised to lie over the rest, as if the whole
     * bed had turned its face there. The nearer the ground, the less.
     */
    private Vector3f combed(Vector3f at)
    {
        float up = at.y - stand.foot;
        if (up <= 0)
            return new Vector3f(at);
        float loose = Math.min(1, up / LOOSE);
        var laid = over(at, stand.foot, BED);
        float against = Math.max(0, -((at.x - 8) * x + (at.z - 8) * z));
        return kept(new Vector3f(laid).lerp(swept(new Vector3f(laid), at).add(0, against * RISE * leaning.amount(), 0), loose), at);
    }

    /** Holds a point back that would go further over the ground than any leaf does. */
    private static Vector3f kept(Vector3f to, Vector3f from)
    {
        float dx = to.x - from.x, dz = to.z - from.z, far = (float) Math.sqrt(dx * dx + dz * dz);
        return far <= FURTHEST ? to : to.set(from.x + dx * FURTHEST / far, to.y, from.z + dz * FURTHEST / far);
    }

    private Vector3f pulled(Vector3f at, float from)
    {
        float down = from - at.y;
        if (down <= 0)
            return new Vector3f(at);
        // Eased into its furthest, so a long strand curves rather than breaks
        float aside = PULL_MOST * (1 - (float) Math.exp(-down * PULL / PULL_MOST)) * leaning.amount();
        return new Vector3f(at.x + x * aside, at.y, at.z + z * aside);
    }

    /** Combs what stands off a wall along it, the way there with what goes through the wall left out. */
    private Vector3f along(Vector3f at)
    {
        var off = stand.out;
        float out = 8 + new Vector3f(at).sub(8, 8, 8).dot(off);
        var way = new Vector3f(leaning.x(), leaning.y(), leaning.z());
        way.fma(-way.dot(off), off);
        float by = WALL * leaning.amount() * Math.clamp((out - WALL_FROM) / (WALL_FULL - WALL_FROM), 0, 1);
        return new Vector3f(at).fma(by, way);
    }
}
