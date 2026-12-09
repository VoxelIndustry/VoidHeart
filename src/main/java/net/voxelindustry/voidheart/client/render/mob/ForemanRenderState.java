package net.voxelindustry.voidheart.client.render.mob;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class ForemanRenderState extends LivingEntityRenderState
{
    /** The heat its seams glow at, raised toward the top while its plates stand open. */
    public float glowHeat;
    /** Ticks into its vent with the partial tick, or 0. */
    public float vent;
    public int plates;
    /** Ticks into a hammer blow or a reach of its tongs with the partial tick, or 0, and the wind-up the blow takes at its heat. */
    public float hammer;
    public float tongs;
    public int windup;
    /** A phase of its own, so two Foremen side by side don't flicker as one. */
    public float flickerPhase;
}
