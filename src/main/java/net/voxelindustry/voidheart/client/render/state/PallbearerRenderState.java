package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.voxelindustry.voidheart.common.content.palatine.keeper.PallbearerGait;

public class PallbearerRenderState extends LivingEntityRenderState
{
    /** How high over the ground its back is carried, in blocks. */
    public float height;
    /** How much of it is out of the stone, 1 whole to 0 sunk away. */
    public float presence = 1;
    /** Where each foot is from the ground under its middle, in blocks: along it, to its right, and up. */
    public final float[] along = new float[PallbearerGait.LEGS];
    public final float[] aside = new float[PallbearerGait.LEGS];
    public final float[] up    = new float[PallbearerGait.LEGS];
}
