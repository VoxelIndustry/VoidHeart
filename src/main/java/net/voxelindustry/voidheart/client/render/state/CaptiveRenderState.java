package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.shores.army.TakenOrigin;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class CaptiveRenderState extends LivingEntityRenderState
{
    public TakenOrigin origin = TakenOrigin.OVERWORLD;
    /** The rope from its wrists to the captive ahead, its points from the captive's feet, or null if it is roped to none. */
    public Vec3 @Nullable [] rope;
    /** What is left of ropes cut from it, each from the wrists or knot it hangs from. */
    public final List<Vec3[]> loose = new ArrayList<>();
}
