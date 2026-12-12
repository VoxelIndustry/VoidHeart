package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.armor.InertialAnchor;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

/**
 * A tentacle risen from a breach's pool of bile, rooted where it rose. It sways there until something living that isn't of the void comes within its
 * reach, then rears, lashes out, wraps round it and drags it into the pool, holding it under until it dies there, the hold gives, or the tentacle is
 * cut down. Blows land on it wherever it is; cut down, it sinks back, and the breach grows another after a while.
 * <p>
 * Over the sea, one also roots in the water beside each rib's tether under the raft: it grabs only swimmers, never anyone in a boat, and holds them
 * under. Its pool is then {@code -1 - rib}, which is how its breach keeps its regrowth apart from the pools'.
 */
public class BileTentacle extends Entity
{
    public enum Mood
    {
        SWAYING,
        REARING,
        LASHING,
        HOLDING,
        SINKING
    }

    private static final EntityDataAccessor<Integer> DATA_MOOD   = SynchedEntityData.defineId(BileTentacle.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_VICTIM = SynchedEntityData.defineId(BileTentacle.class, EntityDataSerializers.INT);

    public static final  int SINK_TICKS  = 16;
    private static final int LOOK_TICKS  = 5;

    private float health = InvasionBalance.BILE_TENTACLE_HEALTH;
    private int   moodTicks;
    private int   rest;
    private long  node;
    // Which breach of its node it rose for, so one broken again after a reset doesn't keep it
    private long  instance = Breach.ANY_BREAK;
    private int   pool;

    /** Client only: its own tick when it last saw the mood change, so its motion starts when it sees it */
    public int moodSeenAt;

    public BileTentacle(EntityType<? extends BileTentacle> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /**
     * A tentacle rising beside a rib's tether, rooted in the water at a spot.
     */
    public static BileTentacle riseAtTether(ServerLevel level, BlockPos water, Breach breach, int rib)
    {
        var tentacle = new BileTentacle(InvasionContent.BILE_TENTACLE, level);
        tentacle.setPos(water.getX() + 0.5, water.getY() + 0.2, water.getZ() + 0.5);
        tentacle.node = breach.node();
        tentacle.instance = breach.instance();
        tentacle.pool = tetherPool(rib);
        level.addFreshEntity(tentacle);
        level.sendParticles(ParticleTypes.BUBBLE, water.getX() + 0.5, water.getY() + 0.8, water.getZ() + 0.5, 20, 0.3, 0.4, 0.3, 0.1);
        level.playSound(null, water, SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, SoundSource.HOSTILE, 0.8F, 0.6F);
        return tentacle;
    }

    /**
     * The pool a rib's tether tentacle counts as.
     */
    public static int tetherPool(int rib)
    {
        return -1 - rib;
    }

    /**
     * Whether it rose beside a tether rather than in a pool.
     */
    public boolean isTether()
    {
        return pool < 0;
    }

    /**
     * Whether its root still stands in what it rose from: acid for a pool's, water beside a tether for a tether's.
     */
    private boolean rooted(ServerLevel level)
    {
        var root = blockPosition();
        if (!isTether())
            return level.getBlockState(root).is(InvasionContent.BREACH_ACID);
        if (!BreachTethers.isWater(level.getBlockState(root)))
            return false;
        for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL)
            if (level.getBlockState(root.relative(side)).is(InvasionContent.RIB_SINEW))
                return true;
        return false;
    }

    /**
     * A tentacle rising in a breach's pool, rooted in the acid at a spot.
     */
    public static BileTentacle rise(ServerLevel level, BlockPos acid, Breach breach, int pool)
    {
        var tentacle = new BileTentacle(InvasionContent.BILE_TENTACLE, level);
        tentacle.setPos(acid.getX() + 0.5, acid.getY() + 0.7, acid.getZ() + 0.5);
        tentacle.node = breach.node();
        tentacle.instance = breach.instance();
        tentacle.pool = pool;
        level.addFreshEntity(tentacle);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, InvasionContent.BREACH_ACID.defaultBlockState()), acid.getX() + 0.5,
                acid.getY() + 0.9, acid.getZ() + 0.5, 20, 0.3, 0.1, 0.3, 0.1);
        level.playSound(null, acid, SoundEvents.BUCKET_EMPTY_LAVA, SoundSource.HOSTILE, 0.8F, 0.6F);
        return tentacle;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_MOOD, Mood.SWAYING.ordinal());
        builder.define(DATA_VICTIM, -1);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> data)
    {
        super.onSyncedDataUpdated(data);
        if (DATA_MOOD.equals(data))
            moodSeenAt = tickCount;
    }

    public Mood mood()
    {
        return Mood.values()[Math.clamp(entityData.get(DATA_MOOD), 0, Mood.values().length - 1)];
    }

    public @Nullable LivingEntity victim()
    {
        return level().getEntity(entityData.get(DATA_VICTIM)) instanceof LivingEntity living ? living : null;
    }

    public long node()
    {
        return node;
    }

    /**
     * Whether it still belongs to a breach: the one it rose for, and not another of its node broken again since.
     */
    public boolean heldBy(@Nullable Breach breach)
    {
        return breach != null && breach.node() == node && Breach.holds(breach, instance);
    }

    public int pool()
    {
        return pool;
    }

    private void setMood(Mood mood)
    {
        entityData.set(DATA_MOOD, mood.ordinal());
        moodTicks = 0;
    }

    @Override
    public void tick()
    {
        super.tick();
        if (!(level() instanceof ServerLevel level))
            return;
        moodTicks++;
        // Gone dry under it, or its breach closed, it has nothing to stand in
        if (mood() != Mood.SINKING && (!rooted(level) || !heldBy(BreachState.get(level).breach(node))))
        {
            sink(level);
            return;
        }
        switch (mood())
        {
            case SWAYING ->
            {
                if (rest > 0)
                    rest--;
                else if (moodTicks % LOOK_TICKS == 0)
                {
                    var prey = findPrey(level);
                    if (prey != null)
                    {
                        entityData.set(DATA_VICTIM, prey.getId());
                        setMood(Mood.REARING);
                        level.playSound(null, blockPosition(), SoundEvents.SLIME_ATTACK, SoundSource.HOSTILE, 1.2F, 0.5F);
                    }
                }
            }
            case REARING ->
            {
                if (moodTicks >= InvasionBalance.BILE_TENTACLE_REAR)
                    setMood(Mood.LASHING);
            }
            case LASHING ->
            {
                if (moodTicks < InvasionBalance.BILE_TENTACLE_LASH)
                    break;
                var victim = victim();
                // One beside a tether holds only a swimmer, as it is when the lash lands
                if (victim != null && victim.isAlive() && withinReach(victim, 1) && (!isTether() || victim.isInWater() && !victim.isPassenger()))
                {
                    setMood(Mood.HOLDING);
                    level.playSound(null, blockPosition(), VoidHeartSounds.TENTACLE_WRAP, SoundSource.HOSTILE, 1.2F, 0.7F);
                }
                else
                    letGo();
            }
            case HOLDING -> hold(level);
            case SINKING ->
            {
                if (moodTicks >= SINK_TICKS)
                    discard();
            }
        }
    }

    /**
     * The nearest living thing in reach that isn't of the void, isn't held already, and is no player in creative or looking on.
     */
    private @Nullable LivingEntity findPrey(ServerLevel level)
    {
        double reach = InvasionBalance.BILE_TENTACLE_REACH;
        var box = new AABB(getX() - reach, getY() - InvasionBalance.BILE_TENTACLE_BELOW, getZ() - reach, getX() + reach,
                getY() + InvasionBalance.BILE_TENTACLE_ABOVE, getZ() + reach);
        LivingEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (var living : level.getEntitiesOfClass(LivingEntity.class, box, this::mayGrab))
        {
            double distance = horizontalDistanceSqr(living);
            if (distance <= reach * reach && distance < bestDistance)
            {
                best = living;
                bestDistance = distance;
            }
        }
        return best;
    }

    private boolean mayGrab(LivingEntity living)
    {
        if (!living.isAlive() || BreachPustuleBlock.ofTheVoid(living) || living instanceof Player player && (player.isCreative() || player.isSpectator()))
            return false;
        // One beside a tether takes only swimmers, never anyone in a boat
        if (isTether() && (!living.isInWater() || living.isPassenger()))
            return false;
        for (var other : level().getEntitiesOfClass(BileTentacle.class, living.getBoundingBox().inflate(8)))
            if (other != this && other.victim() == living)
                return false;
        return true;
    }

    private boolean withinReach(LivingEntity living, double margin)
    {
        double reach = InvasionBalance.BILE_TENTACLE_REACH + margin;
        return horizontalDistanceSqr(living) <= reach * reach && living.getY() > getY() - InvasionBalance.BILE_TENTACLE_BELOW - margin
                && living.getY() < getY() + InvasionBalance.BILE_TENTACLE_ABOVE + margin;
    }

    private double horizontalDistanceSqr(Entity other)
    {
        double dx = other.getX() - getX(), dz = other.getZ() - getZ();
        return dx * dx + dz * dz;
    }

    /**
     * Drags its victim to its root and down into the acid, holding it under, until it dies, slips too far, or the hold gives.
     */
    private void hold(ServerLevel level)
    {
        var victim = victim();
        if (victim == null || !victim.isAlive() || moodTicks > InvasionBalance.BILE_TENTACLE_HOLD || !withinReach(victim, 3) || isTether() && (victim.isPassenger() || !victim.isInWater())
                || victim instanceof Player player && (player.isCreative() || player.isSpectator()))
        {
            letGo();
            return;
        }
        if (InertialAnchor.holds(victim))
            return;
        // Across to the root first, then down under the surface
        var root = new Vec3(getX(), getY() - 0.9, getZ());
        var toward = root.subtract(victim.position());
        double across = Math.sqrt(toward.x * toward.x + toward.z * toward.z);
        double pull = InvasionBalance.BILE_TENTACLE_PULL;
        var flat = across < 1.0E-4 ? Vec3.ZERO : new Vec3(toward.x / across, 0, toward.z / across).scale(Math.min(pull, across));
        double down = across < 0.8 ? Math.max(-pull, Math.min(0, toward.y)) : Math.min(0.05, victim.getDeltaMovement().y);
        victim.setDeltaMovement(flat.x, down, flat.z);
        victim.fallDistance = 0;
        if (victim instanceof ServerPlayer player)
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
        else
            victim.needsSync = true;
        if (moodTicks % 10 == 0)
            level.sendParticles(ParticleTypes.BUBBLE_POP, victim.getX(), getY() + 0.2, victim.getZ(), 6, 0.3, 0.1, 0.3, 0.02);
    }

    private void letGo()
    {
        entityData.set(DATA_VICTIM, -1);
        setMood(Mood.SWAYING);
        rest = InvasionBalance.BILE_TENTACLE_REST;
    }

    private void sink(ServerLevel level)
    {
        entityData.set(DATA_VICTIM, -1);
        setMood(Mood.SINKING);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, InvasionContent.BREACH_FLESH.defaultBlockState()), getX(), getY() + 0.5, getZ(),
                20, 0.3, 0.5, 0.3, 0.1);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        if (isRemoved() || mood() == Mood.SINKING || source.getEntity() != null && BreachPustuleBlock.ofTheVoid(source.getEntity()))
            return false;
        health -= damage;
        level.playSound(null, blockPosition(), VoidHeartSounds.TENTACLE_HURT, SoundSource.HOSTILE, 1, 0.8F + random.nextFloat() * 0.2F);
        if (health <= 0)
        {
            level.playSound(null, blockPosition(), VoidHeartSounds.TENTACLE_SEVER, SoundSource.HOSTILE, 1.4F, 0.7F);
            var breach = BreachState.get(level).breach(node);
            if (heldBy(breach))
            {
                breach.tentacleCut(pool, level.getGameTime());
                BreachState.get(level).changed();
            }
            sink(level);
        }
        return true;
    }

    @Override
    public boolean isPickable()
    {
        return !isRemoved() && mood() != Mood.SINKING;
    }

    @Override
    public boolean isAttackable()
    {
        return true;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        float saved = input.getFloatOr("Health", InvasionBalance.BILE_TENTACLE_HEALTH);
        health = Float.isFinite(saved) ? saved : InvasionBalance.BILE_TENTACLE_HEALTH;
        node = input.getLongOr("Node", 0);
        instance = input.getLongOr("Instance", Breach.ANY_BREAK);
        pool = input.getIntOr("Pool", 0);
        // Saved while it sank, it goes on sinking rather than standing again
        if (health <= 0)
            setMood(Mood.SINKING);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        output.putFloat("Health", health);
        output.putLong("Node", node);
        if (instance != Breach.ANY_BREAK)
            output.putLong("Instance", instance);
        output.putInt("Pool", pool);
    }
}
