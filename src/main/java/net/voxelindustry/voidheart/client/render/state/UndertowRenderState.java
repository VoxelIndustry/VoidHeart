package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.voxelindustry.voidheart.common.content.voidtemple.UndertowBreath;

public class UndertowRenderState extends LivingEntityRenderState
{
    public UndertowBreath.Phase phase = UndertowBreath.Phase.REST;
    /** How far through its phase it is, from 0 to 1. */
    public float progress;
    /** How open its core stands, from 0 to 1. */
    public float open;
}
