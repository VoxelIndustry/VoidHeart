package net.voxelindustry.voidheart.client.render.mob;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.voxelindustry.voidheart.common.content.saltpits.PenitentRules.Hood;

public class PenitentRenderState extends LivingEntityRenderState
{
    public Hood hood = Hood.SOAKED;
    /** Whether its lamp is near gas, so its flame stretches and burns blue. */
    public boolean nearGas;
    /** Ticks with the partial tick into a cast of its hook, or 0. */
    public float hook;
    /** Ticks with the partial tick into a jab, or 0. */
    public float jab;
    /** Ticks with the partial tick into a stagger, or 0. */
    public float stagger;
}
