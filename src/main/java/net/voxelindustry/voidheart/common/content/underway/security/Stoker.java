package net.voxelindustry.voidheart.common.content.underway.security;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.fight.FightParties;
import net.voxelindustry.voidheart.common.content.fight.FightParty;
import net.voxelindustry.voidheart.common.content.fight.PartyBoss;
import net.voxelindustry.voidheart.common.content.underway.SecurityBalance;
import net.voxelindustry.voidheart.common.content.underway.UnderwaySecurity;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A station's head unit: a walking boiler half again as tall as a man, on short thick legs, with iron rams for fists and a glazed firebox in its belly
 * where its section's cell burns. Its firebox roars and its whistle shrills, so it is heard before it is met.
 * <p>
 * With power it draws on the section's cell {@link SecurityBalance#STOKER_BURN} times as fast while it fights, and the fuller the cell, the faster it
 * walks and the harder it rams. Without power, the cell pulled or run dry, it banks: slow, its blows halved, and its firebox door hanging open, which lets
 * every blow hurt it twice over. So a party chooses between fighting it at full strength while the cell drains, and pulling the cell to fight it banked
 * in the dark with the section's doors dead.
 * <p>
 * Its ram is told: it draws back on its legs with its whistle shrieking, then lunges, throwing whatever it meets. It stands up to a party as the Mess
 * does, and is never refitted, rebuilt or posted in a wave.
 */
public class Stoker extends SecurityMob implements PartyBoss
{
    public static final float WIDTH = 1.4F;
    public static final float HEIGHT = 2.6F;
    public static final float EYE_HEIGHT = 2.1F;

    /** Its ram: drawing back, lunging, or neither. */
    public static final int RAM_NONE = 0;
    public static final int RAM_WIND = 1;
    public static final int RAM_LUNGE = 2;

    private static final EntityDataAccessor<Float> DATA_FILL = SynchedEntityData.defineId(Stoker.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_BANKED = SynchedEntityData.defineId(Stoker.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_RAM = SynchedEntityData.defineId(Stoker.class, EntityDataSerializers.INT);

    /** The one modifier its speed and its blows carry for how it burns, replaced as that changes. */
    private static final Identifier STOKE_ID = Identifier.fromNamespaceAndPath(MODID, "stoker_stoke");
    private static final int STOKE_EVERY = 10;
    private static final int ROAR_EVERY = 40;
    private static final int EMBERS_EVERY = 30;
    /** Where its firebox is: how far out in front of its middle, and how high. */
    private static final double FIREBOX_OUT = 0.55;
    private static final double FIREBOX_HEIGHT = 1.44;
    /** How far under its feet its ram still strikes. */
    private static final double RAM_BELOW = 1.1;

    private final FightParty fightParty = new FightParty();
    private int ramCooldown;
    private int whistleIn;
    private float stoke = 1;

    /** Kept by the client for show: how far its firebox door hangs open, and how far it has drawn back for a ram (below 0) or lunged (above 0). */
    public float door;
    public float doorO;
    public float ram;
    public float ramO;

    public Stoker(EntityType<? extends Stoker> type, Level level)
    {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, SecurityBalance.STOKER_HEALTH)
                .add(Attributes.ATTACK_DAMAGE, SecurityBalance.STOKER_RAM_DAMAGE)
                .add(Attributes.ATTACK_KNOCKBACK, SecurityBalance.STOKER_RAM_KNOCKBACK)
                .add(Attributes.MOVEMENT_SPEED, SecurityBalance.STOKER_SPEED)
                .add(Attributes.ARMOR, SecurityBalance.STOKER_ARMOUR)
                .add(Attributes.ARMOR_TOUGHNESS, 8)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, SecurityBalance.STOKER_SIGHT)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    public FightParty fightParty()
    {
        return fightParty;
    }

    @Override
    public double healthPerMate()
    {
        return SecurityBalance.HEAD_HEALTH_PER_MATE;
    }

    @Override
    public int wakeTicks()
    {
        return SecurityBalance.STOKER_WAKE_TICKS;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData)
    {
        super.defineSynchedData(entityData);
        entityData.define(DATA_FILL, 0F);
        entityData.define(DATA_BANKED, false);
        entityData.define(DATA_RAM, RAM_NONE);
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(2, new RamGoal());
        goalSelector.addGoal(3, new KickGoal(this, false));
        // It walks up to whoever it hunts, and only its ram strikes
        goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.0, true)
        {
            @Override
            protected void checkAndPerformAttack(LivingEntity target)
            {
            }
        });
        goalSelector.addGoal(5, new ReturnToPostGoal());
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** @return how full its section's cell is, from 0 to 1, as it last read it */
    public float fill()
    {
        return entityData.get(DATA_FILL);
    }

    /** @return whether it fights without power, slow and weak and its firebox open */
    public boolean isBanked()
    {
        return entityData.get(DATA_BANKED);
    }

    /** @return {@link #RAM_NONE}, {@link #RAM_WIND} or {@link #RAM_LUNGE} */
    public int ramPhase()
    {
        return entityData.get(DATA_RAM);
    }

    /** @return how much faster it moves and harder it hits than on a half full cell, as it burns now */
    public float stoke()
    {
        return stoke;
    }

    /** @return how it burns: from a dry cell to a full one with power, and banked without */
    public static float stoke(boolean banked, float fill)
    {
        if (banked)
            return SecurityBalance.STOKER_BANKED_SPEED;
        return fill < 0.5F ? Mth.lerp(fill * 2, SecurityBalance.STOKER_STOKE_EMPTY, 1) : Mth.lerp(fill * 2 - 1, 1, SecurityBalance.STOKER_STOKE_FULL);
    }

    /** @return how hard it rams for how it burns: halved banked, else as fast as it moves */
    public static float ramStoke(boolean banked, float fill)
    {
        return banked ? SecurityBalance.STOKER_BANKED_DAMAGE : stoke(false, fill);
    }

    @Override
    protected net.minecraft.world.phys.Vec3 vent()
    {
        // Its stack, at the back of its dome
        var back = Vec3.directionFromRotation(0, yBodyRot).scale(-0.2);
        return position().add(back.x, getBbHeight() * 0.98, back.z);
    }

    @Override
    protected void serverTick(ServerLevel level)
    {
        FightParties.tick(this);
        if (ramCooldown > 0)
            ramCooldown--;
        var key = link().key();
        var security = UnderwaySecurity.of(level);
        boolean live = isLive();
        float fill = !live ? 0 : key != null && security != null ? security.fill(level, key) : 1;
        entityData.set(DATA_FILL, fill);
        boolean banked = isAwake() && !live;
        if (banked != isBanked())
        {
            entityData.set(DATA_BANKED, banked);
            if (banked)
            {
                // Its fire sinks and its firebox door falls open
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.IRON_DOOR_OPEN, getSoundSource(), 1.0F, 0.5F);
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.FIRE_EXTINGUISH, getSoundSource(), 1.0F, 0.6F);
            }
        }
        if (tickCount % STOKE_EVERY == 0)
            burn(banked, fill);
        // It burns its cell while it fights
        if (live && isUnderPressure() && getTarget() != null && key != null && security != null)
            security.burn(level, key, (SecurityBalance.STOKER_BURN - 1) * SecurityBalance.DRAIN_PER_TICK);

        if (!isAwake())
            return;
        if (live && tickCount % ROAR_EVERY == 0)
            level.playSound(null, getX(), getY() + FIREBOX_HEIGHT, getZ(), VoidHeartSounds.STOKER_ROAR, getSoundSource(), 1.2F, 0.8F + 0.4F * fill);
        if (banked && tickCount % EMBERS_EVERY == 0)
            level.playSound(null, getX(), getY() + FIREBOX_HEIGHT, getZ(), VoidHeartSounds.STOKER_EMBERS, getSoundSource(), 0.8F, 0.9F);
        if (live && isUnderPressure() && getTarget() != null && --whistleIn <= 0)
        {
            whistleIn = SecurityBalance.STOKER_WHISTLE_EVERY;
            whistle(level, 1.0F);
        }
        if (live && tickCount % 4 == 0)
        {
            var stack = vent();
            level.sendParticles(ParticleTypes.LARGE_SMOKE, stack.x, stack.y, stack.z, 1, 0.05, 0.05, 0.05, 0.01 + 0.02 * fill);
        }
    }

    /** Shrills its whistle, a jet of steam leaving its stack. */
    private void whistle(ServerLevel level, float pitch)
    {
        var stack = vent();
        level.playSound(null, stack.x, stack.y, stack.z, VoidHeartSounds.STOKER_WHISTLE, getSoundSource(), 2.0F, pitch);
        level.sendParticles(ParticleTypes.CLOUD, stack.x, stack.y + 0.2, stack.z, 8, 0.05, 0.3, 0.05, 0.04);
    }

    /** Sets its speed and its blows for how it burns. */
    private void burn(boolean banked, float fill)
    {
        stoke = stoke(banked, fill);
        set(Attributes.MOVEMENT_SPEED, stoke);
        set(Attributes.ATTACK_DAMAGE, ramStoke(banked, fill));
    }

    private void set(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, float times)
    {
        var instance = getAttribute(attribute);
        if (instance == null)
            return;
        instance.removeModifier(STOKE_ID);
        if (Math.abs(times - 1) > 1.0E-3)
            instance.addTransientModifier(new AttributeModifier(STOKE_ID, times - 1, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        // Banked, its firebox door hangs open and every blow tells twice over
        if (isBanked() && isUnderPressure())
            damage *= SecurityBalance.STOKER_BANKED_HURT;
        return super.hurtServer(level, source, damage);
    }

    @Override
    protected void wreck(ServerLevel level)
    {
        super.wreck(level);
        // Its boiler gives way: a last scream of steam and its fire spilled across the floor
        var firebox = firebox();
        level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + getBbHeight() * 0.6, getZ(), 40, 0.6, 0.6, 0.6, 0.08);
        level.sendParticles(ParticleTypes.LAVA, firebox.x, firebox.y, firebox.z, 12, 0.3, 0.2, 0.3, 0.1);
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.STOKER_WHISTLE, getSoundSource(), 2.5F, 0.5F);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), getSoundSource(), 0.8F, 1.4F);
    }

    /** @return the middle of its firebox door */
    public Vec3 firebox()
    {
        var forward = Vec3.directionFromRotation(0, yBodyRot);
        return position().add(forward.x * FIREBOX_OUT, FIREBOX_HEIGHT, forward.z * FIREBOX_OUT);
    }

    @Override
    protected void clientTick()
    {
        doorO = door;
        door = Math.clamp(door + (isBanked() ? 0.08F : -0.15F), 0, 1);
        ramO = ram;
        int phase = ramPhase();
        float wanted = phase == RAM_WIND ? -1 : phase == RAM_LUNGE ? 1 : 0;
        ram += (wanted - ram) * (phase == RAM_LUNGE ? 0.6F : 0.25F);
        // Embers drift out of its open firebox
        if (isBanked() && random.nextInt(3) == 0)
        {
            var firebox = firebox();
            level().addParticle(random.nextInt(4) == 0 ? ParticleTypes.LAVA : ParticleTypes.SMALL_FLAME, firebox.x + (random.nextDouble() - 0.5) * 0.4, firebox.y,
                    firebox.z + (random.nextDouble() - 0.5) * 0.4, 0, 0.02, 0);
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.store("fight_party", FightParty.CODEC, fightParty);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        input.read("fight_party", FightParty.CODEC).ifPresent(fightParty::copyFrom);
    }

    @Override
    protected void playStepSound(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState block)
    {
        playSound(SoundEvents.IRON_GOLEM_STEP, 1.0F, 0.6F);
    }

    /**
     * Rams whoever it hunts once they are in reach: draws back on its legs with its whistle shrieking, which is the tell, then lunges along the way it
     * faced as it drew back, striking whatever it meets once.
     */
    private class RamGoal extends Goal
    {
        private final Set<Entity> struck = new HashSet<>();
        private int wind;
        private int lunge;
        private Vec3 way = Vec3.ZERO;

        RamGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse()
        {
            var target = getTarget();
            return target != null && target.isAlive() && ramCooldown <= 0 && distanceTo(target) <= SecurityBalance.STOKER_RAM_REACH + target.getBbWidth() / 2
                    && getSensing().hasLineOfSight(target);
        }

        @Override
        public boolean canContinueToUse()
        {
            return wind > 0 || lunge > 0;
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void start()
        {
            getNavigation().stop();
            wind = SecurityBalance.STOKER_RAM_WIND_TICKS;
            lunge = 0;
            struck.clear();
            entityData.set(DATA_RAM, RAM_WIND);
            whistle((ServerLevel) level(), 1.4F);
        }

        @Override
        public void tick()
        {
            // Running goals tick between the checks that would stop them, so nothing may start once this goal is due to stop
            if (!canContinueToUse())
                return;
            var level = (ServerLevel) level();
            if (wind > 0)
            {
                var target = getTarget();
                if (target != null)
                {
                    getLookControl().setLookAt(target, 30, 30);
                    float yaw = (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90;
                    setYRot(Mth.approachDegrees(getYRot(), yaw, 12));
                    setYBodyRot(getYRot());
                }
                if (wind % 3 == 0)
                    steam(level, 2);
                if (--wind > 0)
                    return;
                way = target != null ? new Vec3(target.getX() - getX(), 0, target.getZ() - getZ()) : Vec3.directionFromRotation(0, yBodyRot);
                way = way.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0, yBodyRot) : way.normalize();
                lunge = SecurityBalance.STOKER_RAM_LUNGE_TICKS;
                entityData.set(DATA_RAM, RAM_LUNGE);
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.PISTON_EXTEND, getSoundSource(), 1.5F, 0.5F);
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.IRON_GOLEM_ATTACK, getSoundSource(), 1.5F, 0.6F);
            }
            double speed = SecurityBalance.STOKER_RAM_LUNGE_SPEED * stoke;
            setDeltaMovement(way.x * speed, getDeltaMovement().y, way.z * speed);
            // It reaches a step down as well, as when it stands on a crate over whoever it rams
            var reach = getBoundingBox().inflate(0.3, 0, 0.3).expandTowards(way.scale(0.6)).expandTowards(0, -RAM_BELOW, 0);
            for (var hit : level.getEntitiesOfClass(LivingEntity.class, reach, Stoker.this::canRam))
            {
                if (struck.add(hit))
                    doHurtTarget(level, hit);
            }
            lunge--;
        }

        @Override
        public void stop()
        {
            wind = 0;
            lunge = 0;
            ramCooldown = SecurityBalance.STOKER_RAM_COOLDOWN;
            entityData.set(DATA_RAM, RAM_NONE);
        }
    }

    private boolean canRam(LivingEntity hit)
    {
        return hit != this && hit.isAlive() && !(hit instanceof SecurityMob) && !(hit instanceof MountedUnit) && !(hit instanceof Player player && player.isSpectator());
    }
}
