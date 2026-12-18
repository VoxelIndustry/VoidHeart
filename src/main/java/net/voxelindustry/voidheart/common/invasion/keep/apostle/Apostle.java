package net.voxelindustry.voidheart.common.invasion.keep.apostle;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.fight.FightParties;
import net.voxelindustry.voidheart.common.content.fight.FightParty;
import net.voxelindustry.voidheart.common.content.fight.PartyBoss;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepTroop;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

import java.util.EnumSet;

/**
 * The keep's mad preacher, a crown of five skull faces under one deep hood, which manifests in the keep's top hall once the city has risen. One face at a
 * time turns forward to preach, its jaw working and its eyes lit. It strikes with its crozier, and as its health falls its fight grows by thirds
 * ({@link ApostleFight}): it fills the hall with a false court seen by each player alone, then folds the hall about them, then drives the Fallen near it
 * into a frenzy and raises those that fell.
 * <p>
 * Its doubles are Apostles too, made illusions of one player's: they turn another face forward than the real one, which is their only tell, and the
 * voice comes from the real one alone. What it does over the fight is run by {@link KeepApostles}; it is never saved, and manifests again whole if its
 * hall is left.
 */
public class Apostle extends KeepTroop implements PartyBoss
{
    private static final EntityDataAccessor<Byte> DATA_FACE = SynchedEntityData.defineId(Apostle.class, EntityDataSerializers.BYTE);

    private static final int    EXPERIENCE = 120;
    private static final float  SMITE_ARC  = 0.35F;
    /** How fast its crown turns a face forward, in degrees a tick, and its crozier lifts. */
    private static final float  CROWN_TURN = 14;
    private static final float  LIFT_RATE  = 1F / ApostleBalance.SMITE_WIND_UP;

    private final FightParty      fightParty = new FightParty();
    private final ServerBossEvent bossEvent  = new ServerBossEvent(getUUID(), getDisplayName(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_6);

    /** The keep it serves, by node; 0 for one set down by hand. */
    private long keepNode;
    /** Which of its seer's doubles it is, for the face it turns; -1 for the real one. */
    private int  which = -1;
    private int  begun;
    private int  smiteRest;
    private long nextFace;
    /** Client only: its own tick count when it last turned a face forward, so its jaw works a while after. */
    public int   faceTurnedSeen = -100;
    private int  shownFace = -1;
    /** Client only: how far round its crown stands, in degrees, turning toward its face forward, and how far its crozier is lifted. */
    public float crownTurn;
    public float crownTurnO;
    public float windUp;
    public float windUpO;

    public Apostle(EntityType<? extends Apostle> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
        bossEvent.setVisible(true);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(ApostleBalance.HEALTH, ApostleBalance.DAMAGE, ApostleBalance.SPEED)
                .add(Attributes.ARMOR, ApostleBalance.ARMOR)
                .add(Attributes.ARMOR_TOUGHNESS, 4)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.9)
                .add(Attributes.FOLLOW_RANGE, 32);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_FACE, (byte) 0);
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(2, new SmiteGoal());
        addTroopGoals();
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.APOSTLE;
    }

    @Override
    public FightParty fightParty()
    {
        return fightParty;
    }

    @Override
    public double healthPerMate()
    {
        return ApostleBalance.HEALTH_PER_MATE;
    }

    /** Which of its five faces is turned forward. */
    public int face()
    {
        return entityData.get(DATA_FACE);
    }

    public void setFace(int face)
    {
        entityData.set(DATA_FACE, (byte) Math.floorMod(face, ApostleBalance.FACES));
    }

    public long keepNode()
    {
        return keepNode;
    }

    public void setKeepNode(long keepNode)
    {
        this.keepNode = keepNode;
    }

    /** Makes it one of a player's doubles of the real one, turning the face that fits its place among them. */
    public void makeDouble(ServerPlayer seer, Apostle real, int which)
    {
        this.which = which;
        keepNode = real.keepNode;
        makeIllusion(seer);
        bossEvent.setVisible(false);
        setFace(ApostleFight.doubleFace(real.face(), which));
    }

    public int which()
    {
        return which;
    }

    /** The parts of its fight under way, kept once begun. */
    public int parts()
    {
        begun = ApostleFight.parts((double) getHealth() / getMaxHealth(), begun);
        return begun;
    }

    /** Begins a part of its fight at once, for review. */
    public void begin(int part)
    {
        begun |= part;
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (smiteRest > 0)
            smiteRest--;
        if (isIllusion())
            return;
        FightParties.tick(this);
        bossEvent.setProgress(getHealth() / getMaxHealth());
        long now = level.getGameTime();
        if (now >= nextFace)
        {
            nextFace = now + ApostleFight.faceTurnIn(random.nextLong());
            turnFace(level, (face() + 1 + random.nextInt(ApostleBalance.FACES - 1)) % ApostleBalance.FACES);
        }
    }

    /** Turns another face forward to preach a line, and the doubles turn theirs to keep apart from it. */
    public void turnFace(ServerLevel level, int face)
    {
        setFace(face);
        level.playSound(null, getX(), getEyeY(), getZ(), sounds().ambient(), SoundSource.HOSTILE, 2, 0.6F + random.nextFloat() * 0.3F);
        KeepApostles.facesTurned(level, this);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (level().isClientSide())
        {
            int face = face();
            if (face != shownFace)
            {
                if (shownFace >= 0)
                    faceTurnedSeen = tickCount;
                else
                    crownTurn = crownTurnO = face * 360F / ApostleBalance.FACES;
                shownFace = face;
            }
            crownTurnO = crownTurn;
            crownTurn += net.minecraft.util.Mth.clamp(net.minecraft.util.Mth.wrapDegrees(face * 360F / ApostleBalance.FACES - crownTurn), -CROWN_TURN, CROWN_TURN);
            windUpO = windUp;
            windUp = net.minecraft.util.Mth.approach(windUp, hasPose(WINDING) ? 1 : 0, LIFT_RATE);
        }
    }

    /** Never saved: one whose hall was left manifests again whole. */
    @Override
    public boolean shouldBeSaved()
    {
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && !isIllusion())
            KeepApostles.hurt(level, this);
        return hurt;
    }

    @Override
    public void die(DamageSource source)
    {
        super.die(source);
        if (level() instanceof ServerLevel level && !isIllusion())
            KeepApostles.fell(level, this);
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player)
    {
        super.startSeenByPlayer(player);
        if (!isIllusion())
            bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player)
    {
        super.stopSeenByPlayer(player);
        bossEvent.removePlayer(player);
    }

    @Override
    public void remove(RemovalReason reason)
    {
        super.remove(reason);
        bossEvent.removeAllPlayers();
    }

    /**
     * Walks at its foe, then lifts its crozier and brings it down on everyone in reach before it: an illusion only on its seer, at its share of the
     * real blow.
     */
    private final class SmiteGoal extends Goal
    {
        private int ticks = -1;
        private int repath;

        SmiteGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            var foe = getTarget();
            return foe != null && foe.isAlive() && !isUnmade() && !hasPose(RISING);
        }

        @Override
        public boolean canContinueToUse()
        {
            // An unmade double never finishes its blow on the one who saw it
            return ticks >= 0 && !isUnmade() || canUse();
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void start()
        {
            ticks = -1;
            repath = 0;
        }

        @Override
        public void stop()
        {
            ticks = -1;
            setPose(WINDING, false);
            getNavigation().stop();
        }

        @Override
        public void tick()
        {
            // Running goals tick between the checks that would stop them, so nothing may start once this goal is due to stop
            if (!canContinueToUse())
                return;
            var foe = getTarget();
            if (ticks >= 0)
            {
                if (foe != null)
                    getLookControl().setLookAt(foe, 30, 30);
                if (++ticks >= ApostleBalance.SMITE_WIND_UP)
                {
                    if (level() instanceof ServerLevel level)
                        smite(level);
                    ticks = -1;
                    setPose(WINDING, false);
                    smiteRest = ApostleBalance.SMITE_REST;
                }
                return;
            }
            if (foe == null)
                return;
            getLookControl().setLookAt(foe, 30, 30);
            double reach = ApostleBalance.SMITE_REACH;
            if (distanceToSqr(foe) <= reach * reach && smiteRest <= 0 && getSensing().hasLineOfSight(foe))
            {
                ticks = 0;
                getNavigation().stop();
                setPose(WINDING, true);
                playSound(SoundEvents.EVOKER_PREPARE_ATTACK, 1.2F, 0.6F);
                return;
            }
            if (--repath <= 0 || getNavigation().isDone())
            {
                getNavigation().moveTo(foe, 1.1);
                repath = 10;
            }
        }

        private void smite(ServerLevel level)
        {
            swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
            var facing = Vec3.directionFromRotation(0, yBodyRot);
            float damage = (float) getAttributeValue(Attributes.ATTACK_DAMAGE);
            double reach = ApostleBalance.SMITE_REACH;
            for (var other : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(reach), EntitySelector.NO_CREATIVE_OR_SPECTATOR))
            {
                if (other == Apostle.this || !(other instanceof Player) && other != getTarget() || !canAttack(other))
                    continue;
                var toward = other.position().subtract(position()).multiply(1, 0, 1);
                if (toward.lengthSqr() > reach * reach || toward.lengthSqr() > 1.0E-4 && facing.dot(toward.normalize()) < SMITE_ARC)
                    continue;
                other.hurtServer(level, damageSources().mobAttack(Apostle.this), damage);
                other.knockback(0.8, -facing.x, -facing.z, damageSources().mobAttack(Apostle.this), damage);
            }
            playSound(SoundEvents.MACE_SMASH_GROUND, 1.2F, 0.7F);
            if (!isIllusion())
                level.sendParticles(ParticleTypes.SCULK_SOUL, getX() + facing.x * 1.6, getY() + 0.2, getZ() + facing.z * 1.6, 6, 0.5, 0.1, 0.5, 0.02);
        }
    }

}
