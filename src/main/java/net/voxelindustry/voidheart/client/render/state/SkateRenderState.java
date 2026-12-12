package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class SkateRenderState extends LivingEntityRenderState
{
    // Whether it is out of the water in a leap
    public boolean leaping;
    // Its bite, 0 to 1 through the swing
    public float   attackTime;
}
