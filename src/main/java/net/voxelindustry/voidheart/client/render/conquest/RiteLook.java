package net.voxelindustry.voidheart.client.render.conquest;

import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.content.conquest.war.Aid;

/** How far a rite has come, each from 0 to 1: how high both ends of what is poured are, how much land it has, how much of it goes on and what it leaves. */
record RiteLook(Aid aid, float foot, float head, float grown, float live, float scar)
{
    static final float FALLS   = 0.5F;
    static final float SPREADS = 2;
    static final float POURS   = 2.5F;
    static final float FADES   = 5;
    /** The age in seconds of a rite that was under way before anybody looked. */
    static final float LONG_AGO = 1000;
    private static final float EDGE = 0.22F;

    static RiteLook of(Aid aid, float since, float left, float rests)
    {
        float grown = Mth.smoothstep(Math.clamp((since - FALLS) / SPREADS, 0, 1));
        float scar = left > 0 ? 1 : Math.clamp(rests / (Aid.REST - aid.lasts), 0, 1);
        return new RiteLook(aid, high(since), high(since - POURS), grown, Math.clamp(left / FADES, 0, 1), scar);
    }

    private static float high(float fallenFor)
    {
        float fallen = Math.clamp(fallenFor / FALLS, 0, 1);
        return 1 - fallen * fallen;
    }

    boolean pouring()
    {
        return head > foot;
    }

    float spread()
    {
        return grown * live;
    }

    /** How far it has come over a cell, whose order is the share of the land it reaches first. */
    float over(float order)
    {
        float spread = spread();
        return spread <= 0 ? 0 : Math.clamp((spread * (1 + EDGE) - order) / EDGE, 0, 1);
    }
}
