package net.voxelindustry.voidheart.client.shores;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.voxelindustry.voidheart.common.content.shores.ShoresEnvironment;

/**
 * A black tear one of the Weeper's menhirs sheds from its eyes: it swells clinging to the stone a moment as vanilla's drips do, then falls, and splashes
 * as the Weeping's rain does where it lands.
 */
public class WeepingTearParticle extends SingleQuadParticle
{
    /** How long it clings before it falls, give or take a little, and how fast it falls. */
    static final int   CLING        = 18;
    static final int   CLING_SPREAD = 10;
    static final float FALL_GRAVITY = 0.06F;
    static final int   FALL_MOST    = 60;
    /** Its colour, near black with the blood's red in it. */
    static final float RED   = 0.09F;
    static final float GREEN = 0.03F;
    static final float BLUE  = 0.04F;

    private final SpriteSet sprites;
    private boolean falling;

    public WeepingTearParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites)
    {
        super(level, x, y, z, sprites.first());
        this.sprites = sprites;
        setSize(0.01F, 0.01F);
        setColor(RED, GREEN, BLUE);
        gravity = 0;
        lifetime = CLING + random.nextInt(CLING_SPREAD);
        xd = yd = zd = 0;
    }

    @Override
    protected Layer getLayer()
    {
        return Layer.OPAQUE;
    }

    @Override
    public void tick()
    {
        xo = x;
        yo = y;
        zo = z;
        if (age++ >= lifetime)
        {
            if (falling)
            {
                remove();
                return;
            }
            // Let go of the stone
            falling = true;
            age = 0;
            lifetime = FALL_MOST;
            gravity = FALL_GRAVITY;
            setSprite(sprites.get(1, 1));
        }
        yd -= gravity;
        move(xd, yd, zd);
        yd *= 0.98F;
        if (falling && onGround)
        {
            level.addParticle(ShoresEnvironment.WEEPING_SPLASH, x, y, z, 0, 0, 0);
            remove();
        }
    }
}
