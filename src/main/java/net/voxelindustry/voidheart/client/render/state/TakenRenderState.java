package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.voxelindustry.voidheart.common.content.shores.army.TakenOrigin;

public class TakenRenderState extends LivingEntityRenderState
{
    public TakenOrigin        origin = TakenOrigin.OVERWORLD;
    public TakenOrigin.Weapon weapon = TakenOrigin.Weapon.AXE;
    public boolean            aggressive;
    public boolean            atAttention;
    public float              attack;
    /** How far under the floor it stands, rising out of black blood or sinking back into it. */
    public float              sunk;
}
