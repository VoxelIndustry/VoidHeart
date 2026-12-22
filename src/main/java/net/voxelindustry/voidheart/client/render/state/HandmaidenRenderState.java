package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.palatine.keeper.HandmaidenBalance;
import net.voxelindustry.voidheart.common.content.palatine.keeper.HandmaidenSeat;
import org.jspecify.annotations.Nullable;

/** A Handmaiden's looks. What lies by its stain is in blocks right, up and out of it. */
public class HandmaidenRenderState extends LivingEntityRenderState
{
    /** Where it comes out of the stone, and where the stain's middle is from its own place. */
    public @Nullable HandmaidenSeat seat;
    public Vec3 stain = Vec3.ZERO;
    /** Whether all its hands are known yet. */
    public boolean whole;
    /** How much of it is there, 1 whole to 0 sunk away, and how far its body is out of the stone. */
    public float presence = 1, bared;
    /** How far its hands are open toward somebody, closed, held out for a shard, and at work, 0 to 1. */
    public float poise, grasp, beg, busy;
    /** Each hand's middle, the way its fingers point and the way its palm faces. */
    public final Vec3[] hands = new Vec3[HandmaidenBalance.HANDS], fingers = new Vec3[HandmaidenBalance.HANDS], palms = new Vec3[HandmaidenBalance.HANDS];
}
