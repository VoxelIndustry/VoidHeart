package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.voxelindustry.voidheart.common.content.marionette.MarionetteRig;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public class MarionetteRenderState extends LivingEntityRenderState
{
    public static final int MAX_STRINGS = 4;

    public MarionetteRig.Kind kind = MarionetteRig.Kind.SOLDIER;
    public int cutMask;
    /** Ticks since each string snapped, or negative while it holds. */
    public final float[] cutAge = new float[MAX_STRINGS];
    public boolean collapsed;
    public boolean aggressive;
    public float attack;
    /** Where in its lurching step it is, zero to one. */
    public float stepPhase;
    /** Degrees into a Dancer's pirouette, or zero. */
    public float spin;
    public MarionetteRig.Sag sag = MarionetteRig.Sag.NONE;

    /** From each limb to the top of its string, in blocks along the world's axes. */
    public final Vector3f[] stringRise = new Vector3f[MAX_STRINGS];
    /** How high over the limb each string would rise before it has faded out, with nothing above. */
    public final float[] fullRise = new float[MAX_STRINGS];

    /** Filled while drawing: the frame of the puppet's feet undone, and where each string ties on the posed model in that frame. */
    public final Matrix4f feetInverse = new Matrix4f();
    public final Vector3f[] anchors = new Vector3f[MAX_STRINGS];
    public boolean anchored;

    public MarionetteRenderState()
    {
        for (int i = 0; i < MAX_STRINGS; i++)
        {
            stringRise[i] = new Vector3f();
            anchors[i] = new Vector3f();
        }
    }

    public boolean isCut(int index)
    {
        return MarionetteRig.isCut(cutMask, index);
    }
}
