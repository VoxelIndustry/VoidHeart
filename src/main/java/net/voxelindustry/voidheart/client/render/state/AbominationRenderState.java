package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import org.jspecify.annotations.Nullable;

public class AbominationRenderState extends ArmedEntityRenderState
{
    public @Nullable AbominationDesign design;
    /** How far through its bite it is, from 0 to 1. */
    public float                       attackTime;
    /** How far its wings are spread, from 0 folded along its flanks to 1 open. */
    public float                       wingSpread;
    public boolean                     ramming;
    /** An upright body with a foe holds its weapon ready, levels a bow at it, or holds its shield up. */
    public boolean                     ready;
    public boolean                     aiming;
    public boolean                     guarding;
    public float                       bristle;
    /** How far its bellows' sacs balloon with a call, from 0 to 1. */
    public float                       bellow;
    /** How limp it hangs, from 0 standing to 1 on a hook, and how far its limbs swing behind it, in radians. */
    public float                       hang;
    public float                       dangle;
    /** On the drill yard, how far it has its arms presented and how high a foot, each from 0 to 1. */
    public float                       presents;
    public float                       stamps;
    public int                         wounds;
    public int                         patched;
    /** How much of a Wraith body is there to be seen, 1 when it is solid, and how far to its left it has slipped, from -1 to 1. */
    public float                       presence = 1;
    public float                       slip;
    /** The colour of each Graven Mark cut into its hide, oldest first, by its element. */
    public int[]                       graven = new int[0];
}
