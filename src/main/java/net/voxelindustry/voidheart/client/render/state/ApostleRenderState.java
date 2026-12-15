package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class ApostleRenderState extends LivingEntityRenderState
{
    /** The face turned forward, and how far round its crown stands, in degrees. */
    public int   face;
    public float crownTurn;
    /** How far its speaking jaw hangs open, from 0 shut to 1. */
    public float jaw;
    /** How far its crozier is lifted for its blow, and how far through the swing it is. */
    public float windUp;
    public float attack;
    /** How far a double struck has come apart, from 0 whole to 1 gone. */
    public float unmade;
}
