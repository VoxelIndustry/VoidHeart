package net.voxelindustry.voidheart.common.content.voidtemple;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.FloatingEye;
import net.voxelindustry.voidheart.common.content.voidtemple.UndertowBreath.Phase;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;

/**
 * The Void Temple's Undertow: a ring of voidstone shards orbiting a dark core, adrift a little over the floor. It breathes on a slow cycle. Drawing breath, it
 * pulls players, creatures, items and arrows toward it as its shards close over its core; breathing out, it throws everything near it outward and its core
 * stands open. Only then does a blow or an arrow land on it, so a fighter has to take the throw to strike, or shoot as it opens. It hurts only by touch and
 * by its throw. Pulled across phasing masonry, a player falls through where the floor is gone.
 * <p>
 * It flies as the eyes do, steering its velocity, and keeps a few blocks from its foe at the height of their chest.
 */
public class Undertow extends FloatingEye
{
    public static final float WIDTH = 1.3F;
    public static final float HEIGHT = 1.3F;

    private static final EntityDataAccessor<Long> DATA_ORIGIN = SynchedEntityData.defineId(Undertow.class, EntityDataSerializers.LONG);

    public static final int HEALTH = 90;
    private static final double ARMOR = 2;
    /** What touching it does, and its throw to whoever stands right by it. */
    public static final float TOUCH_DAMAGE = 4;
    public static final float THROW_DAMAGE = 5;
    private static final double SPEED = 0.08;
    private static final double FOLLOW_RANGE = 28;
    private static final int EXPERIENCE = 25;
    /** How far from its foe it likes to hang, and how high over the floor. */
    private static final double HOLD_DISTANCE = 3.5;
    public static final double HOVER = 1.0;
    private static final int FLOOR_SCAN = 8;
    private static final int FLOOR_CHECK_TICKS = 10;
    private static final double TURN_RATE = 0.08;
    private static final double RISE_RATE = 0.06;
    private static final double WALL_REACH = 0.8;
    /** Its breath is heard far down the halls. */
    private static final float BREATH_VOLUME = 2.5F;
    private static final int THROW_RING_MOTES = 28;
    private static final double THROW_RING_SPEED = 0.7;

    private boolean originSet;
    /** Its phase on the server's last tick, so each turn of its breath is taken once. */
    private Phase lastPhase;
    private double floorY = Double.NaN;

    public Undertow(EntityType<? extends Undertow> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return eyeAttributes(HEALTH, TOUCH_DAMAGE, SPEED)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, FOLLOW_RANGE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_ORIGIN, 0L);
    }

    @Override
    protected void registerGoals()
    {
        addPlayerTarget(true);
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.UNDERTOW;
    }

    // Breath --------------------------------------------------------------------------------------------------------------

    /** How far into its breath it is, by the level's clock. */
    public int breath()
    {
        return (int) Math.floorMod(level().getGameTime() - entityData.get(DATA_ORIGIN), (long) UndertowBreath.PERIOD);
    }

    /** Sets how far into its breath it is, for commands and tests. */
    public void setBreath(int tick)
    {
        entityData.set(DATA_ORIGIN, level().getGameTime() - Math.floorMod(tick, UndertowBreath.PERIOD));
        originSet = true;
    }

    public Phase phase()
    {
        return UndertowBreath.phaseAt(breath());
    }

    public boolean coreOpen()
    {
        return UndertowBreath.open(breath());
    }

    /** The middle of its core, what it pulls toward and throws from. */
    public Vec3 core()
    {
        return getBoundingBox().getCenter();
    }

    @Override
    public void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putInt("Breath", breath());
    }

    @Override
    public void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        input.getInt("Breath").ifPresent(this::setBreath);
    }

    // Blows ---------------------------------------------------------------------------------------------------------------

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || isInvulnerableTo(level, source))
            return super.hurtServer(level, source, amount);
        // Its shards turn every blow and arrow aside until it breathes out; the temple's own dangers reach it whenever
        if ((source.getEntity() != null || source.getDirectEntity() != null) && !coreOpen())
        {
            playSound(VoidHeartSounds.UNDERTOW_DEFLECT, 1, 0.9F + random.nextFloat() * 0.25F);
            var at = source.getSourcePosition() != null ? core().lerp(source.getSourcePosition(), 0.3) : core();
            level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 6, 0.2, 0.2, 0.2, 0.1);
            return false;
        }
        return super.hurtServer(level, source, amount);
    }

    // Ticking -------------------------------------------------------------------------------------------------------------

    @Override
    public void aiStep()
    {
        super.aiStep();
        int tick = breath();
        var phase = UndertowBreath.phaseAt(tick);
        if (phase == Phase.IN)
            pull();
        if (level().isClientSide())
            effects(tick, phase);
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (!originSet)
            setBreath(random.nextInt(UndertowBreath.PERIOD));

        // Each breath's turn is taken as its phase changes, so one set by hand or missed by a skipped tick still sounds and throws
        var phase = UndertowBreath.phaseAt(breath());
        if (phase != lastPhase)
        {
            if (phase == Phase.IN)
                playSound(VoidHeartSounds.UNDERTOW_INHALE, BREATH_VOLUME, 0.9F + random.nextFloat() * 0.15F);
            else if (phase == Phase.OUT && lastPhase == Phase.IN)
                exhale(level);
            lastPhase = phase;
        }
        if (phase != Phase.OUT)
            touch(level);

        var target = getTarget();
        if (target != null && !stillHunted(target))
        {
            setTarget(null);
            target = null;
        }
        drift(target, phase);
    }

    /**
     * Its pull: everything within reach drawn toward its core, a player by their own client and the rest by the server, and arrows in flight bent
     * toward it.
     */
    private void pull()
    {
        var core = core();
        var reach = new AABB(core, core).inflate(UndertowBreath.PULL_REACH);
        for (var entity : level().getEntities(this, reach, this::pulls))
        {
            var offset = entity.getBoundingBox().getCenter().subtract(core);
            if (entity instanceof Projectile)
                entity.setDeltaMovement(UndertowBreath.curved(entity.getDeltaMovement(), offset.reverse()));
            else
                entity.setDeltaMovement(UndertowBreath.pulled(entity.getDeltaMovement(), offset, entity.isShiftKeyDown()));
            if (!(entity instanceof Projectile))
                entity.resetFallDistance();
        }
    }

    private boolean pulls(Entity entity)
    {
        if (entity.isSpectator() || entity.isPassenger() || entity.noPhysics || entity instanceof Undertow)
            return false;
        if (entity instanceof Player player)
            return level().isClientSide() && player.isLocalInstanceAuthoritative() && !player.getAbilities().flying;
        if (level().isClientSide())
            return false;
        if (entity instanceof Projectile projectile)
            return !projectile.onGround() && projectile.getDeltaMovement().lengthSqr() > 0.01;
        return entity instanceof LivingEntity || entity instanceof ItemEntity;
    }

    /** Its throw: everything near it flung outward, and whoever stood right by it struck. */
    private void exhale(ServerLevel level)
    {
        var core = core();
        playSound(VoidHeartSounds.UNDERTOW_EXHALE, BREATH_VOLUME, 0.85F + random.nextFloat() * 0.15F);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, core.x, core.y, core.z, 40, 0.5, 0.4, 0.5, 0.25);
        // A ring of motes flung flat across the floor, the way the throw goes
        for (int i = 0; i < THROW_RING_MOTES; i++)
        {
            double angle = i * Math.PI * 2 / THROW_RING_MOTES;
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, core.x, core.y - 0.3, core.z, 0, Math.cos(angle), 0.05, Math.sin(angle), THROW_RING_SPEED);
        }
        var reach = new AABB(core, core).inflate(UndertowBreath.THROW_REACH);
        for (var entity : level.getEntities(this, reach, this::thrown))
        {
            var offset = entity.position().add(0, entity.getBbHeight() / 2, 0).subtract(core);
            if (offset.length() >= UndertowBreath.THROW_REACH)
                continue;
            if (entity instanceof LivingEntity living && (living instanceof Player || living == getTarget()) && offset.length() <= UndertowBreath.THROW_HURT_REACH)
                living.hurtServer(level, damageSources().mobAttack(this), THROW_DAMAGE);
            entity.setDeltaMovement(UndertowBreath.thrown(entity.getDeltaMovement(), offset, entity.isShiftKeyDown(), getLookAngle()));
            entity.needsSync = true;
            entity.resetFallDistance();
        }
    }

    private boolean thrown(Entity entity)
    {
        if (entity.isSpectator() || entity.isPassenger() || entity.noPhysics || entity instanceof Undertow || entity instanceof Projectile)
            return false;
        if (entity instanceof Player player)
            return !player.getAbilities().flying;
        return entity instanceof LivingEntity || entity instanceof ItemEntity;
    }

    /** Whoever touches its shards while they turn is cut by them. */
    private void touch(ServerLevel level)
    {
        var target = getTarget();
        for (var touched : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.15), living -> (living instanceof Player || living == target) && canAttack(living)))
            doHurtTarget(level, touched);
    }

    /**
     * Drifts toward a spot a few blocks short of its foe at the height of their chest, holding still while it draws breath, and otherwise hangs where it
     * is, a little over the floor.
     */
    private void drift(LivingEntity target, Phase phase)
    {
        if ((tickCount + getId()) % FLOOR_CHECK_TICKS == 0 || Double.isNaN(floorY))
            floorY = floorUnder();

        Vec3 wanted = Vec3.ZERO;
        if (target != null && phase != Phase.IN)
        {
            faceTarget(target);
            var toward = position().subtract(target.position());
            var across = new Vec3(toward.x, 0, toward.z);
            var spot = across.lengthSqr() < 1e-4 ? position() : target.position().add(across.normalize().scale(HOLD_DISTANCE));
            if (spot.distanceToSqr(position()) > 0.25)
                wanted = headingTo(target, spot).scale(flightSpeed());
        }
        else if (target != null)
            faceTarget(target);

        double height = Double.isNaN(floorY) ? 0 : floorY + HOVER - getY();
        double rise = Math.clamp(height * 0.15, -RISE_RATE, RISE_RATE);
        wanted = new Vec3(wanted.x, rise, wanted.z).add(wallPush(WALL_REACH).scale(flightSpeed()));
        steer(wanted, TURN_RATE);
    }

    /** The top of the floor under it, or NaN when there is none within reach. */
    private double floorUnder()
    {
        var pos = BlockPos.containing(getX(), getY() + 0.5, getZ()).mutable();
        for (int down = 0; down < FLOOR_SCAN; down++)
        {
            pos.move(0, -1, 0);
            var shape = level().getBlockState(pos).getCollisionShape(level(), pos);
            if (!shape.isEmpty())
                return pos.getY() + shape.max(Direction.Axis.Y);
        }
        return Double.NaN;
    }

    private void effects(int tick, Phase phase)
    {
        var core = core();
        if (phase == Phase.IN && random.nextInt(2) == 0)
        {
            // Portal motes start where their motion points and close on where they are set: drawn in from all around
            for (int i = 0; i < 2; i++)
                level().addParticle(ParticleTypes.PORTAL, core.x, core.y, core.z, (random.nextDouble() - 0.5) * 6, (random.nextDouble() - 0.5) * 3,
                        (random.nextDouble() - 0.5) * 6);
        }
        else if (phase == Phase.OUT && UndertowBreath.progress(tick) < 0.6F && random.nextInt(2) == 0)
            level().addParticle(ParticleTypes.REVERSE_PORTAL, core.x, core.y, core.z, (random.nextDouble() - 0.5) * 0.2, (random.nextDouble() - 0.5) * 0.2,
                    (random.nextDouble() - 0.5) * 0.2);
        else if (random.nextInt(12) == 0)
            level().addParticle(ParticleTypes.PORTAL, core.x, core.y, core.z, (random.nextDouble() - 0.5), (random.nextDouble() - 0.5),
                    (random.nextDouble() - 0.5));
    }

    @Override
    public boolean isPushable()
    {
        return false;
    }
}
