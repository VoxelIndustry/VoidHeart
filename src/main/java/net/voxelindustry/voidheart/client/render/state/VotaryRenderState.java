package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

public class VotaryRenderState extends LivingEntityRenderState
{
    /** Ticks since its threads reached out, or below 0 with none out. */
    public float unwindAge = -1;
    /** Ticks since it last cast glyphs, or below 0. */
    public float castAge = -1;
    /** Ticks since it last stepped out of its veil, or below 0. */
    public float veilAge = -1;
    /** Where its threads are tied, the middle of what it unwinds, from its own feet; null with none out or nothing at their end. */
    public @Nullable Vector3f threadEnd;
    /** Where its threads leave its sleeves' mouths, right then left, from its own feet. */
    public final Vector3f rightMouth = new Vector3f();
    public final Vector3f leftMouth  = new Vector3f();
    /** What keeps one votary's sway apart from another's. */
    public int seed;
}
