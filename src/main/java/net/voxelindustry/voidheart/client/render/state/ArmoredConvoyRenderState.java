package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.voxelindustry.voidheart.common.content.underway.convoy.ArmoredConvoy.Stage;
import net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyAssembly;
import net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance;

public class ArmoredConvoyRenderState extends EntityRenderState
{
    /** Each segment's middle from the head's, and its facing in degrees, head first. */
    public final float[] segmentX   = new float[ConvoyBalance.SEGMENTS];
    public final float[] segmentZ   = new float[ConvoyBalance.SEGMENTS];
    public final float[] segmentYaw = new float[ConvoyBalance.SEGMENTS];
    /** One state a segment, since each is set up on its own when the frame is drawn. */
    public final Segment[] segments = new Segment[ConvoyBalance.SEGMENTS];
    public Stage stage = Stage.ASSEMBLING;
    /** How lit its headlamp is, from dark while it assembles to whole once it hunts. */
    public float lamp;

    public ArmoredConvoyRenderState()
    {
        for (int i = 0; i < segments.length; i++)
            segments[i] = new Segment(i);
    }

    public static class Segment extends EntityRenderState
    {
        public final int index;
        /** How far each piece still has to fly home, in model units, and how far round it still spins. */
        public final float[] pieceX    = new float[ConvoyAssembly.PIECES];
        public final float[] pieceY    = new float[ConvoyAssembly.PIECES];
        public final float[] pieceZ    = new float[ConvoyAssembly.PIECES];
        public final float[] pieceSpin = new float[ConvoyAssembly.PIECES];
        /** Whether each piece has torn out of its wall yet. */
        public final boolean[] pieceShown = new boolean[ConvoyAssembly.PIECES];
        public float legs  = 1;
        public float flesh = 1;
        public float walk;
        public float walkSpeed;
        public float bite;

        public Segment(int index)
        {
            this.index = index;
        }
    }
}
