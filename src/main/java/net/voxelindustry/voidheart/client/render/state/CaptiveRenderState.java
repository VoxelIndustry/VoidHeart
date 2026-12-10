package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.voxelindustry.voidheart.common.content.shores.army.TakenOrigin;

public class CaptiveRenderState extends LivingEntityRenderState
{
    public TakenOrigin origin = TakenOrigin.OVERWORLD;
}
