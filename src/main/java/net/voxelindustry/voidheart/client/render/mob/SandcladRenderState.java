package net.voxelindustry.voidheart.client.render.mob;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.voxelindustry.voidheart.common.content.glassed.SandcladShell;

public class SandcladRenderState extends LivingEntityRenderState
{
    /** Plates of its coat it wears. */
    public int plates = SandcladShell.PLATES;
    public boolean bare;
    /** Whether it stands in sand drawing its coat back. */
    public boolean gathering;
    /** Ticks with the partial tick into a sweep, a lunge and a stun, or 0. */
    public float sweep;
    public float lunge;
    public float stun;
}
