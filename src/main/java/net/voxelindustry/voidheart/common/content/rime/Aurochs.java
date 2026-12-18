package net.voxelindustry.voidheart.common.content.rime;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.content.rime.AurochsCharge.Phase;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

/**
 * The Rime Bastion's war ox, frost-hided, its horns sheathed in void-ice. It paws the floor with its head lowered, then charges in a straight line
 * (see {@link AurochsCharge}), tossing aside whatever it runs through. On void-ice it cannot stop and slides on; a wall struck at speed stuns it
 * and shakes loose the icicles over the hall and the ice of frozen effigies near it. Close in it gores with its horns, and now and then in a fight it
 * breathes on the floor before it and glazes it into void-ice, which never melts.
 * <p>
 * Its body always faces as its yaw does, on both sides, so its charge runs where its head points.
 */
public class Aurochs extends VoidMonster
{
    public static final float WIDTH = 1.6F;
    public static final float HEIGHT = 1.7F;

    private static final EntityDataAccessor<Integer> DATA_PHASE = SynchedEntityData.defineId(Aurochs.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_GORE = SynchedEntityData.defineId(Aurochs.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_BREATH = SynchedEntityData.defineId(Aurochs.class, EntityDataSerializers.INT);

    public static final int HEALTH = 130;
    public static final float GORE_DAMAGE = 8;
    public static final double ARMOR = 10;
    private static final int EXPERIENCE = 30;
    private static final double SPEED = 0.25;
    private static final double FOLLOW_RANGE = 32;

    /** What a charge's blow does against a gore's, and how far and high it throws what it runs through. */
    public static final float CHARGE_DAMAGE = 1.6F;
    private static final double CHARGE_THROW = 1.5;
    private static final double CHARGE_LIFT = 0.55;
    /** Below this speed it no longer strikes what it runs into. */
    private static final double HARMLESS_SPEED = 0.15;

    /** The gore: how far its horns reach from its middle, the ticks it lowers its head, the whole toss, its cone and the wait after. */
    public static final double GORE_REACH = 2.9;
    public static final int GORE_WINDUP = 8;
    public static final int GORE_TICKS = 18;
    private static final double GORE_HALF_ANGLE = 60;
    private static final int GORE_COOLDOWN = 30;
    private static final double GORE_THROW = 0.7;
    private static final double GORE_LIFT = 0.5;

    /** Degrees a tick it turns to face its target, while roaming and while it paws. */
    private static final float TURN = 8;
    private static final float PAW_TURN = 6;
    /** Odds a tick it chooses to charge when it could, so it does not always charge on the first tick it may. */
    private static final float CHARGE_CHANCE = 0.08F;
    private static final double CHASE_SPEED = 1;
    private static final double STROLL_SPEED = 0.6;
    private static final int REPATH_TICKS = 10;
    /** A move stopped short to under this share of what it meant to go was blocked. */
    private static final double BLOCKED_SHARE = 0.5;
    private static final int PAW_EVERY = 10;
    private static final int BREATH_JITTER = 40;

    private final AurochsCharge charge = new AurochsCharge();
    private final Set<Integer> struck = new HashSet<>();
    private boolean blocked;
    private int goreCooldown;
    private int breathWait = AurochsCharge.BREATH_EVERY;

    /** On the client, what it last saw of its phase, and since when, to time its poses from. */
    private int seenPhase = -1;
    private int seenAt;

    public Aurochs(EntityType<? extends Aurochs> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, GORE_DAMAGE, SPEED)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.STEP_HEIGHT, 1)
                .add(Attributes.FOLLOW_RANGE, FOLLOW_RANGE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, Phase.ROAM.ordinal());
        builder.define(DATA_GORE, 0);
        builder.define(DATA_BREATH, 0);
    }

    public Phase phase()
    {
        return Phase.values()[Mth.clamp(entityData.get(DATA_PHASE), 0, Phase.values().length - 1)];
    }

    /** On the client, ticks since its phase last changed as this client saw it. */
    public int phaseTicks()
    {
        return entityData.get(DATA_PHASE) == seenPhase ? tickCount - seenAt : 0;
    }

    /** Ticks into a gore, or 0. */
    public int goreTicks()
    {
        return entityData.get(DATA_GORE);
    }

    /** Ticks into a breath, or 0. */
    public int breathTicks()
    {
        return entityData.get(DATA_BREATH);
    }

    /** Its charge, for commands and tests to set it running; what it does is synced on its next tick. */
    public AurochsCharge charge()
    {
        return charge;
    }

    @Override
    protected BodyRotationControl createBodyControl()
    {
        // The body is turned with its yaw, and nothing else turns it
        return new BodyRotationControl(this)
        {
            @Override
            public void clientTick()
            {
                Aurochs.this.yBodyRot = Aurochs.this.getYRot();
            }
        };
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(2, new FightGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, STROLL_SPEED));
        addIdleGoals(6);
        addPlayerTarget(true);
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.AUROCHS;
    }

    @Override
    public boolean isPushable()
    {
        return !charge.isCharging() && super.isPushable();
    }

    // Movement ---------------------------------------------------------------------------------------------------------

    @Override
    public void travel(Vec3 input)
    {
        if (level().isClientSide() || isDormant())
        {
            super.travel(input);
            return;
        }
        if (charge.isCharging())
        {
            run();
            return;
        }
        var phase = charge.phase();
        super.travel(phase == Phase.PAW || phase == Phase.STUN || goreTicks() > 0 ? Vec3.ZERO : input);
    }

    /** Runs along its heading at its charge's speed, whatever it was told, and notes whether a wall stopped it short. */
    private void run()
    {
        var step = AurochsCharge.step(charge.heading());
        double speed = charge.speed();
        double fall = onGround() ? 0 : (getDeltaMovement().y - getGravity()) * 0.98;
        var motion = new Vec3(step[0] * speed, fall, step[1] * speed);
        setDeltaMovement(motion);
        double fromX = getX();
        double fromZ = getZ();
        move(MoverType.SELF, motion);
        double moved = Math.sqrt(Mth.square(getX() - fromX) + Mth.square(getZ() - fromZ));
        blocked = horizontalCollision && moved < speed * BLOCKED_SHARE;
    }

    private boolean onIce()
    {
        var below = getBlockPosBelowThatAffectsMyMovement();
        return level().getBlockState(below).getBlock().getFriction() > 0.9F;
    }

    // Ticking ----------------------------------------------------------------------------------------------------------

    @Override
    public void tick()
    {
        super.tick();
        if (level() instanceof ServerLevel server)
            tickServer(server);
        else if (entityData.get(DATA_PHASE) != seenPhase)
        {
            seenPhase = entityData.get(DATA_PHASE);
            seenAt = tickCount;
        }
    }

    private void tickServer(ServerLevel level)
    {
        if (isDormant())
            return;
        boolean wasBlocked = blocked;
        blocked = false;
        var event = charge.tick(wasBlocked, onIce());
        switch (event)
        {
            case RUN ->
            {
                struck.clear();
                setYRot(charge.heading());
                setYBodyRot(charge.heading());
                playSound(VoidHeartSounds.AUROCHS_CHARGE, 1.6F, 0.9F + random.nextFloat() * 0.2F);
            }
            case STUNNED -> impact(level);
            case STOPPED, RECOVERED -> getNavigation().stop();
            default ->
            {
            }
        }

        var phase = charge.phase();
        if (phase == Phase.PAW && charge.ticks() % PAW_EVERY == 1)
            paw(level);
        if (charge.isCharging())
        {
            setYRot(charge.heading());
            setYBodyRot(charge.heading());
            setYHeadRot(charge.heading());
            trample(level);
        }
        if (phase == Phase.STUN && charge.ticks() % 4 == 0)
            level.sendParticles(RimeContent.FLAKE_PARTICLE, getX(), getY() + getBbHeight() + 0.2, getZ(), 2, 0.4, 0.1, 0.4, 0.02);

        tickGore(level);
        tickBreath(level);
        entityData.set(DATA_PHASE, phase.ordinal());
    }

    private void paw(ServerLevel level)
    {
        playSound(VoidHeartSounds.AUROCHS_PAW, 1, 0.9F + random.nextFloat() * 0.2F);
        var floor = level.getBlockState(getBlockPosBelowThatAffectsMyMovement());
        var front = front(0.9);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, floor), front.x, getY() + 0.1, front.z, 6, 0.2, 0.05, 0.2, 0.1);
        if (charge.ticks() % (PAW_EVERY * 2) == 1)
        {
            playSound(VoidHeartSounds.AUROCHS_SNORT, 1.2F, 0.8F + random.nextFloat() * 0.2F);
            snortPuff(level, 4);
        }
    }

    /** White breath out of its nostrils, low before its lowered head. */
    private void snortPuff(ServerLevel level, int count)
    {
        var muzzle = front(1.3);
        level.sendParticles(ParticleTypes.POOF, muzzle.x, getY() + 0.7, muzzle.z, count, 0.1, 0.05, 0.1, 0.01);
    }

    private Vec3 front(double distance)
    {
        var step = AurochsCharge.step(getYRot());
        return new Vec3(getX() + step[0] * distance, getY(), getZ() + step[1] * distance);
    }

    /** Strikes and throws what its run carries it through, each once a charge. */
    private void trample(ServerLevel level)
    {
        double speed = charge.speed();
        if (speed < HARMLESS_SPEED)
            return;
        var step = AurochsCharge.step(charge.heading());
        var area = getBoundingBox().inflate(0.4, 0, 0.4).expandTowards(step[0] * 0.6, 0, step[1] * 0.6);
        float damage = (float) (getAttributeValue(Attributes.ATTACK_DAMAGE) * CHARGE_DAMAGE * Math.min(1, speed / AurochsCharge.RUN_SPEED));
        for (var victim : level.getEntitiesOfClass(LivingEntity.class, area,
                entity -> entity != this && entity.isAlive() && !struck.contains(entity.getId()) && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(entity)))
        {
            struck.add(victim.getId());
            var source = damageSources().mobAttack(this);
            if (victim.hurtServer(level, source, damage))
                net.minecraft.world.item.enchantment.EnchantmentHelper.doPostAttackEffects(level, victim, source);
            // Thrown along its run and to the side it stood on, so it isn't run down again
            double side = (victim.getX() - getX()) * step[1] - (victim.getZ() - getZ()) * step[0];
            double sx = step[1] * Math.signum(side) * 0.5;
            double sz = -step[0] * Math.signum(side) * 0.5;
            throwOff(victim, (step[0] + sx) * CHARGE_THROW, CHARGE_LIFT, (step[1] + sz) * CHARGE_THROW);
        }
    }

    private static void throwOff(LivingEntity entity, double x, double y, double z)
    {
        double resist = 1 - entity.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        if (resist <= 0)
            return;
        entity.setDeltaMovement(entity.getDeltaMovement().add(x * resist, y * resist, z * resist));
        if (entity instanceof ServerPlayer player)
        {
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
            player.syncVelocity = false;
        }
        else
            entity.needsSync = true;
    }

    /**
     * The wall it struck shakes: the icicles hanging over the hall near it drop at once, and frozen effigies near it crack open on whoever is nearest.
     */
    private void impact(ServerLevel level)
    {
        getNavigation().stop();
        setDeltaMovement(Vec3.ZERO);
        playSound(VoidHeartSounds.AUROCHS_IMPACT, 2, 0.9F + random.nextFloat() * 0.1F);
        var struckAt = front(WIDTH / 2 + 0.5);
        var wall = BlockPos.containing(struckAt.x, getY() + 0.5, struckAt.z);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(wall)), struckAt.x, getY() + 0.8, struckAt.z, 24, 0.4, 0.5, 0.4, 0.15);
        level.sendParticles(RimeContent.FLAKE_PARTICLE, struckAt.x, getY() + 1.2, struckAt.z, 16, 0.8, 0.6, 0.8, 0.05);

        var origin = blockPosition();
        int reach = AurochsCharge.ICICLE_SHAKE;
        var player = level.getNearestPlayer(getX(), getY(), getZ(), reach * 2, EntitySelector.NO_CREATIVE_OR_SPECTATOR);
        for (var pos : BlockPos.betweenClosed(origin.offset(-reach, -1, -reach), origin.offset(reach, RimeIcicleTile.MAX_DROP + 1, reach)))
        {
            var state = level.getBlockState(pos);
            if (state.getBlock() instanceof RimeIcicleBlock && state.getValue(RimeIcicleBlock.SEGMENT) == RimeIcicleBlock.Segment.TIP
                    && pos.distSqr(origin) <= (double) reach * reach * 2)
                RimeIcicleBlock.loosen(level, pos.immutable());
            else if (state.is(RimeContent.FROZEN_EFFIGY) && state.getValue(FrozenEffigyBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER
                     && pos.distSqr(wall) <= (double) AurochsCharge.EFFIGY_SHAKE * AurochsCharge.EFFIGY_SHAKE)
                FrozenEffigyBlock.shatter(level, pos.immutable(), player);
        }
    }

    // The gore ---------------------------------------------------------------------------------------------------------

    /** Lowers its head and tosses its horns up through what stands before it. */
    public void startGore()
    {
        if (goreTicks() > 0 || charge.phase() != Phase.ROAM)
            return;
        entityData.set(DATA_GORE, 1);
        getNavigation().stop();
    }

    private void tickGore(ServerLevel level)
    {
        if (goreCooldown > 0)
            goreCooldown--;
        int gore = goreTicks();
        if (gore == 0)
            return;
        if (charge.phase() != Phase.ROAM)
        {
            entityData.set(DATA_GORE, 0);
            return;
        }
        if (gore == GORE_WINDUP)
            gore(level);
        if (gore >= GORE_TICKS)
        {
            entityData.set(DATA_GORE, 0);
            goreCooldown = GORE_COOLDOWN;
        }
        else
            entityData.set(DATA_GORE, gore + 1);
    }

    private void gore(ServerLevel level)
    {
        playSound(VoidHeartSounds.AUROCHS_GORE, 1.3F, 0.9F + random.nextFloat() * 0.2F);
        var step = AurochsCharge.step(getYRot());
        for (var victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(GORE_REACH - WIDTH / 2, 0.5, GORE_REACH - WIDTH / 2),
                entity -> entity != this && entity.isAlive() && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(entity)))
        {
            if (distanceTo(victim) > GORE_REACH + victim.getBbWidth() / 2 || !AurochsCharge.isWithin(getYRot(), victim.getX() - getX(), victim.getZ() - getZ(), GORE_HALF_ANGLE)
                    || !hasLineOfSight(victim))
                continue;
            if (doHurtTarget(level, victim))
                throwOff(victim, step[0] * GORE_THROW, GORE_LIFT, step[1] * GORE_THROW);
        }
    }

    // The breath -------------------------------------------------------------------------------------------------------

    /** Breathes out over the floor before it, glazing it into void-ice. */
    public void startBreath()
    {
        if (breathTicks() > 0 || charge.phase() != Phase.ROAM)
            return;
        entityData.set(DATA_BREATH, 1);
        playSound(VoidHeartSounds.AUROCHS_BREATH, 1.4F, 0.9F + random.nextFloat() * 0.2F);
    }

    private void tickBreath(ServerLevel level)
    {
        int breath = breathTicks();
        if (breath == 0)
        {
            if (getTarget() != null && charge.phase() == Phase.ROAM && goreTicks() == 0 && --breathWait <= 0)
            {
                breathWait = AurochsCharge.BREATH_EVERY + random.nextInt(BREATH_JITTER);
                startBreath();
            }
            return;
        }
        var step = AurochsCharge.step(getYRot());
        var muzzle = front(1.3);
        level.sendParticles(RimeContent.FLAKE_PARTICLE, muzzle.x, getY() + 0.6, muzzle.z, 3, 0.25 + Math.abs(step[1]) * 0.6, 0.05, 0.25 + Math.abs(step[0]) * 0.6, 0.04);
        if (breath % 3 == 0)
            snortPuff(level, 2);
        if (breath == AurochsCharge.BREATH_GLAZE)
            glaze(level);
        entityData.set(DATA_BREATH, breath >= AurochsCharge.BREATH_TICKS ? 0 : breath + 1);
    }

    /**
     * Turns the floor under the cells before it into void-ice, nearest first. Only in the void's dungeons, where every floor belongs to the dungeon;
     * anywhere else its breath is only frost.
     */
    private void glaze(ServerLevel level)
    {
        if (level.dimension() != VoidDungeons.WORLD_KEY)
            return;
        var origin = blockPosition();
        int glazed = 0;
        for (var cell : AurochsCharge.breath(getYRot()))
        {
            if (glazed >= AurochsCharge.BREATH_MOST)
                break;
            for (int down = 1; down <= 2; down++)
            {
                var floor = origin.offset(cell[0], -down, cell[1]);
                var state = level.getBlockState(floor);
                if (state.isAir())
                    continue;
                if (canGlaze(level, floor))
                {
                    level.setBlockAndUpdate(floor, RimeContent.VOID_ICE.defaultBlockState());
                    level.sendParticles(RimeContent.FLAKE_PARTICLE, floor.getX() + 0.5, floor.getY() + 1.05, floor.getZ() + 0.5, 3, 0.3, 0.02, 0.3, 0.01);
                    glazed++;
                }
                break;
            }
        }
    }

    private static boolean canGlaze(ServerLevel level, BlockPos floor)
    {
        var state = level.getBlockState(floor);
        if (state.is(RimeContent.VOID_ICE) || state.hasBlockEntity() || state.getDestroySpeed(level, floor) < 0 || !Block.isShapeFullBlock(state.getCollisionShape(level, floor)))
            return false;
        return level.getBlockState(floor.above()).getCollisionShape(level, floor.above()).isEmpty();
    }

    // Goals ------------------------------------------------------------------------------------------------------------

    /** Turns its body and head toward a point by at most {@code most} degrees. */
    private void turnToward(LivingEntity target, float most)
    {
        float want = AurochsCharge.yawToward(target.getX() - getX(), target.getZ() - getZ());
        float yaw = Mth.approachDegrees(getYRot(), want, most);
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    /** Nothing solid stands on the line from its chest to its target's, so a charge would reach it. */
    private boolean laneClear(LivingEntity target)
    {
        var from = position().add(0, 0.8, 0);
        var to = target.position().add(0, 0.8, 0);
        var hit = level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return hit.getType() == HitResult.Type.MISS;
    }

    private final class FightGoal extends Goal
    {
        private int repathDelay;

        private FightGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            var target = getTarget();
            return target != null && target.isAlive();
        }

        @Override
        public boolean canContinueToUse()
        {
            return canUse() || charge.phase() != Phase.ROAM;
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void start()
        {
            setAggressive(true);
            repathDelay = 0;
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
            // Running goals tick between the checks that would stop them, so nothing may start once this goal is due to stop
            if (!canContinueToUse())
                return;
            var target = getTarget();
            var phase = charge.phase();
            if (phase != Phase.ROAM)
            {
                getNavigation().stop();
                if (phase == Phase.PAW && target != null)
                {
                    turnToward(target, PAW_TURN);
                    charge.aim(getYRot());
                }
                return;
            }
            if (target == null)
                return;
            getLookControl().setLookAt(target, 30, 30);
            if (goreTicks() > 0)
            {
                if (goreTicks() < GORE_WINDUP)
                    turnToward(target, TURN);
                return;
            }

            double distance = distanceTo(target);
            if (charge.canCharge(distance) && random.nextFloat() < CHARGE_CHANCE && hasLineOfSight(target) && laneClear(target))
            {
                getNavigation().stop();
                turnToward(target, 180);
                charge.paw(getYRot());
                entityData.set(DATA_PHASE, Phase.PAW.ordinal());
                return;
            }
            if (distance <= GORE_REACH + target.getBbWidth() / 2)
            {
                getNavigation().stop();
                turnToward(target, TURN);
                if (goreCooldown == 0 && breathTicks() == 0
                        && AurochsCharge.isWithin(getYRot(), target.getX() - getX(), target.getZ() - getZ(), GORE_HALF_ANGLE))
                    startGore();
                return;
            }
            if (--repathDelay <= 0)
            {
                repathDelay = REPATH_TICKS;
                getNavigation().moveTo(target, CHASE_SPEED);
            }
        }
    }
}
