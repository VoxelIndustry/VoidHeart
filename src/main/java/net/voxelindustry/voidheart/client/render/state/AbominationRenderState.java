package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import org.jspecify.annotations.Nullable;

public class AbominationRenderState extends LivingEntityRenderState
{
    public @Nullable AbominationDesign design;
    /** How far through its bite it is, from 0 to 1. */
    public float                       attackTime;
    /** How far its wings are spread, from 0 folded along its flanks to 1 open. */
    public float                       wingSpread;
    public boolean                     ramming;
    public float                       bristle;
    /** How far its bellows' sacs balloon with a call, from 0 to 1. */
    public float                       bellow;
    public int                         wounds;
    public int                         patched;
    /** The colour of each Graven Mark cut into its hide, oldest first, by its element. */
    public int[]                       graven = new int[0];
}
