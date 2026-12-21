package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

public class GyreRenderState extends LivingEntityRenderState
{
    /** Ticks since its thread was cast, or below 0 with none out. */
    public float threadAge = -1;
    /** Ticks since it began gathering a flare, or below 0. */
    public float flareAge = -1;
    /** Ticks since a maw last budded from its blessing or its halo, or below 0. */
    public float budAge = -1;
    /** Where its thread is tied, on the blessed's middle, from its own feet; null with no thread out or nobody at its end. */
    public @Nullable Vector3f threadEnd;
    /** Where its thread leaves it, the great eye, from its own feet. */
    public final Vector3f threadStart = new Vector3f();
    /** What keeps one gyre's turning apart from another's. */
    public int seed;
}
