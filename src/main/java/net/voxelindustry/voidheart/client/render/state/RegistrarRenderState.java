package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class RegistrarRenderState extends LivingEntityRenderState
{
    /** Ticks into its stamp, with the partial tick, or 0. */
    public float stamp;
    /** Ticks left of its idle stamping, with the partial tick, or 0. */
    public float work;
    public float attackTime;
}
