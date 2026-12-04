package net.voxelindustry.voidheart.client.render.invasion;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.util.Mth;
import org.joml.Vector3d;

/**
 * A gnat of the swarm: born out of the flesh under its cloud, it circles the cloud's middle on an orbit of its own, darting off it now and then, and
 * pours onto whomever its cloud falls on. Its wings beat between two frames; it takes the world's light and doesn't glow.
 */
public class SwarmGnatParticle extends SingleQuadParticle
{
    // Its sprite is two block pixels across, half a pixel to a texel, so its body is a single block pixel; the smaller ones less
    private static final float  SIZE        = 0.0625F;
    private static final float  SMALL       = 0.75F;
    private static final float  SMALL_SHARE = 0.35F;
    private static final int    FADE_TICKS  = 12;
    // How the cloud thickens toward its heart: above 1, gnats keep nearer its middle
    private static final double CORE        = 2.2;
    // How flat its circles lie: 1 round, less squashed
    private static final double SQUASH      = 0.85;
    // Steering: how hard it is drawn to where it makes for, how much it is slowed, how fast it may go, the twitch in its flight, and how often it
    // darts off and how hard
    private static final double PULL        = 0.03;
    private static final double DAMP        = 0.16;
    private static final double MAX_SPEED   = 0.32;
    private static final double JITTER      = 0.035;
    private static final int    DART_EVERY  = 45;
    private static final double DART        = 0.22;
    // Falling on prey: the share of a cloud's gnats that go, how close round it they wrap, and how fast they come
    private static final float  ATTACK_SHARE = 0.75F;
    private static final double SHELL_MIN    = 0.6;
    private static final double SHELL_MAX    = 1.4;
    private static final double ATTACK_PULL  = 0.08;
    private static final double ATTACK_DAMP  = 0.3;
    // How far they keep from the eye, so those wrapping the player looking out stay small dots and never fill the view
    private static final double EYE_CLEAR    = 1.4;
    // Nearer the eye than this they draw smaller, down to this share of their size, so a swarm wrapped round the player stays a buzz of specks
    private static final double NEAR_SHRINK  = 5;
    private static final float  NEAREST      = 0.3F;
    // Past this far they draw larger with distance, keeping their size on screen up to so many times their own, so a far cloud's gnats crowd into
    // one mass; and they darken toward this share of their colour, wings and all, so the mass reads dark against the sky
    private static final double FAR_GROW     = 8;
    private static final float  FARTHEST     = 3.5F;
    private static final double FAR_DARK     = 30;
    private static final float  DARKEST      = 0.45F;
    private static final double ATTACK_SPEED = 0.7;

    private final SwarmCloud cloud;
    // Whether it counted itself among its cloud's living, which it does once the engine took it
    private boolean counted;
    private final SpriteSet  sprites;
    private final double     orbit;
    private final double     spin;
    private final double     phase;
    private final Vector3d   tilt;
    private final float      slot;
    private final float      size;
    private final int        wing;
    private final float      shade;
    private final float      green;
    private boolean          leaving;
    private int              fade;

    public SwarmGnatParticle(ClientLevel level, double x, double y, double z, SwarmCloud cloud, SpriteSet sprites)
    {
        super(level, x, y, z, sprites.get(0, 1));
        this.cloud = cloud;
        this.sprites = sprites;
        hasPhysics = false;
        gravity = 0;
        friction = 1;
        lifetime = Integer.MAX_VALUE;
        // Filling the cloud through, thick at its heart and thinner toward its edge
        orbit = 0.1 + 0.9 * Math.pow(random.nextDouble(), CORE);
        spin = (0.04 + random.nextDouble() * 0.09) * (random.nextBoolean() ? 1 : -1);
        phase = random.nextDouble() * Mth.TWO_PI;
        tilt = new Vector3d(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
        slot = random.nextFloat();
        size = SIZE * (random.nextFloat() < SMALL_SHARE ? SMALL : 1);
        quadSize = size;
        wing = random.nextInt(2);
        shade = 0.8F + random.nextFloat() * 0.2F;
        green = 0.92F + random.nextFloat() * 0.08F;
        alpha = 0;
        // Out of the flesh and up
        xd = (random.nextDouble() - 0.5) * 0.1;
        yd = 0.12 + random.nextDouble() * 0.1;
        zd = (random.nextDouble() - 0.5) * 0.1;
    }

    @Override
    public void tick()
    {
        if (!counted)
        {
            counted = true;
            cloud.alive++;
        }
        xo = x;
        yo = y;
        zo = z;
        age++;
        if (cloud.dispersing)
            leaving = true;
        fade = leaving ? fade - 1 : Math.min(FADE_TICKS, fade + 1);
        if (fade <= 0 && leaving)
        {
            remove();
            return;
        }
        alpha = fade / (float) FADE_TICKS;
        var camera = net.minecraft.client.Minecraft.getInstance().gameRenderer.mainCamera().position();
        float dark = Mth.lerp((float) Math.min(1, Math.sqrt(distanceToSqr(camera.x, camera.y, camera.z)) / FAR_DARK), 1, DARKEST) * shade;
        setColor(dark, dark * green, dark);
        setSprite(sprites.get((age + wing) & 1, 1));

        double tx, ty, tz, pull = PULL, damp = DAMP, max = MAX_SPEED;
        double t = cloud.age;
        var prey = cloud.prey;
        if (prey != null && prey.isAlive() && slot < ATTACK_SHARE)
        {
            // A shell round the prey, turning fast, gnats on its far side wrapping round to the near
            double angle = t * spin * 3 + phase, shell = SHELL_MIN + (SHELL_MAX - SHELL_MIN) * orbit;
            double rise = Math.sin(t * spin * 2 + phase * 2) * prey.getBbHeight() * 0.6;
            tx = prey.getX() + Math.cos(angle) * shell;
            ty = prey.getY() + prey.getBbHeight() * 0.5 + rise;
            tz = prey.getZ() + Math.sin(angle) * shell;
            pull = ATTACK_PULL;
            damp = ATTACK_DAMP;
            max = ATTACK_SPEED;
        }
        else if (cloud.streaming() && slot > 1 - SwarmCloud.STREAM_SHARE)
        {
            var point = cloud.streamPoint((1 - slot) / SwarmCloud.STREAM_SHARE);
            tx = point.x + random.nextGaussian() * 0.3;
            ty = point.y + random.nextGaussian() * 0.3;
            tz = point.z + random.nextGaussian() * 0.3;
        }
        else
        {
            // Its own circle round the cloud's middle, tipped its own way, the whole breathing and stretched along the cloud's turning axis
            double radius = cloud.radius * cloud.billow(t) * orbit;
            double angle = t * spin + phase;
            var side = new Vector3d(tilt).cross(0, 1, 0);
            if (side.lengthSquared() < 1.0E-4)
                side.set(1, 0, 0);
            side.normalize();
            var up = new Vector3d(tilt).cross(side).normalize();
            double ox = (side.x * Math.cos(angle) + up.x * Math.sin(angle)) * radius;
            double oy = (side.y * Math.cos(angle) + up.y * Math.sin(angle)) * radius * SQUASH;
            double oz = (side.z * Math.cos(angle) + up.z * Math.sin(angle)) * radius;
            double axis = cloud.stretchAngle(t), ax = Math.cos(axis), az = Math.sin(axis);
            double along = (ox * ax + oz * az) * (cloud.stretch(t) - 1);
            tx = cloud.centerX(t) + ox + ax * along;
            ty = cloud.centerY(t) + oy;
            tz = cloud.centerZ(t) + oz + az * along;
        }

        // Kept off the eye: what it makes for is pushed out to the edge of a ball round the camera, and so is the gnat itself if it strays in
        var eye = net.minecraft.client.Minecraft.getInstance().gameRenderer.mainCamera().position();
        double ex = tx - eye.x, ey = ty - eye.y, ez = tz - eye.z, reach = Math.sqrt(ex * ex + ey * ey + ez * ez);
        if (reach < EYE_CLEAR && reach > 1.0E-4)
        {
            tx = eye.x + ex / reach * EYE_CLEAR;
            ty = eye.y + ey / reach * EYE_CLEAR;
            tz = eye.z + ez / reach * EYE_CLEAR;
        }
        double gx = x - eye.x, gy = y - eye.y, gz = z - eye.z, near = Math.sqrt(gx * gx + gy * gy + gz * gz);
        if (near < EYE_CLEAR && near > 1.0E-4)
        {
            double push = (EYE_CLEAR - near) * 0.5 / near;
            xd += gx * push;
            yd += gy * push;
            zd += gz * push;
        }

        xd += (tx - x) * pull - xd * damp + random.nextGaussian() * JITTER;
        yd += (ty - y) * pull - yd * damp + random.nextGaussian() * JITTER * 0.6;
        zd += (tz - z) * pull - zd * damp + random.nextGaussian() * JITTER;
        if (random.nextInt(DART_EVERY) == 0)
        {
            xd += random.nextGaussian() * DART;
            yd += random.nextGaussian() * DART * 0.5;
            zd += random.nextGaussian() * DART;
        }
        double speed = Math.sqrt(xd * xd + yd * yd + zd * zd);
        if (speed > max)
        {
            xd *= max / speed;
            yd *= max / speed;
            zd *= max / speed;
        }
        setPos(x + xd, y + yd, z + zd);
    }

    @Override
    public void remove()
    {
        if (!removed && counted)
            cloud.alive--;
        super.remove();
    }

    private double distanceToSqr(double ox, double oy, double oz)
    {
        return (x - ox) * (x - ox) + (y - oy) * (y - oy) + (z - oz) * (z - oz);
    }

    @Override
    public float getQuadSize(float partial)
    {
        var eye = net.minecraft.client.Minecraft.getInstance().gameRenderer.mainCamera().position();
        double dx = Mth.lerp(partial, xo, x) - eye.x, dy = Mth.lerp(partial, yo, y) - eye.y, dz = Mth.lerp(partial, zo, z) - eye.z;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (distance < NEAR_SHRINK)
            return quadSize * Mth.lerp((float) (distance / NEAR_SHRINK), NEAREST, 1);
        return quadSize * (float) Math.min(FARTHEST, Math.max(1, distance / FAR_GROW));
    }

    @Override
    protected Layer getLayer()
    {
        return Layer.TRANSLUCENT;
    }
}
