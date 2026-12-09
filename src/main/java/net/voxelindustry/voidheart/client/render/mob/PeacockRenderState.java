package net.voxelindustry.voidheart.client.render.mob;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.voxelindustry.voidheart.common.content.geode.GeodeCrystal;

import java.util.List;

public class PeacockRenderState extends LivingEntityRenderState
{
    /** The gem eyes in its train, from the rump outward. */
    public List<GeodeCrystal> gems = List.of();
    /** Ticks with the partial tick into a fan, a graze and a peck, or 0. */
    public float fan;
    public float graze;
    public float peck;
}
