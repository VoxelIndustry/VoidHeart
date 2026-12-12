package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.joml.Vector3f;

public class ColonyBellRenderState extends LivingEntityRenderState
{
    /** How far into its beat it is, from 0 relaxed to 1 drawn in. Each bell beats a little after the one before it, so a wave runs down the chain. */
    public float pulse;
    /** How far its threads reach down. */
    public float threads;
    /** How far it has sunk and dimmed alone, from 0 linked to 1 dead. */
    public float lone;
    /** How it leans with its drift, forward and to the side, in radians. */
    public float leanForward;
    public float leanSide;
    /** Its drift across the floor, in its own frame, which its threads trail behind. */
    public final Vector3f drift = new Vector3f();
    /** The top of the bell before it, from its own feet, or null for the head. */
    public Vector3f stem;
    /** A turn of its own, so its threads don't sway in step with every other bell's. */
    public float phase;
    /** Whether it is a bell a litany budded: smaller, and tinted toward Suffering's red so it is never taken for a wild one. */
    public boolean budded;
}
