package net.voxelindustry.voidheart.client.render.invasion;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.util.Mth;

/**
 * A spore of a calling breach's rain: a small rust and ochre puff drifting down at about a block a second, swaying as it falls. Landed, it lies a couple
 * of seconds and dissolves away, shrinking in whole steps. It takes the world's light.
 */
public class SporeParticle extends SingleQuadParticle
{
    // A texel to a block pixel on its eight-texel sprite
    private static final float SIZE       = 0.25F;
    private static final float SIZE_SPREAD = 0.3F;
    // How fast it falls, in blocks a tick, and how wide and fast it sways
    private static final double FALL      = 0.05;
    private static final double SWAY      = 0.025;
    private static final double SWAY_RATE = 0.08;
    // How long it lies landed, and the steps it dissolves in
    private static final int    REST_TICKS = 40;
    private static final int    DISSOLVE_STEPS = 3;
    private static final int    MAX_AGE   = 20 * 20;

    private final double phase;
    private final double swayX;
    private final double swayZ;
    private final float  size;
    private int          landed = -1;
    // Whether the rain counts it among its own, which it does once the engine took it
    boolean              ofRain;
    private boolean      counted;

    public SporeParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites)
    {
        super(level, x, y, z, sprites.get(level.getRandom()));
        hasPhysics = true;
        gravity = 0;
        friction = 1;
        lifetime = MAX_AGE;
        phase = random.nextDouble() * Mth.TWO_PI;
        double turn = random.nextDouble() * Mth.TWO_PI;
        swayX = Math.cos(turn);
        swayZ = Math.sin(turn);
        size = SIZE * (1 - SIZE_SPREAD / 2 + random.nextFloat() * SIZE_SPREAD);
        quadSize = size;
        xd = 0;
        yd = -FALL;
        zd = 0;
    }

    @Override
    public void tick()
    {
        xo = x;
        yo = y;
        zo = z;
        if (ofRain && !counted)
        {
            counted = true;
            SporeRainClient.ALIVE.add(this);
        }
        if (age++ >= lifetime)
        {
            remove();
            return;
        }
        if (landed < 0 && onGround)
            landed = age;
        if (landed >= 0)
        {
            int resting = age - landed;
            if (resting >= REST_TICKS)
            {
                remove();
                return;
            }
            // Dissolving in whole steps over its last half
            float left = 1 - Math.max(0, resting - REST_TICKS / 2F) / (REST_TICKS / 2F);
            quadSize = size * Mth.ceil(left * DISSOLVE_STEPS) / DISSOLVE_STEPS;
            return;
        }
        double sway = Math.sin(age * SWAY_RATE + phase) * SWAY;
        move(swayX * sway, -FALL, swayZ * sway);
    }

    @Override
    public void remove()
    {
        if (counted)
            SporeRainClient.ALIVE.remove(this);
        super.remove();
    }

    @Override
    protected Layer getLayer()
    {
        return Layer.TRANSLUCENT;
    }
}
