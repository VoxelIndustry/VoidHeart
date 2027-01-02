package net.voxelindustry.voidheart.client.render.conquest.factory;

import net.voxelindustry.voidheart.client.render.conquest.factory.Limb.Reach;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * What an Armoury's two arms do over its beats: the one at a body's right hand fetches a weapon from the rack, puts it there and closes the fingers on it while
 * the other holds the body still, which then does the same with a shield, if there is one. In blocks from the middle of the station's floor. Pure and unit tested.
 */
final class ArmouryWork
{
    enum Arm
    {
        WEST(-1),
        EAST(1);

        final int   side;
        final Limb  limb;
        final Reach rest;

        Arm(int side)
        {
            this.side = side;
            limb = new Limb(new Vector3f(side * 0.969F, 1.125F, -0.719F), 1.35F, 1.25F, new Vector3f(side * 0.35F, 1, 0.5F));
            rest = new Reach(new Vector3f(side * 0.62F, 1.7F, -0.72F), new Vector3f(side * -0.3F, -0.9F, 0.1F).normalize(), 0.3F);
        }
    }

    record Work(Vector3f weapon, @Nullable Vector3f shield, Vector3f rightHand, Vector3f leftHand, Vector3f rightFlank, Vector3f leftFlank)
    {
        Arm right()
        {
            return rightHand.x < leftHand.x ? Arm.WEST : Arm.EAST;
        }
    }

    /** The beats of handing one thing over, the shield's coming so many after the weapon's. */
    static final int FETCH = 1, PULL = 2, SET = 3, CLASP = 4, RESTS = 7, SHIELD_AFTER = 4;
    /** Ticks after the drum that an arm sets off, the one with the shield a little later. */
    private static final float LATE = 0.8F, LATER = 1.7F;
    private static final float ARC = 0.16F, OVER = -0.1F;
    private static final float AWAY = 0.95F, LIFTED = 0.4F, BEHIND = -0.55F, LOOSENED = 0.06F;

    private ArmouryWork()
    {
    }

    static Reach at(Arm arm, @Nullable Work work, int beat)
    {
        if (work == null)
            return arm.rest;
        boolean right = arm == work.right();
        int own = right ? beat : work.shield == null ? 0 : beat - SHIELD_AFTER;
        if (own < FETCH)
            return !right && beat >= FETCH && beat < (work.shield == null ? RESTS : FETCH + SHIELD_AFTER) ? holding(arm, work.leftFlank) : arm.rest;
        // The weapon's arm steadies the body in its turn while the shield is put on
        if (own >= RESTS)
            return right && work.shield != null && beat < RESTS + SHIELD_AFTER - 1 ? holding(arm, work.rightFlank) : arm.rest;
        var hand = right ? work.rightHand : work.leftHand;
        return switch (own)
        {
            case FETCH -> new Reach(right ? work.weapon : work.shield, new Vector3f(0, 0.1F, -1).normalize(), 0.1F);
            case PULL -> new Reach(new Vector3f(arm.side * AWAY, hand.y + LIFTED, BEHIND), new Vector3f(arm.side * -0.2F, 0.1F, 1).normalize(), 0.85F);
            case SET -> new Reach(hand, toward(arm, hand), 0.85F);
            default -> new Reach(new Vector3f(hand).add(own % 2 == 0 ? 0 : arm.side * LOOSENED, 0, 0), toward(arm, hand), own % 2 == 0 ? 1 : 0.45F);
        };
    }

    private static Reach holding(Arm arm, Vector3f flank)
    {
        return new Reach(flank, toward(arm, flank), 0.6F);
    }

    static Reach moving(Reach from, Reach to, float since, boolean right)
    {
        return Limb.moving(from, to, since - (right ? LATE : LATER), ARC, OVER);
    }

    /** Whether the weapon, or else the shield, is in the body's hand yet, for whoever draws it there or in an arm's fingers. */
    static boolean set(boolean weapon, int beat, float since)
    {
        int own = own(weapon, beat);
        return own > SET || own == SET && since >= (weapon ? LATE : LATER) + Beat.STRIKE;
    }

    static boolean carried(boolean weapon, int beat, float since)
    {
        int own = own(weapon, beat);
        return own == PULL && since > (weapon ? LATE : LATER) || own == SET && !set(weapon, beat, since);
    }

    /** How far from standing on the rack to lying as the hand holds it a thing in an arm's fingers has been turned. */
    static float turned(boolean weapon, int beat, float since)
    {
        int own = own(weapon, beat);
        return own > PULL ? 1 : own < PULL ? 0 : Beat.pulled(since - (weapon ? LATE : LATER));
    }

    static int own(boolean weapon, int beat)
    {
        return weapon ? beat : beat - SHIELD_AFTER;
    }

    private static Vector3f toward(Arm arm, Vector3f at)
    {
        var way = new Vector3f(at).sub(arm.limb.shoulder()).normalize();
        return way.mul(0.5F).add(arm.side * -0.55F, 0, 0.35F).normalize();
    }
}
