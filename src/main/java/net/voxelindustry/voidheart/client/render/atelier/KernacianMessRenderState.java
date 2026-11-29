package net.voxelindustry.voidheart.client.render.atelier;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.atelier.mess.AtelierBalance;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessTactics.Action;
import org.jspecify.annotations.Nullable;

public class KernacianMessRenderState extends LivingEntityRenderState
{
    public Action action = Action.DORMANT;
    public float actionTicks;
    public int reloadTicks;
    public Vec3 spot = Vec3.ZERO;
    /** Where its arbalest's bolt leaves, from its feet. */
    public Vec3 muzzle = Vec3.ZERO;
    /** 1 as a bolt leaves, falling to 0 as its streak fades. */
    public float tracer;
    public boolean eyeLit;
    /** How hot its hammer's head glows, from 0 to 1. */
    public float heat;
    /**
     * Each sword's blade over the last moments, newest first, as {base x, y, z, tip x, y, z} in the model's frame, for the swish its swing
     * leaves; empty while the blades are still.
     */
    public float[][][] swish = new float[0][][];
    /** Whether its chest stands open on its core, and how much of its venting after a beam is left, from 1 to 0. */
    public boolean coreOpen;
    public float venting;
    /** How long its blows wind up and its crouch lasts, shorter once its core is bare. */
    public float cutWindup = AtelierBalance.TWIN_CUT_WINDUP, hammerWindup = AtelierBalance.HAMMER_WINDUP, crouchTicks = AtelierBalance.LEAP_CROUCH;
    /** How bright the core glows, from 0 to 1. */
    public float coreGlow;
    /** Its beam from the core to where it stops, from its feet, and how long it has fired; null while it doesn't. */
    public @Nullable Vec3 beamFrom, beamTo;
    public float beamTicks;
}
