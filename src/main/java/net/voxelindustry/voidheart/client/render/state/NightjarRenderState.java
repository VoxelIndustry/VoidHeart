package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class NightjarRenderState extends LivingEntityRenderState
{
    /** How much of it is there, 1 whole to 0 sunk away. */
    public float presence = 1;
    /** How far its body is tipped forward and leant over, in degrees: 90 forward as it hangs. */
    public float tip, bank;
    /** How far its wings are wrapped round it, its mouth is open and its wings are raised, 0 to 1. */
    public float folded, gape, raised;
    /** Where its wings are in their beat, in radians, and how much they beat rather than lie flat. */
    public float flap, beat;
    /** How its head is turned from its body, in radians. */
    public float headYaw, headPitch;
}
