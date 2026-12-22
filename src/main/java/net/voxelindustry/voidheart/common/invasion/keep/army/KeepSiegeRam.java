package net.voxelindustry.voidheart.common.invasion.keep.army;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.GlebeHewing;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBalance;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/**
 * A siege ram rolled out with a sortie: a shed on wheels with an iron-headed beam hung under it. Whoever it goes for walled away, it rolls up to the wall
 * between them and swings its beam into it until the wall gives; whatever stands before it when the beam comes home is struck too.
 */
public class KeepSiegeRam extends KeepTroop
{
    /** The entity event that starts its swing on every client. */
    private static final byte SWING_EVENT = 61;

    private static final int    LOOK_EVERY = 10;
    /** How near the wall's face its front stands to batter it. */
    private static final double BATTER_REACH = 2.6;
    private static final int    GIVE_UP      = 20 * 20;
    /** How far before it its beam strikes. */
    private static final double STRIKE_AHEAD = 1.6;

    /** Ticks into its swing, server side, or -1 when its beam hangs still. */
    private int  swingTicks = -1;
    /** When its last swing started, client side, by its own ticks. */
    private int  swungAt    = -1000;
    private @Nullable BlockPos batteringAt;
    private int  blows;

    public KeepSiegeRam(EntityType<? extends KeepSiegeRam> type, Level level)
    {
        super(type, level);
        xpReward = 12;
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return VoidMonster.attributes(120, KeepBalance.RAM_BLOW, 0.2)
                .add(Attributes.ARMOR, 12)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.STEP_HEIGHT, 1);
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(2, new BatterGoal());
        addTroopGoals();
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.KEEP_SIEGE_RAM;
    }

    @Override
    protected double marchSpeed()
    {
        return 1.1;
    }

    /** It rolls over a glebe rather than stopping to hew at it. */
    @Override
    protected boolean hewsHeads()
    {
        return false;
    }

    @Override
    public boolean isPushable()
    {
        return false;
    }

    /** Its beam swings at whoever it closes on rather than striking at once. */
    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target)
    {
        swingBeam(level);
        return true;
    }

    /** How far through a swing its beam is, from 0 drawn back to 1 home, or -1 while it hangs. Client side. */
    public float swing(float partial)
    {
        float age = tickCount - swungAt + partial;
        return age < 0 || age > KeepBalance.RAM_SWING ? -1 : age / KeepBalance.RAM_SWING;
    }

    @Override
    public void handleEntityEvent(byte id)
    {
        if (id == SWING_EVENT)
            swungAt = tickCount;
        else
            super.handleEntityEvent(id);
    }

    private void swingBeam(ServerLevel level)
    {
        if (swingTicks >= 0)
            return;
        swingTicks = 0;
        level.broadcastEntityEvent(this, SWING_EVENT);
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.KEEP_RAM_SWING, SoundSource.HOSTILE, 1.4F, 0.9F + random.nextFloat() * 0.1F);
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (tickCount % KeepBalance.RAM_CRUSH_EVERY == 0)
            GlebeHewing.crush(level, getBoundingBox());
        if (swingTicks < 0)
            return;
        if (++swingTicks == KeepBalance.RAM_STRIKE_AT)
            strike(level);
        if (swingTicks >= KeepBalance.RAM_SWING)
            swingTicks = -1;
    }

    /** Its beam comes home: into the wall it batters, and into whatever stands before it. */
    private void strike(ServerLevel level)
    {
        var ahead = Vec3.directionFromRotation(0, getYRot());
        var head = position().add(ahead.scale(STRIKE_AHEAD)).add(0, 0.9, 0);
        level.playSound(null, head.x, head.y, head.z, VoidHeartSounds.KEEP_RAM_STRIKE, SoundSource.HOSTILE, 1.8F, 0.8F + random.nextFloat() * 0.15F);
        DamageSource source = level.damageSources().mobAttack(this);
        for (var struck : level.getEntitiesOfClass(LivingEntity.class, new AABB(head, head).inflate(1.2, 1, 1.2),
                entity -> entity != this && entity.isAlive() && !(entity instanceof KeepTroop) && !(entity instanceof KeepEngine)))
        {
            if (struck.hurtServer(level, source, KeepBalance.RAM_BLOW))
                struck.knockback(1.4, -ahead.x, -ahead.z, source, KeepBalance.RAM_BLOW);
        }
        if (batteringAt == null || orders() == null)
            return;
        if (!KeepBreaching.battered(level, batteringAt, orders().keep()))
        {
            batteringAt = null;
            return;
        }
        var state = level.getBlockState(batteringAt);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), head.x, head.y, head.z, 16, 0.4, 0.4, 0.4, 0.1);
        int needed = KeepBreaching.blows(level, batteringAt);
        if (++blows < needed)
        {
            level.destroyBlockProgress(getId(), batteringAt, blows * 10 / needed);
            return;
        }
        level.destroyBlockProgress(getId(), batteringAt, -1);
        level.destroyBlock(batteringAt, true, this);
        var above = batteringAt.above();
        if (KeepBreaching.battered(level, above, orders().keep()))
            level.destroyBlock(above, true, this);
        batteringAt = null;
        blows = 0;
    }

    @Override
    public void remove(RemovalReason reason)
    {
        if (batteringAt != null && level() instanceof ServerLevel level)
            level.destroyBlockProgress(getId(), batteringAt, -1);
        super.remove(reason);
    }

    /** The wall walling in a foe it can't roll to, on its own side, or null where none of it may be battered. */
    private @Nullable BlockPos wallToward(ServerLevel level, LivingEntity foe, BlockPos keep)
    {
        var wall = KeepBreaching.wallOut(level, foe, position(), pos -> KeepBreaching.battered(level, pos, keep));
        return wall == null ? null : wall.getBlockPos();
    }

    /** Up to the wall between it and its foe, and its beam swung into it until it gives. */
    private final class BatterGoal extends Goal
    {
        private int  looked;
        private long since;

        BatterGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            if (orders() == null || !(level() instanceof ServerLevel level))
                return false;
            var foe = getTarget();
            if (foe == null || ++looked < LOOK_EVERY)
                return false;
            looked = 0;
            var path = getNavigation().createPath(foe, 0);
            if (path != null && path.canReach())
                return false;
            var wall = wallToward(level, foe, orders().keep());
            if (wall == null)
                return false;
            if (!wall.equals(batteringAt))
                blows = 0;
            batteringAt = wall;
            return true;
        }

        @Override
        public void start()
        {
            since = level().getGameTime();
        }

        @Override
        public boolean canContinueToUse()
        {
            return batteringAt != null && level().getGameTime() - since < GIVE_UP;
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
            if (batteringAt == null || !(level() instanceof ServerLevel level))
                return;
            var wall = Vec3.atCenterOf(batteringAt);
            getLookControl().setLookAt(wall);
            double dx = wall.x - getX();
            double dz = wall.z - getZ();
            if (dx * dx + dz * dz > BATTER_REACH * BATTER_REACH)
            {
                if (getNavigation().isDone())
                    getNavigation().moveTo(wall.x, getY(), wall.z, 1);
                return;
            }
            getNavigation().stop();
            float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90;
            setYRot(yaw);
            yBodyRot = yaw;
            swingBeam(level);
        }

        @Override
        public void stop()
        {
            if (batteringAt != null && level() instanceof ServerLevel level)
                level.destroyBlockProgress(getId(), batteringAt, -1);
            batteringAt = null;
            blows = 0;
        }
    }
}
