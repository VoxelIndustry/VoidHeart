package net.voxelindustry.voidheart.client.shadowflesh;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * One puff of a cloud of Shadow Flesh: near black, thinning to a dusky violet as it fades, and lit by the world so that it stays the darkest thing in it. A
 * body's puff keeps to its player and falls slowly behind their run, a trail's hangs where it was left, and a wisp is a faint one passing its owner's eyes.
 */
public class ShadowSmokeParticle extends SingleQuadParticle
{
    private static final float INK_RED    = 0.05F;
    private static final float INK_GREEN  = 0.03F;
    private static final float INK_BLUE   = 0.08F;
    private static final float THIN_RED   = 0.2F;
    private static final float THIN_GREEN = 0.14F;
    private static final float THIN_BLUE  = 0.28F;

    private static final float  FADE_IN    = 0.15F;
    private static final double DRAG       = 0.88;
    private static final double RISE       = 0.012;
    /** The share of the player's way a body's puff loses each tick, more as it ages. */
    private static final double FALL_BACK  = 0.035;
    private static final float  ROLL_SPEED = 0.12F;
    /** Right against the eye a puff would hide the whole view, so it fades out over this stretch before it. */
    private static final double CLEAR_WITHIN = 1;
    private static final double CLEAR_RANGE  = 2;

    private final @Nullable Player player;
    private final float startSize;
    private final float endSize;
    private final float maxAlpha;
    private final float rollSpeed;
    /** Where a body's puff lies from its player's feet. */
    private Vec3 offset = Vec3.ZERO;

    private ShadowSmokeParticle(ClientLevel level, Vec3 at, Vec3 motion, TextureAtlasSprite sprite, @Nullable Player player, float startSize, float endSize, float maxAlpha,
                                int lifetime)
    {
        super(level, at.x, at.y, at.z, sprite);
        this.player = player;
        this.startSize = startSize * (0.8F + random.nextFloat() * 0.4F);
        this.endSize = endSize * (0.8F + random.nextFloat() * 0.4F);
        this.maxAlpha = maxAlpha;
        this.lifetime = lifetime + random.nextInt(lifetime / 2 + 1);
        xd = motion.x;
        yd = motion.y;
        zd = motion.z;
        gravity = 0;
        hasPhysics = false;
        roll = random.nextFloat() * Mth.TWO_PI;
        oRoll = roll;
        rollSpeed = (random.nextFloat() - 0.5F) * 2 * ROLL_SPEED;
        quadSize = this.startSize;
        // Shown from its first tick on, once it has caught up with whoever it follows
        alpha = 0;
        setColor(INK_RED, INK_GREEN, INK_BLUE);
    }

    static ShadowSmokeParticle body(Player player, Vec3 offset, TextureAtlasSprite sprite)
    {
        var puff = new ShadowSmokeParticle((ClientLevel) player.level(), player.position().add(offset), Vec3.ZERO, sprite, player, 0.5F, 0.62F, 0.95F, 8);
        puff.offset = offset;
        return puff;
    }

    static ShadowSmokeParticle trail(ClientLevel level, Vec3 at, Vec3 motion, TextureAtlasSprite sprite)
    {
        return new ShadowSmokeParticle(level, at, motion, sprite, null, 0.5F, 0.85F, 0.8F, 14);
    }

    static ShadowSmokeParticle wisp(ClientLevel level, Vec3 at, Vec3 motion, TextureAtlasSprite sprite)
    {
        return new ShadowSmokeParticle(level, at, motion, sprite, null, 0.22F, 0.34F, 0.4F, 7);
    }

    @Override
    public void tick()
    {
        xo = x;
        yo = y;
        zo = z;
        oRoll = roll;
        if (age++ >= lifetime)
        {
            remove();
            return;
        }

        float progress = age / (float) lifetime;
        if (player != null && !player.isRemoved())
        {
            var moved = player.position().subtract(player.xo, player.yo, player.zo);
            // Its place last tick is worked out from the player's too, so that it moves with them between ticks and never trembles against them
            xo = player.xo + offset.x;
            yo = player.yo + offset.y;
            zo = player.zo + offset.z;
            offset = offset.subtract(moved.scale(FALL_BACK * age));
            setPos(player.getX() + offset.x, player.getY() + offset.y, player.getZ() + offset.z);
        }
        else
        {
            xd *= DRAG;
            yd = yd * DRAG + RISE * (1 - DRAG);
            zd *= DRAG;
            move(xd, yd, zd);
        }
        roll += rollSpeed;

        float grown = 1 - (1 - progress) * (1 - progress);
        quadSize = Mth.lerp(grown, startSize, endSize);
        alpha = maxAlpha * Math.min(1, progress / FADE_IN) * (1 - progress * progress) * cameraFade();
        setColor(Mth.lerp(progress, INK_RED, THIN_RED), Mth.lerp(progress, INK_GREEN, THIN_GREEN), Mth.lerp(progress, INK_BLUE, THIN_BLUE));
    }

    private float cameraFade()
    {
        double distance = Minecraft.getInstance().gameRenderer.mainCamera().position().distanceTo(new Vec3(x, y, z));
        return (float) Mth.clamp((distance - CLEAR_WITHIN) / CLEAR_RANGE, 0, 1);
    }

    @Override
    protected Layer getLayer()
    {
        return Layer.TRANSLUCENT;
    }
}
