package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.invasion.keep.wyvern.Wyvern;
import org.jspecify.annotations.Nullable;

public class WyvernRenderState extends LivingEntityRenderState
{
    public Wyvern.Phase phase = Wyvern.Phase.PATROL;
    /** How far its frame has grown in the bay, from 0 bare to 1 whole. */
    public float built = 1;
    /** How far it banks into its turn, in radians, positive to its right. */
    public float bank;
    /** How hot its throat glows, from 0 cold to 1 pouring. */
    public float throat;
    /** How far its jaw hangs open, from 0 shut to 1 wide. */
    public float jaw;
    /** Ticks since it was downed, for its fall and break. */
    public float downed;
    /** Its breath, from its maw to where it ends, relative to its feet, or null while it doesn't pour. */
    public @Nullable Vec3 beamFrom;
    public @Nullable Vec3 beamTo;
    public float beamTicks;
}
