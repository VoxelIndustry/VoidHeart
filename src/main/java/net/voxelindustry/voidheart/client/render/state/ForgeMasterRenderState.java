package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.palatine.forge.Arsenal.Weapon;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class ForgeMasterRenderState extends LivingEntityRenderState
{
    /** A thread from the needle to one of the wounds it left, seen from him, and how taut it is. */
    public record Thread(Vec3 to, float taut)
    {
    }

    /** How much of him is there, 1 whole to 0 gone to ink. */
    public float presence = 1;
    /** Which of his weapons is in his hand, and which lies on the anvil; with none in his hand he holds his hammer. */
    public @Nullable Weapon held, lain;
    /** Whether the one there is came back improved. */
    public boolean warp;
    /** How what is in his hand is held: its tip's bearing and rise, its grip's bearing, in radians, and how far out and how high, in blocks. */
    public float round, up, side, reach, height;
    /** Whether his other hand is on it too, or steadies what lies on the anvil. */
    public boolean both, steadies;
    /** Whether what he was at work on lies on the anvil, or is worn as one of his arms, and how far it is flung out. */
    public boolean working, worn;
    public float grasp;
    public float stride, pace, kneel, tuck, lean, headYaw, headPitch;

    // The rings his blows send out: where they start from him, and how far each has run
    public float ringX, ringY, ringZ;
    public final List<Float> rings = new ArrayList<>();
    public final List<Thread> threads = new ArrayList<>();
    /** Where those threads start, seen from him. */
    public Vec3 hand = Vec3.ZERO;
}
