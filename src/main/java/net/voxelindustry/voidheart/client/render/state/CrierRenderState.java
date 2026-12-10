package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class CrierRenderState extends LivingEntityRenderState
{
    /** Ticks into its cry with the partial tick, counting the tell, or 0. */
    public float cry;
    /** How far through a swipe of its claws it is, 0 to 1. */
    public float attackTime;
}
