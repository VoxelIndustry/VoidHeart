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
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

/**
 * One of the people of a taken world, held in a muster's pen until it is herded into a kiln to come out Taken. It never fights; it shuffles about its pit
 * with its wrists bound. Freed by a hand laid on it, it straightens and comes apart into pale dust, gone from the void's hold; freed or killed, it is one
 * Taken fewer the muster can make. One the kilns have taken leaves its pen once nobody is near to see it go.
 */
public class Captive extends PathfinderMob
{
    private static final EntityDataAccessor<Byte> DATA_ORIGIN = SynchedEntityData.defineId(Captive.class, EntityDataSerializers.BYTE);

    private static final double HEALTH       = 20;
    private static final double SPEED        = 0.18;
    private static final double SHUFFLE      = 0.55;
    /** How far from its pen's middle it wanders: the pit's floor, off the stair. */
    private static final int    PEN_REACH    = 2;
    /** How often it asks whether the kilns have taken it, and how near a player keeps it in its pen until they go. */
    private static final int    CHECK_TICKS  = 40;
    private static final double SEEN_WITHIN  = 24;
    private static final int    FREED_DUST   = 24;

    /** The muster's number for it, or -1 for one not placed by a muster. */
    private int                captive = -1;
    private int                dominion;
    private @Nullable BlockPos pen;

    public Captive(EntityType<? extends Captive> type, Level level)
    {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, HEALTH)
                .add(Attributes.MOVEMENT_SPEED, SPEED);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_ORIGIN, (byte) 0);
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(0, new FloatGoal(this));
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
