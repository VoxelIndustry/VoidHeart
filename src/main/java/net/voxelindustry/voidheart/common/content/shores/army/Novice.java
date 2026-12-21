package net.voxelindustry.voidheart.common.content.shores.army;

import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.world.shores.ShoresArmy;
import net.voxelindustry.voidheart.common.world.shores.ShoresMarch;
import net.voxelindustry.voidheart.common.world.shores.ShoresMuster;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/**
 * A pilgrim in the making: small, under a tall empty hood and a pale robe over nothing, black blood running from it. It never strikes. From behind the army
 * it bleeds black blood into whichever of the army near is worst hurt, mending it ({@link MendGoal}), and lays runes under whoever it fights, which erupt
 * a moment later ({@link NoviceRune}). Anyone coming close, it backs away from. One posted before a kiln's mouth stokes it while its crucible stands,
 * heaving black blood into the fire, which flares out of the mouth at each heave.
 */
public class Novice extends ArmyMob
{
    private static final EntityDataAccessor<Byte> DATA_ACT = SynchedEntityData.defineId(Novice.class, EntityDataSerializers.BYTE);

    public static final byte IDLE = 0, MENDING = 1, CASTING = 2, STOKING = 3;
    /** How long one heave of stoking takes, and how far into it the fire flares out of the mouth. */
    public static final int STOKE_EVERY = 36;
    public static final int STOKE_FLARE = 22;

    private static final int    EXPERIENCE = 12;
    private static final double HEALTH     = 30;
    private static final double DAMAGE     = 2;
    private static final double SPEED      = 0.27;
    private static final double ARMOR      = 2;

    /** How near the one it mends must stand, how hurt, how long it bleeds into it, how much each draught mends, and how long it rests after. */
    public static final double MEND_REACH  = 12;
    public static final float  MEND_BELOW  = 0.8F;
    public static final int    MEND_TICKS  = 40;
    private static final int   MEND_EVERY  = 8;
    public static final float  MEND_DRAUGHT = 4;
    public static final int    MEND_REST   = 8 * 20;
    /** How near whoever it fights must stand for a rune, how long it raises its hands before laying it, and how long it rests after. */
    public static final double RUNE_REACH  = 16;
    private static final int   RUNE_RAISE  = 12;
    public static final int    RUNE_REST   = 5 * 20;
    /** How near someone may come before it backs away, and how far it goes. */
    private static final double KEEP_AWAY  = 6;
    private static final int    BACK_AWAY  = 8;
    private static final double BACK_SPEED = 1.2;

    private static final int BLOOD      = 0x1A0E10;
    private static final int BLOOD_DOTS = 6;

    private long lastMend = Long.MIN_VALUE / 2;
    private long lastRune = Long.MIN_VALUE / 2;

    public Novice(EntityType<? extends Novice> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, DAMAGE, SPEED).add(Attributes.ARMOR, ARMOR);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_ACT, IDLE);
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(0, new FloatGoal(this));
        addArmyGoals(1, 4);
        goalSelector.addGoal(2, new KeepAwayGoal());
        goalSelector.addGoal(3, new MendGoal());
        goalSelector.addGoal(3, new RuneGoal());
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10));
        addPlayerTarget(true);
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        boolean stoking = chore() == Chore.STOKE && isAtPost() && getNavigation().isDone() && kilnStands(level);
        byte act = act();
        if (stoking && act == IDLE)
            act(STOKING);
        else if (!stoking && act == STOKING)
            act(IDLE);
    }

    /** Whether the crucible of the kiln it stokes still stands on its hearth. */
    private boolean kilnStands(ServerLevel level)
    {
        var post = post();
        if (post == null)
            return false;
        var hearth = post.relative(Direction.fromYRot(postYaw()), ShoresArmy.STOKER_BEFORE + ShoresMuster.KILN_MOUTH);
        return level.getBlockState(hearth).getBlock() instanceof KilnCrucibleBlock;
    }

    @Override
    public void tick()
    {
        super.tick();
        // Stoking, the fire flares out of the kiln's mouth at each heave
        if (!level().isClientSide() || act() != STOKING || tickCount % STOKE_EVERY != STOKE_FLARE)
            return;
        double radians = Math.toRadians(getYRot());
        double[] ahead = { -Math.sin(radians), Math.cos(radians) };
        for (int each = 0; each < 6; each++)
        {
            double out = 1.6 + random.nextDouble() * 0.8;
            level().addParticle(each < 4 ? ParticleTypes.FLAME : ParticleTypes.LARGE_SMOKE, getX() + ahead[0] * out + (random.nextDouble() - 0.5) * 0.6,
                    getY() + 0.6 + random.nextDouble() * 0.9, getZ() + ahead[1] * out + (random.nextDouble() - 0.5) * 0.6, -ahead[0] * 0.04,
                    0.03 + random.nextDouble() * 0.03, -ahead[1] * 0.04);
        }
        level().addParticle(ParticleTypes.GLOW, getX() + ahead[0] * 2.2, getY() + 1.2, getZ() + ahead[1] * 2.2, 0, 0.05, 0);
    }

    /** What it is doing with its hands: {@link #IDLE}, {@link #MENDING}, {@link #CASTING} or {@link #STOKING}. */
    public byte act()
    {
        return entityData.get(DATA_ACT);
    }

    private void act(byte act)
    {
        entityData.set(DATA_ACT, act);
    }

    /** The one of the army near it worst hurt, which it can see, or null if none is hurt enough. */
    private @Nullable ArmyMob worstHurt(ServerLevel level)
    {
        ArmyMob worst = null;
        float lowest = MEND_BELOW;
        for (var mob : level.getEntitiesOfClass(ArmyMob.class, getBoundingBox().inflate(MEND_REACH), mob -> mob != this && mob.isAlive()))
        {
            float share = mob.getHealth() / mob.getMaxHealth();
            if (share < lowest && distanceToSqr(mob) <= MEND_REACH * MEND_REACH && hasLineOfSight(mob))
            {
                lowest = share;
                worst = mob;
            }
        }
        return worst;
    }

    /** A thread of black blood from its hands to the one it mends. */
    private void bleedInto(ServerLevel level, LivingEntity mended)
    {
        var from = position().add(0, getBbHeight() * 0.55, 0);
        var to = mended.position().add(0, mended.getBbHeight() * 0.6, 0);
        var dust = new DustParticleOptions(BLOOD, 1.2F);
        for (int dot = 0; dot <= BLOOD_DOTS; dot++)
        {
            var at = from.lerp(to, (dot + random.nextFloat()) / (BLOOD_DOTS + 1));
            level.sendParticles(dust, at.x, at.y, at.z, 1, 0.03, 0.03, 0.03, 0);
        }
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.NOVICE;
    }

    /** Away from whoever it fights once they come close. */
    private final class KeepAwayGoal extends Goal
    {
        KeepAwayGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            var target = getTarget();
            return target != null && distanceToSqr(target) < KEEP_AWAY * KEEP_AWAY;
        }

        @Override
        public void start()
        {
            var target = getTarget();
            if (target == null)
                return;
            var away = LandRandomPos.getPosAway(Novice.this, BACK_AWAY, 4, target.position());
            if (away != null && !ShoresMarch.nearTide(-away.z, tideLine()))
                getNavigation().moveTo(away.x, away.y, away.z, BACK_SPEED);
        }

        @Override
        public boolean canContinueToUse()
        {
            return !getNavigation().isDone();
        }
    }

    /** Bleeds black blood into the worst hurt of the army near, a draught at a time. */
    private final class MendGoal extends Goal
    {
        private @Nullable ArmyMob mended;
        private int               left;

        MendGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            if (!(level() instanceof ServerLevel level) || level.getGameTime() - lastMend < MEND_REST)
                return false;
            mended = worstHurt(level);
            return mended != null;
        }

        @Override
        public boolean canContinueToUse()
        {
            return left > 0 && mended != null && mended.isAlive() && distanceToSqr(mended) <= MEND_REACH * MEND_REACH;
        }

        @Override
        public void start()
        {
            left = MEND_TICKS;
            getNavigation().stop();
            act(MENDING);
            level().playSound(null, getX(), getY(), getZ(), VoidHeartSounds.NOVICE_MEND, SoundSource.HOSTILE, 1, 1);
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void tick()
        {
            // Running goals tick between the checks that would stop them, so nothing may start once this goal is due to stop
            if (!canContinueToUse())
                return;
            if (mended == null || !(level() instanceof ServerLevel level))
                return;
            getLookControl().setLookAt(mended);
            left--;
            if (left % 2 == 0)
                bleedInto(level, mended);
            if (left % MEND_EVERY == 0)
                mended.heal(MEND_DRAUGHT);
        }

        @Override
        public void stop()
        {
            lastMend = level().getGameTime();
            mended = null;
            left = 0;
            act(IDLE);
        }
    }

    /** Raises its hands at whoever it fights and lays a rune under them. */
    private final class RuneGoal extends Goal
    {
        private int raised;

        RuneGoal()
        {
            setFlags(EnumSet.of(Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            var target = getTarget();
            return target != null && target.isAlive() && level().getGameTime() - lastRune >= RUNE_REST && distanceToSqr(target) <= RUNE_REACH * RUNE_REACH
                   && hasLineOfSight(target);
        }

        @Override
        public boolean canContinueToUse()
        {
            var target = getTarget();
            return raised < RUNE_RAISE && target != null && target.isAlive();
        }

        @Override
        public void start()
        {
            raised = 0;
            act(CASTING);
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void tick()
        {
            // Running goals tick between the checks that would stop them, so nothing may start once this goal is due to stop
            if (!canContinueToUse())
                return;
            var target = getTarget();
            if (target == null || !(level() instanceof ServerLevel level))
                return;
            getLookControl().setLookAt(target);
            if (++raised == RUNE_RAISE)
            {
                NoviceRune.lay(level, Novice.this, target.position());
                level.playSound(null, target.getX(), target.getY(), target.getZ(), VoidHeartSounds.NOVICE_RUNE, SoundSource.HOSTILE, 1, 1);
            }
        }

        @Override
        public void stop()
        {
            lastRune = level().getGameTime();
            act(IDLE);
        }
    }
}
