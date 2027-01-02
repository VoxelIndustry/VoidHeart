package net.voxelindustry.voidheart.common.content.conquest.factory;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.conquest.muster.Musters;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/**
 * A body a line has made: a creature of a design with nobody to answer to. It drops off its hooks in the kiln, raises its head and walks out to its place in
 * the ranks, where it waits. It fights nobody and nothing hunts it, only a player's blows harm it, and carried off from its place it falls to ash.
 */
public class Soldier extends PathfinderMob
{
    public enum Phase
    {
        HUNG,
        LANDED,
        LEAVING,
        RANKED
    }

    /** What it is drawn doing at its squad's drill. */
    public enum Bearing
    {
        AT_EASE,
        STAMPS,
        PRESENTS
    }

    private static final EntityDataAccessor<Integer> DATA_DESIGN = SynchedEntityData.defineId(Soldier.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long>    DATA_PARTS  = SynchedEntityData.defineId(Soldier.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long>    DATA_SEED   = SynchedEntityData.defineId(Soldier.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long>    DATA_GRAFT  = SynchedEntityData.defineId(Soldier.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Byte>    DATA_PHASE  = SynchedEntityData.defineId(Soldier.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte>    DATA_BEARS  = SynchedEntityData.defineId(Soldier.class, EntityDataSerializers.BYTE);

    private static final double HEALTH = 20, SPEED = 0.22, FOLLOW = 48;
    /** How long it still hangs as the door lifts, how it falls, and how long it takes to come to itself once it has landed. */
    private static final int    HANGS = 9, WAKES = 22;
    private static final double GRAVITY = 0.06, HEADROOM = 0.3, STRIDE = 0.09;
    /** How far ahead of the kiln's middle its bed ends and the floor outside begins. */
    private static final double BED_ENDS = 0.9, FLOOR_BEGINS = 1.7;
    private static final double KEEPS_WITHIN = 0.4, STRAYED = 48;
    private static final float  RISES = 1 / 14F, PRESENTED = 1 / 5F, LIFTED = 1 / 5F;
    private static final int    ASH = 30;
    /** How near its place it goes there by itself, step by step, and how long it stands with no word from its squad. */
    private static final double STEPS_WITHIN = 3;
    private static final float  TURNS = 15;
    private static final int    UNHEARD = 60;

    private @Nullable AbominationDesign design;
    private @Nullable GlobalPos         kiln;
    private Vec3      post   = Vec3.ZERO;
    private float     faces;
    private Direction facing = Direction.SOUTH;
    /** The squad it is called to and its place there, or -1. Its squad keeps it from then on. */
    private int       squad  = -1, place;
    private double    pace;
    private int       unheard;
    private int       since;
    private double    falling;
    /** On a client, how limp it still hangs and how limp it did a tick ago. */
    private float     limp, limpBefore;
    /** On a client, how far it has its arms up and how far a foot, and both a tick ago. */
    private float     presents, presentsBefore, stamps, stampsBefore;

    public Soldier(EntityType<? extends Soldier> type, Level level)
    {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, HEALTH)
                .add(Attributes.MOVEMENT_SPEED, SPEED)
                .add(Attributes.FOLLOW_RANGE, FOLLOW)
                .add(Attributes.STEP_HEIGHT, 1);
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new RankGoal());
    }

    // What it is ------------------------------------------------------------------------------------------------------

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_DESIGN, 0);
        builder.define(DATA_PARTS, 0L);
        builder.define(DATA_SEED, 0L);
        builder.define(DATA_GRAFT, 0L);
        builder.define(DATA_PHASE, (byte) Phase.RANKED.ordinal());
        builder.define(DATA_BEARS, (byte) 0);
    }

    public void setDesign(AbominationDesign design)
    {
        entityData.set(DATA_DESIGN, design.pack());
        entityData.set(DATA_PARTS, design.partBits());
        entityData.set(DATA_SEED, design.seed());
        entityData.set(DATA_GRAFT, design.graftBits());
        read();
    }

    private void read()
    {
        design = AbominationDesign.unpack(entityData.get(DATA_DESIGN), entityData.get(DATA_PARTS), entityData.get(DATA_SEED), entityData.get(DATA_GRAFT));
        refreshDimensions();
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor)
    {
        super.onSyncedDataUpdated(accessor);
        if (level().isClientSide() && (DATA_DESIGN.equals(accessor) || DATA_PARTS.equals(accessor) || DATA_SEED.equals(accessor) || DATA_GRAFT.equals(accessor)))
            read();
        if (DATA_PHASE.equals(accessor))
        {
            noPhysics = phase() != Phase.RANKED;
            setNoGravity(noPhysics);
        }
    }

    public AbominationDesign design()
    {
        if (design == null)
            read();
        return design;
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose)
    {
        // Asked for while the entity is still being built, before it has a design
        return design == null ? super.getDefaultDimensions(pose) : Abomination.dimensionsOf(design);
    }

    public Phase phase()
    {
        return Phase.values()[entityData.get(DATA_PHASE)];
    }

    private void enter(Phase phase)
    {
        entityData.set(DATA_PHASE, (byte) phase.ordinal());
        since = 0;
    }

    public Vec3 post()
    {
        return post;
    }

    // In a squad ------------------------------------------------------------------------------------------------------

    public Bearing bearing()
    {
        return Bearing.values()[entityData.get(DATA_BEARS)];
    }

    /** The squad it is called to, or -1. */
    public int squad()
    {
        return squad;
    }

    public boolean enlisted()
    {
        return squad >= 0;
    }

    /** Whether a squad may call it. */
    public boolean waits()
    {
        return phase() == Phase.RANKED && !enlisted() && isAlive();
    }

    public void enlist(int squad, int place)
    {
        this.squad = squad;
        this.place = place;
        unheard = 0;
    }

    /** Stands it up again where its squad has it. */
    public void standUp(AbominationDesign design, HeldArms arms, Vec3 at, float yaw)
    {
        setDesign(design);
        hold(EquipmentSlot.MAINHAND, arms.weaponStack());
        hold(EquipmentSlot.OFFHAND, arms.shieldStack());
        enter(Phase.RANKED);
        setPos(at);
        turn(yaw);
        yRotO = yaw;
        post = at;
        faces = yaw;
    }

    /** Where its squad has it now, each tick. */
    public void order(Vec3 at, float yaw, double pace, Bearing bearing)
    {
        post = at;
        faces = yaw;
        this.pace = pace;
        unheard = 0;
        entityData.set(DATA_BEARS, (byte) bearing.ordinal());
    }

    /** Lets it go to stand somewhere, whoever calls it next. */
    public void dismiss(BlockPos home, Vec3 post, Direction facing)
    {
        squad = -1;
        entityData.set(DATA_BEARS, (byte) 0);
        this.kiln = GlobalPos.of(level().dimension(), home.immutable());
        this.post = post;
        this.facing = facing;
        faces = facing.toYRot();
    }

    @Override
    public boolean shouldBeSaved()
    {
        return !enlisted() && super.shouldBeSaved();
    }

    @Override
    public boolean isPushable()
    {
        return !enlisted() && super.isPushable();
    }

    private boolean steps()
    {
        return enlisted() && post.subtract(position()).horizontalDistanceSqr() < STEPS_WITHIN * STEPS_WITHIN;
    }

    /** Steps toward its place, facing the way it goes while that is far. */
    private void step()
    {
        var way = post.subtract(position()).multiply(1, 0, 1);
        double far = way.length();
        turn(Mth.approachDegrees(getYRot(), far > 0.6 ? (float) Math.toDegrees(Math.atan2(-way.x, way.z)) : faces, TURNS));
        if (far > 0.01)
            move(MoverType.SELF, far <= pace ? way : way.scale(pace / far));
    }

    // Out of the kiln -------------------------------------------------------------------------------------------------

    /** Hangs it where its body hung on the line, to come out that way and stand in a place. */
    void comeOut(AbominationDesign design, @Nullable HeldArms arms, BlockPos kiln, Direction way, Vec3 post)
    {
        setDesign(design);
        if (arms != null)
        {
            hold(EquipmentSlot.MAINHAND, arms.weaponStack());
            hold(EquipmentSlot.OFFHAND, arms.shieldStack());
        }
        this.kiln = GlobalPos.of(level().dimension(), kiln.immutable());
        this.post = post;
        facing = way;
        faces = way.toYRot();
        enter(Phase.HUNG);
        double hung = StationGeometry.CHAIN - HEADROOM - getBbHeight();
        setPos(Vec3.atBottomCenterOf(kiln).add(0, Math.max(bed(), hung), 0));
        // An upright body hangs across the line by its shoulders
        turn((design.biped() ? way.getClockWise() : way).toYRot());
        yRotO = getYRot();
    }

    /** What it is given is its own for good and falls to ash with it. */
    private void hold(EquipmentSlot slot, ItemStack stack)
    {
        setItemSlot(slot, stack);
        setDropChance(slot, 0);
    }

    public HeldArms arms()
    {
        return HeldArms.of(getMainHandItem(), getOffhandItem());
    }

    private static double bed()
    {
        return StationGeometry.BED_HIGH / 16.0;
    }

    private void turn(float yaw)
    {
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    @Override
    public void tick()
    {
        if (level().isClientSide())
        {
            boolean first = firstTick;
            super.tick();
            limpBefore = limp;
            limp = phase() == Phase.HUNG ? 1 : first ? 0 : Math.max(0, limp - RISES);
            limpBefore = first ? limp : limpBefore;
            presentsBefore = presents;
            presents = Mth.approach(presents, bearing() == Bearing.PRESENTS ? 1 : 0, PRESENTED);
            stampsBefore = stamps;
            stamps = bearing() == Bearing.STAMPS ? Math.min(1, stamps + LIFTED) : 0;
            return;
        }
        super.tick();
        if (!(level() instanceof ServerLevel level) || isRemoved())
            return;
        if (enlisted())
        {
            if (++unheard > UNHEARD)
                discard();
            else if (steps())
                step();
        }
        else if (kiln == null || kiln.dimension() != level.dimension() || position().distanceToSqr(post) > STRAYED * STRAYED)
            crumble(level);
        else if (phase() != Phase.RANKED)
            leave(level, kiln.pos());
    }

    private void leave(ServerLevel level, BlockPos foot)
    {
        since++;
        setDeltaMovement(Vec3.ZERO);
        double floor = foot.getY() + bed();
        switch (phase())
        {
            case HUNG ->
            {
                if (since <= HANGS)
                    return;
                falling += GRAVITY;
                setPos(getX(), Math.max(floor, getY() - falling), getZ());
                if (getY() <= floor)
                {
                    playSound(VoidHeartSounds.SOLDIER_LAND, 1, getVoicePitch());
                    enter(Phase.LANDED);
                }
            }
            case LANDED ->
            {
                turn(Mth.approachDegrees(getYRot(), facing.toYRot(), 180F / WAKES));
                if (since >= WAKES)
                    enter(Phase.LEAVING);
            }
            case LEAVING ->
            {
                turn(facing.toYRot());
                double ahead = Math.min(Ranks.DOORSTEP, since * STRIDE);
                double down = Math.clamp((ahead - BED_ENDS) / (FLOOR_BEGINS - BED_ENDS), 0, 1);
                setPos(Vec3.atBottomCenterOf(foot).add(facing.getUnitVec3().scale(ahead)).add(0, bed() * (1 - down), 0));
                if (since % 9 == 5)
                    playSound(Abomination.voiceOf(design()).step(), 0.4F, getVoicePitch());
                if (ahead < Ranks.DOORSTEP)
                    return;
                enter(Phase.RANKED);
                if (level.getBlockEntity(foot) instanceof KilnTile tile)
                    tile.shut();
            }
            case RANKED ->
            {
            }
        }
    }

    /** How limp it hangs at a moment, for whoever draws it. */
    public float limp(float partialTicks)
    {
        return Mth.lerp(partialTicks, limpBefore, limp);
    }

    public float presents(float partialTicks)
    {
        return Mth.lerp(partialTicks, presentsBefore, presents);
    }

    /** How high it has a foot, which comes down all at once. */
    public float stamps(float partialTicks)
    {
        return Mth.lerp(partialTicks, stampsBefore, stamps);
    }

    /** Walks to its place whenever it isn't in it, and stands there looking the way the ranks face. */
    private final class RankGoal extends Goal
    {
        private static final int LOOKS_AGAIN = 20;
        private int waited;

        RankGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            return phase() == Phase.RANKED && !steps();
        }

        @Override
        public void stop()
        {
            getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void tick()
        {
            if (position().distanceToSqr(post) <= KEEPS_WITHIN * KEEPS_WITHIN)
            {
                getNavigation().stop();
                turn(Mth.approachDegrees(getYRot(), faces, 12));
                waited = 0;
            }
            else if (waited-- <= 0)
            {
                waited = LOOKS_AGAIN;
                // The last step is too short for a path of whole blocks
                if (position().distanceToSqr(post) < 2.25)
                    getMoveControl().setWantedPosition(post.x, post.y, post.z, 0.7);
                else
                    getNavigation().moveTo(post.x, post.y, post.z, 0, 1);
            }
            else if (getNavigation().isDone())
                getMoveControl().setWantedPosition(post.x, post.y, post.z, 0.7);
        }
    }

    // Left alone ------------------------------------------------------------------------------------------------------

    @Override
    public boolean canBeSeenAsEnemy()
    {
        return false;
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
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        return (source.getEntity() instanceof Player || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) && super.hurtServer(level, source, amount);
    }

    @Override
    protected void tickDeath()
    {
        if (level() instanceof ServerLevel level)
            crumble(level);
    }

    public void crumble(ServerLevel level)
    {
        level.sendParticles(ParticleTypes.WHITE_ASH, getX(), getY() + getBbHeight() / 2, getZ(), ASH, getBbWidth() * 0.4, getBbHeight() * 0.35, getBbWidth() * 0.4, 0.02);
        playSound(VoidHeartSounds.SOLDIER_CRUMBLE, 0.8F, getVoicePitch());
        discard();
        if (enlisted())
            Musters.lost(level, squad, place);
    }

    @Override
    public @Nullable SoundEvent getHurtSound(DamageSource source)
    {
        return Abomination.voiceOf(design()).hurt();
    }

    @Override
    public @Nullable SoundEvent getDeathSound()
    {
        return null;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state)
    {
        playSound(Abomination.voiceOf(design()).step(), 0.4F, getVoicePitch());
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.store("design", AbominationDesign.CODEC, design());
        output.storeNullable("kiln", GlobalPos.CODEC, kiln);
        output.store("post", Vec3.CODEC, post);
        output.store("facing", Direction.CODEC, facing);
        output.putByte("phase", (byte) phase().ordinal());
        output.putInt("since", since);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        input.read("design", AbominationDesign.CODEC).ifPresent(this::setDesign);
        kiln = input.read("kiln", GlobalPos.CODEC).orElse(null);
        post = input.read("post", Vec3.CODEC).orElse(position());
        facing = input.read("facing", Direction.CODEC).orElse(Direction.SOUTH);
        faces = facing.toYRot();
        enter(Phase.values()[Math.clamp(input.getByteOr("phase", (byte) Phase.RANKED.ordinal()), 0, Phase.values().length - 1)]);
        since = input.getIntOr("since", 0);
    }
}
