package net.voxelindustry.voidheart.common.content.saltpits;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.content.saltpits.PenitentRules.Hood;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/**
 * The Salt Pits' Penitent, hooded in soaked sackcloth, with a long hooked pole and a miner's safety lamp whose flame stretches and turns blue near gas.
 * It walks its round through the pits' pockets of firedamp and keeps to them in a fight, hooking whoever stands within its pole's reach and dragging them
 * in, so a player's own fire becomes their risk. It never lights the gas, not with its lamp and not burning. Its soaked hood shrugs off fire, and a
 * firedamp burn only dries it; dry, the next flame catches it like anything else.
 */
public class Penitent extends VoidMonster
{
    public static final float WIDTH = 0.7F;
    public static final float HEIGHT = 1.9F;

    private static final EntityDataAccessor<Integer> DATA_HOOK = SynchedEntityData.defineId(Penitent.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_JAB = SynchedEntityData.defineId(Penitent.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_STAGGER = SynchedEntityData.defineId(Penitent.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_DRY = SynchedEntityData.defineId(Penitent.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_GAS = SynchedEntityData.defineId(Penitent.class, EntityDataSerializers.BOOLEAN);

    public static final int HEALTH = 100;
    public static final float JAB_DAMAGE = 6;
    private static final double ARMOR = 4;
    private static final double SPEED = 0.24;
    private static final double FOLLOW_RANGE = 32;
    private static final int EXPERIENCE = 25;

    /** How far it looks for pockets to walk its round through and hold in a fight. */
    private static final double GAS_SEARCH = 32;
    private static final int GAS_CHECK_EVERY = 10;
    private static final int REPATH_TICKS = 10;
    private static final double WALK_SPEED = 0.8;
    private static final double HOLD_SPEED = 1.0;
    private static final double CHASE_SPEED = 1.0;
    /** Close enough to the cell it means to hold. */
    private static final double HOLDING = 0.8;
    private static final int LAMP_FLICKER_EVERY = 5;
    private static final int DRIP_EVERY = 12;
    /** How far before its feet its stoop carries its hood. */
    private static final double HOOD_FORWARD = 0.35;

    private int hookCooldown;
    private int jabCooldown;
    private boolean wasOnFire;
    private @Nullable LivingEntity hooked;
    private List<FiredampTile> gas = List.of();

    public Penitent(EntityType<? extends Penitent> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, JAB_DAMAGE, SPEED)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4)
                .add(Attributes.FOLLOW_RANGE, FOLLOW_RANGE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_HOOK, 0);
        builder.define(DATA_JAB, 0);
        builder.define(DATA_STAGGER, 0);
        builder.define(DATA_DRY, false);
        builder.define(DATA_GAS, false);
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(2, new FightGoal());
        goalSelector.addGoal(4, new RoundGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, WALK_SPEED));
        addIdleGoals(6);
        addPlayerTarget(true);
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.PENITENT;
    }

    // State -------------------------------------------------------------------------------------------------------------

    public Hood hood()
    {
        return entityData.get(DATA_DRY) ? Hood.DRY : Hood.SOAKED;
    }

    /** Whether its lamp is near gas, so its flame stretches and burns blue. */
    public boolean nearGas()
    {
        return entityData.get(DATA_GAS);
    }

    /** Ticks into a cast of its hook, or 0. */
    public int hookTicks()
    {
        return entityData.get(DATA_HOOK);
    }

    /** Ticks into a jab, or 0. */
    public int jabTicks()
    {
        return entityData.get(DATA_JAB);
    }

    /** Ticks into a stagger, or 0. */
    public int staggerTicks()
    {
        return entityData.get(DATA_STAGGER);
    }

    public boolean isBusy()
    {
        return hookTicks() > 0 || jabTicks() > 0 || staggerTicks() > 0;
    }

    @Override
    public void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putBoolean("Dry", entityData.get(DATA_DRY));
    }

    @Override
    public void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        entityData.set(DATA_DRY, input.getBooleanOr("Dry", false));
    }

    // The hood ----------------------------------------------------------------------------------------------------------

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        if (PenitentRules.resistsFire(hood()) && source.is(DamageTypeTags.IS_FIRE) && !source.is(DamageTypes.LAVA))
        {
            if (source.is(SaltPitsContent.FIREDAMP_DAMAGE))
                dry(level);
            clearFire();
            return false;
        }
        return super.hurtServer(level, source, amount);
    }

    /** A firedamp burn passed over it: its hood steams dry, unharmed this once. */
    private void dry(ServerLevel level)
    {
        if (hood() == Hood.DRY)
            return;
        entityData.set(DATA_DRY, PenitentRules.scorch(hood()) == Hood.DRY);
        playSound(VoidHeartSounds.PENITENT_DRY, 1.2F, 0.9F + random.nextFloat() * 0.2F);
        level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + getBbHeight() - 0.3, getZ(), 12, 0.3, 0.2, 0.3, 0.02);
    }

    /** Sets its hood soaked or dry, for commands and tests. */
    public void setHood(Hood hood)
    {
        entityData.set(DATA_DRY, hood == Hood.DRY);
    }

    // Ticking ----------------------------------------------------------------------------------------------------------

    @Override
    public void tick()
    {
        super.tick();
        if (level() instanceof ServerLevel server)
            tickServer(server);
        else
            tickClient();
    }

    private void tickServer(ServerLevel level)
    {
        if (isDormant())
            return;
        if (hookCooldown > 0)
            hookCooldown--;
        if (jabCooldown > 0)
            jabCooldown--;
        if (tickCount % GAS_CHECK_EVERY == 0)
        {
            gas = FiredampTile.near(level, position(), GAS_SEARCH);
            entityData.set(DATA_GAS, lampNearGas());
        }

        // A soaked hood will not take fire; a dry one catches, and it staggers
        boolean onFire = isOnFire();
        if (onFire && PenitentRules.resistsFire(hood()))
        {
            clearFire();
            onFire = false;
        }
        if (onFire && !wasOnFire)
        {
            entityData.set(DATA_STAGGER, 1);
            entityData.set(DATA_HOOK, 0);
            entityData.set(DATA_JAB, 0);
            playSound(VoidHeartSounds.PENITENT_CATCH_FIRE, 1.3F, 0.9F + random.nextFloat() * 0.2F);
        }
        wasOnFire = onFire;

        int stagger = staggerTicks();
        if (stagger > 0)
        {
            getNavigation().stop();
            entityData.set(DATA_STAGGER, stagger >= PenitentRules.STAGGER_TICKS ? 0 : stagger + 1);
        }
        tickHook(level);
        tickJab(level);
    }

    private boolean lampNearGas()
    {
        var lamp = lampPosition();
        for (var tile : gas)
        {
            if (!tile.isIdle())
                continue;
            var bounds = tile.bounds();
            double outside = Math.sqrt(Mth.square(Math.max(0, Math.max(bounds.minX - lamp.x, lamp.x - bounds.maxX)))
                                       + Mth.square(Math.max(0, Math.max(bounds.minY - lamp.y, lamp.y - bounds.maxY)))
                                       + Mth.square(Math.max(0, Math.max(bounds.minZ - lamp.z, lamp.z - bounds.maxZ))));
            if (PenitentRules.nearGas(outside))
                return true;
        }
        return false;
    }

    /** Where its lamp hangs, from its left hand, a little before it. */
    public Vec3 lampPosition()
    {
        float yaw = yBodyRot * Mth.DEG_TO_RAD;
        double leftX = Mth.cos(yaw);
        double leftZ = Mth.sin(yaw);
        double forwardX = -Mth.sin(yaw);
        double forwardZ = Mth.cos(yaw);
        return new Vec3(getX() + leftX * 0.42 + forwardX * 0.2, getY() + 0.75, getZ() + leftZ * 0.42 + forwardZ * 0.2);
    }

    private void tickClient()
    {
        if (isDormant() || isInvisible())
            return;
        if (tickCount % LAMP_FLICKER_EVERY == 0)
        {
            var lamp = lampPosition();
            level().addParticle(nearGas() ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.SMALL_FLAME, lamp.x, lamp.y + 0.05, lamp.z, 0, 0.01, 0);
        }
        if (hood() == Hood.SOAKED && tickCount % DRIP_EVERY == 0)
        {
            // From the hood's brim, which its stoop carries out before it
            float yaw = yBodyRot * Mth.DEG_TO_RAD;
            level().addParticle(ParticleTypes.DRIPPING_WATER, getX() - Mth.sin(yaw) * HOOD_FORWARD + (random.nextDouble() - 0.5) * 0.4,
                    getY() + getBbHeight() - 0.55, getZ() + Mth.cos(yaw) * HOOD_FORWARD + (random.nextDouble() - 0.5) * 0.4, 0, 0, 0);
        }
    }

    // The hook ----------------------------------------------------------------------------------------------------------

    /** Casts its hook at a foe, drawing the pole back first, or at nothing for commands and tests. */
    public boolean startHook(@Nullable LivingEntity target)
    {
        if (isBusy() || hookCooldown > 0)
            return false;
        hooked = target;
        entityData.set(DATA_HOOK, 1);
        getNavigation().stop();
        return true;
    }

    private void tickHook(ServerLevel level)
    {
        int hook = hookTicks();
        if (hook == 0)
            return;
        if (hook == PenitentRules.HOOK_WINDUP)
        {
            playSound(VoidHeartSounds.PENITENT_HOOK, 1.2F, 0.9F + random.nextFloat() * 0.2F);
            var target = hooked;
            if (target != null && target != this && target.isAlive() && distanceTo(target) <= PenitentRules.HOOK_REACH + 1 && hasLineOfSight(target))
                yank(level, target);
        }
        if (hook >= PenitentRules.HOOK_TICKS)
        {
            entityData.set(DATA_HOOK, 0);
            hookCooldown = PenitentRules.HOOK_COOLDOWN;
            hooked = null;
        }
        else
            entityData.set(DATA_HOOK, hook + 1);
    }

    /** Catches them on the hook and drags them to its feet, into whatever gas it stands in. */
    private void yank(ServerLevel level, LivingEntity target)
    {
        var source = damageSources().mobAttack(this);
        target.hurtServer(level, source, PenitentRules.HOOK_DAMAGE);
        playSound(VoidHeartSounds.PENITENT_CATCH, 1.3F, 0.9F + random.nextFloat() * 0.2F);
        double resist = 1 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) * 0.5;
        var pull = PenitentRules.pull(getX() - target.getX(), getY() - target.getY(), getZ() - target.getZ());
        target.setDeltaMovement(pull[0] * resist, pull[1], pull[2] * resist);
        if (target instanceof ServerPlayer player)
        {
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
            player.syncVelocity = false;
        }
        else
            target.needsSync = true;
    }

    // The jab -----------------------------------------------------------------------------------------------------------

    public boolean startJab()
    {
        if (isBusy() || jabCooldown > 0)
            return false;
        entityData.set(DATA_JAB, 1);
        return true;
    }

    private void tickJab(ServerLevel level)
    {
        int jab = jabTicks();
        if (jab == 0)
            return;
        if (jab == PenitentRules.JAB_WINDUP)
        {
            playSound(VoidHeartSounds.PENITENT_JAB, 1, 0.9F + random.nextFloat() * 0.2F);
            var target = getTarget();
            if (target != null && target.isAlive() && distanceTo(target) <= PenitentRules.JAB_REACH + 0.5 && hasLineOfSight(target))
                doHurtTarget(level, target);
        }
        if (jab >= PenitentRules.JAB_TICKS)
        {
            entityData.set(DATA_JAB, 0);
            jabCooldown = PenitentRules.JAB_COOLDOWN;
        }
        else
            entityData.set(DATA_JAB, jab + 1);
    }

    // The gas ---------------------------------------------------------------------------------------------------------

    /** The pocket of gas still waiting to be lit that holds this point, or none. */
    private @Nullable FiredampTile gasAt(BlockPos pos)
    {
        for (var tile : gas)
        {
            if (tile.isIdle() && (tile.indexAt(pos) >= 0 || tile.indexAt(pos.above()) >= 0))
                return tile;
        }
        return null;
    }

    /** Whether it stands in gas waiting to be lit. */
    public boolean inGas()
    {
        return gasAt(blockPosition()) != null;
    }

    /** The idle pocket nearest it, or none. */
    private @Nullable FiredampTile nearestGas()
    {
        FiredampTile best = null;
        double bestDistance = Double.MAX_VALUE;
        for (var tile : gas)
        {
            if (!tile.isIdle())
                continue;
            double distance = tile.bounds().getCenter().distanceToSqr(position());
            if (distance < bestDistance)
            {
                bestDistance = distance;
                best = tile;
            }
        }
        return best;
    }

    /** The cells of a pocket it may stand on: solid under them and the gas over its head. */
    private List<int[]> floorOf(FiredampTile tile)
    {
        var level = level();
        var floor = new ArrayList<int[]>();
        for (var cell : tile.cells())
        {
            var under = cell.below();
            if (tile.indexAt(under) >= 0 || !level.getBlockState(under).isFaceSturdy(level, under, Direction.UP))
                continue;
            if (!level.getBlockState(cell).getCollisionShape(level, cell).isEmpty() || !level.getBlockState(cell.above()).getCollisionShape(level, cell.above()).isEmpty())
                continue;
            floor.add(new int[] { cell.getX(), cell.getY(), cell.getZ() });
        }
        return floor;
    }

    private void turnToward(LivingEntity target)
    {
        float yaw = (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    // Goals ------------------------------------------------------------------------------------------------------------

    /** Its round through the pockets, standing a while in each. */
    private final class RoundGoal extends Goal
    {
        private @Nullable FiredampTile stop;
        private int waiting;
        private int repathDelay;

        private RoundGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            return getTarget() == null && !isBusy() && gas.stream().anyMatch(FiredampTile::isIdle);
        }

        @Override
        public boolean canContinueToUse()
        {
            return canUse();
        }

        @Override
        public void start()
        {
            waiting = 0;
            repathDelay = 0;
            if (stop == null || !stop.isIdle())
                stop = nearestGas();
        }

        @Override
        public void tick()
        {
            if (stop == null || !stop.isIdle() || stop.isRemoved())
            {
                stop = nearestGas();
                return;
            }
            if (gasAt(blockPosition()) == stop)
            {
                getNavigation().stop();
                if (++waiting >= PenitentRules.WAIT_TICKS)
                {
                    waiting = 0;
                    stop = next(stop);
                }
                return;
            }
            if (--repathDelay <= 0)
            {
                repathDelay = REPATH_TICKS * 2;
                var floor = floorOf(stop);
                if (!floor.isEmpty())
                {
                    int[] cell = floor.get(random.nextInt(floor.size()));
                    getNavigation().moveTo(cell[0] + 0.5, cell[1], cell[2] + 0.5, WALK_SPEED);
                }
            }
        }

        /** The next idle pocket after this one, by their places, so its round keeps one order. */
        private @Nullable FiredampTile next(FiredampTile from)
        {
            var idle = gas.stream().filter(FiredampTile::isIdle).sorted((a, b) -> Long.compare(a.getBlockPos().asLong(), b.getBlockPos().asLong())).toList();
            if (idle.isEmpty())
                return null;
            int at = idle.indexOf(from);
            return idle.get((at + 1) % idle.size());
        }

        @Override
        public void stop()
        {
            getNavigation().stop();
        }
    }

    /** Holds in its gas as near its foe as the gas lets it, hooking them in from there and jabbing them close in; with no gas left, it closes in. */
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
            return canUse() || hookTicks() > 0 || jabTicks() > 0;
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
            if (target == null)
                return;
            getLookControl().setLookAt(target, 30, 30);
            if (staggerTicks() > 0)
                return;
            if (hookTicks() > 0 || jabTicks() > 0)
            {
                getNavigation().stop();
                if (hookTicks() < PenitentRules.HOOK_WINDUP || jabTicks() > 0 && jabTicks() < PenitentRules.JAB_WINDUP)
                    turnToward(target);
                return;
            }

            double distance = distanceTo(target);
            var holding = nearestGas();
            boolean standsInGas = inGas();
            if (distance <= PenitentRules.JAB_REACH && jabCooldown == 0)
            {
                turnToward(target);
                startJab();
                return;
            }
            // It hooks from inside its gas, dragging its foe in; with none left it hooks them close
            if ((standsInGas || holding == null) && PenitentRules.canHook(distance) && hookCooldown == 0 && hasLineOfSight(target))
            {
                turnToward(target);
                startHook(target);
                return;
            }

            if (--repathDelay > 0)
                return;
            repathDelay = REPATH_TICKS;
            if (holding != null)
            {
                var floor = floorOf(holding);
                int at = PenitentRules.holdAt(floor, target.getX(), target.getZ());
                if (at >= 0)
                {
                    int[] cell = floor.get(at);
                    if (Mth.square(cell[0] + 0.5 - getX()) + Mth.square(cell[2] + 0.5 - getZ()) > HOLDING * HOLDING)
                        getNavigation().moveTo(cell[0] + 0.5, cell[1], cell[2] + 0.5, HOLD_SPEED);
                    else
                        getNavigation().stop();
                    return;
                }
            }
            getNavigation().moveTo(target, CHASE_SPEED);
        }
    }
}
