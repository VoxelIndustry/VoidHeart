package net.voxelindustry.voidheart.client.research;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.Minecraft;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.research.SkinOfTheVoid;

/**
 * The few star glints a Skin of the Void wearer sheds now and then while they move through the void, as the void moves them. Nothing while they stand
 * still, away from the void, or in the Void Armor, which carries them at its own pace.
 */
public final class SkinGlints
{
    /** Chance a tick that a moving wearer sheds a glint. */
    private static final float  CHANCE        = 0.2F;
    /** Blocks a tick they must move along the ground, or through the air, to count as moving. */
    private static final double MOVING        = 0.06;
    private static final double VISIBLE_RANGE = 32;
    /** How far out from the middle of the body glints leave it: just past its skin, so the body never hides them. */
    private static final double RING_FROM     = 0.42;
    private static final double RING_TO       = 0.55;

    private SkinGlints()
    {
    }

    public static void register()
    {
        ParticleProviderRegistry.getInstance().register(VoidHeart.SKIN_GLINT_PARTICLE,
                spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) -> new SkinGlintParticle(level, x, y, z, xAux, yAux, zAux, spriteSet.get(random)));
        ClientTickEvents.END_CLIENT_TICK.register(SkinGlints::tick);
    }

    private static void tick(Minecraft minecraft)
    {
        var level = minecraft.level;
        if (level == null || minecraft.isPaused())
            return;

        var camera = minecraft.gameRenderer.mainCamera().position();
        var random = level.getRandom();
        for (var player : level.players())
        {
            if (player.isInvisible() || player.position().distanceTo(camera) > VISIBLE_RANGE || !SkinOfTheVoid.isQuickened(player))
                continue;
            var moved = player.position().subtract(player.xo, player.yo, player.zo);
            if (moved.length() < MOVING || random.nextFloat() >= CHANCE)
                continue;

            double angle = random.nextDouble() * Math.TAU;
            double out = RING_FROM + random.nextDouble() * (RING_TO - RING_FROM);
            level.addParticle(VoidHeart.SKIN_GLINT_PARTICLE,
                    player.getX() + Math.cos(angle) * out,
                    player.getY() + random.nextDouble() * player.getBbHeight(),
                    player.getZ() + Math.sin(angle) * out,
                    moved.x, moved.y, moved.z);
        }
    }
}
