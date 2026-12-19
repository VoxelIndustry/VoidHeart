package net.voxelindustry.voidheart.common.content.shores.natives;

import net.voxelindustry.voidheart.common.content.armor.TideStride;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.content.shores.ShoresClocks;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.FerrymansOar;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.world.shores.ShoresTide;
import org.jspecify.annotations.Nullable;

import java.util.function.BooleanSupplier;

/**
 * A long pale arm of the surf. With the tide in it rises out of the tide's sheet near someone at its edge ({@link BackwashSurf}), sways, and once they
 * come within its reach rears back, then seizes them if they are still there and drags them out toward where it rose and on seaward, until it has held
 * them a while, is struck hard enough to let go, or loses them. Then it sinks back. It never moves from where it rose, and it isn't kept when the world
 * saves. One risen out of another tide than the coast's, such as a Ferryman's hall's, is told when that tide is in and which way its sea lies
 * ({@link #riseFrom}).
 */
public class Backwash extends VoidMonster
{
    private static final EntityDataAccessor<Byte> DATA_STATE = SynchedEntityData.defineId(Backwash.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Long> DATA_SINCE = SynchedEntityData.defineId(Backwash.class, EntityDataSerializers.LONG);

    public static final byte RISING = 0, WAITING = 1, REARING = 2, HOLDING = 3, SINKING = 4;

    private static final int    EXPERIENCE = 6;
    private static final double HEALTH     = 24;
    private static final double DAMAGE     = 4;

    /** How long it takes to rise and to sink, how long it rears before it grabs, holds at most, and waits for someone before it sinks unfed. */
    public static final int RISE_TICKS = 20;
    public static final int REAR_TICKS = 15;
    public static final int HOLD_TICKS = 60;
    public static final int SINK_TICKS = 20;
    public static final int WAIT_MOST  = 10 * 20;
    /** How far from where it rose it reaches, across, up and down. */
    public static final double REACH      = 4;
    public static final double REACH_UP   = 3;
    public static final double REACH_DOWN = 3;
    /** How fast it drags whoever it holds, how much of that is straight out to sea, and how much they must strike it for before it lets go. */
    public static final double PULL     = 0.14;
    private static final double SEAWARD = 0.6;
    public static final float  LET_GO   = 10;
    /** How hard it slows whoever it holds. */
    private static final int   HELD_SLOW = 3;

    private int     stateTicks;
    private int     stateSince;
    /** How old its state already was when this side first saw it, for one only now come into sight. */
    private long    ageWhenSeen;
    private @Nullable Player held;
    private float   struckWhileHolding;
    /** The tide it rose from when not the coast's, and which way that tide's sea lies; the coast's lies south. */
    private @Nullable BooleanSupplier tideIn;
    private Vec3    seaward = new Vec3(0, 0, 1);

    public Backwash(EntityType<? extends Backwash> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
        setNoGravity(true);
        if (!level.isClientSide())
            entityData.set(DATA_SINCE, level.getGameTime());
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, DAMAGE, 0).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_STATE, RISING);
        builder.define(DATA_SINCE, 0L);
    }

    @Override
    protected void registerGoals()
    {
        // It never walks: what it does is worked out each tick in customServerAiStep
    }

    public byte state()
    {
        return entityData.get(DATA_STATE);
    }

    private void state(byte state)
    {
        entityData.set(DATA_STATE, state);
        entityData.set(DATA_SINCE, level().getGameTime());
        stateTicks = 0;
    }

    /** Ticks since its state last changed, as this side saw it, or since the server changed it for one this side has only now seen. */
    public float stateAge(float partialTicks)
    {
        return ageWhenSeen + tickCount - stateSince + partialTicks;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key)
    {
        super.onSyncedDataUpdated(key);
        if (DATA_STATE.equals(key) || DATA_SINCE.equals(key))
        {
            stateSince = tickCount;
            ageWhenSeen = tickCount == 0 ? Math.max(0, level().getGameTime() - entityData.get(DATA_SINCE)) : 0;
        }
    }

    /** Who it holds, if anyone. */
    public @Nullable Player held()
    {
        return state() == HOLDING ? held : null;
    }

    /** Rises out of another tide than the coast's: it stays while that tide is in, and drags whoever it holds toward that tide's sea. */
    public void riseFrom(BooleanSupplier tideIn, Vec3 seaward)
    {
        this.tideIn = tideIn;
        this.seaward = seaward.normalize();
    }

    private boolean tideIn(ServerLevel level)
    {
        if (tideIn != null)
            return tideIn.getAsBoolean();
        return ShoresTide.reach(level.getGameTime() + ShoresClocks.get(level.getServer()).tideShift()) >= BackwashRise.TIDE_IN;
    }

    private boolean inReach(Player player, double slack)
    {
        double dx = player.getX() - getX(), dz = player.getZ() - getZ();
        double dy = player.getY() - getY();
        return dx * dx + dz * dz <= (REACH + slack) * (REACH + slack) && dy <= REACH_UP + getBbHeight() && dy >= -REACH_DOWN - slack;
    }

    private static boolean prey(Player player)
    {
        return player.isAlive() && !player.isCreative() && !player.isSpectator();
    }

    private void face(Vec3 at)
    {
        float yaw = (float) (Mth.atan2(at.z - getZ(), at.x - getX()) * Mth.RAD_TO_DEG) - 90;
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        stateTicks++;
        byte state = state();
        if (state != SINKING && !tideIn(level))
        {
            sink(level);
            return;
        }
        switch (state)
        {
            case RISING ->
            {
                if (stateTicks >= RISE_TICKS)
                    state(WAITING);
            }
            case WAITING ->
            {
                var near = level.getNearestPlayer(getX(), getY(), getZ(), REACH + REACH_UP,
                        player -> player instanceof Player one && prey(one) && inReach(one, 0) && hasLineOfSight(one));
                if (near != null)
                {
                    held = near;
                    face(near.position());
                    state(REARING);
                    level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.BACKWASH_REAR, SoundSource.HOSTILE, 1, 1);
                }
                else if (stateTicks > WAIT_MOST)
                    sink(level);
            }
            case REARING ->
            {
                if (held == null || !prey(held))
                {
                    state(WAITING);
                    return;
                }
                face(held.position());
                if (stateTicks < REAR_TICKS)
                    return;
                if (!inReach(held, 0.5) || !hasLineOfSight(held))
                {
                    // Missed: they stepped out of its reach or sight while it reared
                    held = null;
                    state(WAITING);
                    return;
                }
                held.hurtServer(level, level.damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
                // The Ferryman's Oar's carrier slips its grip, and so does a frame wading the tide on Firmament
                if (FerrymansOar.undrawn(held) || TideStride.wading(held))
                {
                    sink(level);
                    return;
                }
                struckWhileHolding = 0;
                state(HOLDING);
                level.playSound(null, held.getX(), held.getY(), held.getZ(), VoidHeartSounds.BACKWASH_SEIZE, SoundSource.HOSTILE, 1, 1);
            }
            case HOLDING ->
            {
                // A frame whose wearer starts wading the tide as it falls slips the grip it was caught in
                if (held == null || !prey(held) || !inReach(held, 3) || stateTicks >= HOLD_TICKS || struckWhileHolding >= LET_GO || TideStride.wading(held))
                {
                    sink(level);
                    return;
                }
                face(held.position());
                drag(held);
            }
            case SINKING ->
            {
                if (stateTicks >= SINK_TICKS)
                    discard();
            }
            default ->
            {
            }
        }
    }

    /** Drags whoever it holds toward where it rose and on out to sea, slowed so they can't simply walk off. */
    private void drag(Player player)
    {
        var toward = new Vec3(getX() - player.getX(), 0, getZ() - player.getZ());
        toward = toward.lengthSqr() < 0.25 ? Vec3.ZERO : toward.normalize();
        var pull = toward.scale(1 - SEAWARD).add(seaward.scale(SEAWARD));
        pull = pull.lengthSqr() < 1.0E-4 ? seaward.scale(PULL) : pull.normalize().scale(PULL);
        player.setDeltaMovement(pull.x, Math.min(player.getDeltaMovement().y, 0.05), pull.z);
        player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 10, HELD_SLOW, false, false));
        if (player instanceof ServerPlayer server)
            server.syncVelocity = true;
    }

    private void sink(ServerLevel level)
    {
        held = null;
        state(SINKING);
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.BACKWASH_SINK, SoundSource.HOSTILE, 0.8F, 1);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && state() == HOLDING)
            struckWhileHolding += damage;
        return hurt;
    }

    @Override
    public boolean isPushable()
    {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceSqr)
    {
        return true;
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.BACKWASH;
    }
}
