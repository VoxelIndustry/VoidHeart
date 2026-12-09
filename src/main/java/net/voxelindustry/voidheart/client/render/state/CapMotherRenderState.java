package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.voxelindustry.voidheart.common.content.mycosis.CapMother;

public class CapMotherRenderState extends LivingEntityRenderState
{
    public CapMother.Action action = CapMother.Action.NONE;
    /** How long it has been at its action, in ticks with the partial tick. */
    public float actionAge;
}
