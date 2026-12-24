package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.voxelindustry.voidheart.common.content.palatine.seneschal.SeneschalArms;
import org.jspecify.annotations.Nullable;

public class HighSeneschalRenderState extends LivingEntityRenderState
{
    /** One of its arms while it wears a statue: how it lies in the statue's frame, and which of it is there. */
    public static final class Arm
    {
        public int side;
        public SeneschalArms.@Nullable Pose pose;
        /** Whether its forearm is drawn, and its hand: neither while they lie there as blocks. */
        public boolean fore, hand;
        /** How far its fingers curl, and how far its palm is turned in toward the other hand, 0 to 1. */
        public float curl, inward;
        /** How strongly light shows through its stone and in its palm: rising as it is about to strike. */
        public float kindled;
    }

    /** Whether it wears a statue, or stands. */
    public boolean worn;
    /** How much of it is there, 1 whole to 0 gone to ink. */
    public float presence = 1;

    // Worn: where its statue's frame starts from it, and the frame's ways along and out over the ground
    public float originX, originY, originZ, alongX, alongZ, outX, outZ;
    public final Arm[] arms = { new Arm(), new Arm() };
    /** The light on each piece of an arm, by arm and piece, and on its mask. */
    public final int[][] lights = new int[2][32];
    public int faceLight;
    /** How its mask is turned from straight out and down, in radians, and how much of it is there. */
    public float faceYaw, facePitch, face;
    /** How bright the socket in its chest is, and how far it is open. */
    public float socket, open;
    /** Where on its laid arm a light runs, along from its statue's middle, NaN while none does, and which side that arm lies at. */
    public float bow = Float.NaN;
    public int laid;
    /** How bright the edges of the stair it lies as are. */
    public float stair;

    // The light it holds everyone to kneel to: its strength, and its round in pieces of six, x, y and z of either end
    public float waveFade, waveRadius, waveX, waveZ;
    public int wavePieces;
    public float[] wave = new float[0];

    // Standing
    public float stride, pace, round, up, bend, kneel, headYaw, headPitch;
}
