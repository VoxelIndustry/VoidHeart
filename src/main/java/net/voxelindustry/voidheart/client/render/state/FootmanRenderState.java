package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class FootmanRenderState extends LivingEntityRenderState
{
    /** How far its mask is rolled over, and turned from where its hood faces, and how far the hood has come round after it, in degrees. */
    public float maskRoll, maskYaw, maskPitch, hoodYaw;
    /** Whether it stands at its post, its glaive upright beside it, rather than hunting with it levelled. */
    public boolean atPost = true;
    /** How far on its blow is, in ticks from when its glaive starts up, or below 0 for none. */
    public float blow = -1;
    /** How much of its body is left, 1 whole to 0 gone to ink. */
    public float presence = 1;
    /** How long ago it was slain, or below 0 while it lives, and how much of its mask is left. */
    public float dying = -1;
    public float maskPresence = 1;
}
