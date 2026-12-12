package net.voxelindustry.voidheart.client.render.sin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.ResearchUnlocks;
import net.voxelindustry.voidheart.common.content.sin.RavenousBite;
import net.voxelindustry.voidheart.common.content.sin.appetite.Appetites;

/**
 * A Ravenous tool with an upgrade to take throws gold sparks: a burst from its icon in every slot, the hotbar's included, and from the hand holding it.
 * <p>
 * In a slot, each burst is a handful of one-pixel GUI fills drawn after the item, so they stand over it; slots start their bursts apart, by where they
 * are. In the world, vanilla's wax sparks from the hand, a few every burst, and only seen from outside: in first person they would burst in the
 * player's face, and the hotbar's slot shows them already.
 */
public final class AppetiteSparks
{
    private static final long  BURST_MILLIS  = 1500;
    /** Part of each burst's span the sparks fly for, the rest is quiet. */
    private static final float FLIGHT        = 0.45F;
    private static final int   SPARKS        = 6;
    private static final float START_RADIUS  = 2.5F;
    private static final float END_RADIUS    = 10;
    private static final int   HOT_COLOR     = 0xFFF3C2;
    private static final int   COOL_COLOR    = 0xE2B740;
    private static final int   HELD_TICKS    = 30;
    private static final int   HELD_SPARKS   = 5;
    private static final double HAND_SIDE    = 0.4;
    private static final double HAND_FORWARD = 0.3;
    /** Part of the player's height the held tool's head sits at. */
    private static final double HAND_HEIGHT  = 0.45;

    private AppetiteSparks()
    {
    }

    public static boolean sparks(ItemStack stack)
    {
        return RavenousBite.bites(stack) && Appetites.of(stack).upgradeable(ResearchUnlocks::knows);
    }

    /** Over an item drawn in a slot at this corner. */
    public static void slot(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y)
    {
        if (!sparks(stack))
            return;

        int seed = x * 31 + y * 17;
        float cycle = Math.floorMod(Util.getMillis() + seed * 97L, BURST_MILLIS) / (float) BURST_MILLIS;
        if (cycle > FLIGHT)
            return;

        float t = cycle / FLIGHT;
        float radius = Mth.lerp(t, START_RADIUS, END_RADIUS);
        // Bright for most of the flight, gone at its end
        int alpha = Math.round(255 * (1 - t * t * t * t));
        int color = ARGB.color(alpha, ARGB.srgbLerp(t, HOT_COLOR, COOL_COLOR));
        for (int spark = 0; spark < SPARKS; spark++)
        {
            float angle = (spark + 0.4F * hash(seed + spark)) * Mth.TWO_PI / SPARKS;
            // Gold falls a little as it flies
            int px = x + 8 + Math.round(Mth.cos(angle) * radius);
            int py = y + 8 + Math.round(Mth.sin(angle) * radius + t * t * 3);
            graphics.fill(px, py, px + 1, py + 1, color);
        }
    }

    private static float hash(int value)
    {
        return (Mth.murmurHash3Mixer(value) & 0xFFFF) / 65535F;
    }

    /** Sparks from the hand holding one, every burst. */
    public static void tick(Minecraft minecraft)
    {
        var player = minecraft.player;
        if (player == null || minecraft.level == null || minecraft.isPaused() || minecraft.options.getCameraType().isFirstPerson()
            || player.tickCount % HELD_TICKS != 0 || !sparks(player.getMainHandItem()))
            return;

        // The main hand, by the body's turn rather than the head's
        float yaw = player.yBodyRot * Mth.DEG_TO_RAD;
        var forward = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        var right = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw));
        double side = player.getMainArm() == HumanoidArm.RIGHT ? HAND_SIDE : -HAND_SIDE;
        var hand = player.position().add(right.scale(side)).add(forward.scale(HAND_FORWARD)).add(0, HAND_HEIGHT * player.getBbHeight(), 0);
        var random = player.getRandom();
        for (int spark = 0; spark < HELD_SPARKS; spark++)
            minecraft.level.addParticle(ParticleTypes.WAX_ON, hand.x, hand.y, hand.z,
                    (random.nextDouble() - 0.5) * 2, random.nextDouble() * 1.5, (random.nextDouble() - 0.5) * 2);
    }
}
