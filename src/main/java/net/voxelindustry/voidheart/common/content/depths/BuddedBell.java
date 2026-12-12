package net.voxelindustry.voidheart.common.content.depths;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.rune.RuneAct;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A bell of the Colony budded from a staff by the Colony Bell litany. It drifts by its caster for a while and steers over the foes near them that move or
 * fight, its threads stinging what is under them with the litany's own harm. It is its caster's, so their runes and allies leave it be, and it is never
 * saved: a bell outlives no restart.
 */
public class BuddedBell extends ColonyBell implements OwnableEntity
{
    /** Ticks it lasts, and over how many of its last it fades and lets its threads go. */
    public static final int    LIFE          = 300;
    public static final int    FADE          = 20;
    /** How far from its caster it looks for foes, how high over the floor it hangs, and how fast it drifts. */
    public static final double FOE_REACH     = 10;
    public static final double HOVER         = 3.2;
    public static final double SPEED         = 0.14;
    public static final double TURN          = 0.15;
    /** Where it waits by its caster when it has no foe: to their side and over their head. */
    public static final double BESIDE        = 1.6;
    public static final double OVER          = 2.4;
    public static final int    STING_EVERY   = 10;
    public static final float  STING_DAMAGE  = 2;
    public static final int    POISON_TICKS  = 60;
    public static final int    SLOW_TICKS    = 40;
    /** How lately a creature must have moved, struck or been struck to be heard. */
    private static final int   HEARD_WITHIN  = 40;
    private static final int   THREADS_EVERY = 10;

    /** Each caster's one bell; budding another makes this one fade, however far off it is. */
    private static final Map<UUID, BuddedBell> BUDDED = new ConcurrentHashMap<>();

    private @Nullable EntityReference<LivingEntity> caster;
    private @Nullable RuneAct                       act;
    private Vec3                                    drift = Vec3.ZERO;

    public BuddedBell(EntityType<? extends BuddedBell> type, Level level)
    {
        super(type, level);
        xpReward = 0;
    }

    /** Buds a bell for a caster at the staff's head, its stings the litany's. */
    public static BuddedBell bud(ServerLevel level, Player caster, RuneAct act, Vec3 at)
    {
        var bell = new BuddedBell(VoidHeartEntities.BUDDED_BELL, level);
        bell.caster = EntityReference.of(caster);
        bell.act = act;
        bell.snapTo(at.x, at.y, at.z, caster.getYRot(), 0);
        var old = BUDDED.put(caster.getUUID(), bell);
        if (old != null && !old.isRemoved())
            old.discard();
        level.addFreshEntity(bell);
        return bell;
    }

    /** Forgets every caster's bell, as the server stops. */
    public static void forgetAll()
    {
        BUDDED.clear();
    }

    @Override
    protected void registerGoals()
    {
    }

    @Override
    public @Nullable EntityReference<LivingEntity> getOwnerReference()
    {
        return caster;
    }

    /** Whether it is this player's. */
    public boolean buddedBy(Player player)
    {
        return caster != null && caster.getUUID().equals(player.getUUID());
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        var owner = getOwner();
        if (act == null || owner == null || !owner.isAlive() || owner.level() != level || tickCount >= LIFE || BUDDED.get(owner.getUUID()) != this)
        {
            fade(level);
            return;
        }
        if ((tickCount + getId()) % THREADS_EVERY == 0)
        {
            double floor = floorUnder();
            double clear = Double.isNaN(floor) ? ColonyChain.THREAD_LENGTH + 1 : getY() - floor;
            float length = (float) ColonyChain.threadLength(clear);
            int left = LIFE - tickCount;
            setThreads(left < FADE ? length * left / FADE : length);
        }
        var foe = heardFoe(level, owner);
        Vec3 wanted;
        if (foe != null)
        {
            double floor = floorUnder();
            double y = Double.isNaN(floor) ? foe.getY() + HOVER : floor + HOVER;
            wanted = new Vec3(foe.getX(), Math.max(y, foe.getY() + foe.getBbHeight() + 0.5), foe.getZ());
        }
        else
        {
            var look = owner.getLookAngle();
            var side = new Vec3(-look.z, 0, look.x).normalize();
            wanted = owner.position().add(side.scale(BESIDE)).add(0, owner.getBbHeight() + OVER - 1, 0);
        }
        var toward = wanted.subtract(position());
        var step = toward.length() > SPEED ? toward.normalize().scale(SPEED) : toward;
        drift = drift.lerp(step, TURN);
        setDeltaMovement(drift);
        if (drift.horizontalDistanceSqr() > 1.0E-5)
            faceAlong(new Vec3(drift.x, 0, drift.z));
        if ((tickCount + getId()) % STING_EVERY == 0)
            sting(level, act, owner);
    }

    /** The nearest foe by its caster that is making itself heard: moving, fighting, or hurt of late. */
    private @Nullable LivingEntity heardFoe(ServerLevel level, LivingEntity owner)
    {
        LivingEntity best = null;
        double nearest = Double.MAX_VALUE;
        for (var living : level.getEntitiesOfClass(LivingEntity.class, owner.getBoundingBox().inflate(FOE_REACH), act::foe))
        {
            if (living instanceof ColonyBell || !heard(living))
                continue;
            double distance = living.distanceToSqr(this);
            if (distance < nearest)
            {
                nearest = distance;
                best = living;
            }
        }
        return best;
    }

    private boolean heard(LivingEntity living)
    {
        boolean moving = living.getDeltaMovement().horizontalDistanceSqr() > 1.0E-4 && !living.isShiftKeyDown();
        boolean fighting = living.tickCount - living.getLastHurtByMobTimestamp() < HEARD_WITHIN
                           || living.tickCount - living.getLastHurtMobTimestamp() < HEARD_WITHIN;
        return moving || fighting;
    }

    private void sting(ServerLevel level, RuneAct act, LivingEntity owner)
    {
        double length = threadLength();
        if (length <= 0)
            return;
        var curtain = ColonyChain.threads(new Vec3(getX(), getY() + 0.1, getZ()), length + 0.1);
        for (var caught : level.getEntitiesOfClass(LivingEntity.class, curtain, living -> living != owner && !(living instanceof ColonyBell) && act.reaches(living)))
        {
            if (act.lands(caught, this, STING_DAMAGE))
                playSound(VoidHeartSounds.COLONY_STING, 0.6F, 1.1F + random.nextFloat() * 0.3F);
            act.afflict(caught, new MobEffectInstance(MobEffects.POISON, POISON_TICKS));
            act.afflict(caught, new MobEffectInstance(MobEffects.SLOWNESS, SLOW_TICKS, 0));
        }
    }

    /** Its time is up, or its caster gone: it clouds over and is gone, its threads let go. */
    private void fade(ServerLevel level)
    {
        level.sendParticles(ParticleTypes.GLOW, getX(), getY() + 0.3, getZ(), 12, 0.25, 0.2, 0.25, 0.01);
        level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.3, getZ(), 6, 0.2, 0.15, 0.2, 0.01);
        playSound(VoidHeartSounds.COLONY_LONE, 0.6F, 1.3F);
        discard();
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source)
    {
        // Its own caster's and their allies' blows and runes pass it by
        var by = source.getEntity();
        boolean spared = caster != null && by != null
                         && (caster.getUUID().equals(by.getUUID()) || act != null && by instanceof LivingEntity living && act.allied(living));
        return spared || super.isInvulnerableTo(level, source);
    }

    @Override
    protected boolean restsUnwatched()
    {
        // It must keep counting down to its end, with or without anyone near
        return false;
    }

    @Override
    public void onRemoval(RemovalReason reason)
    {
        super.onRemoval(reason);
        if (caster != null)
            BUDDED.remove(caster.getUUID(), this);
    }

    @Override
    public long loneTicks()
    {
        return -1;
    }

    @Override
    public boolean isLastOfColony()
    {
        return false;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer)
    {
    }

    @Override
    public boolean shouldDropExperience()
    {
        return false;
    }

    @Override
    public boolean shouldBeSaved()
    {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceSqr)
    {
        return false;
    }

    @Override
    public void addAdditionalSaveData(ValueOutput output)
    {
    }

    @Override
    public void readAdditionalSaveData(ValueInput input)
    {
    }
}
