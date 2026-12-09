package net.voxelindustry.voidheart.client.render.mob;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.voxelindustry.voidheart.common.content.palace.SeneschalDuel.Move;
import net.voxelindustry.voidheart.common.content.palace.SeneschalDuel.Stance;
import org.jspecify.annotations.Nullable;

public class SeneschalRenderState extends LivingEntityRenderState
{
    public Stance stance = Stance.GUARD;
    public @Nullable Move move;
    /** Ticks with the partial tick since its stance or move last changed, as this client saw it. */
    public float poseTicks;
    /** Ticks with the partial tick into its strike on the floor, or 0. */
    public float slam;
    /** Whether it has a target, so it stands in guard rather than walking at ease. */
    public boolean guarding;
}
