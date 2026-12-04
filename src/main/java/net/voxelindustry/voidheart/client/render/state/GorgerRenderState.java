package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class GorgerRenderState extends LivingEntityRenderState
{
    // How full it is, 0 to 1, which swells its sac
    public float   fullness;
    // How far into its burst, 0 to 1, or 0 while it isn't bursting
    public float   burst;
    public boolean chewing;
    // Its bite, 0 to 1 through the swing
    public float   attackTime;
}
