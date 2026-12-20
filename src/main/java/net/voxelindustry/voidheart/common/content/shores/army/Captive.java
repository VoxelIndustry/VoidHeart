package net.voxelindustry.voidheart.common.content.shores.army;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.shores.ShoresMuster;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/**
 * One of the people of a taken world, held in a muster's pen until it is herded into a kiln to come out Taken. It never fights; it shuffles about its pit
 * with its wrists bound. Freed by a hand laid on it, it straightens and comes apart into pale dust, gone from the void's hold; freed or killed, it is one
 * Taken fewer the muster can make. One the kilns have taken leaves its pen once nobody is near to see it go. One brought down a drove road in a coffle
 * ({@link Coffles}) walks where it is led, roped by the wrists to the one ahead, until it is let into an empty place in the pens and walks to it.
 */
public class Captive extends PathfinderMob
{
    private static final EntityDataAccessor<Byte>    DATA_ORIGIN   = SynchedEntityData.defineId(Captive.class, EntityDataSerializers.BYTE);
    /** The id of the captive ahead of it in its coffle, roped to its wrists, or -1. */
    private static final EntityDataAccessor<Integer> DATA_ROPED_TO = SynchedEntityData.defineId(Captive.class, EntityDataSerializers.INT);

    private static final double HEALTH       = 20;
    private static final double SPEED        = 0.18;
    private static final double SHUFFLE      = 0.55;
    /** How far from its pen's middle it wanders: the pit's floor, off the stair. */
    private static final int    PEN_REACH    = 2;
    /** How often it asks whether the kilns have taken it, and how near a player keeps it in its pen until they go. */
    private static final int    CHECK_TICKS  = 40;
    private static final double SEEN_WITHIN  = 24;
    private static final int    FREED_DUST   = 24;
    /** How far it finds its way in one go, so it can walk from the gate to its pen. */
    private static final double FOLLOW       = 64;
    /** How long one let into the pens takes to walk to its place before it is set there, once nobody is near to see. */
    private static final int    SETTLE_WAIT  = 90 * 20;
    /** How far up the muster's road one let into the pens walks in one leg, and how near its pen's depth it turns off toward it. */
    private static final double SETTLE_LEG   = 12;
    private static final double TURN_OFF     = 2;

    /** The muster's number for it, or -1 for one not placed by a muster. */
    private int                captive = -1;
    private int                dominion;
    private @Nullable BlockPos pen;
    /** Whether it walks in a coffle, not yet let into the pens. */
    private boolean            coffled;
    /** Where it is led, by its coffle or to its place in the pens, and how fast. */
    private @Nullable Vec3     led;
    private double             ledSpeed = 1;
    /** For one let into the pens, when, so it is set in its place if it takes too long walking there, and the place. */
    private long               settling = -1;
    private @Nullable Vec3     settleTo;

    public Captive(EntityType<? extends Captive> type, Level level)
    {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, HEALTH)
                .add(Attributes.MOVEMENT_SPEED, SPEED)
                .add(Attributes.FOLLOW_RANGE, FOLLOW);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_ORIGIN, (byte) 0);
        builder.define(DATA_ROPED_TO, -1);
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LedGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, SHUFFLE));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 6));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    public TakenOrigin origin()
    {
        return TakenOrigin.byIndex(entityData.get(DATA_ORIGIN));
    }

    public void setOrigin(TakenOrigin origin)
    {
        entityData.set(DATA_ORIGIN, (byte) origin.ordinal());
    }

    /** Holds it in a muster's pen as that muster's captive by its number. */
    public void hold(int dominion, int captive, BlockPos pen)
    {
        this.dominion = dominion;
        this.captive = captive;
        this.pen = pen.immutable();
        setHomeTo(this.pen, PEN_REACH);
    }

    public int captive()
    {
        return captive;
    }

    /** Takes it into a coffle, to walk where it is led. */
    public void coffle()
    {
        coffled = true;
    }

    public boolean coffled()
    {
        return coffled;
    }

    /** Leads it toward a place at a pace, or lets it stand with none. */
    public void lead(@Nullable Vec3 to, double speed)
    {
        led = to;
        ledSpeed = speed;
    }

    /** Ropes its wrists to the captive ahead of it, or cuts the rope. */
    public void ropeTo(@Nullable Captive ahead)
    {
        entityData.set(DATA_ROPED_TO, ahead == null ? -1 : ahead.getId());
    }

    /** The id of the captive its rope runs to, or -1. */
    public int ropedTo()
    {
        return entityData.get(DATA_ROPED_TO);
    }

    /** Lets it out of its coffle into an empty place in a muster's pen: its rope is cut and it walks to the place, to be held there by its number. */
    public void settle(int dominion, int captive, BlockPos pen, Vec3 place)
    {
        hold(dominion, captive, pen);
        coffled = false;
        ropeTo(null);
        settleTo = place;
        ledSpeed = 1;
        settling = level().getGameTime();
        led = place;
    }

    /** Where one let into the pens walks next: up the muster's road a leg at a time to its pen's depth, then across to its place. */
    private @Nullable Vec3 settleLeg(ServerLevel level)
    {
        var to = settleTo;
        if (to == null)
            return null;
        var muster = ShoresPlan.of(level.getSeed()).muster(dominion);
        if (muster == null)
            return to;
        double inland = -getZ();
        double penInland = -to.z;
        boolean onRoad = Math.abs(getX() - (muster.axis() + 0.5)) <= ShoresMuster.ROAD_HALF + 0.5;
        if (!onRoad || inland >= penInland - TURN_OFF)
            return to;
        int next = (int) Math.floor(Math.min(penInland, inland + SETTLE_LEG));
        return new Vec3(muster.axis() + 0.5, muster.floorAt(next), -next + 0.5);
    }

    public int dominion()
    {
        return dominion;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand)
    {
        if (player.isSpectator())
            return InteractionResult.PASS;
        if (level() instanceof ServerLevel level)
            free(level);
        return InteractionResult.SUCCESS;
    }

    /** Lets it go: it comes apart into pale dust, and its muster has one captive fewer to make Taken of. */
    public void free(ServerLevel level)
    {
        lost(level);
        level.sendParticles(ParticleTypes.WHITE_ASH, getX(), getY() + getBbHeight() / 2, getZ(), FREED_DUST, 0.3, 0.6, 0.3, 0.02);
        level.sendParticles(ParticleTypes.POOF, getX(), getY() + getBbHeight() / 2, getZ(), 6, 0.2, 0.4, 0.2, 0.01);
        level.playSound(null, blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.NEUTRAL, 1, 0.8F);
        discard();
    }

    @Override
    public void die(DamageSource source)
    {
        super.die(source);
        if (level() instanceof ServerLevel level)
            lost(level);
    }

    private void lost(ServerLevel level)
    {
        if (captive < 0)
            return;
        MusterState.get(level.getServer()).lose(dominion, captive);
        MusterWaves.unreserve(dominion, captive);
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        // One left over from a coffle no longer walking, as when the server stopped with it on the road, was never brought down
        if (coffled && !Coffles.leads(this))
        {
            discard();
            return;
        }
        if (settling >= 0 && settleTo != null)
        {
            if (level.getGameTime() - settling > SETTLE_WAIT && level.getNearestPlayer(this, SEEN_WITHIN) == null)
            {
                snapTo(settleTo.x, settleTo.y, settleTo.z, getYRot(), 0);
                getNavigation().stop();
                settled();
            }
            else if (tickCount % 10 == 0 && led != null)
                led = settleLeg(level);
        }
        if (pen != null && !hasHome())
            setHomeTo(pen, PEN_REACH);
        // Taken to a kiln for a wave: it goes once nobody is near enough to see its pen empty
        if (captive >= 0 && tickCount % CHECK_TICKS == 0 && MusterState.get(level.getServer()).gone(dominion, captive)
                && !MusterWaves.reserves(dominion, captive) && level.getNearestPlayer(this, SEEN_WITHIN) == null)
            discard();
    }

    @Override
    public boolean removeWhenFarAway(double distance)
    {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putByte("origin", entityData.get(DATA_ORIGIN));
        output.putInt("captive", captive);
        output.putInt("dominion", dominion);
        output.putBoolean("coffled", coffled);
        if (settleTo != null)
            output.store("settle_to", Vec3.CODEC, settleTo);
        if (pen != null)
            output.store("pen", BlockPos.CODEC, pen);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        entityData.set(DATA_ORIGIN, input.getByteOr("origin", (byte) 0));
        captive = input.getIntOr("captive", -1);
        dominion = input.getIntOr("dominion", 0);
        pen = input.read("pen", BlockPos.CODEC).orElse(null);
        coffled = input.getBooleanOr("coffled", false);
        // One saved on its way to its place in the pens is set there once nobody is near
        settleTo = input.read("settle_to", Vec3.CODEC).orElse(null);
        settling = settleTo == null ? -1 : 0;
        led = settleTo;
    }

    /** It stands in its place in the pens, led no further. */
    private void settled()
    {
        led = null;
        settleTo = null;
        settling = -1;
    }

    /** Whether it is walking to its place in the pens. */
    public boolean settling()
    {
        return settling >= 0;
    }

    /** Where it is led: its place in its coffle, or its place in the pens once let in. */
    private final class LedGoal extends Goal
    {
        private static final int    REPATH_TICKS = 10;
        /** How near its place it walks straight to it, and how near counts as there. */
        private static final double CLOSE        = 2.5;
        private static final double THERE        = 0.3;
        private static final double SETTLED      = 0.8;

        private int repath;

        LedGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            return led != null;
        }

        @Override
        public void start()
        {
            repath = 0;
        }

        @Override
        public void tick()
        {
            var to = led;
            if (to == null)
                return;
            double dx = to.x - getX();
            double dz = to.z - getZ();
            double flat = dx * dx + dz * dz;
            if (settling >= 0 && to == settleTo && flat < SETTLED * SETTLED && Math.abs(to.y - getY()) < 1)
            {
                settled();
                getNavigation().stop();
                return;
            }
            if (flat < CLOSE * CLOSE && Math.abs(to.y - getY()) < 1.5)
            {
                if (!getNavigation().isDone())
                    getNavigation().stop();
                if (flat > THERE * THERE)
                    getMoveControl().setWantedPosition(to.x, to.y, to.z, ledSpeed);
                return;
            }
            if (--repath > 0 && !getNavigation().isDone())
                return;
            repath = REPATH_TICKS;
            getNavigation().moveTo(to.x, to.y, to.z, ledSpeed);
        }

        @Override
        public void stop()
        {
            getNavigation().stop();
        }
    }

    @Override
    public @Nullable SoundEvent getAmbientSound()
    {
        return VoidHeartSounds.CAPTIVE.ambient();
    }

    @Override
    public SoundEvent getHurtSound(DamageSource source)
    {
        return VoidHeartSounds.CAPTIVE.hurt();
    }

    @Override
    public SoundEvent getDeathSound()
    {
        return VoidHeartSounds.CAPTIVE.death();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state)
    {
        playSound(VoidHeartSounds.CAPTIVE.step(), 0.12F, 1);
    }

    @Override
    public int getAmbientSoundInterval()
    {
        return 240;
    }
}
