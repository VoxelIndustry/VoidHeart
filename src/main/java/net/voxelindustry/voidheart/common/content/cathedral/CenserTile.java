package net.voxelindustry.voidheart.common.content.cathedral;

import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.steamlayer.tile.TileBase;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Follows {@link CenserSwing}: the server strikes whatever the censer meets and throws it along the swing, players and mobs alike; the client trails
 * incense from it and hears it pass. How long its chain hangs and how wide it may swing are read from the world under it, on both sides alike, and read
 * again now and then, so a block set in its way narrows the swing or stops it.
 */
public class CenserTile extends TileBase
{
    public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "censer"));
    /** Two hearts: the blow is a shove more than a wound, and the fall it throws you into does the rest. */
    public static final float DAMAGE_AMOUNT = 4;
    public static final double THROW = 1.1;
    /** A creature struck isn't struck again by the same censer for this long, so one pass is one blow. */
    private static final int HIT_COOLDOWN_TICKS = 15;
    private static final int MEASURE_EVERY_TICKS = 100;
    private static final int SMOKE_EVERY_TICKS = 2;
    /** Under this share of its top speed, the censer is near the end of its swing and its chain creaks. */
    private static final double TURNING = 0.06;

    private final long seed;
    private double length = -1;
    private double amplitude;
    private long measuredAt = Long.MIN_VALUE;
    private boolean wasTurning;
    private final Int2LongOpenHashMap lastHit = new Int2LongOpenHashMap();

    public CenserTile(BlockPos pos, BlockState state)
    {
        super(CathedralContent.CENSER_TILE, pos, state);
        seed = CenserSwing.seed(pos);
    }

    public long seed()
    {
        return seed;
    }

    /** How far the censer's middle hangs under the anchor at rest, or 0 if it has no room to swing. */
    public double length()
    {
        return length > 0 && amplitude > 0 ? length : 0;
    }

    public double amplitude()
    {
        return amplitude;
    }

    /** Whether its chain and swing have been read from the world yet; after that its tick reads them again now and then. */
    public boolean measured()
    {
        return measuredAt != Long.MIN_VALUE;
    }

    public Direction swings()
    {
        var state = getBlockState();
        return state.hasProperty(CenserBlock.FACING) ? state.getValue(CenserBlock.FACING) : Direction.SOUTH;
    }

    public void measure(BlockGetter level, long time)
    {
        measuredAt = time;
        var pos = getBlockPos();
        var cursor = pos.mutable();
        length = 0;
        amplitude = 0;
        for (int fall = 1; fall <= CenserSwing.MOST_LENGTH + 3; fall++)
        {
            cursor.move(0, -1, 0);
            var shape = level.getBlockState(cursor).getCollisionShape(level, cursor);
            if (!shape.isEmpty())
            {
                double floor = cursor.getY() + shape.max(Direction.Axis.Y);
                double hang = pos.getY() - (floor + CenserSwing.BOB_HEIGHT);
                if (hang < CenserSwing.MIN_LENGTH || hang > CenserSwing.MOST_LENGTH)
                    return;
                length = hang;
                var swings = swings();
                var probe = new BlockPos.MutableBlockPos();
                amplitude = CenserSwing.clearAmplitude((x, y, z) -> !level.getBlockState(probe.set(x, y, z)).getCollisionShape(level, probe).isEmpty(),
                        pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, swings.getStepX(), swings.getStepZ(), length);
                return;
            }
        }
    }

    /** The censer's middle, in the world, at this time. */
    public Vec3 bob(double time)
    {
        var pos = getBlockPos();
        var swings = swings();
        double angle = CenserSwing.angle(seed, time, length, amplitude);
        double along = CenserSwing.along(angle, length);
        return new Vec3(pos.getX() + 0.5 + swings.getStepX() * along, pos.getY() + CenserSwing.up(angle, length), pos.getZ() + 0.5 + swings.getStepZ() * along);
    }

    void tick(Level level)
    {
        long time = level.getGameTime();
        // Never measured yet: time - Long.MIN_VALUE overflows negative, so it must be asked for on its own
        if (measuredAt == Long.MIN_VALUE || time - measuredAt >= MEASURE_EVERY_TICKS)
            measure(level, time);
        if (length() <= 0)
            return;

        var bob = bob(time);
        if (level instanceof ServerLevel server)
            strike(server, time, bob);
        else
            effects(level, time, bob);
    }

    private void strike(ServerLevel level, long time, Vec3 bob)
    {
        double half = CenserSwing.BOB_HALF + 0.1;
        var box = new AABB(bob.x - half, bob.y - half, bob.z - half, bob.x + half, bob.y + half, bob.z + half);
        var entities = level.getEntitiesOfClass(LivingEntity.class, box, entity -> entity.isAlive() && !entity.isSpectator());
        if (entities.isEmpty())
            return;
        var swings = swings();
        double speed = CenserSwing.angularSpeed(seed, time, length, amplitude);
        double sign = Math.signum(speed) == 0 ? 1 : Math.signum(speed);
        var source = level.damageSources().source(DAMAGE);
        for (var entity : entities)
        {
            if (time - lastHit.getOrDefault(entity.getId(), Long.MIN_VALUE / 2) < HIT_COOLDOWN_TICKS)
                continue;
            lastHit.put(entity.getId(), time);
            entity.hurtServer(level, source, DAMAGE_AMOUNT);
            // Knockback pushes away from the point given, so give the point behind the censer's way
            entity.knockback(THROW, -swings.getStepX() * sign, -swings.getStepZ() * sign, source, DAMAGE_AMOUNT);
            level.playSound(null, bob.x, bob.y, bob.z, CathedralSounds.CENSER_STRIKE, SoundSource.BLOCKS, 1, 0.8F + level.getRandom().nextFloat() * 0.2F);
        }
        if (lastHit.size() > 32)
            lastHit.int2LongEntrySet().removeIf(entry -> time - entry.getLongValue() > HIT_COOLDOWN_TICKS);
    }

    private void effects(Level level, long time, Vec3 bob)
    {
        var random = level.getRandom();
        if (time % SMOKE_EVERY_TICKS == 0)
            level.addParticle(ParticleTypes.SMOKE, bob.x + (random.nextDouble() - 0.5) * 0.2, bob.y + 0.2, bob.z + (random.nextDouble() - 0.5) * 0.2, 0, 0.01, 0);
        if (random.nextInt(6) == 0)
            level.addParticle(ParticleTypes.WHITE_ASH, bob.x, bob.y, bob.z, 0, 0, 0);

        double speed = CenserSwing.angularSpeed(seed, time, length, amplitude);
        double top = Math.toRadians(amplitude) * 2 * Math.PI / CenserSwing.period(length);
        boolean turning = Math.abs(speed) < top * TURNING;
        if (turning && !wasTurning)
            level.playLocalSound(bob.x, bob.y, bob.z, CathedralSounds.CENSER_CREAK, SoundSource.BLOCKS, 0.5F, 0.8F + random.nextFloat() * 0.2F, false);
        // Its whoosh as it sweeps through the bottom of its arc
        double angle = CenserSwing.angle(seed, time, length, amplitude);
        double before = CenserSwing.angle(seed, time - 1, length, amplitude);
        if (Math.signum(angle) != Math.signum(before))
            level.playLocalSound(bob.x, bob.y, bob.z, CathedralSounds.CENSER_SWING, SoundSource.BLOCKS, 0.7F, 0.7F + random.nextFloat() * 0.2F, false);
        wasTurning = turning;
    }
}
