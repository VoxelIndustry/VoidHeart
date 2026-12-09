package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class IngrownRenderState extends LivingEntityRenderState
{
    /** Ticks into its slam with the partial tick, or 0. */
    public float slam;
    /** How far through a lash it is, 0 to 1. */
    public float attackTime;
}
