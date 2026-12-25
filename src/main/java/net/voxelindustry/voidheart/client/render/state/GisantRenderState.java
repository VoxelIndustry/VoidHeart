package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public class GisantRenderState extends LivingEntityRenderState
{
    /** One block of the figure it stands in for, from its middle, and whether it turns with its head. */
    public record Stone(Vec3 at, boolean head, MovingBlockRenderState block)
    {
    }

    /** Whether any of it is drawn, and as whose blocks while it is still, none once it has opened. */
    public boolean shown;
    public final List<Stone> stones = new ArrayList<>();
    /** How much of it is there, 1 whole to 0 sunk away. */
    public float presence = 1;
    /** How far its steel is open, how much of its glaive is drawn and how far it kneels, 0 to 1. */
    public float open, drawn, kneel;
    /** How far it has walked, in blocks, and how much it strides, 0 to 1. */
    public float stride, pace;
    /** Where its glaive points, round to its right and up from level, and how its blade is turned about it, in radians. */
    public float round, up, roll;
    /** How its head is turned from its body, in radians. */
    public float headYaw, headPitch;
}
