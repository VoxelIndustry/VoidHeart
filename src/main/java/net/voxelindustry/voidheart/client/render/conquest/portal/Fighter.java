package net.voxelindustry.voidheart.client.render.conquest.portal;

/** Somebody seen beyond a portal, of the army or against it: where they are, and how they walk, strike, flinch and fall. */
class Fighter
{
    static final int STRIKES_FOR = 8, LANDS_AT = 4, FLINCHES_FOR = 8;

    private static final int   TIPS_FOR = 20, LIES_FOR = 34, SINKS_FOR = 16;
    private static final float TURNS = 0.18F, CLOSE = 0.12F, STRIDES_A_BLOCK = 4;

    /** How far they reach out to either side. */
    final float half;
    float x, z, yaw, stride, strode;
    /** How long before they may strike again. */
    int   rests;

    private float wasX, wasZ, wasYaw, wasStrode, going;
    private int   striking = -1, fallen = -1, flinches;

    Fighter(float half, float x, float z, float yaw)
    {
        this.half = half;
        this.x = wasX = x;
        this.z = wasZ = z;
        this.yaw = wasYaw = yaw;
    }

    /** Puts them there at once. */
    final void stand(float x, float z)
    {
        this.x = wasX = x;
        this.z = wasZ = z;
    }

    final void begin()
    {
        wasX = x;
        wasZ = z;
        wasYaw = yaw;
        wasStrode = strode;
        going = 0;
        flinches = Math.max(0, flinches - 1);
        rests = Math.max(0, rests - 1);
        if (striking >= 0 && ++striking >= STRIKES_FOR)
            striking = -1;
        if (fallen >= 0)
            fallen++;
    }

    /** @return whether they have come to it */
    final boolean walk(float toX, float toZ, float pace)
    {
        float far = far(toX, toZ), step = Math.min(far, pace);
        if (far > 1.0E-4F)
        {
            x += (toX - x) / far * step;
            z += (toZ - z) / far * step;
            going = pace;
        }
        return far - step < CLOSE;
    }

    final void end(float toward)
    {
        stride += (going * STRIDES_A_BLOCK - stride) * 0.4F;
        strode += stride;
        yaw += wrapped(toward - yaw) * TURNS;
    }

    final float far(float toX, float toZ)
    {
        return (float) Math.hypot(toX - x, toZ - z);
    }

    final float bearing(float toX, float toZ)
    {
        return (float) Math.toDegrees(Math.atan2(x - toX, toZ - z));
    }

    // Blows -----------------------------------------------------------------------------------------------------------

    final void strike(int rests)
    {
        striking = 0;
        this.rests = rests;
    }

    /** Whether the blow they are striking comes down this tick. */
    final boolean lands()
    {
        return striking == LANDS_AT;
    }

    /** How far through a blow they are, 0 while they strike none. */
    final float blow(float partial)
    {
        return striking < 0 ? 0 : Math.min(1, (striking + partial) / STRIKES_FOR);
    }

    final void flinch()
    {
        flinches = FLINCHES_FOR;
    }

    final boolean flinches()
    {
        return flinches > 0 || fallen >= 0 && fallen < TIPS_FOR;
    }

    final void fall()
    {
        fallen = Math.max(fallen, 0);
    }

    final boolean down()
    {
        return fallen >= 0;
    }

    final boolean buried()
    {
        return fallen > TIPS_FOR + LIES_FOR + SINKS_FOR;
    }

    /** How far they have tipped over, in degrees, as whatever dies does. */
    final float tipped(float partial)
    {
        return fallen < 0 ? 0 : 90 * (float) Math.sqrt(Math.min(1, (fallen + partial) / TIPS_FOR * 1.6F));
    }

    /** How far they have sunk into the ground, of the whole of them. */
    final float sunk(float partial)
    {
        return Math.clamp((fallen + partial - TIPS_FOR - LIES_FOR) / SINKS_FOR, 0, 1);
    }

    // Between ticks ---------------------------------------------------------------------------------------------------

    final float x(float partial)
    {
        return wasX + (x - wasX) * partial;
    }

    final float z(float partial)
    {
        return wasZ + (z - wasZ) * partial;
    }

    final float yaw(float partial)
    {
        return wasYaw + wrapped(yaw - wasYaw) * partial;
    }

    final float strode(float partial)
    {
        return wasStrode + (strode - wasStrode) * partial;
    }

    private static float wrapped(float degrees)
    {
        float turned = degrees % 360;
        return turned >= 180 ? turned - 360 : turned < -180 ? turned + 360 : turned;
    }
}
