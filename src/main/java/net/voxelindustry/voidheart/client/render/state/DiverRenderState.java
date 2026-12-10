package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class DiverRenderState extends LivingEntityRenderState
{
    /** Ticks into its grab with the partial tick: through the tell, then held at the hold, then on through its recovery; or 0. */
    public float grab;
    /** Whether its portholes are fogged, from the first hiss until it lets go. */
    public boolean fogged;
    /** How far through a blow of its fist it is, 0 to 1. */
    public float attackTime;
}
