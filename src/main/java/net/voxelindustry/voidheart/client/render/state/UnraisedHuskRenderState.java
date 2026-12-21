package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.voxelindustry.voidheart.common.content.shores.tomb.UnraisedHusk;

public class UnraisedHuskRenderState extends HumanoidRenderState
{
    /** How much of its rising is left, 1 as it starts and 0 once it stands. */
    public float            rising;
    public UnraisedHusk.Act act = UnraisedHusk.Act.NONE;
    public boolean          shielded;
}
