package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class StandardRenderState extends LivingEntityRenderState
{
    public boolean carriesBanner = true;
    public boolean bannerSnuffed;
    public boolean aggressive;
    public boolean atAttention;
    public float   attack;
}
