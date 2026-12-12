package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class LampreyRenderState extends LivingEntityRenderState
{
    // How full it is, 0 to 1, which swells the sac along its belly
    public float   fullness;
    // How far into its burst, 0 to 1, or 0 while it isn't bursting
    public float   burst;
    public boolean chewing;
    // Whether its mouth is fastened onto something
    public boolean latched;
}
