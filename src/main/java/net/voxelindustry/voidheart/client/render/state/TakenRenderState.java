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
    /** How it holds itself at its chore ({@code ArmyMob}'s bearings), and what it carries in its arms ({@code Taken}'s burdens). */
    public byte               bearing;
    public byte               burden;
    /** How far under the floor it stands, rising out of black blood or sinking back into it. */
    public float              sunk;
}
