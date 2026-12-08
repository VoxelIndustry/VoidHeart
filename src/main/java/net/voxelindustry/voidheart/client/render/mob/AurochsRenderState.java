package net.voxelindustry.voidheart.client.render.mob;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.voxelindustry.voidheart.common.content.rime.AurochsCharge.Phase;

public class AurochsRenderState extends LivingEntityRenderState
{
    public Phase phase = Phase.ROAM;
    /** Ticks with the partial tick since its phase last changed, as this client saw it. */
    public float phaseTicks;
    /** Ticks with the partial tick into a gore, or 0. */
    public float gore;
    /** Ticks with the partial tick into a breath, or 0. */
    public float breath;
}
