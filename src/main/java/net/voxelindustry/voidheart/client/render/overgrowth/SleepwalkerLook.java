package net.voxelindustry.voidheart.client.render.overgrowth;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.renderer.entity.state.EquineRenderState;
import net.minecraft.client.renderer.entity.state.FoxRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.IllagerRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Dusted;
import net.voxelindustry.voidheart.common.invasion.overgrowth.PodSize;

/** How any creature a Suitor has dusted holds itself: its head hanging, and in a pod sunk onto its legs or, if it goes about upright, laid on its back. */
final class SleepwalkerLook
{
    /** @param hangs how far its head has sunk, {@code lies} how far it has lain down, from 0 to 1, and {@code shut} whether its eyes have */
    private record Look(float hangs, float lies, boolean shut, boolean upright)
    {
    }

    private static final RenderStateDataKey<Look> LOOK = RenderStateDataKey.create(() -> "voidheart:sleepwalker");

    /** How far a head hangs whose host has no measure of its own, and one lying down, in degrees, and how far it nods with each step. */
    private static final float DROOPS = 34, RESTS = 18, NODS = 6, WALK = 0.6662F;
    /** How far along their drowsing its eyes shut, and how far along waking they open. */
    private static final float SHUTS = 0.55F, OPENS = 0.4F;
    /** How high off the ground the middle of one lying on its back is, for how wide it is. */
    private static final float PROPPED = 0.24F;
    /** How much smaller one lying is, and how far down a fox curls up. */
    private static final float DRAWN_IN = 0.86F, CURLS = 0.5F;

    private SleepwalkerLook()
    {
    }

    /** @param droop how far its kind lets its head hang, or 0 for one with no measure */
    static void extract(LivingEntity entity, LivingEntityRenderState state, float droop, float partialTicks)
    {
        var dusted = entity.getAttached(Dusted.DUSTED);
        if (dusted == null)
        {
            none(state);
            return;
        }
        float ticks = (float) Math.max(GameClock.exact(entity.level().getGameTime(), partialTicks) - dusted.since(), 0);
        float drowses = Math.min(1, ticks / Dusted.DROWSES), lies = Mth.smoothstep(Math.min(1, ticks / Dusted.LIES)), wakes = Math.min(1, ticks / Dusted.WAKES);
        var look = switch (dusted.phase())
        {
            case DROWSING -> new Look(Mth.smoothstep(drowses), 0, drowses > SHUTS, false);
            case FOLLOWING -> new Look(1, 0, true, false);
            case LYING -> new Look(1, lies, true, upright(state));
            case WAKING -> new Look(1 - Mth.smoothstep(wakes), 0, wakes < OPENS, false);
            case RISING -> new Look(1 - Mth.smoothstep(wakes), 1 - Mth.smoothstep(wakes), wakes < OPENS, upright(state));
        };
        state.setData(LOOK, look);
        float hung = Mth.lerp(look.lies, droop == 0 ? DROOPS : droop, look.upright ? 0 : RESTS)
                + Mth.sin(state.walkAnimationPos * WALK * 2) * NODS * Math.min(state.walkAnimationSpeed, 1);
        state.xRot = Mth.lerp(look.hangs, state.xRot, hung);
        state.yRot = Mth.lerp(look.hangs, state.yRot, 0);
    }

    private static boolean upright(LivingEntityRenderState state)
    {
        return PodSize.of(state.boundingBoxWidth, state.boundingBoxHeight).upright();
    }

    static void none(LivingEntityRenderState state)
    {
        state.setData(LOOK, null);
    }

    static float hangs(LivingEntityRenderState state)
    {
        var look = state.getData(LOOK);
        return look == null ? 0 : look.hangs;
    }

    static boolean shut(LivingEntityRenderState state)
    {
        var look = state.getData(LOOK);
        return look != null && look.shut;
    }

    /** Lays one down in its pod, once it has been turned the way it faces. */
    static void lay(LivingEntityRenderState state, PoseStack poseStack)
    {
        var look = state.getData(LOOK);
        if (look == null || look.lies == 0)
            return;
        // It lies in a pod, and doesn't sit on it as a rider would
        if (state instanceof HumanoidRenderState humanoid)
            humanoid.isPassenger = false;
        if (state instanceof IllagerRenderState illager)
            illager.isRiding = false;
        // Its head on the ground before it
        if (state instanceof EquineRenderState equine)
            equine.eatAnimation = look.lies;
        // Drawn in, for its leaves to shut over all of it
        float drawn = Mth.lerp(look.lies, 1, DRAWN_IN);
        poseStack.scale(drawn, drawn, drawn);
        // One of these has a way of its own to lie, curled round
        if (state instanceof FoxRenderState fox)
        {
            fox.isSleeping = look.lies > CURLS;
            return;
        }
        if (!look.upright)
        {
            poseStack.translate(0, -PodSize.SINKS * state.boundingBoxHeight * look.lies, 0);
            return;
        }
        poseStack.translate(0, PROPPED * state.boundingBoxWidth * look.lies, -state.boundingBoxHeight / 2 * look.lies);
        poseStack.rotate(Axis.XP.rotationDegrees(90 * look.lies));
    }
}
