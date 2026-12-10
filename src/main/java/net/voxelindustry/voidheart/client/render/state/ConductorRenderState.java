package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.phys.Vec3;

public class ConductorRenderState extends LivingEntityRenderState
{
    /** Ticks into its plant with the partial tick, counting the tell, or 0. */
    public float plant;
    /** How many arcs it holds, each lighting a coil. */
    public int charge;
    /** How far through a staff thrust it is, 0 to 1. */
    public float attackTime;
    /** How far the ring of current has run, in blocks, or 0 while none runs. */
    public float ringRadius;
    /** Where the ring runs out from, from the Conductor's feet: where it left the staff, wherever the Conductor was pushed since. */
    public Vec3 ringOffset = Vec3.ZERO;
    /** Which jag of the ring to draw, changing every few ticks as lightning does. */
    public long ringJag;
    public int id;
    /** The camera, from the Conductor's feet. */
    public Vec3 camera = Vec3.ZERO;
}
