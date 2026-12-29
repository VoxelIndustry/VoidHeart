package net.voxelindustry.voidheart.client.render.atelier;

import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.atelier.mess.AtelierBalance;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessTactics.Action;
import org.jspecify.annotations.Nullable;

/** Positions are from its feet, glows and progress run from 0 to 1, and a progress below 0 means there is none. */
public class KernacianMessRenderState extends LivingEntityRenderState
{
    public Action action = Action.DORMANT;
    public float actionTicks;
    /** Its blow's place in a chain, and the blow it follows there. */
    public int link;
    public Action linkedFrom = Action.STALKING;
    public int reloadTicks;
    public Vec3 spot = Vec3.ZERO;
    public Vec3 muzzle = Vec3.ZERO;
    public float tracer;
    /** How long its arbalest has been out aside, or below 0, where that line starts and ends, and which way the arm turns and tips, in degrees. */
    public float asideTicks = -1;
    public Vec3 asideSpot = Vec3.ZERO, asideMuzzle = Vec3.ZERO;
    public float asideYaw, asidePitch;
    public boolean tracerAside;
    /**
     * How far its catching arm is out of its own pose, which arm it is by the model's order, which way it points, the middle of what its hand holds,
     * and the anvil there or null.
     */
    public float catching;
    public int catchArm = 1;
    public Vec3 catchWay = new Vec3(0, 1, 0), hand = Vec3.ZERO;
    public @Nullable MovingBlockRenderState anvil;
    /** Where what it holds will strike and how wide, drawn in from a little more as it winds back, or a radius of 0. */
    public Vec3 thrownTo = Vec3.ZERO;
    public float thrownRadius, thrownThrough;
    public boolean eyeLit;
    public float heat;
    /** Each sword's blade over the last moments, newest first, as {base x, y, z, tip x, y, z} in the model's frame. */
    public float[][][] swish = new float[0][][];
    public boolean coreOpen;
    /** How far open its ribs and iris stand on its core once its chest is open. */
    public float iris;
    public float venting;
    public float cutWindup = AtelierBalance.TWIN_CUT_WINDUP, hammerWindup = AtelierBalance.HAMMER_WINDUP, spinWindup = AtelierBalance.SPIN_WINDUP, crouchTicks = AtelierBalance.LEAP_CROUCH;
    public float coreGlow;
    public @Nullable Vec3 beamFrom, beamTo;
    public float beamTicks;
    public float eyeGlow;
    public float pulse = -1;
    /** Its vents not idling, each {x, y, z of the hole's floor, phase, progress through it, a number of its own}. */
    public float[][] vents = new float[0][];
    public final float[] drops = { -1, -1, -1, -1 };
}
