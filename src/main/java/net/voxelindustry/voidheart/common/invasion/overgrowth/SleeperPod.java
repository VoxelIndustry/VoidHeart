package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.SickleItem;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

/**
 * Two leaves of an overgrowth's founder that shut over a creature like eyelids. Its sleeper rides in it, so the two are saved together. Shut, its
 * Monstrance has the sleeper's kind; from then on it only keeps it, until it is beaten or cut open or a strain walks it off.
 */
public class SleeperPod extends Entity
{
    public enum Phase
    {
        /** Open, for whoever is being led to it. */
        WAITING, SHUTTING, SHUT, PARTING
    }

    /** How long its leaves take to come up open, how long they then lie, and how long they take to fall apart once empty, in ticks. */
    public static final int COMES = 30, PARTS = 24, WILTS = 70;
    /** How long one waits for a creature that never comes, in ticks. */
    private static final int WAITS = 600;
    /** How long after a blow the next one tells, in ticks. */
    private static final int NUMB = 6;
    private static final int TOLD_EVERY = 20;
    /** How far past it the Verdure lies low, in blocks, and how often what grew again is pressed down, in ticks. */
    private static final int PRESSES = 2, PRESSES_EVERY = 100;
    /** How far past its ends none of it grows, in blocks. */
    private static final float UNDER = 0.4F;
    /** Told to clients as it is struck. */
    private static final byte STRUCK = 60;

    private static final EntityDataAccessor<Integer> DATA_PHASE  = SynchedEntityData.defineId(SleeperPod.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_AGE    = SynchedEntityData.defineId(SleeperPod.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FEED   = SynchedEntityData.defineId(SleeperPod.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SEED   = SynchedEntityData.defineId(SleeperPod.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float>   DATA_WIDTH  = SynchedEntityData.defineId(SleeperPod.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float>   DATA_HEIGHT = SynchedEntityData.defineId(SleeperPod.class, EntityDataSerializers.FLOAT);

    private BlockPos home = BlockPos.ZERO;
    /** For how long it has been in its phase, for how long its sleeper has slept in it, and how often it has been struck. */
    private int      age, slept, blows;
    private long     struck;
    /** For how long clients have seen it shake after a blow. */
    private int      shakes;

    public SleeperPod(EntityType<? extends SleeperPod> type, Level level)
    {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
        blocksBuilding = true;
    }

    /** Opens one for a creature on its way. */
    static SleeperPod open(ServerLevel level, OvergrowthState.Overgrowth overgrowth, BlockPos bed, Mob mob)
    {
        var pod = new SleeperPod(InvasionContent.SLEEPER_POD, level);
        pod.home = overgrowth.spot;
        pod.entityData.set(DATA_FEED, Math.max(0, Allele.of(Locus.FEED).indexOf(overgrowth.strains.getFirst().expressed(Locus.FEED))));
        pod.entityData.set(DATA_SEED, level.getRandom().nextInt(1 << 16));
        pod.entityData.set(DATA_WIDTH, mob.getBbWidth());
        pod.entityData.set(DATA_HEIGHT, mob.getBbHeight());
        // Its slit toward the way its sleeper comes, which is most often the way anybody would
        var from = mob.position().subtract(Vec3.atBottomCenterOf(bed));
        pod.snapTo(Vec3.atBottomCenterOf(bed), (float) Math.toDegrees(Math.atan2(-from.x, from.z)), 0);
        level.addFreshEntity(pod);
        pod.sound(VoidHeartSounds.POD_UNFOLDS, 1);
        pod.press(level);
        return pod;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_PHASE, 0);
        builder.define(DATA_AGE, 0);
        builder.define(DATA_FEED, 0);
        builder.define(DATA_SEED, 0);
        builder.define(DATA_WIDTH, 0.9F);
        builder.define(DATA_HEIGHT, 1.4F);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key)
    {
        super.onSyncedDataUpdated(key);
        if (DATA_WIDTH.equals(key) || DATA_HEIGHT.equals(key) || DATA_PHASE.equals(key))
            refreshDimensions();
        if (level().isClientSide() && (DATA_PHASE.equals(key) || DATA_AGE.equals(key) && Math.abs(age - entityData.get(DATA_AGE)) > 5))
            age = entityData.get(DATA_AGE);
    }

    public Phase phase()
    {
        return Phase.values()[Math.clamp(entityData.get(DATA_PHASE), 0, Phase.values().length - 1)];
    }

    private void turn(Phase to)
    {
        age = 0;
        entityData.set(DATA_AGE, 0);
        entityData.set(DATA_PHASE, to.ordinal());
    }

    /** Has the Verdure lie low round it, or nobody would ever find it. */
    private void press(ServerLevel level)
    {
        var size = size();
        Verdures.press(level, blockPosition(), size.half() / 16F + UNDER, Mth.ceil(size.across() / 2) + PRESSES);
    }

    boolean of(OvergrowthState.Overgrowth overgrowth)
    {
        return home.equals(overgrowth.spot) && !isRemoved() && phase() != Phase.PARTING;
    }

    /** Who lies in it, or null. */
    public @Nullable Mob sleeper()
    {
        return getFirstPassenger() instanceof Mob mob ? mob : null;
    }

    /** Lays a creature in it. */
    void tuck(Mob mob)
    {
        if (phase() != Phase.WAITING)
            return;
        Sleepwalkers.lie(mob);
        mob.startRiding(this, true, true);
    }

    @Override
    public void tick()
    {
        super.tick();
        age++;
        if (shakes > 0)
            shakes--;
        if (!(level() instanceof ServerLevel level))
            return;
        if (age % TOLD_EVERY == 0)
            entityData.set(DATA_AGE, age);
        if (tickCount % PRESSES_EVERY == 0 && phase() != Phase.PARTING)
            press(level);
        var overgrowth = OvergrowthState.get(level).founded(home);
        var sleeper = sleeper();
        // With its overgrowth closed it goes with the Verdure round it
        if (overgrowth == null && phase() != Phase.PARTING && !Autumns.passed(level, home, blockPosition()))
            return;
        switch (phase())
        {
            case WAITING ->
            {
                if (sleeper != null && age > COMES && sleeper.getAttached(Dusted.DUSTED) instanceof Dusted dusted && level.getGameTime() - dusted.since() >= Dusted.LIES)
                {
                    turn(Phase.SHUTTING);
                    sound(VoidHeartSounds.POD_SHUTS, 1);
                }
                else if (overgrowth == null || sleeper == null && age > WAITS)
                    part();
            }
            case SHUTTING ->
            {
                if (overgrowth == null || sleeper == null)
                    part();
                else if (age >= SuitorRules.SHUTS)
                    shut(level, overgrowth, sleeper);
            }
            case SHUT ->
            {
                slept++;
                if (overgrowth == null || sleeper == null)
                    part();
                else if (slept >= SuitorRules.HATCHES && slept % TOLD_EVERY == 0 && Changelings.HOSTS.contains(sleeper.getType())
                        && SuitorRules.hatches(overgrowth.tally.stage(), slept, Suitors.changelings(level, overgrowth)))
                    hatch(level, overgrowth, sleeper);
            }
            case PARTING ->
            {
                if (age >= WILTS)
                    discard();
            }
        }
    }

    private void shut(ServerLevel level, OvergrowthState.Overgrowth overgrowth, Mob sleeper)
    {
        turn(Phase.SHUT);
        sound(VoidHeartSounds.POD_SHUTS, 0.75F);
        Suitors.bring(level, overgrowth, Sleepwalkers.kind(sleeper));
    }

    /** One of the strains it came of takes the sleeper, and its leaves let it up. */
    private void hatch(ServerLevel level, OvergrowthState.Overgrowth overgrowth, Mob sleeper)
    {
        part();
        sleeper.removeAttached(Dusted.DUSTED);
        Changelings.graft(level, sleeper, overgrowth.strains.get(level.getRandom().nextInt(overgrowth.strains.size())));
        Changelings.sound(sleeper, VoidHeartSounds.CHANGELING_ROUSE);
    }

    /** Has a strain walk its sleeper off now, however short a while it slept, shut in or not. False for one no strain can. */
    boolean wakes(ServerLevel level, OvergrowthState.Overgrowth overgrowth)
    {
        var sleeper = sleeper();
        if (phase() == Phase.PARTING || sleeper == null || !Changelings.HOSTS.contains(sleeper.getType()))
            return false;
        hatch(level, overgrowth, sleeper);
        return true;
    }

    /** Has it shut, or its sleeper slept long enough, at once, for review. */
    void hurry()
    {
        if (phase() == Phase.SHUTTING)
            age = SuitorRules.SHUTS;
        else if (phase() == Phase.SHUT)
            slept = SuitorRules.HATCHES;
    }

    /** Lets whoever lies in it go, and falls apart. */
    void part()
    {
        if (phase() == Phase.PARTING)
            return;
        turn(Phase.PARTING);
        sound(VoidHeartSounds.POD_PARTS, 1);
        var sleeper = sleeper();
        if (sleeper != null)
            Sleepwalkers.wake(sleeper);
    }

    // What is done to it

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        if (phase() == Phase.PARTING || source.getEntity() == null || level.getGameTime() - struck < NUMB)
            return false;
        struck = level.getGameTime();
        var weapon = source.getWeaponItem();
        breaks(source.getEntity());
        if (weapon != null && weapon.getItem() instanceof SickleItem)
            cut(level);
        else if (++blows >= SuitorRules.BLOWS)
            tear(level);
        else
        {
            sound(VoidHeartSounds.POD_STRUCK, 0.9F + blows * 0.1F);
            level.broadcastEntityEvent(this, STRUCK);
            leaves(level, 10);
        }
        return true;
    }

    private void breaks(Entity by)
    {
        if (by instanceof ServerPlayer player)
            OvergrowthTruce.get(player.level()).breaks(player);
    }

    private void cut(ServerLevel level)
    {
        sound(SoundEvents.SHEEP_SHEAR, 0.8F);
        tear(level);
    }

    private void tear(ServerLevel level)
    {
        leaves(level, 26);
        part();
    }

    private void leaves(ServerLevel level, int many)
    {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.AZALEA_LEAVES.defaultBlockState()), getX(), getY(0.6), getZ(), many, getBbWidth() / 4, getBbHeight() / 4,
                getBbWidth() / 4, 0.06);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 at)
    {
        var held = player.getItemInHand(hand);
        if (phase() == Phase.PARTING || !(held.getItem() instanceof SickleItem))
            return super.interact(player, hand, at);
        if (!(level() instanceof ServerLevel level))
            return InteractionResult.SUCCESS;
        breaks(player);
        cut(level);
        held.hurtAndBreak(1, player, hand.asEquipmentSlot());
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    public void handleEntityEvent(byte event)
    {
        if (event == STRUCK)
            shakes = 10;
        else
            super.handleEntityEvent(event);
    }

    private void sound(SoundEvent sound, float pitch)
    {
        level().playSound(null, getX(), getY(), getZ(), sound, SoundSource.HOSTILE, 1, pitch * (0.95F + random.nextFloat() * 0.1F));
    }

    // What is seen of it

    /** How far its leaves are shut, from 0 where they lie open to 1. */
    public float shut(float partialTicks)
    {
        float at = age + partialTicks;
        return switch (phase())
        {
            case WAITING -> 0;
            case SHUTTING -> Mth.clamp(at / SuitorRules.SHUTS, 0, 1);
            case SHUT -> 1;
            case PARTING -> 1 - Mth.clamp(at / PARTS, 0, 1);
        };
    }

    /** How far it has come up out of the ground, and how far it has wilted, both from 0 to 1. */
    public float grown(float partialTicks)
    {
        return phase() == Phase.WAITING ? Mth.clamp((age + partialTicks) / COMES, 0, 1) : 1;
    }

    public float wilted(float partialTicks)
    {
        return phase() == Phase.PARTING ? Mth.clamp((age + partialTicks) / WILTS, 0, 1) : 0;
    }

    public float shakes(float partialTicks)
    {
        return Math.max(0, shakes - partialTicks) / 10;
    }

    public int seed()
    {
        return entityData.get(DATA_SEED);
    }

    public Allele feed()
    {
        var feeds = Allele.of(Locus.FEED);
        return feeds.get(Math.clamp(entityData.get(DATA_FEED), 0, feeds.size() - 1));
    }

    public PodSize size()
    {
        return PodSize.of(entityData.get(DATA_WIDTH), entityData.get(DATA_HEIGHT));
    }

    // Its body

    @Override
    public EntityDimensions getDimensions(Pose pose)
    {
        if (entityData == null)
            return super.getDimensions(pose);
        var size = size();
        boolean over = phase() == Phase.SHUTTING || phase() == Phase.SHUT;
        // At least over its sleeper's own box, or a blow would go to that
        return EntityDimensions.scalable(Math.max(size.across(), entityData.get(DATA_WIDTH) + 0.2F), over ? Math.max(size.tall(), entityData.get(DATA_HEIGHT) + 0.05F) : 0.4F);
    }

    @Override
    protected void positionRider(Entity passenger, MoveFunction moveFunction)
    {
        moveFunction.accept(passenger, getX(), getY(), getZ());
        // Along its slit
        float yaw = getYRot() + 90;
        passenger.setYRot(yaw);
        passenger.setYBodyRot(yaw);
        passenger.setYHeadRot(yaw);
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger)
    {
        return position();
    }

    @Override
    protected boolean canAddPassenger(Entity passenger)
    {
        return getPassengers().isEmpty();
    }

    @Override
    public boolean isPickable()
    {
        return phase() != Phase.PARTING;
    }

    @Override
    public boolean isPushable()
    {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        home = input.read("home", BlockPos.CODEC).orElse(BlockPos.ZERO);
        entityData.set(DATA_PHASE, input.getIntOr("phase", 0));
        age = input.getIntOr("age", 0);
        entityData.set(DATA_AGE, age);
        slept = input.getIntOr("slept", 0);
        blows = input.getIntOr("blows", 0);
        entityData.set(DATA_FEED, input.getIntOr("feed", 0));
        entityData.set(DATA_SEED, input.getIntOr("seed", 0));
        entityData.set(DATA_WIDTH, input.getFloatOr("width", 0.9F));
        entityData.set(DATA_HEIGHT, input.getFloatOr("height", 1.4F));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        output.store("home", BlockPos.CODEC, home);
        output.putInt("phase", entityData.get(DATA_PHASE));
        output.putInt("age", age);
        output.putInt("slept", slept);
        output.putInt("blows", blows);
        output.putInt("feed", entityData.get(DATA_FEED));
        output.putInt("seed", seed());
        output.putFloat("width", entityData.get(DATA_WIDTH));
        output.putFloat("height", entityData.get(DATA_HEIGHT));
    }
}
