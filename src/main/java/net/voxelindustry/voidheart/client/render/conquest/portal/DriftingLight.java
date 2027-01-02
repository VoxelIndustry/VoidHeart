package net.voxelindustry.voidheart.client.render.conquest.portal;

import org.joml.Vector3f;

/** The shards a world leaves, out through its portal one by one and on into its core. Places go right from its middle, up from its sill and outward. */
final class DriftingLight
{
    static final float FIRST = 2.2F, EVERY = 1.1F, LASTS = 5.5F;

    private static final float COMES = 0.12F, GOES = 0.14F, STANDS_OFF = 0.55F;

    private DriftingLight()
    {
    }

    /** How far on its way a shard is, from 0 to 1, or outside of that before it comes and once it is taken in. */
    static float along(int shard, float seconds)
    {
        return (seconds - FIRST - shard * EVERY) / LASTS;
    }

    static boolean over(int shards, float seconds)
    {
        return along(shards - 1, seconds) >= 1;
    }

    static float size(float along)
    {
        return DoorLook.eased(along / COMES) * DoorLook.eased((1 - along) / GOES);
    }

    /** @param core where on the opening its core is, which lies just past its edge */
    static Vector3f at(int shard, float along, float half, float tall, float[] core)
    {
        float side = own(shard, 1) * 2 - 1;
        var from = new Vector3f(side * half * 0.6F, tall * (0.3F + 0.4F * own(shard, 2)), 0);
        var by = new Vector3f(from.x * 1.2F - core[0] * 0.25F, from.y + 0.5F, 3.4F + 2.2F * own(shard, 3));
        var to = new Vector3f(core[0], core[1], STANDS_OFF);
        float eased = along * along * (1.6F - 0.6F * along), left = 1 - eased;
        var at = from.mul(left * left).fma(2 * left * eased, by).fma(eased * eased, to);
        float sways = along * (1 - along) * 4;
        return at.add((float) Math.sin(along * 9 + shard) * 0.12F * sways, (float) Math.sin(along * 13 + shard * 2) * 0.1F * sways, 0);
    }

    static float own(int shard, int what)
    {
        double drawn = Math.sin(shard * 12.9898 + what * 78.233) * 43758.5453;
        return (float) (drawn - Math.floor(drawn));
    }
}
