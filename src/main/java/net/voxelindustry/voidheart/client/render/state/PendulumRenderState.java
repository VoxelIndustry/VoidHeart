package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class PendulumRenderState extends LivingEntityRenderState
{
    /** How far through its lash it is, 0 to 1, or 0. */
    public float lash;
    /** How far its body leans along its chain, toward its front and toward its right, in radians. */
    public float leanForward;
    public float leanRight;
    /** Where its winch hangs, from its feet. */
    public float anchorX;
    public float anchorY;
    public float anchorZ;
    /** How far its winch's drum has turned. */
    public float drum;
    /** How far its winch is turned about the vertical, so its drum lies across the plane it swings in. */
    public float winchYaw;
    /** Whether its chain still holds it. */
    public boolean hung;
    /** The shadow it casts on the walkway it will strike, from its feet: its middle, its half sizes and how dark it is. */
    public float shadowAlpha;
    public float shadowX;
    public float shadowY;
    public float shadowZ;
    public float shadowHalfX;
    public float shadowHalfZ;
}
