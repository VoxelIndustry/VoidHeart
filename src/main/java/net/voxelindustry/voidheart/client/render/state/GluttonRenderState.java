package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class GluttonRenderState extends LivingEntityRenderState
{
    /** Ticks since its bite's windup began, or below 0 when not biting. */
    public float bite = -1;
    /** Ticks since it began chewing a rib down, or below 0 when not chewing. */
    public float chew = -1;
    /** The ribs it has swallowed, 0 to 4. */
    public int gorged;
    /** What keeps one glutton's breath apart from another's. */
    public int seed;
}
