package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.invasion.overgrowth.NuncioRules.Move;
import org.joml.Vector3f;

/**
 * How a Nuncio holds itself through each move, the same on both sides: how far it bows, where its halo hangs and where its two hands are. In pixels from its
 * foot, X to its left, Y up and Z ahead of it. Pure.
 */
public final class NuncioPosture
{
    /** How high its shoulders, the cut end of its neck and its halo are. */
    public static final float SHOULDERS = 41, NECK = 47, HALO = 52;
    /** How far out its eggs hang from the middle of its halo, and how far that is tipped, its back the higher, in radians. */
    public static final float RING = 13, TIPPED = 0.3F;
    /** How long its halo takes to turn once, in ticks. */
    public static final int   TURNS = 240;
    /** From where up it bends, over how much of its height, how far, in radians, and how much it sinks as it does. */
    private static final float WAIST = 13, BENDS = 19, BOWS = 1.42F, SINKS = 9;
    private static final float WIDE = 6;

    /**
     * A hand: where its wrist is, the way its fingers go and the way its palm faces, how far those are curled and how far the eye in it is open.
     */
    public record Hand(Vector3f wrist, Vector3f fingers, Vector3f palm, float curl, float open)
    {
        private Hand to(Hand other, float share)
        {
            return share <= 0 ? this : new Hand(new Vector3f(wrist).lerp(other.wrist, share), turned(fingers, other.fingers, share), turned(palm, other.palm, share),
                    Mth.lerp(share, curl, other.curl), Mth.lerp(share, open, other.open));
        }

        private static Vector3f turned(Vector3f from, Vector3f to, float share)
        {
            var way = new Vector3f(from).lerp(to, share);
            return way.lengthSquared() < 1.0E-4F ? new Vector3f(to) : way.normalize();
        }

        private Hand mirrored()
        {
            return new Hand(new Vector3f(wrist).mul(-1, 1, 1), new Vector3f(fingers).mul(-1, 1, 1), new Vector3f(palm).mul(-1, 1, 1), curl, open);
        }
    }

    private static Hand hand(float x, float y, float z, float fx, float fy, float fz, float nx, float ny, float nz, float curl, float open)
    {
        return new Hand(new Vector3f(x, y, z), new Vector3f(fx, fy, fz).normalize(), new Vector3f(nx, ny, nz).normalize(), curl, open);
    }

    // Each as its left hand has it

    private static final Hand RESTS   = hand(17, 29, 7, 0.3F, -0.92F, 0.22F, -0.1F, 0.25F, 1, 0.16F, 0.62F);
    private static final Hand RAISED  = hand(19, 54, 3, 0.35F, 0.93F, 0.05F, -0.45F, 0.1F, 1, 0.05F, 1);
    private static final Hand LAID    = hand(8, 24, 27, 0.1F, -0.4F, 0.9F, -0.1F, -0.9F, -0.4F, 0.12F, 0.8F);
    private static final Hand HELD_UP = hand(11, 40, 15, 0.12F, 1, 0.02F, -0.1F, 0.05F, 1, 0, 1.3F);
    private static final Hand SPREAD  = hand(31, 33, 9, 0.35F, 0.25F, 0.85F, -1, 0, 0.2F, 0, 0.8F);
    private static final Hand SHUT    = hand(1.9F, 31, 23, 0, 0.25F, 1, -1, 0, 0, 0, 0);
    private static final Hand TAKES   = hand(9, 52, 1, -0.25F, 0.9F, -0.1F, -0.8F, 0.1F, 0.5F, 0.75F, 0.5F);
    private static final Hand FLINGS  = hand(12, 41, 23, 0, 0.35F, 0.95F, -0.1F, -0.9F, 0.35F, 0, 0.7F);
    private static final Hand DROPPED = hand(14, 2.2F, 9, 0.35F, 0.02F, 0.94F, 0, 1, 0, 0.3F, 0);

    /** When its hands meet in a clap and how long they stay so, in ticks. */
    private static final int  MEETS = 3, STAYS = 7;
    /** How long its robe takes to fall empty, and when its hands drop after it and are gone, in ticks. */
    private static final int  EMPTIES = 34, DROPS = 40, LANDS = 52;

    private final Move  move;
    private final float age, bow;
    private final Hand  left, right;

    private NuncioPosture(Move move, float age, float time)
    {
        this.move = move;
        this.age = age;
        this.bow = move == Move.LAYS ? held(age, 14, Move.LAYS.tells + 2, Move.LAYS.ends) : 0;
        this.left = breathes(at(true), time, 0);
        this.right = breathes(at(false), time, 2.1F).mirrored();
    }

    /**
     * @param age  for how long it has been at the move, in ticks
     * @param time any clock, for its breath
     */
    public static NuncioPosture at(Move move, float age, float time)
    {
        return new NuncioPosture(move, age, time);
    }

    private Hand at(boolean left)
    {
        return switch (move)
        {
            case GIVES -> RESTS.to(RAISED, held(age, 26, move.tells + 4, move.ends));
            case LAYS -> RESTS.to(LAID, held(age, 16, move.tells + 2, move.ends));
            // It gives with its right and keeps the left low
            case BLESSES -> left ? RESTS : RESTS.to(HELD_UP, held(age, 10, move.tells + 4, move.ends));
            case CLAPS -> RESTS.to(SPREAD, Mth.smoothstep(Math.min(1, age / 9))).to(SHUT, met()).to(RESTS, Mth.smoothstep(share(age, move.tells + STAYS, move.ends)));
            case LOBS -> left ? RESTS : RESTS.to(TAKES, Mth.smoothstep(Math.min(1, age / 8))).to(FLINGS, share(age, move.tells - 3, move.tells + 1))
                    .to(RESTS, Mth.smoothstep(share(age, move.tells + 5, move.ends)));
            case FALLS ->
            {
                float drops = share(age, DROPS, LANDS);
                yield RESTS.to(DROPPED, drops * drops);
            }
            default -> RESTS;
        };
    }

    private float met()
    {
        float share = share(age, move.tells - MEETS, move.tells);
        return share * share;
    }

    private Hand breathes(Hand hand, float time, float off)
    {
        float keeps = move == Move.FALLS && age >= DROPS ? 0 : 1;
        var wrist = new Vector3f(hand.wrist).add(Mth.sin(time * 0.031F + off) * 0.6F * keeps, Mth.sin(time * 0.05F + off) * 0.8F * keeps, 0);
        return new Hand(wrist, hand.fingers, hand.palm, hand.curl, hand.open);
    }

    /** Up over the first so many ticks, held until it lets go, and back by its end. */
    private static float held(float age, float up, float lets, float ends)
    {
        return Mth.smoothstep(Math.min(1, age / up)) * (1 - Mth.smoothstep(share(age, lets, ends)));
    }

    private static float share(float age, float from, float to)
    {
        return Math.clamp((age - from) / (to - from), 0, 1);
    }

    public Move move()
    {
        return move;
    }

    public float age()
    {
        return age;
    }

    /** How far it bows, from 0 to 1. */
    public float bow()
    {
        return bow;
    }

    /** Whether its halo hangs low enough for a blade. */
    public boolean bowed()
    {
        return bow > 0.6F;
    }

    public Hand hand(boolean left)
    {
        return left ? this.left : right;
    }

    /** How much of it is out of the ground, from 0 to 1. */
    public float risen()
    {
        return move == Move.COMES ? Mth.smoothstep(Math.min(1, age / move.ends)) : 1;
    }

    /** How far its robe has fallen in on nothing, from 0 to 1. */
    public float emptied()
    {
        float share = move == Move.FALLS ? share(age, 4, EMPTIES) : 0;
        return share * share * (3 - 2 * share);
    }

    /** How much of its hands is left, the last there is of it, from 0 to 1. */
    public float left()
    {
        return move == Move.FALLS ? 1 - share(age, move.ends - 16, move.ends) : 1;
    }

    // Its back, which everything it wears hangs from

    /** How far over it leans so high up, in radians. */
    public float leans(float up)
    {
        return bow * BOWS * Math.clamp((up - WAIST) / BENDS, 0, 1);
    }

    /** Where the middle of it is so high up. */
    public Vector3f spine(float up)
    {
        float over = leans(up), bends = Math.clamp(up - WAIST, 0, BENDS), all = bow * BOWS;
        float y = Math.min(up, WAIST), z = 0;
        if (all < 1.0E-3F)
            y = up;
        else
        {
            float round = BENDS / all;
            y += round * Mth.sin(over);
            z += round * (1 - Mth.cos(over));
            float on = Math.max(0, up - WAIST - bends);
            y += on * Mth.cos(all);
            z += on * Mth.sin(all);
        }
        return new Vector3f(0, y - SINKS * bow, z);
    }

    /** Where something hung on it is, given as it is while it stands straight. */
    public Vector3f hung(float x, float up, float ahead)
    {
        float over = leans(up);
        return spine(up).add(x, -ahead * Mth.sin(over), ahead * Mth.cos(over));
    }

    public Vector3f shoulder(boolean left)
    {
        return hung(left ? WIDE : -WIDE, SHOULDERS, 0);
    }

    /** Where the egg at a place in its halo is, that turned so far round, in radians. */
    public Vector3f egg(int seed, int slot, float turned)
    {
        float round = slot * Mth.TWO_PI / NuncioRules.EGGS + odd(seed, slot, 0) * 0.1F + turned, out = RING + odd(seed, slot, 1) * 1.3F, over = odd(seed, slot, 2) * 1.1F;
        return halo(Mth.sin(round) * out, over, Mth.cos(round) * out);
    }

    /** A place in its halo's own frame: across it and off its plane. */
    public Vector3f halo(float x, float over, float ahead)
    {
        float tip = leans(HALO) + TIPPED, sin = Mth.sin(tip), cos = Mth.cos(tip);
        return spine(HALO).add(x, over * cos - ahead * sin, over * sin + ahead * cos);
    }

    /** What sets one place in its halo apart from the others, from -1 to 1. */
    public static float odd(int seed, int slot, int salt)
    {
        int hashed = seed * 374761393 + slot * 668265263 + salt * 1274126177;
        hashed = (hashed ^ hashed >>> 13) * 1103515245;
        return ((hashed ^ hashed >>> 16) & 0xFFFF) / 32768F - 1;
    }
}
