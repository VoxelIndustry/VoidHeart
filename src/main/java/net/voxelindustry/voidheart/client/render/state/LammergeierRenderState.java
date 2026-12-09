package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.voxelindustry.voidheart.common.content.monastery.LammergeierFlight;

public class LammergeierRenderState extends LivingEntityRenderState
{
    public LammergeierFlight.Phase phase = LammergeierFlight.Phase.CIRCLE;
    /** Whether it stands on the ground, feeding. */
    public boolean grounded;
    public boolean pecking;
    /** How far it banks into its turn, in radians, positive to its right. */
    public float bank;
    /** How far its wings are swept back for a dive, from 0 to 1. */
    public float diveSweep;
    /** How far below it the ground lies, or NaN with none in reach, for its shadow. */
    public float groundDepth = Float.NaN;
}
