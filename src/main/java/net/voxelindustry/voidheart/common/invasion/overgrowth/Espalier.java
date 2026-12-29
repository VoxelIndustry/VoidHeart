package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.overgrowth.EspalierBoughs.Arm;
import net.voxelindustry.voidheart.common.invasion.overgrowth.EspalierBoughs.Stage;
import net.voxelindustry.voidheart.common.invasion.overgrowth.EspalierShape.Bearing;
import net.voxelindustry.voidheart.common.invasion.overgrowth.EspalierShape.Seat;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Three Changelings grafted on one trunk, grown flat as a gardener trains a tree, each arm a lineage of the garden it came of. Its hosts ride it, so they are
 * saved together, and keep their own health: the wood takes no harm, an arm beaten hangs down for a sickle, and the trunk falls with its last. What it does is
 * {@link EspalierMind}'s, where it bears them the pure {@link EspalierShape}'s.
 */
public class Espalier extends PathfinderMob
{
    /** How often it looks whether its overgrowth's closing has come to it, in ticks. */
    private static final int   AUTUMN_EVERY = 10;
    private static final int   CREAKS_EVERY = 70, BREAKS_GROUND_EVERY = 8;
    /** How far off the ground it looks out of its trunk from, and how far under its eye that is, in blocks. */
    static final float         LOOKS_FROM = 3;

    private final EspalierMind mind = new EspalierMind(this);
    private BlockPos home = BlockPos.ZERO;

    // On clients alone
    private final RootFeet feet = new RootFeet();

    public Espalier(EntityType<? extends Espalier> type, Level level)
    {
        super(type, level);
        moveControl = new EspalierWalk.Control(this);
        setPersistenceRequired();
    }

    static void register()
    {
        EspalierBoughs.register();
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 100).add(Attributes.MOVEMENT_SPEED, 0.21).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.STEP_HEIGHT, 1.1);
    }

    /**
     * Has one rise between three Changelings, or stand there already.
     *
     * @param hosts   whom its low arm, its high one and its crown bear
     * @param strains the lineage of each
     */
    public static Espalier raise(ServerLevel level, BlockPos home, Vec3 at, float yaw, int seed, List<? extends Mob> hosts, List<Genome> strains, boolean grown)
    {
        var tree = new Espalier(InvasionContent.ESPALIER, level);
        tree.home = home;
        tree.snapTo(at, yaw, 0);
        tree.setYBodyRot(yaw);
        tree.setYHeadRot(yaw);
        long now = level.getGameTime();
        var arms = new ArrayList<Arm>();
        for (int arm = 0; arm < EspalierShape.ARMS; arm++)
            arms.add(new Arm(strains.get(arm), hosts.get(arm).getUUID(), hosts.get(arm).getId(), Bearing.HELD, now, EspalierShape.rest(seed, arm), Seat.FOOT));
        tree.setAttached(EspalierBoughs.BOUGHS, new EspalierBoughs(seed, grown ? Stage.STANDING : Stage.RISING, now, grown ? 1 : 0, List.copyOf(arms)));
        level.addFreshEntity(tree);
        for (int arm = 0; arm < EspalierShape.ARMS; arm++)
        {
            var host = hosts.get(arm);
            Changelings.settle(level, host);
            var graft = host.getAttachedOrThrow(ChangelingGraft.GRAFT);
            host.setAttached(ChangelingGraft.GRAFT, graft.of(strains.get(arm)).turned(ChangelingGraft.Mood.BORNE, now));
            host.startRiding(tree, true, true);
        }
        tree.sound(VoidHeartSounds.ESPALIER_RISES, 1);
        return tree;
    }

    public EspalierBoughs boughs()
    {
        return getAttachedOrElse(EspalierBoughs.BOUGHS, NONE);
    }

    /** What a client takes it for until it is told. */
    private static final EspalierBoughs NONE = new EspalierBoughs(0, Stage.FALLING, 0, 0, List.of());

    BlockPos home()
    {
        return home;
    }

    boolean of(OvergrowthState.Overgrowth overgrowth)
    {
        return home.equals(overgrowth.spot) && !isRemoved() && boughs().stage() != Stage.FALLING;
    }

    /** For how long it has been at its stage, and an arm at its bearing, in ticks; a client's time may trail the server's a little. */
    public float age(float partialTicks)
    {
        return (float) Math.max(0, level().getGameTime() - boughs().since() + (double) partialTicks);
    }

    private float bearingFor(Arm arm)
    {
        return Math.max(0, level().getGameTime() - arm.since());
    }

    /** How much of it is out of the ground, from 0 to 1. */
    public float risen(float partialTicks)
    {
        return switch (boughs().stage())
        {
            case RISING -> Math.min(1, age(partialTicks) / EspalierShape.RISES);
            case STANDING -> 1;
            case FALLING -> boughs().risen();
        };
    }

    /** Where an arm is now. */
    public Seat seat(int which)
    {
        var boughs = boughs();
        if (boughs.risen() < 1 && boughs.stage() != Stage.STANDING)
            return EspalierShape.rising(boughs.seed(), which, risen(0));
        var arm = boughs.arms().get(which);
        return EspalierShape.seat(boughs.seed(), which, arm.bearing(), bearingFor(arm), arm.start(), arm.aim());
    }

    /** Whom an arm bears, on either side. */
    public @Nullable Mob host(int which)
    {
        var id = boughs().arms().get(which).host();
        for (var rider : getPassengers())
            if (rider instanceof Mob mob && mob.getUUID().equals(id))
                return mob;
        return null;
    }

    public boolean crowned(Entity host)
    {
        return arm(host) == EspalierShape.CROWN;
    }

    private int arm(Entity host)
    {
        var arms = boughs().arms();
        for (int arm = 0; arm < arms.size(); arm++)
            if (arms.get(arm).host().equals(host.getUUID()))
                return arm;
        return -1;
    }

    // Places round it, along its plane on x and ahead of its flat side on z

    Vec3 local(Vec3 at)
    {
        double dx = at.x - getX(), dz = at.z - getZ();
        float cos = Mth.cos(getYRot() * Mth.DEG_TO_RAD), sin = Mth.sin(getYRot() * Mth.DEG_TO_RAD);
        return new Vec3(dx * cos + dz * sin, at.y - getY(), dz * cos - dx * sin);
    }

    Vec3 world(Seat seat)
    {
        return world(position(), getYRot(), seat);
    }

    static Vec3 world(Vec3 foot, float yaw, Seat seat)
    {
        float cos = Mth.cos(yaw * Mth.DEG_TO_RAD), sin = Mth.sin(yaw * Mth.DEG_TO_RAD);
        return new Vec3(foot.x + seat.x() * cos - seat.z() * sin, foot.y + seat.y(), foot.z + seat.x() * sin + seat.z() * cos);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (!(level() instanceof ServerLevel level))
        {
            if (feet.tick(getX(), getY(), getZ(), getYRot(), getX() - xo, getZ() - zo, this::ground) && boughs().stage() == Stage.STANDING)
                level().playLocalSound(getX(), getY(), getZ(), VoidHeartSounds.ESPALIER_STEPS, SoundSource.HOSTILE, 0.7F, 0.85F + random.nextFloat() * 0.3F, false);
            return;
        }
        if (boughs().arms().isEmpty())
        {
            discard();
            return;
        }
        for (int arm = 0; arm < EspalierShape.ARMS; arm++)
            keep(arm);
        switch (boughs().stage())
        {
            case RISING ->
            {
                if (tickCount % AUTUMN_EVERY == 0 && Autumns.turned(level, home, blockPosition()))
                    stop();
                else
                    rises(level);
            }
            case STANDING ->
            {
                if (tickCount % AUTUMN_EVERY == 0 && Autumns.turned(level, home, blockPosition()))
                {
                    for (var rider : List.copyOf(getPassengers()))
                        if (rider instanceof Mob host)
                            Changelings.wake(host);
                    fall();
                }
                else if (boughs().laden() == 0)
                {
                    OvergrowthRewards.espalierFell(level, position());
                    fall();
                }
            }
            case FALLING ->
            {
                if (age(0) >= EspalierShape.TOPPLES + EspalierShape.WITHERS)
                    discard();
                else if (age(0) == EspalierShape.TOPPLES)
                    bark(level, position().add(0, 0.3, 0), 60, 1.6);
            }
        }
    }

    /** Learns anew what its host goes by, lets an arm go bare that lost it, and lifts one that has hung long enough. */
    private void keep(int which)
    {
        var arm = boughs().arms().get(which);
        if (arm.bearing() == Bearing.BARE)
            return;
        var host = host(which);
        if (host == null || !host.isAlive() || !(host.getAttached(ChangelingGraft.GRAFT) instanceof ChangelingGraft graft) || !graft.borne())
        {
            if (boughs().stage() == Stage.RISING)
                stop();
            else
                turn(which, Bearing.BARE, Seat.FOOT);
            return;
        }
        if (arm.id() != host.getId())
            setAttached(EspalierBoughs.BOUGHS, boughs().with(which, arm.known(host.getId())));
        if (arm.bearing() == Bearing.DROOPING && bearingFor(arm) >= EspalierRules.DROOPS)
        {
            host.setHealth(Math.max(host.getHealth(), host.getMaxHealth() * EspalierRules.LIFTS_AT));
            Changelings.turn(host, ChangelingGraft.Mood.BORNE);
            turn(which, Bearing.HELD, Seat.FOOT);
            sound(VoidHeartSounds.ESPALIER_DRAWS, 0.8F);
        }
    }

    private void rises(ServerLevel level)
    {
        int age = (int) age(0);
        if (age >= EspalierShape.RISES)
        {
            setAttached(EspalierBoughs.BOUGHS, boughs().turned(Stage.STANDING, level.getGameTime(), 1));
            return;
        }
        if (age % CREAKS_EVERY == CREAKS_EVERY - 1)
            sound(VoidHeartSounds.ESPALIER_RISES, 0.85F + 0.3F * age / EspalierShape.RISES);
        if (age % BREAKS_GROUND_EVERY == 0 && age < EspalierShape.RISES * 0.8F)
        {
            var under = getBlockStateOn();
            if (!under.isAir())
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), getX(), getY() + 0.1, getZ(), 6, 0.35, 0.05, 0.35, 0.02);
        }
    }

    // What becomes of its arms

    void turn(int which, Bearing to, Seat aim)
    {
        setAttached(EspalierBoughs.BOUGHS, boughs().with(which, boughs().arms().get(which).turned(to, level().getGameTime(), seat(which), aim)));
    }

    /** Settles where an arm already drawn back is to land. */
    void aim(int which, Seat aim)
    {
        var arm = boughs().arms().get(which);
        setAttached(EspalierBoughs.BOUGHS, boughs().with(which, arm.turned(arm.bearing(), arm.since(), arm.start(), aim)));
    }

    float bearingFor(int which)
    {
        return bearingFor(boughs().arms().get(which));
    }

    /** One of its hosts is beaten: its arm hangs down within reach. */
    void droop(Mob host)
    {
        int which = arm(host);
        if (which < 0 || boughs().stage() != Stage.STANDING)
            return;
        Changelings.turn(host, ChangelingGraft.Mood.DROOPING);
        turn(which, Bearing.DROOPING, Seat.FOOT);
        sound(VoidHeartSounds.CHANGELING_KNEEL, 0.8F);
    }

    /** Sets one of its hosts down on the ground, for good. */
    void letDown(Mob host)
    {
        int which = arm(host);
        if (which >= 0 && boughs().stage() == Stage.STANDING)
            turn(which, Bearing.BARE, Seat.FOOT);
        host.stopRiding();
    }

    void struckBy(LivingEntity by)
    {
        if (boughs().stage() == Stage.RISING)
            stop();
        else
            mind.struckBy(by);
    }

    /** Stopped as it rises: those it rose between get up as they were, and what had come up of it withers. */
    void stop()
    {
        if (boughs().stage() != Stage.RISING)
            return;
        fall();
        sound(VoidHeartSounds.CHANGELING_KNEEL, 0.7F);
    }

    /** Topples it, whoever it still bears set down first. */
    void fall()
    {
        if (boughs().stage() == Stage.FALLING)
            return;
        float risen = risen(0);
        for (var rider : List.copyOf(getPassengers()))
            rider.stopRiding();
        setAttached(EspalierBoughs.BOUGHS, boughs().turned(Stage.FALLING, level().getGameTime(), risen));
        getNavigation().stop();
        sound(VoidHeartSounds.ESPALIER_FALLS, 1);
    }

    /** Has an arm draw back at once, for review. False with none that can. */
    public boolean strikes()
    {
        return mind.strikes();
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        if (boughs().stage() == Stage.STANDING)
            mind.tick(level);
        else
            getNavigation().stop();
    }

    // Blows on its wood

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
            return super.hurtServer(level, source, amount);
        if (boughs().stage() == Stage.FALLING || source.getEntity() == null || source.getEntity() == this || isPassengerOfSameVehicle(source.getEntity()))
            return false;
        if (source.getEntity() instanceof ServerPlayer player)
            OvergrowthTruce.get(player.level()).breaks(player);
        if (source.getEntity() instanceof LivingEntity striker && !Changelings.holds(striker))
            struckBy(striker);
        sound(VoidHeartSounds.ESPALIER_STRUCK, 1);
        var at = source.getSourcePosition();
        if (at != null)
            bark(level, position().add(0, Math.clamp(at.y + 1.2 - getY(), 0.4, 3), 0).add(at.subtract(position()).multiply(1, 0, 1).normalize().scale(0.4)), 8, 0.1);
        return false;
    }

    void bark(ServerLevel level, Vec3 at, int many, double wide)
    {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.JUNGLE_WOOD.defaultBlockState()), at.x, at.y, at.z, many, wide, 0.15, wide, 0.05);
    }

    void sound(SoundEvent sound, float pitch)
    {
        level().playSound(null, getX(), getY() + 2, getZ(), sound, SoundSource.HOSTILE, 1.4F, pitch * (0.95F + random.nextFloat() * 0.1F));
    }

    @Override
    public @Nullable SoundEvent getAmbientSound()
    {
        return boughs().stage() == Stage.STANDING ? VoidHeartSounds.CHANGELING_AMBIENT : null;
    }

    // Bearing its hosts

    @Override
    protected void positionRider(Entity passenger, MoveFunction moveFunction)
    {
        int which = arm(passenger);
        if (which < 0)
            return;
        var at = world(seat(which));
        moveFunction.accept(passenger, at.x, at.y, at.z);
        float yaw = getYRot() + turned(which, passenger);
        passenger.setYRot(yaw);
        passenger.setYBodyRot(yaw);
        passenger.setYHeadRot(yaw);
    }

    /** How far off the way it faces it lays a host: whatever goes on four legs lies along its plane, its head outward. */
    private float turned(int which, Entity host)
    {
        if (upright(host))
            return 0;
        int side = EspalierShape.side(boughs().seed(), which == EspalierShape.CROWN ? EspalierShape.LOW : which);
        return side > 0 ? -90 : 90;
    }

    /** Whether a creature goes upright, and so sits in an arm rather than lies along it. */
    static boolean upright(Entity host)
    {
        return host.getType() == EntityTypes.VILLAGER || host.getType() == EntityTypes.ZOMBIE;
    }

    /** On the ground under where it was borne, or by the trunk with no room there. */
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger)
    {
        for (double up = 0; up <= Math.max(0, passenger.getY() - getY()); up += 0.5)
        {
            var at = new Vec3(passenger.getX(), getY() + up, passenger.getZ());
            if (level().noCollision(passenger, passenger.getDimensions(passenger.getPose()).makeBoundingBox(at)))
                return at;
        }
        return position();
    }

    @Override
    protected boolean canAddPassenger(Entity passenger)
    {
        return getPassengers().size() < EspalierShape.ARMS;
    }

    /** Whom it bears steer nothing. */
    @Override
    public @Nullable LivingEntity getControllingPassenger()
    {
        return null;
    }

    @Override
    public boolean dismountsUnderwater()
    {
        return false;
    }

    // Its body

    @Override
    protected PathNavigation createNavigation(Level level)
    {
        return new EspalierWalk.Navigation(this, level);
    }

    /** Its trunk is as it stands, only its eye turning. */
    @Override
    protected BodyRotationControl createBodyControl()
    {
        return new BodyRotationControl(this)
        {
            @Override
            public void clientTick()
            {
                yBodyRot = getYRot();
            }
        };
    }

    @Override
    public int getMaxHeadYRot()
    {
        return 180;
    }

    @Override
    public boolean isPushable()
    {
        return false;
    }

    @Override
    protected void doPush(Entity entity)
    {
    }

    @Override
    public boolean isPickable()
    {
        return super.isPickable() && boughs().stage() != Stage.FALLING;
    }

    @Override
    public boolean canBeLeashed()
    {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance)
    {
        return false;
    }

    @Override
    protected void checkFallDamage(double ya, boolean onGround, BlockState onState, BlockPos pos)
    {
    }

    // What clients see of it

    public RootFeet feet()
    {
        return feet;
    }

    /** The top of what lies under a place a little over or under it. */
    private double ground(double x, double y, double z)
    {
        var at = BlockPos.containing(x, y + 1.01, z);
        for (int down = 0; down < 4; down++)
        {
            var shape = level().getBlockState(at).getCollisionShape(level(), at);
            if (!shape.isEmpty() && at.getY() + shape.max(net.minecraft.core.Direction.Axis.Y) <= y + 1.3)
                return at.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
            at = at.below();
        }
        return y;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        home = input.read("home", BlockPos.CODEC).orElse(BlockPos.ZERO);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.store("home", BlockPos.CODEC, home);
    }
}
