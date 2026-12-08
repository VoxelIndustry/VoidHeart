package net.voxelindustry.voidheart.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.content.geode.SingingCrystalTile;
import net.voxelindustry.voidheart.common.content.geode.SingingPulse;

/**
 * How strongly the singing crystals nearby take the player's senses: each crystal reports itself as it ticks on the client, the strongest one wins,
 * and the result eases in and out so the view never jerks. The camera sways by it, the screen blurs by it and other sounds are muffled by it.
 */
public final class SingingSway
{
    private static final float EASE_IN = 0.12F;
    private static final float EASE_OUT = 0.05F;
    private static final float MAX_DEGREES = 3.2F;
    private static final float YAW_SPEED = 0.045F;
    private static final float PITCH_SPEED = 0.031F;
    private static final float ROLL_SHARE = 0.4F;

    private static float target;
    private static float strength;
    private static float previous;

    private SingingSway()
    {
    }

    public static void register()
    {
        SingingCrystalTile.clientListener = SingingSway::hear;
    }

    private static void hear(Level level, SingingCrystalTile tile)
    {
        var player = Minecraft.getInstance().player;
        if (player == null || player.level() != level || player.isSpectator())
            return;
        // Sway only reaches within SWAY_RANGE, well inside the range at which a crystal starts singing, so whoever it reaches it sings to
        float sway = SingingPulse.sway(player.getEyePosition().distanceTo(tile.voice()), SingingPulse.intensity(SingingPulse.phase(level.getGameTime(), tile.seed())));
        target = Math.max(target, sway);
    }

    public static void tick(Minecraft client)
    {
        previous = strength;
        if (client.level == null || client.isPaused())
        {
            if (client.level == null)
                strength = previous = target = 0;
            return;
        }
        strength += (target - strength) * (target > strength ? EASE_IN : EASE_OUT);
        if (strength < 0.002F)
            strength = 0;
        target = 0;
    }

    public static void clear()
    {
        target = strength = previous = 0;
    }

    public static float strength(float partialTick)
    {
        return previous + (strength - previous) * partialTick;
    }

    public static boolean isSwaying()
    {
        return strength > 0 || previous > 0;
    }

    public static float yawOffset(float time, float partialTick)
    {
        return strength(partialTick) * MAX_DEGREES * (float) Math.sin(time * YAW_SPEED * Math.PI * 2);
    }

    public static float pitchOffset(float time, float partialTick)
    {
        return strength(partialTick) * MAX_DEGREES * ROLL_SHARE * (float) Math.sin(time * PITCH_SPEED * Math.PI * 2 + 1.3);
    }

    /** What other sounds keep of their volume right now. */
    public static float volume()
    {
        return SingingPulse.volume(strength);
    }
}
