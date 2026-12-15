package net.voxelindustry.voidheart.common.energy.reactor;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * What a failed reactor leaves around where it stood: a dead zone sized by the Contravoid its intake held, closing in to its centre over the end of
 * its time, and the aftermath of the fuel it burned, lasting by the essence its intake held. An exit scar is the same, carried out through a portal
 * or door, with no wound at its centre. Pure, so its sizes and timings are tested without a level.
 *
 * @param radius         the dead zone's full radius, kept apart from the fill so a pocket's scar can cover the whole pocket
 * @param contravoidFill the Contravoid intake's fill when it failed, from 0 to 1
 * @param essenceFill    the essence intake's fill when it failed, from 0 to 1
 * @param aftermath      the fuel it burned, or null when it never burned any
 */
public record ReactorScar(int id, int x, int y, int z, long start, float radius, float contravoidFill, float essenceFill,
                          @Nullable ReactorEssence aftermath, boolean exit)
{
    private static final Codec<ReactorEssence> ESSENCE_CODEC = Codec.STRING.xmap(ReactorEssence::valueOf, ReactorEssence::name);

    public static final Codec<ReactorScar> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("id").forGetter(ReactorScar::id),
            Codec.INT.fieldOf("x").forGetter(ReactorScar::x),
            Codec.INT.fieldOf("y").forGetter(ReactorScar::y),
            Codec.INT.fieldOf("z").forGetter(ReactorScar::z),
            Codec.LONG.fieldOf("start").forGetter(ReactorScar::start),
            Codec.FLOAT.fieldOf("radius").forGetter(ReactorScar::radius),
            Codec.FLOAT.fieldOf("contravoid").forGetter(ReactorScar::contravoidFill),
            Codec.FLOAT.fieldOf("essence").forGetter(ReactorScar::essenceFill),
            ESSENCE_CODEC.optionalFieldOf("aftermath").forGetter(scar -> Optional.ofNullable(scar.aftermath())),
            Codec.BOOL.optionalFieldOf("exit", false).forGetter(ReactorScar::exit)
    ).apply(instance, (id, x, y, z, start, radius, contravoid, essence, aftermath, exit) ->
            new ReactorScar(id, x, y, z, start, radius, contravoid, essence, aftermath.orElse(null), exit)));

    /** A byte for the aftermath, -1 for none. */
    public static final StreamCodec<ByteBuf, ReactorScar> STREAM_CODEC = new StreamCodec<>()
    {
        @Override
        public ReactorScar decode(ByteBuf buf)
        {
            var id = ByteBufCodecs.VAR_INT.decode(buf);
            var x = ByteBufCodecs.VAR_INT.decode(buf);
            var y = ByteBufCodecs.VAR_INT.decode(buf);
            var z = ByteBufCodecs.VAR_INT.decode(buf);
            var start = ByteBufCodecs.VAR_LONG.decode(buf);
            var radius = ByteBufCodecs.FLOAT.decode(buf);
            var contravoid = ByteBufCodecs.FLOAT.decode(buf);
            var essence = ByteBufCodecs.FLOAT.decode(buf);
            int kind = ByteBufCodecs.BYTE.decode(buf);
            var exit = ByteBufCodecs.BOOL.decode(buf);
            var values = ReactorEssence.values();
            return new ReactorScar(id, x, y, z, start, radius, contravoid, essence, kind >= 0 && kind < values.length ? values[kind] : null, exit);
        }

        @Override
        public void encode(ByteBuf buf, ReactorScar scar)
        {
            ByteBufCodecs.VAR_INT.encode(buf, scar.id());
            ByteBufCodecs.VAR_INT.encode(buf, scar.x());
            ByteBufCodecs.VAR_INT.encode(buf, scar.y());
            ByteBufCodecs.VAR_INT.encode(buf, scar.z());
            ByteBufCodecs.VAR_LONG.encode(buf, scar.start());
            ByteBufCodecs.FLOAT.encode(buf, scar.radius());
            ByteBufCodecs.FLOAT.encode(buf, scar.contravoidFill());
            ByteBufCodecs.FLOAT.encode(buf, scar.essenceFill());
            ByteBufCodecs.BYTE.encode(buf, (byte) (scar.aftermath() == null ? -1 : scar.aftermath().ordinal()));
            ByteBufCodecs.BOOL.encode(buf, scar.exit());
        }
    };

    public ReactorScar
    {
        contravoidFill = clamp(contravoidFill);
        essenceFill = clamp(essenceFill);
        radius = Math.max(0, radius);
    }

    /**
     * The scar a reactor leaves where its core stood, its dead zone sized by the Contravoid it held.
     */
    public static ReactorScar left(int id, int x, int y, int z, long start, float contravoidFill, float essenceFill, @Nullable ReactorEssence aftermath)
    {
        return new ReactorScar(id, x, y, z, start, deadRadius(contravoidFill), contravoidFill, essenceFill, aftermath, false);
    }

    /**
     * The same scar carried out through a way at the given spot, as large and on its own clock from the same start.
     */
    public ReactorScar exitAt(int id, int x, int y, int z)
    {
        return new ReactorScar(id, x, y, z, start, deadRadius(contravoidFill), contravoidFill, essenceFill, aftermath, true);
    }

    public ReactorScar withRadius(float radius)
    {
        return new ReactorScar(id, x, y, z, start, radius, contravoidFill, essenceFill, aftermath, exit);
    }

    /**
     * The least radius from x, y, z whose dead zone covers every block of the box from min to max.
     */
    public static float radiusCovering(int x, int y, int z, int minX, int minY, int minZ, int maxX, int maxY, int maxZ)
    {
        long dx = Math.max(Math.abs((long) x - minX), Math.abs((long) x - maxX));
        long dy = Math.max(Math.abs((long) y - minY), Math.abs((long) y - maxY));
        long dz = Math.max(Math.abs((long) z - minZ), Math.abs((long) z - maxZ));
        return (float) Math.ceil(Math.sqrt(dx * dx + dy * dy + dz * dz));
    }

    public static float deadRadius(float contravoidFill)
    {
        return lerp(ReactorBalance.DEAD_ZONE_MIN_RADIUS, ReactorBalance.DEAD_ZONE_MAX_RADIUS, clamp(contravoidFill));
    }

    /**
     * How long the dead zone stands, in ticks.
     */
    public int deadTicks()
    {
        return Math.round(lerp(ReactorBalance.DEAD_ZONE_MIN_TICKS, ReactorBalance.DEAD_ZONE_MAX_TICKS, contravoidFill));
    }

    /**
     * How long the aftermath lasts, in ticks, 0 when it burned nothing.
     */
    public int aftermathTicks()
    {
        if (aftermath == null)
            return 0;
        return Math.round(lerp(ReactorBalance.AFTERMATH_MIN_TICKS, ReactorBalance.AFTERMATH_MAX_TICKS, essenceFill));
    }

    /**
     * The dead zone's radius at a tick: whole until its closing, then shrinking evenly to nothing as it ends.
     */
    public float radiusAt(long tick)
    {
        var elapsed = Math.max(0, tick - start);
        var total = deadTicks();
        if (elapsed >= total)
            return 0;
        var closing = total * (1 - ReactorBalance.DEAD_ZONE_CLOSING);
        if (elapsed <= closing)
            return radius;
        return radius * (float) ((total - elapsed) / (total - closing));
    }

    public boolean deadAt(long tick)
    {
        return radiusAt(tick) > 0;
    }

    /**
     * Whether the block at x, y, z lies in the dead zone at a tick, measured from its centre.
     */
    public boolean deadCovers(int x, int y, int z, long tick)
    {
        return within(x, y, z, radiusAt(tick));
    }

    /**
     * The chance the pulse fouls a placed bundle this far from the centre: {@link ReactorBalance#PULSE_FOUL_CHANCE} at it, none at the edge or past.
     */
    public float foulChance(double distance)
    {
        if (radius <= 0 || distance >= radius)
            return 0;
        return ReactorBalance.PULSE_FOUL_CHANCE * (float) (1 - Math.max(0, distance) / radius);
    }

    /**
     * How many ticks after the pulse a bundle this far from the centre fouls, as the fouling ripples outward: one block a tick, give or take the
     * jitter, which runs from -1 to 1.
     */
    public static int foulDelay(double distance, float jitter)
    {
        var delay = distance / ReactorBalance.FOUL_RIPPLE_SPEED + jitter * ReactorBalance.FOUL_RIPPLE_JITTER;
        return (int) Math.max(0, Math.round(delay));
    }

    public boolean aftermathAt(long tick)
    {
        return tick - start < aftermathTicks();
    }

    public boolean aftermathCovers(int x, int y, int z, long tick)
    {
        return aftermathAt(tick) && within(x, y, z, ReactorBalance.AFTERMATH_RADIUS);
    }

    /**
     * The tick by which both the dead zone and the aftermath are over.
     */
    public long endsAt()
    {
        return start + Math.max(deadTicks(), aftermathTicks());
    }

    public boolean over(long tick)
    {
        return tick >= endsAt();
    }

    private boolean within(int x, int y, int z, float reach)
    {
        if (reach <= 0)
            return false;
        long dx = x - this.x;
        long dy = y - this.y;
        long dz = z - this.z;
        return dx * dx + dy * dy + dz * dz <= (double) reach * reach;
    }

    private static float clamp(float fill)
    {
        return Float.isNaN(fill) ? 0 : Math.clamp(fill, 0F, 1F);
    }

    private static float lerp(float from, float to, float share)
    {
        return from + (to - from) * share;
    }
}
