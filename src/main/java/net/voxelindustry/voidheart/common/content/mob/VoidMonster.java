package net.voxelindustry.voidheart.common.content.mob;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.energy.ley.LeyStoneBalance;
import net.voxelindustry.voidheart.common.energy.ley.LeyWards;
import net.voxelindustry.voidheart.common.content.shores.transport.TransportWard;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusFence;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;

import org.jspecify.annotations.Nullable;

import java.util.EnumSet;
import java.util.function.Predicate;

/**
 * What every mob of the void shares. They fight players, the creatures that strike them and, with no player to fight, players' pets, and never despawn, as a
 * cleared dungeon must stay cleared.
 * In Peaceful they lie dormant rather than being removed, and are back as they were when the difficulty rises again.
 * In the Daedalus they never leave their district, so a player on a bridge is out of their reach but for what they throw or fire.
 */
public abstract class VoidMonster extends Monster
{
    public static final double NOTICE_RANGE = 24;
    public static final double THROUGH_WALLS_RANGE = 16;
    /** Below every goal finding players or what it is made to hunt, so a pet is only ever hunted with nothing else to. */
    private static final int PET_PRIORITY = 3;

    private static final EntityDataAccessor<Boolean> DATA_DORMANT = SynchedEntityData.defineId(VoidMonster.class, EntityDataSerializers.BOOLEAN);

    private static final float STEP_VOLUME = 0.15F;
    // Beyond every mob's notice and follow range, so a resting mob misses nothing it could have reacted to
    private static final double REST_RANGE = 40;
    private static final int REST_CHECK_TICKS = 20;

    private boolean resting;

    private static final int    WARD_CHECK_TICKS  = 10;
    private static final double WARD_LEAVE_MARGIN = 2;
    private static final double WARD_LEAVE_SPEED  = 1.2;
    private static final double WARD_PUSH         = 0.3;
    /** How far out of the wrecked transport's reach it makes for at a time. */
    private static final double WARD_LEAVE_STRIDE = 12;

    protected VoidMonster(EntityType<? extends VoidMonster> type, Level level)
    {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes(double health, double damage, double speed)
    {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, health)
                .add(Attributes.ATTACK_DAMAGE, damage)
                .add(Attributes.MOVEMENT_SPEED, speed)
                .add(Attributes.FOLLOW_RANGE, NOTICE_RANGE);
    }

    protected abstract MobSounds sounds();

    protected void addIdleGoals(int priority)
    {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(priority, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(priority, new RandomLookAroundGoal(this));
    }

    protected void addPlayerTarget(boolean mustSee)
    {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, mustSee));
        addCreatureTargets(mustSee);
    }

    /**
     * Beside a goal finding players at priority 1: it turns on a player's creature that strikes it, before anything else, and hunts their pets only while
     * it has no target, so any player it finds takes it off them.
     */
    protected void addCreatureTargets(boolean mustSee)
    {
        addCreatureTargets(mustSee, target -> true);
    }

    /**
     * As {@link #addCreatureTargets(boolean)}, hunting only the pets that stand where it would hunt a player. One already turning on whoever strikes it,
     * as a troop does, only gains the hunt.
     */
    protected void addCreatureTargets(boolean mustSee, Predicate<LivingEntity> where)
    {
        if (targetSelector.getAvailableGoals().stream().noneMatch(wrapped -> wrapped.getGoal() instanceof HurtByTargetGoal))
            targetSelector.addGoal(0, new StruckByCreatureGoal());
        targetSelector.addGoal(PET_PRIORITY, new PetTargetGoal(mustSee, where));
    }

    /**
     * A player's pet: an animal a player tamed, whoever it passed through, never one they made, which is fought only when it strikes. Pets are all
     * animals, which also leaves out what a player sets down, a pot or a lure, and the void's own.
     */
    public static boolean isPet(LivingEntity entity)
    {
        return entity instanceof Animal && entity instanceof OwnableEntity owned && owned.getRootOwner() instanceof Player;
    }

    /** Whether it is a player's creature, made or tamed, that it turns on once struck by it. */
    public static boolean isPlayersCreature(LivingEntity entity)
    {
        return entity instanceof Abomination || isPet(entity);
    }

    /** Whether it hunts a pet it went after for want of a player, not one that struck it, which the first player it finds takes it off. */
    protected boolean huntsPetForWantOfPlayer()
    {
        var target = getTarget();
        return target != null && isPet(target) && target != getLastHurtByMob();
    }

    /** The player a blow or a sighting stands for: a player themselves, or the owner of their pet. */
    public static @Nullable Player playerBehind(@Nullable Entity entity)
    {
        if (entity instanceof Player player)
            return player;
        return entity instanceof LivingEntity living && isPet(living) && ((OwnableEntity) living).getRootOwner() instanceof Player owner ? owner : null;
    }

    /**
     * Turns on a player's creature that struck it and keeps on it, which a goal finding players would otherwise take it off within the second.
     */
    protected final class StruckByCreatureGoal extends TargetGoal
    {
        private static final TargetingConditions STRUCK = TargetingConditions.forCombat().ignoreLineOfSight().ignoreInvisibilityTesting();
        private static final int UNSEEN_MEMORY_TICKS = 300;

        private int timestamp;

        private StruckByCreatureGoal()
        {
            super(VoidMonster.this, true);
            setFlags(EnumSet.of(Flag.TARGET));
        }

        @Override
        public boolean canUse()
        {
            var by = getLastHurtByMob();
            return by != null && getLastHurtByMobTimestamp() != timestamp && isPlayersCreature(by) && canAttack(by, STRUCK);
        }

        @Override
        public void start()
        {
            targetMob = getLastHurtByMob();
            timestamp = getLastHurtByMobTimestamp();
            unseenMemoryTicks = UNSEEN_MEMORY_TICKS;
            mob.setTarget(targetMob);
            super.start();
        }

        /** Once it lets go of whoever struck it, as one out of the bounds it keeps to, it is over rather than taking them up again. */
        @Override
        public boolean canContinueToUse()
        {
            return getTarget() != null && super.canContinueToUse();
        }
    }

    /** Hunts a player's pet, only while it has no target at all, as one a player's blow gave it. */
    protected final class PetTargetGoal extends NearestAttackableTargetGoal<Animal>
    {
        private PetTargetGoal(boolean mustSee, Predicate<LivingEntity> where)
        {
            super(VoidMonster.this, Animal.class, mustSee, (target, level) -> isPet(target) && where.test(target));
        }

        @Override
        public boolean canUse()
        {
            return mob.getTarget() == null && super.canUse();
        }
    }

    /**
     * A wraith's senses: it notices a player it could see from far off, but one behind a wall only when close, so those loaded round an arrival don't all come at once.
     */
    protected final class SenseThroughWallsGoal extends NearestAttackableTargetGoal<Player>
    {
        protected SenseThroughWallsGoal()
        {
            super(VoidMonster.this, Player.class, 10, false, false, (player, level) -> VoidMonster.this.sensesPastWalls(player));
            targetConditions.ignoreLineOfSight();
        }
    }

    // A selector runs ahead of its goal's own range check, so sight is only traced to players within follow range
    private boolean sensesPastWalls(LivingEntity player)
    {
        double distance = distanceToSqr(player);
        double range = getAttributeValue(Attributes.FOLLOW_RANGE);
        return distance <= THROUGH_WALLS_RANGE * THROUGH_WALLS_RANGE || distance <= range * range && hasLineOfSight(player);
    }

    public boolean isDormant()
    {
        return entityData.get(DATA_DORMANT);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_DORMANT, false);
    }

    @Override
    public void tick()
    {
        if (!level().isClientSide())
        {
            updateDormancy();
            // One that skips its ticks or its AI never spends the push, which would pile up and fling it once it wakes
            if ((tickCount + getId()) % WARD_CHECK_TICKS == 0 && !isResting() && !isDormant())
                leaveWard();
            if ((tickCount + getId()) % REST_CHECK_TICKS == 0)
                resting = restsUnwatched() && level().getNearestPlayer(this, restRange()) == null && !petToHunt();
            if (isResting())
                return;
        }
        super.tick();
    }

    /**
     * The Daedalus keeps a hundred mobs to a district and loads several districts around each player, so those with no one near rest where they stand and skip
     * their ticks altogether, which is most of what so many would cost. Only one held up by something rests, so none hangs in the air, and anything happening to it
     * wakes it.
     */
    public boolean isResting()
    {
        return resting && getTarget() == null && hurtTime == 0 && !isDeadOrDying() && !isOnFire() && (onGround() || isNoGravity() || isHeldInPlace());
    }

    /** Whether a pet it would hunt is in its reach, however far off its owner is. */
    private boolean petToHunt()
    {
        return targetSelector.getAvailableGoals().stream().anyMatch(wrapped -> wrapped.getGoal() instanceof PetTargetGoal)
               && level().hasEntities(EntityTypeTest.forClass(Animal.class), getBoundingBox().inflate(getAttributeValue(Attributes.FOLLOW_RANGE)),
                pet -> isPet(pet) && canAttack(pet));
    }

    /**
     * @return whether something other than the ground or a lack of gravity holds it where it is, as a wall holds a crawler
     */
    protected boolean isHeldInPlace()
    {
        return false;
    }

    private void updateDormancy()
    {
        boolean peaceful = level().getDifficulty() == Difficulty.PEACEFUL;
        if (peaceful == isDormant())
            return;

        entityData.set(DATA_DORMANT, peaceful);
        setNoAi(peaceful);
        setInvisible(peaceful);
        setPermanentlyInvulnerable(peaceful);
        if (peaceful)
            setTarget(null);
    }

    @Override
    public boolean isPickable()
    {
        return !isDormant() && super.isPickable();
    }

    @Override
    public boolean isPushable()
    {
        return !isDormant() && super.isPushable();
    }

    @Override
    public void move(MoverType type, Vec3 delta)
    {
        if (isInDistricts())
        {
            var box = getBoundingBox();
            delta = new Vec3(DaedalusFence.clipX(getX(), getZ(), box.minX, box.maxX, delta.x), DaedalusFence.clipY(box.minY, delta.y), DaedalusFence.clipZ(getX(), getZ(), box.minZ, box.maxZ, delta.z));
        }
        // A ward remembering its kind is a wall it can't step through, though it may always step out of one
        if (type == MoverType.SELF && delta.lengthSqr() > 0 && level() instanceof ServerLevel server && keptOutOf(server, delta))
        {
            delta = new Vec3(0, delta.y, 0);
            if (isNoGravity() && keptOutOf(server, delta))
                delta = Vec3.ZERO;
        }
        super.move(type, delta);
    }

    /** @return whether it may put itself at a spot, as by crossing a wall, which only the Daedalus' district edges and floor forbid */
    public boolean mayGoTo(Vec3 spot)
    {
        if (level() instanceof ServerLevel server && LeyWards.keepsOut(server, getType(), spot.x, spot.y, spot.z))
            return false;
        if (TransportWard.at(level(), spot.x, spot.z) != null)
            return false;
        return !isInDistricts() || DaedalusFence.allows(getX(), getZ(), spot.x, spot.y, spot.z);
    }

    /**
     * Whether this step would take it from outside a ward keeping its kind out, or the wrecked transport's reach, to inside one.
     */
    protected boolean keptOutOf(ServerLevel level, Vec3 delta)
    {
        var to = position().add(delta);
        return LeyWards.entersKept(level, getType(), position(), to) || TransportWard.enters(level, position(), to);
    }

    @Override
    protected PathNavigation createNavigation(Level level)
    {
        return WardedPaths.ground(this, level);
    }

    /**
     * One that finds itself inside a ward keeping its kind out, set there or caught as the ward woke, walks back out of its reach.
     */
    private void leaveWard()
    {
        var transport = TransportWard.at(level(), getX(), getZ());
        if (transport != null)
        {
            double[] out = transport.wayOut(getX(), getZ());
            leave(new Vec3(out[0], 0, out[1]), position().add(out[0] * WARD_LEAVE_STRIDE, 0, out[1] * WARD_LEAVE_STRIDE));
            return;
        }
        var ward = LeyWards.keptOutOf(this);
        if (ward == null)
            return;
        var away = position().subtract(ward).multiply(1, 0, 1);
        if (away.lengthSqr() < 1.0E-4)
            away = new Vec3(1, 0, 0);
        away = away.normalize();
        leave(away, ward.add(away.scale(LeyStoneBalance.WARD_RADIUS + WARD_LEAVE_MARGIN)));
    }

    private void leave(Vec3 away, Vec3 target)
    {
        setTarget(null);
        getNavigation().moveTo(target.x, getY(), target.z, WARD_LEAVE_SPEED);
        // Pressed outward too, so a goal steering it back in can't keep it there
        addDeltaMovement(away.scale(WARD_PUSH));
    }

    /**
     * Whoever goes down into the Underway is out of the void's reach: nothing of the Daedalus follows, hunts or strikes at them from above. Nor does anything
     * of the void strike at whoever stands by the transport wrecked on the Shores.
     */
    @Override
    public boolean canAttack(LivingEntity target)
    {
        return super.canAttack(target) && !(isInDistricts() && DaedalusFence.isUnderFloor(target.getY()))
               && TransportWard.at(level(), target.getX(), target.getZ()) == null;
    }

    /** A target it may no longer attack, as one it followed below the floor before rising back into the districts, it doesn't strike either. */
    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target)
    {
        return !(target instanceof LivingEntity living && !canAttack(living)) && super.doHurtTarget(level, target);
    }

    /** Whether it rests with nobody near, where the void keeps far more mobs loaded than anyone is near: the Daedalus' districts and the Shores' musters. */
    protected boolean restsUnwatched()
    {
        return isInDaedalus() || level().dimension() == VoidShores.WORLD_KEY;
    }

    /** How near a player must be for it not to rest: past every range it could react at, and past where resting would show. */
    protected double restRange()
    {
        return REST_RANGE;
    }

    protected boolean isInDaedalus()
    {
        return level().dimension() == VoidDaedalus.WORLD_KEY;
    }

    /** @return whether it walks the Daedalus' districts, whose fences hold it, rather than the Underway under their floor, as the atelier's Mess does */
    protected boolean isInDistricts()
    {
        return isInDaedalus() && !DaedalusFence.isUnderFloor(getY());
    }

    @Override
    public boolean removeWhenFarAway(double distanceSqr)
    {
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        // A Fallen standing in a broken lancet's light is warded
        damage = net.voxelindustry.voidheart.common.content.cathedral.LightShafts.warded(level, this, damage);
        if (source.getEntity() instanceof LivingEntity creature && isPlayersCreature(creature) && getType().builtInRegistryHolder().is(VoidHeartTags.SHRUGS_OFF_CREATURES))
            damage *= (float) AbominationBalance.WARDEN_TAKEN;
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && source.getEntity() instanceof Player player && !player.isCreative() && !player.isSpectator() && canAttack(player))
            setTarget(player);
        else if (hurt && source.getEntity() instanceof LivingEntity creature && isPlayersCreature(creature) && creature.isAlive() && !isDormant() && canAttack(creature))
            setTarget(creature);
        return hurt;
    }

    @Override
    public void playAmbientSound()
    {
        if (!isDormant())
            super.playAmbientSound();
    }

    @Override
    public SoundEvent getAmbientSound()
    {
        return sounds().ambient();
    }

    @Override
    public SoundEvent getHurtSound(DamageSource source)
    {
        return sounds().hurt();
    }

    @Override
    public SoundEvent getDeathSound()
    {
        return sounds().death();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState block)
    {
        playSound(sounds().step(), STEP_VOLUME, 1);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putBoolean("Dormant", isDormant());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        entityData.set(DATA_DORMANT, input.getBooleanOr("Dormant", false));
    }
}
