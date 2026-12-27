package net.voxelindustry.voidheart.common.content.palatine.footman;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.palatine.seneschal.Courts;
import net.voxelindustry.voidheart.common.content.palatine.wreck.DisruptionFields;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.content.palatine.footman.MaskTilt.Kind;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

import static net.voxelindustry.voidheart.common.content.palatine.footman.FootmanBalance.*;

/**
 * A foot soldier of the palatine halls, as tall as a man, a blank pale mask hung before its hood. A company of them stands to attention at its post. Seeing
 * somebody none of them moves but for its mask, which turns on them, cocks itself to one side, holds there too long and springs back in a run of bounces
 * ({@link MaskTilt}); each comes for them once its own hangs straight, and lets be whoever got out of its sight before. One is weak and keeps its distance;
 * together they shut their foe in and strike all at once ({@link FootmanFight}). Slain, its body runs to ink and the mask drops to the floor.
 */
public class Footman extends VoidMonster
{
    public enum Phase
    {
        /** At its post, or on its way back there. */
        POST,
        /** Its mask turned on somebody, itself yet to move. */
        LOOK,
        HUNT;

        private static final Phase[] ALL = values();
    }

    private static final EntityDataAccessor<Byte>    DATA_PHASE   = SynchedEntityData.defineId(Footman.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> DATA_COCK    = SynchedEntityData.defineId(Footman.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_WATCHED = SynchedEntityData.defineId(Footman.class, EntityDataSerializers.INT);

    private static final TargetingConditions SEEN     = TargetingConditions.forCombat().range(NOTICE).selector((seen, level) -> !DisruptionFields.shelters(seen));
    private static final TargetingConditions SHELTERED = TargetingConditions.forCombat().range(NOTICE);
    private static final TargetingConditions FAR_SEEN = TargetingConditions.forCombat().range(GLANCE);
    private static final int    SEEK_TICKS = 5;
    /** One look in this many, one cocks its mask at somebody it can't come to, and how often one finds itself held off. */
    private static final int    HELD_ODDS = 24, OUST_TICKS = 10;
    private static final double AT_POST    = 0.7;
    private static final float  FACE_TURN  = 12;
    /** How soon a mask cocked again goes from where it was to where it is drawn. */
    private static final int    BLEND_TICKS = 4;

    private @Nullable BlockPos post;
    private float              postYaw;

    // The mask, its age counted on either side from when it is cocked
    private MaskTilt.@Nullable Cock cock;
    private int   cockAge;
    private float blendFrom, blendTurn;

    private boolean lost;
    private int     unseen, flinch;
    private boolean raised;

    public Footman(EntityType<? extends Footman> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, DAMAGE, SPEED).add(Attributes.FOLLOW_RANGE, 40);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, (byte) 0);
        builder.define(DATA_COCK, 0);
        builder.define(DATA_WATCHED, -1);
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new HuntGoal());
        goalSelector.addGoal(2, new ReturnGoal());
    }

    /** Stands it at a post it goes back to between fights, facing a way. */
    public void setPost(BlockPos post, float yaw)
    {
        this.post = post.immutable();
        postYaw = yaw;
    }

    public @Nullable BlockPos post()
    {
        return post;
    }

    public Phase phase()
    {
        return Phase.ALL[entityData.get(DATA_PHASE)];
    }

    private void setPhase(Phase phase)
    {
        entityData.set(DATA_PHASE, (byte) phase.ordinal());
    }

    /** Whom its mask is turned on, or null. */
    public @Nullable Entity watched()
    {
        int id = entityData.get(DATA_WATCHED);
        return id < 0 ? null : level().getEntity(id);
    }

    // The mask

    private void cock(Kind kind, @Nullable Entity at)
    {
        entityData.set(DATA_WATCHED, at == null ? -1 : at.getId());
        int seed = MaskTilt.seed(kind, random.nextInt());
        entityData.set(DATA_COCK, seed);
        cock = MaskTilt.of(seed);
        cockAge = 0;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor)
    {
        super.onSyncedDataUpdated(accessor);
        if (!DATA_COCK.equals(accessor) || !level().isClientSide())
            return;
        blendFrom = rolled(1);
        blendTurn = turned(1);
        int seed = entityData.get(DATA_COCK);
        cock = seed == 0 ? null : MaskTilt.of(seed);
        cockAge = 0;
    }

    /** What its mask was last cocked at, still going or hanging straight again, or null. */
    public MaskTilt.@Nullable Cock cock()
    {
        return cock;
    }

    public int cockAge()
    {
        return cockAge;
    }

    /** Whether its mask is still moving. */
    public boolean isCocked()
    {
        return cock != null && cockAge < cock.settled();
    }

    /** How far its mask is rolled, in degrees. */
    public float rolled(float partialTicks)
    {
        return cock == null ? 0 : blend(blendFrom, cock.rolled(cockAge + partialTicks), partialTicks);
    }

    /** How far its mask is turned from straight ahead onto whom it watches, 1 wholly, swinging past straight as the roll does. */
    public float turned(float partialTicks)
    {
        if (cock == null)
            return 0;
        // A blow's mask keeps facing its foe, who is before it
        return blend(blendTurn, cock.kind() == Kind.BLOW || cock.kind() == Kind.LOOSE ? 0 : cock.amount(cockAge + partialTicks), partialTicks);
    }

    private float blend(float from, float to, float partialTicks)
    {
        return Mth.lerp(Math.min(1, (cockAge + partialTicks) / BLEND_TICKS), from, to);
    }

    /** How long its glaive has been going up, or since it came down, by its mask, or -1 while it strikes at nobody. */
    public float blowTime(float partialTicks)
    {
        return cock != null && cock.kind() == Kind.BLOW && cockAge < cock.settled() ? cockAge + partialTicks : -1;
    }

    /** The mask's own noises, heard where it is seen: a creak as it goes over, and a click at each bounce, fainter and higher as they die down. */
    private void soundMask()
    {
        if (cock == null)
            return;
        int bounce = cock.bounce(cockAge);
        if (bounce > 0 && cock.kind() != Kind.BLOW)
            level().playLocalSound(getX(), getEyeY(), getZ(), VoidHeartSounds.FOOTMAN_CLICK, SoundSource.HOSTILE, 0.75F * (float) Math.pow(0.75, bounce - 1), 0.85F + 0.09F * bounce + random.nextFloat() * 0.06F, false);
        if (cockAge == cock.delay() + 1 && (cock.kind() == Kind.LOOK || cock.kind() == Kind.GLANCE))
            level().playLocalSound(getX(), getEyeY(), getZ(), VoidHeartSounds.FOOTMAN_COCK, SoundSource.HOSTILE, 0.6F, 0.9F + random.nextFloat() * 0.2F, false);
    }

    // Seeing, looking and hunting

    @Override
    public void tick()
    {
        super.tick();
        if (!isAlive())
            return;
        cockAge++;
        if (level().isClientSide() && !isDormant())
            soundMask();
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (flinch > 0)
            flinch--;
        // Made by hand, it keeps where it first stands
        if (post == null && onGround())
            setPost(blockPosition(), getYRot());
        if ((tickCount + getId()) % OUST_TICKS == 0)
            keepOut(level);
        // Struck, it is set on whoever did by VoidMonster
        if (getTarget() != null && phase() != Phase.HUNT)
            rouse(level, getTarget());
        switch (phase())
        {
            case POST -> keepPost(level);
            case LOOK -> look(level);
            case HUNT -> hunt(level);
        }
    }

    /** It steps into no disruption field either, though it may step out of one. */
    @Override
    protected boolean keptOutOf(ServerLevel level, Vec3 delta)
    {
        if (super.keptOutOf(level, delta))
            return true;
        // Its weight pulls each step down into the floor that holds it up, which would put one just past a field's edge outside it
        return !DisruptionFields.shelters(this) && (DisruptionFields.holds(level, position().add(delta)) || DisruptionFields.holds(level, position().add(delta.x, 0, delta.z)));
    }

    /** Caught in a disruption field, it runs to ink and rises past the edge, the nearest way out there is ground, its post still where it was. */
    private void keepOut(ServerLevel level)
    {
        var field = DisruptionFields.at(level, position());
        if (field == null)
            return;
        var out = position().subtract(field.middle());
        double start = Math.atan2(out.z, out.x), high = getY() - field.middle().y;
        double across = Math.sqrt(Math.max(1, field.radius() * field.radius() - high * high)) + 1.5;
        for (int n = 0; n < 16; n++)
        {
            double angle = start + (n % 2 == 0 ? n : -n - 1) / 2 * Math.PI / 8;
            double x = field.middle().x + Math.cos(angle) * across, z = field.middle().z + Math.sin(angle) * across;
            for (int up = 2; up >= -2; up--)
            {
                var at = BlockPos.containing(x, getY() + up, z);
                if (!level.isLoaded(at) || !level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP) || !level.getBlockState(at).isAir() || !level.getBlockState(at.above()).isAir()
                        || DisruptionFields.holds(level, Vec3.atBottomCenterOf(at)))
                    continue;
                var stood = post;
                float faced = postYaw;
                riseAt(level, Vec3.atBottomCenterOf(at), (float) Math.toDegrees(Math.atan2(at.getX() + 0.5 - field.middle().x, field.middle().z - at.getZ() - 0.5)), null);
                if (stood != null && !DisruptionFields.holds(level, Vec3.atBottomCenterOf(stood)))
                    setPost(stood, faced);
                return;
            }
        }
    }

    private void keepPost(ServerLevel level)
    {
        if (isAtPost() && getNavigation().isDone())
        {
            float yaw = Mth.approachDegrees(getYRot(), postYaw, FACE_TURN);
            setYRot(yaw);
            yBodyRot = yaw;
            yHeadRot = yaw;
        }
        if (!isCocked() && entityData.get(DATA_WATCHED) >= 0)
            entityData.set(DATA_WATCHED, -1);
        if ((tickCount + getId()) % SEEK_TICKS == 0)
        {
            var seen = level.getNearestPlayer(SEEN, this);
            if (seen != null)
            {
                lookAt(seen);
                return;
            }
            // One in a disruption field it can only look at
            var sheltered = level.getNearestPlayer(SHELTERED, this);
            if (sheltered != null)
            {
                if (!isCocked() && random.nextInt(HELD_ODDS) == 0)
                    cock(Kind.GLANCE, sheltered);
                return;
            }
        }
        // Now and then it looks at somebody it is too far from to mind
        if (!isCocked() && isAtPost() && random.nextInt(GLANCE_ODDS) == 0)
        {
            var far = level.getNearestPlayer(FAR_SEEN, this);
            if (far != null)
                cock(Kind.GLANCE, far);
        }
    }

    /** Turns its mask on somebody, whom it comes for once it hangs straight again. */
    public void lookAt(LivingEntity seen)
    {
        if (phase() != Phase.POST || !isAlive() || isDormant())
            return;
        setPhase(Phase.LOOK);
        getNavigation().stop();
        lost = false;
        unseen = 0;
        cock(Kind.LOOK, seen);
    }

    /** Runs to ink where it stands and rises somewhere else, its post from then on, its mask turning on somebody if it is given them. */
    public void riseAt(ServerLevel level, Vec3 at, float yaw, @Nullable LivingEntity seen)
    {
        letBe();
        ink(level);
        snapTo(at.x, at.y, at.z, yaw, 0);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
        setPost(BlockPos.containing(at), yaw);
        ink(level);
        if (seen != null && seen.level() == level)
            lookAt(seen);
    }

    private void ink(ServerLevel level)
    {
        level.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 0.9, getZ(), 24, 0.2, 0.55, 0.2, 0.02);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.HOSTILE, 1, 0.5F);
    }

    private void look(ServerLevel level)
    {
        getNavigation().stop();
        if (!(watched() instanceof LivingEntity seen) || !mayHunt(seen))
            lost = true;
        else if (getSensing().hasLineOfSight(seen))
            unseen = 0;
        else if (++unseen > LOST_LOOK_TICKS)
            lost = true;
        if (isCocked())
            return;
        if (lost || !(watched() instanceof LivingEntity seen))
        {
            entityData.set(DATA_WATCHED, -1);
            setPhase(Phase.POST);
            return;
        }
        goAfter(level, seen);
    }

    /** Sets it on somebody at once, its mask knocked loose, and the others near with it: nobody of a company stands by while one is struck. */
    public void rouse(ServerLevel level, LivingEntity foe)
    {
        cock(Kind.LOOSE, foe);
        goAfter(level, foe);
    }

    private void goAfter(ServerLevel level, LivingEntity foe)
    {
        setPhase(Phase.HUNT);
        setTarget(foe);
        unseen = 0;
        for (var other : level.getEntitiesOfClass(Footman.class, getBoundingBox().inflate(CALL), other -> other != this && other.phase() == Phase.POST))
            other.lookAt(foe);
    }

    private boolean mayHunt(LivingEntity foe)
    {
        return foe.isAlive() && foe.level() == level() && canAttack(foe) && !(foe instanceof Player player && (player.isCreative() || player.isSpectator()))
                && !DisruptionFields.shelters(foe) && !Courts.holds(level(), foe.position()) && (post == null || foe.distanceToSqr(Vec3.atBottomCenterOf(post)) < LEASH * LEASH);
    }

    private void hunt(ServerLevel level)
    {
        var foe = getTarget();
        if (foe != null && getSensing().hasLineOfSight(foe))
            unseen = 0;
        else
            unseen++;
        if (foe == null || !mayHunt(foe) || unseen > LOST_TICKS)
        {
            letBe();
            return;
        }
        entityData.set(DATA_WATCHED, foe.getId());
        FootmanFight.of(level, foe);
    }

    /** Gives up whoever it hunts or looks at, and goes back to its post. */
    public void letBe()
    {
        setTarget(null);
        raised = false;
        entityData.set(DATA_WATCHED, -1);
        getNavigation().stop();
        setPhase(Phase.POST);
    }

    boolean isHunting(LivingEntity foe)
    {
        return isAlive() && !isDormant() && phase() == Phase.HUNT && getTarget() == foe;
    }

    // Striking, on the beat of its fight

    boolean isReady()
    {
        return flinch == 0 && !raised;
    }

    boolean isRaised()
    {
        return raised;
    }

    boolean reaches(LivingEntity foe, double leeway)
    {
        double across = Math.hypot(foe.getX() - getX(), foe.getZ() - getZ()) - foe.getBbWidth() / 2;
        return across <= REACH + leeway && Math.abs(foe.getRootVehicle().getY() - getY()) <= REACH_UP && getSensing().hasLineOfSight(foe);
    }

    void raise(LivingEntity foe)
    {
        raised = true;
        cock(Kind.BLOW, foe);
    }

    void bringDown()
    {
        raised = false;
    }

    float blow()
    {
        return (float) getAttributeValue(Attributes.ATTACK_DAMAGE);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        // Nothing that shelters where it can't come reaches it either
        if (DisruptionFields.shelters(source.getEntity()) && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY))
            return false;
        boolean hurt = super.hurtServer(level, source, damage);
        // Struck with its glaive up, it is out of the volley
        if (hurt && isAlive() && phase() == Phase.HUNT)
        {
            if (raised)
                cock(Kind.LOOSE, getTarget());
            raised = false;
            flinch = FLINCH_TICKS;
        }
        return hurt;
    }

    // Its end

    @Override
    protected void tickDeath()
    {
        deathTime++;
        if (level() instanceof ServerLevel level)
        {
            if (deathTime < INK_TICKS && deathTime % 2 == 0)
                level.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 1 - 0.8 * deathTime / INK_TICKS, getZ(), 5, 0.16, 0.35, 0.16, 0.015);
            if (deathTime >= DEATH_TICKS && !isRemoved())
                remove(RemovalReason.KILLED);
            return;
        }
        int strikes = MaskFall.strikes(deathTime);
        if (strikes > 0)
            level().playLocalSound(getX(), getY(), getZ(), VoidHeartSounds.FOOTMAN_MASK, SoundSource.HOSTILE, 0.9F * (float) Math.pow(0.6, strikes - 1), 0.9F + 0.12F * strikes, false);
    }

    /** Slain, only its mask is left, which nothing stops at or strikes. */
    @Override
    public boolean isPickable()
    {
        return isAlive() && super.isPickable();
    }

    @Override
    public boolean isPushable()
    {
        return isAlive() && super.isPushable();
    }

    // Its post

    public boolean isAtPost()
    {
        return post == null || distanceToSqr(Vec3.atBottomCenterOf(post)) <= AT_POST * AT_POST;
    }

    @Override
    protected boolean restsUnwatched()
    {
        return super.restsUnwatched() || level().dimension() == VoidPalatine.WORLD_KEY;
    }

    @Override
    protected double restRange()
    {
        return GLANCE + 8;
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.FOOTMAN;
    }

    /** They stand in silence. */
    @Override
    public @Nullable SoundEvent getAmbientSound()
    {
        return phase() == Phase.HUNT ? super.getAmbientSound() : null;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.storeNullable("post", BlockPos.CODEC, post);
        output.putFloat("post_yaw", postYaw);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        post = input.read("post", BlockPos.CODEC).orElse(null);
        postYaw = input.getFloatOr("post_yaw", 0);
    }

    /** Goes where its fight has it stand, and stands fast while its glaive is up. */
    private final class HuntGoal extends Goal
    {
        private static final int    REPATH_TICKS = 6;
        /** How near its place is near enough: a path ends somewhere on its last block. */
        private static final double THERE = 0.9;

        private int repath;

        HuntGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            return phase() == Phase.HUNT && getTarget() != null;
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void start()
        {
            repath = 0;
            setAggressive(true);
        }

        @Override
        public void stop()
        {
            setAggressive(false);
            getNavigation().stop();
        }

        @Override
        public void tick()
        {
            var foe = getTarget();
            if (foe == null || !(level() instanceof ServerLevel level))
                return;
            getLookControl().setLookAt(foe, 30, 30);
            var fight = FootmanFight.of(level, foe);
            var place = fight.place(Footman.this);
            if (raised || place != null && place.distanceToSqr(position()) < THERE * THERE || place == null && reaches(foe, -0.6))
            {
                getNavigation().stop();
                turnTo(foe);
                return;
            }
            if (--repath > 0)
                return;
            repath = REPATH_TICKS;
            boolean came = place != null && getNavigation().moveTo(place.x, place.y, place.z, CHASE);
            if (!came)
                getNavigation().moveTo(foe, CHASE);
        }

        private void turnTo(LivingEntity foe)
        {
            float yaw = (float) Math.toDegrees(Math.atan2(getX() - foe.getX(), foe.getZ() - getZ()));
            setYRot(Mth.approachDegrees(getYRot(), yaw, 20));
            yBodyRot = getYRot();
        }
    }

    /** Back to its post, once it has nobody to hunt. */
    private final class ReturnGoal extends Goal
    {
        private static final int    REPATH_TICKS = 30;
        private static final double LAST_STEPS   = 1.8;

        private int repath;

        ReturnGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            return phase() == Phase.POST && post != null && !isAtPost();
        }

        @Override
        public void start()
        {
            repath = 0;
        }

        @Override
        public void stop()
        {
            getNavigation().stop();
        }

        @Override
        public void tick()
        {
            if (post == null)
                return;
            var to = Vec3.atBottomCenterOf(post);
            // The last of it straight on, as a path ends anywhere on its block or beside it
            if (distanceToSqr(to) < LAST_STEPS * LAST_STEPS)
            {
                getMoveControl().setWantedPosition(to.x, to.y, to.z, RETURN);
                return;
            }
            if (--repath > 0)
                return;
            repath = REPATH_TICKS;
            getNavigation().moveTo(to.x, to.y, to.z, RETURN);
        }
    }
}
