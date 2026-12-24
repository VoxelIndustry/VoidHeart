package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.voxelindustry.voidheart.client.model.mob.VergerPose;

public class VergerRenderState extends LivingEntityRenderState
{
    /** Whether all of it is there to be drawn. */
    public boolean whole;
    /** How much of it is out of the stone, 1 whole to 0 sunk away. */
    public float presence = 1;
    /** How far its fingers are drawn off its mask, 0 to 1. */
    public float bared;
    /** How each of its segments lies, its head's first. */
    public final VergerPose pose = new VergerPose();
}
