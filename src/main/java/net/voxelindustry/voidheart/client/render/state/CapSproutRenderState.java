package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class CapSproutRenderState extends LivingEntityRenderState
{
    /** How grown it is, from 0 as the spore lands to 1 ripe. */
    public float growth;
    /** How near it is to bursting once ripe, from 0 to 1. */
    public float swell;
    /** A turn of its own, so sown sprouts don't all lean alike. */
    public float lean;
}
