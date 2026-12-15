package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class FallenSoldierRenderState extends LivingEntityRenderState
{
    public boolean aggressive;
    public boolean atAttention;
    public boolean guarding;
    public boolean winding;
    public boolean rushing;
    public float   attack;
    /** Seated on a wyvern, its lance couched. */
    public boolean mounted;
    /** Driven by the Apostle's sermon: its slits burn bright and it twitches. */
    public boolean fervent;
    /** How far out of the floor it has climbed, raised by the Apostle, from 0 under it to 1 out. */
    public float   risen = 1;
    /** How far one of the Apostle's false court struck has come apart, from 0 whole to 1 gone. */
    public float   unmade;
}
