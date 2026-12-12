package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.voxelindustry.voidheart.common.content.underway.convoy.ArmoredConvoy.Stage;
import net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance;

public class ArmoredConvoyRenderState extends EntityRenderState
{
    /** Each segment's middle from the head's, and its facing in degrees, head first. */
    public final float[] segmentX   = new float[ConvoyBalance.SEGMENTS];
    public final float[] segmentZ   = new float[ConvoyBalance.SEGMENTS];
    public final float[] segmentYaw = new float[ConvoyBalance.SEGMENTS];
    public Stage stage = Stage.ASSEMBLING;
    /** How whole it is, from nothing while it assembles to whole while it hunts, and back to nothing as it comes apart. */
    public float whole;
    public float walk;
}
