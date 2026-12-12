package net.voxelindustry.voidheart.common.content.underway.convoy.pylon;

import static net.voxelindustry.voidheart.common.content.underway.convoy.pylon.PylonBalance.DEPLOY;
import static net.voxelindustry.voidheart.common.content.underway.convoy.pylon.PylonBalance.FALL;
import static net.voxelindustry.voidheart.common.content.underway.convoy.pylon.PylonBalance.FOLD;
import static net.voxelindustry.voidheart.common.content.underway.convoy.pylon.PylonBalance.RADIUS;

/**
 * A Contravoid Pylon's deploying, standing and folding, and how far its field reaches. It deploys only while its draw is met, and its field falls
 * within {@link PylonBalance#FALL} of the draw going unmet. Folding goes on whatever its power, and its field fades with it.
 */
public final class PylonRise
{
    public enum Stage
    {
        DEPLOYING,
        UP,
        FOLDING,
        /** Folded away: the block becomes its item again. */
        FOLDED
    }

    /** How far it has deployed, from 0 to {@link PylonBalance#DEPLOY}; folding counts it back down at the deploy's pace. */
    private int     rise;
    /** How much of the field its power holds up, from 0 to {@link PylonBalance#FALL}. */
    private int     charge;
    private boolean folding;

    public PylonRise()
    {
    }

    public PylonRise(int rise, int charge, boolean folding)
    {
        this.rise = Math.clamp(rise, 0, DEPLOY);
        this.charge = Math.clamp(charge, 0, FALL);
        this.folding = folding;
    }

    /**
     * @param powered whether its draw was met this tick
     */
    public Stage tick(boolean powered)
    {
        charge = Math.clamp(charge + (powered ? 1 : -1), 0, FALL);
        if (folding)
            rise = Math.max(0, rise - (int) Math.ceil((double) DEPLOY / FOLD));
        else if (powered && rise < DEPLOY)
            rise++;
        return stage();
    }

    public Stage stage()
    {
        if (folding)
            return rise <= 0 ? Stage.FOLDED : Stage.FOLDING;
        return rise >= DEPLOY ? Stage.UP : Stage.DEPLOYING;
    }

    /** Starts folding it up, or, while it folds, sets it deploying again from where the fold has got to. */
    public void toggleFold()
    {
        folding = !folding;
    }

    /** @return how much of its full reach its field has, from 0 to 1 */
    public double field()
    {
        return (double) rise / DEPLOY * charge / FALL;
    }

    public double radius()
    {
        return RADIUS * field();
    }

    /** @return whether it draws: from being set down until folded away */
    public boolean draws()
    {
        return stage() != Stage.FOLDED;
    }

    public int rise()
    {
        return rise;
    }

    public int charge()
    {
        return charge;
    }

    public boolean folding()
    {
        return folding;
    }
}
