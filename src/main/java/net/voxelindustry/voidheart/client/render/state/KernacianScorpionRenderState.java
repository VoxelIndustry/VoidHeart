package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.scorpion.ScorpionGait;
import net.voxelindustry.voidheart.common.content.scorpion.ScorpionTail;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

public class KernacianScorpionRenderState extends LivingEntityRenderState
{
    /** How its body lies, from pointing south on level ground, and where the middle of its feet is from its position. */
    public final Quaternionf turn = new Quaternionf();
    public Vec3 offset = Vec3.ZERO;
    /** What of that turn isn't its heading, which its seats undo to stay level. */
    public final Quaternionf level = new Quaternionf();
    /** How full its charge is, 0 to 1. */
    public float charged = 1;
    public float tailSway;
    public ScorpionTail.Pose tail = ScorpionTail.REST;
    /** How far out each pincer strikes and how wide it gapes, the right one first, and how far both are raised to parry. */
    public final float[] thrust = new float[2], gape = new float[2];
    public float raised;
    /** How steeply its arms point up at what they hold, in radians. */
    public float lift;
    /** Where its lance leaves and ends from its position, null while it doesn't pour, and how long it has poured. */
    public @Nullable Vec3 beamFrom, beamTo;
    public float beamTicks;
    /** How far its seats are swung out from its back, in blocks. */
    public float seatsOut;
    /** Whether its front is left out, for its driver's own eyes to see the wall it climbs past it. */
    public boolean seenThrough;
    /** How far its limbs are tucked in as it folds, and how large it is. */
    public float tuck, size = 1;
    /** Where each foot is from the middle of its feet, in blocks: along the body, to its right, and up. */
    public final float[] along = new float[ScorpionGait.LEGS];
    public final float[] aside = new float[ScorpionGait.LEGS];
    public final float[] up    = new float[ScorpionGait.LEGS];
}
