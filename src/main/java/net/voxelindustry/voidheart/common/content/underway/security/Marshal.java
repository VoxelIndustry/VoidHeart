package net.voxelindustry.voidheart.common.content.underway.security;

import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.fight.FightParties;
import net.voxelindustry.voidheart.common.content.fight.FightParty;
import net.voxelindustry.voidheart.common.content.fight.PartyBoss;
import net.voxelindustry.voidheart.common.content.underway.MarshalMark;
import net.voxelindustry.voidheart.common.content.underway.SecurityBalance;
import net.voxelindustry.voidheart.common.content.underway.UnderwaySecurity;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A hub's head unit: a tall command automaton in banded brass skirts, a signal lamp behind amber shutters for a head and a sabre-lance in its hand. Its
 * shutters clack, and every unit of its section near enough answers with a click, so it is heard before it is met.
 * <p>
 * Every ten seconds it signals a player it sees, its shutters clattering at them for a second down a beam of its lamp; if it still sees them then, they
 * are marked. Every unit of its section turns on whom it marked and knows where they are, guns bear on them when they can, and the mortars shell them
 * behind any cover (see {@link MarshalMark}). The mark passes at once to whoever strikes it, so one player of a party can draw the section on purpose, and
 * it fades once it has lost sight of whom it marked for four seconds.
 * <p>
 * When its health first falls to half it calls its section's reserve, a wave as a newcomer would bring, stood up out of sight even in a fight alone, its
 * lamp sweeping the ceiling as it calls. It stands up to a party as the Mess does, and is never refitted, rebuilt or posted in a wave.
 */
public class Marshal extends SecurityMob implements PartyBoss
{
    public static final float WIDTH = 1.0F;
    public static final float HEIGHT = 2.8F;
    public static final float EYE_HEIGHT = 2.45F;
    /** Where its lamp is, over its feet: what it signals from, and where its beam leaves. */
    public static final double LAMP_HEIGHT = 2.56;
    private static final double LENS_AHEAD = 0.3;

    private static final EntityDataAccessor<Integer> DATA_SIGNAL = SynchedEntityData.defineId(Marshal.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_CALL = SynchedEntityData.defineId(Marshal.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_MARKED = SynchedEntityData.defineId(Marshal.class, EntityDataSerializers.INT);

    private static final int CLATTER_EVERY = 3;
    private static final int TOLL_EVERY = 12;
    /** How far a click travels in a tick, so the units' answers come back nearest first. */
    private static final double ANSWER_SPEED = 8;

    private final FightParty fightParty = new FightParty();
    /** Whom it is signalling, while its shutters clatter at them. */
    private @Nullable Player signalled;
    private int nextSignal = SecurityBalance.MARSHAL_SIGNAL_EVERY / 2;
    private boolean calledReserve;
    /** The clicks its section's units are still to answer with, each when its tick comes. */
    private final List<Answer> answers = new ArrayList<>();

    /** Kept by the client for show: how far its shutters are open, and how far round its lamp has swept the ceiling as it calls. */
    public float shutters;
    public float shuttersO;
    public float sweep;
    public float sweepO;

    private record Answer(long at, Vec3 where)
    {
    }

    public Marshal(EntityType<? extends Marshal> type, Level level)
    {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, SecurityBalance.MARSHAL_HEALTH)
                .add(Attributes.ATTACK_DAMAGE, SecurityBalance.MARSHAL_LANCE_DAMAGE)
                .add(Attributes.ATTACK_KNOCKBACK, 1)
                .add(Attributes.MOVEMENT_SPEED, SecurityBalance.MARSHAL_SPEED)
                .add(Attributes.ARMOR, SecurityBalance.MARSHAL_ARMOUR)
                .add(Attributes.ARMOR_TOUGHNESS, 6)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(Attributes.FOLLOW_RANGE, SecurityBalance.MARSHAL_SIGHT)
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
        return SecurityBalance.MARSHAL_WAKE_TICKS;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData)
    {
        super.defineSynchedData(entityData);
        entityData.define(DATA_SIGNAL, 0);
        entityData.define(DATA_CALL, 0);
        entityData.define(DATA_MARKED, -1);
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(3, new KickGoal(this, false));
        goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(5, new ReturnToPostGoal());
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** @return ticks its shutters still clatter at whom it signals, 0 when it signals no one */
    public int signalTicks()
    {
        return entityData.get(DATA_SIGNAL);
    }

    /** @return ticks its lamp still sweeps the ceiling as it calls the reserve, 0 when it does not */
    public int callTicks()
    {
        return entityData.get(DATA_CALL);
    }

    /** @return the id of whom it marked, while the mark holds, or -1 */
    public int markedId()
    {
        return entityData.get(DATA_MARKED);
    }

    /** @return whether it has called its section's reserve */
    public boolean hasCalledReserve()
    {
        return calledReserve;
    }

    @Override
    public Vec3 muzzle()
    {
        // Its beam leaves the lens of its lamp
        var ahead = Vec3.directionFromRotation(getXRot(), getYHeadRot()).scale(LENS_AHEAD);
        return position().add(ahead.x, LAMP_HEIGHT + ahead.y, ahead.z);
    }

    @Override
    protected Vec3 vent()
    {
        var back = Vec3.directionFromRotation(0, yBodyRot).scale(-0.3);
        return position().add(back.x, getBbHeight() * 0.72, back.z);
    }

    @Override
    protected void serverTick(ServerLevel level)
    {
        FightParties.tick(this);
        var key = link().key();
        var security = UnderwaySecurity.of(level);
        playAnswers(level);
        if (!isUnderPressure() || key == null || security == null)
        {
            stopSignal();
            entityData.set(DATA_MARKED, -1);
            return;
        }

        // It keeps its mark up while it sees whom it marked
        var marked = security.marked(level, key);
        if (marked != null && hasLineOfSight(marked))
            security.markSeen(level, key, marked);
        marked = security.marked(level, key);
        entityData.set(DATA_MARKED, marked != null ? marked.getId() : -1);

        if (signalled != null)
            signal(level, security, key);
        else if (--nextSignal <= 0)
        {
            nextSignal = SecurityBalance.MARSHAL_SIGNAL_EVERY;
            var seen = seenPlayer(level);
            if (seen != null)
            {
                signalled = seen;
                entityData.set(DATA_SIGNAL, SecurityBalance.MARSHAL_SIGNAL_TICKS);
            }
        }
        if (signalled == null && tickCount % SecurityBalance.MARSHAL_CLACK_EVERY == 0)
            clack(level, key);

        int call = callTicks();
        if (call > 0)
        {
            entityData.set(DATA_CALL, call - 1);
            if (call % TOLL_EVERY == 0)
                level.playSound(null, getX(), getY() + LAMP_HEIGHT, getZ(), VoidHeartSounds.MARSHAL_CALL, getSoundSource(), 2.5F, 1.0F);
        }
    }

    /** Clatters its shutters at whom it signals, down its lamp's beam, and marks them at the end if it still sees them. */
    private void signal(ServerLevel level, UnderwaySecurity security, UnderwaySecurity.Key key)
    {
        int left = signalTicks();
        var target = signalled;
        if (target == null || !target.isAlive() || target.isSpectator() || target.isCreative())
        {
            stopSignal();
            return;
        }
        getLookControl().setLookAt(target, 30, 30);
        showAim(target.getBoundingBox().getCenter(), SecurityBalance.MARSHAL_SIGNAL_TICKS - left + 1);
        if (left % CLATTER_EVERY == 0)
            level.playSound(null, getX(), getY() + LAMP_HEIGHT, getZ(), VoidHeartSounds.MARSHAL_SHUTTER, getSoundSource(), 1.4F, 1.3F + random.nextFloat() * 0.3F);
        if (--left > 0)
        {
            entityData.set(DATA_SIGNAL, left);
            return;
        }
        if (hasLineOfSight(target) && security.mark(level, key, target))
        {
            level.playSound(null, target.getX(), target.getY(), target.getZ(), VoidHeartSounds.MARSHAL_MARK, getSoundSource(), 1.5F, 1.0F);
            answer(level, key);
        }
        stopSignal();
    }

    private void stopSignal()
    {
        signalled = null;
        entityData.set(DATA_SIGNAL, 0);
        if (aimTicks() > 0)
            showAim(Vec3.ZERO, 0);
    }

    /** @return whom it signals next: whom it hunts if it is a player it sees, else the nearest player it sees */
    private @Nullable Player seenPlayer(ServerLevel level)
    {
        if (getTarget() instanceof Player player && canSignal(player))
            return player;
        Player nearest = null;
        double sight = SecurityBalance.MARSHAL_SIGHT;
        for (var player : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(sight), this::canSignal))
        {
            if (player.distanceToSqr(this) <= sight * sight && (nearest == null || player.distanceToSqr(this) < nearest.distanceToSqr(this)))
                nearest = player;
        }
        return nearest;
    }

    private boolean canSignal(Player player)
    {
        return player.isAlive() && !player.isCreative() && !player.isSpectator() && hasLineOfSight(player);
    }

    /** Its shutters clack, and the units of its section answer. */
    private void clack(ServerLevel level, UnderwaySecurity.Key key)
    {
        level.playSound(null, getX(), getY() + LAMP_HEIGHT, getZ(), VoidHeartSounds.MARSHAL_SHUTTER, getSoundSource(), 1.2F, 0.85F + random.nextFloat() * 0.1F);
        answer(level, key);
    }

    /** Has every unit of its section within hearing click back, nearest first. */
    private void answer(ServerLevel level, UnderwaySecurity.Key key)
    {
        long now = level.getGameTime();
        var reach = new AABB(position(), position()).inflate(SecurityBalance.MARSHAL_ANSWER_REACH);
        for (var unit : level.getEntitiesOfClass(Mob.class, reach, mob -> mob != this && mob.isAlive() && key.equals(keyOf(mob))))
            answers.add(new Answer(now + 2 + (long) (unit.distanceTo(this) / ANSWER_SPEED), unit.getEyePosition()));
    }

    private static UnderwaySecurity.@Nullable Key keyOf(Mob mob)
    {
        if (mob instanceof SecurityMob walker)
            return walker.link().key();
        return mob instanceof MountedUnit mounted ? mounted.link().key() : null;
    }

    private void playAnswers(ServerLevel level)
    {
        if (answers.isEmpty())
            return;
        long now = level.getGameTime();
        answers.removeIf(answer ->
        {
            if (answer.at() > now)
                return false;
            level.playSound(null, answer.where().x, answer.where().y, answer.where().z, VoidHeartSounds.MARSHAL_ANSWER, getSoundSource(), 0.8F, 1.2F + random.nextFloat() * 0.3F);
            return true;
        });
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        boolean hurt = super.hurtServer(level, source, damage);
        if (!hurt || !isAlive())
            return hurt;
        var key = link().key();
        var security = UnderwaySecurity.of(level);
        if (key == null || security == null)
            return true;
        // The mark passes to whoever struck it
        if (source.getEntity() instanceof Player player && !player.isCreative() && !player.isSpectator())
            security.markStruck(level, key, player);
        if (MarshalMark.callsReserve(getHealth(), getMaxHealth(), calledReserve))
            callReserve(level, security, key);
        return true;
    }

    /** Calls its section's reserve, its lamp sweeping the ceiling as its bell tolls. */
    private void callReserve(ServerLevel level, UnderwaySecurity security, UnderwaySecurity.Key key)
    {
        calledReserve = true;
        entityData.set(DATA_CALL, SecurityBalance.MARSHAL_CALL_TICKS);
        security.raiseAlarm(level, key);
        security.callReserve(level, key);
        level.playSound(null, getX(), getY() + LAMP_HEIGHT, getZ(), VoidHeartSounds.MARSHAL_CALL, getSoundSource(), 3.0F, 1.0F);
    }

    @Override
    protected void wreck(ServerLevel level)
    {
        super.wreck(level);
        var key = link().key();
        var security = UnderwaySecurity.of(level);
        if (key != null && security != null)
            security.unmark(key);
        // Its lamp bursts and its shutters fall
        var lamp = muzzle();
        level.sendParticles(ColorParticleOption.create(ParticleTypes.FLASH, 0xFFF0A030), lamp.x, lamp.y, lamp.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, lamp.x, lamp.y, lamp.z, 24, 0.3, 0.3, 0.3, 0.3);
        level.playSound(null, lamp.x, lamp.y, lamp.z, SoundEvents.GLASS_BREAK, getSoundSource(), 1.2F, 0.7F);
        level.playSound(null, lamp.x, lamp.y, lamp.z, VoidHeartSounds.MARSHAL_SHUTTER, getSoundSource(), 1.5F, 0.6F);
    }

    @Override
    protected void clientTick()
    {
        shuttersO = shutters;
        sweepO = sweep;
        // Its shutters stand open once it moves, and clatter as it signals
        float open = isUnderPressure() ? 1 : wake * 0.3F;
        if (signalTicks() > 0)
            open = (tickCount / 2) % 2 == 0 ? 1 : 0.1F;
        shutters += (open - shutters) * 0.5F;
        sweep = callTicks() > 0 ? sweep + 1 : 0;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.store("fight_party", FightParty.CODEC, fightParty);
        output.putBoolean("called_reserve", calledReserve);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        input.read("fight_party", FightParty.CODEC).ifPresent(fightParty::copyFrom);
        calledReserve = input.getBooleanOr("called_reserve", false);
    }
}
