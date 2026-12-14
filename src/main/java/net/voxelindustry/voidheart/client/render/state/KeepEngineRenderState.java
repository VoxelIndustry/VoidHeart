package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public class KeepEngineRenderState extends LivingEntityRenderState
{
    /** A ballista's arms, from slack after a bolt to drawn, and whether a bolt lies in its groove. */
    public float   draw   = 1;
    public boolean loaded = true;

    /** The line a ballista lays, from its bolt to where it ends, from the engine's feet; null when it lays on nobody. */
    public @Nullable Vec3 lineFrom;
    public @Nullable Vec3 lineEnd;
    public boolean        locked;

    /** A turret's beam, from its maw to where it ends, from its feet, while it fires; how long it has fired; and how far its charge has come. */
    public @Nullable Vec3 beamFrom;
    public @Nullable Vec3 beamTo;
    public float          beamTicks;
    public float          charge;
}
