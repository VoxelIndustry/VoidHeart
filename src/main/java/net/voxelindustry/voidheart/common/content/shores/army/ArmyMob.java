package net.voxelindustry.voidheart.common.content.shores.army;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.content.shores.ShoresClocks;
import net.voxelindustry.voidheart.common.content.shores.hold.BorderHolds;
import net.voxelindustry.voidheart.common.content.shores.mark.CenserSmokes;
import net.voxelindustry.voidheart.common.content.shores.mark.AvenueLamps;
import net.voxelindustry.voidheart.common.world.shores.MusterDrill;
import net.voxelindustry.voidheart.common.world.shores.ShoresMarch;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresTide;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/**
 * What every one of a muster's army shares. One placed at a post stands there, turning only its head, and walks back to it once it has nobody left to
 * fight. One sent out in a wave goes where {@link MusterWaves} orders it, and walks back to its camp's gate and in once its wave is over or lost. None of
 * them go near the tide of nothing while it is in, nor into the light of a lamp burning on one of the Lamplighter's avenues ({@link AvenueLamps}).
 * Between fights, while someone is near enough to keep it awake, one at a post may have a chore: the yard's companies drill on their muster's drum clock
 * ({@link MusterDrill}), pacing off their posts and back, a carrier walks its round between a barrack and a kiln, and a stoker stokes its kiln.
 */
public abstract class ArmyMob extends VoidMonster
{
    static final double CHASE_SPEED  = 1.15;
    static final double RETURN_SPEED = 0.9;
    /** In blocks, how near its post counts as standing at it. */
    private static final double AT_POST   = 0.8;
    /** How far a turn toward its post's facing goes each tick, in degrees. */
    private static final float  FACE_TURN = 12;

    /** How long one of a wave goes without orders before it takes its wave for lost and makes for its camp's gate. */
    private static final int    ORPHANED    = 20 * 20;
    /** How near its gate one of a wave goes back in, once no player is near enough to see it. */
    private static final double AT_GATE     = 2;
    private static final double GATE_UNSEEN = 20;
    /** How far from the road's middle counts as on it, and how far seaward of its gate one going back in first makes for the road. */
    private static final double ON_ROAD     = 2.5;
    private static final int    BEFORE_GATE = 14;
    /** How far it walks in one leg toward a place too far to find a path to at once. */
    private static final double LEG         = 20;
    /** How far the army sees whoever stands deep in the sea-fret, or out of it from inside. */
    public static final double  FRET_SIGHT  = 12;

    private static final EntityDataAccessor<Byte> DATA_BEARING = SynchedEntityData.defineId(ArmyMob.class, EntityDataSerializers.BYTE);
    /** How it holds itself at its chore, for its renderer: at ease, presenting arms, or bringing a foot down in a stamp. */
    public static final byte AT_EASE = 0, PRESENTING = 1, STAMPING = 2;

    /** What it does at its post between fights while someone is near. */
    public enum Chore
    {
        NONE,
        /** Drills with its company on the yard. */
        DRILL,
        /** Carries a burden between a barrack and a kiln, its post moving from one end of its round to the other. */
        CARRY,
        /** Stokes the kiln its post stands before. */
        STOKE
    }

    private @Nullable BlockPos post;
    private float              postYaw;
    // Unknown until it looks itself up, for one placed before there were chores
    private @Nullable Chore    chore;
    private MusterDrill.Step   drill = MusterDrill.AT_EASE;
    /** For one sent out in a wave, the place inside its camp's gate it goes back in at. */
    private @Nullable BlockPos gate;
    private @Nullable Vec3     order;
    private double             orderSpeed = 1;
    private long               orderedAt;
    /** For one of a border hold's guards, the dominion east of the border it keeps, else -1. */
    private int                hold = -1;

    protected ArmyMob(EntityType<? extends ArmyMob> type, Level level)
    {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_BEARING, AT_EASE);
    }

    /** How it holds itself at its chore, one of {@link #AT_EASE}, {@link #PRESENTING} or {@link #STAMPING}. */
    public byte bearing()
    {
        return entityData.get(DATA_BEARING);
    }

    public void setChore(Chore chore)
    {
        this.chore = chore;
    }

    public Chore chore()
    {
        return chore == null ? Chore.NONE : chore;
    }

    /**
     * Where it stands at its post now: on it, or paced forward of it while its company drills. Null with no post.
     */
    public @Nullable BlockPos spot()
    {
        if (post == null || drill.forward() == 0)
            return post;
        return post.relative(Direction.fromYRot(postYaw), drill.forward());
    }

    /** The way it faces at its post now: its post's way, or the other while its company has turned about. */
    public float facing()
    {
        return drill.about() ? postYaw + 180 : postYaw;
    }

    public float postYaw()
    {
        return postYaw;
    }

    /** The goals that keep it clear of the tide, back at its post and where its wave orders it, at the priorities given. */
    protected void addArmyGoals(int tide, int orders)
    {
        goalSelector.addGoal(tide, new KeepClearOfTideGoal());
        goalSelector.addGoal(tide, new KeepOutOfLampLightGoal());
        goalSelector.addGoal(orders, new ReturnToPostGoal());
        goalSelector.addGoal(orders, new FollowOrderGoal());
    }

    /** Stands it at a post it keeps to between fights, facing a way. */
    public void setPost(BlockPos post, float yaw)
    {
        this.post = post.immutable();
        this.postYaw = yaw;
    }

    public @Nullable BlockPos post()
    {
        return post;
    }

    /** Posts it as one of the guards of the hold on a border, given by the dominion east of it. */
    public void keepHold(int border)
    {
        hold = border;
    }

    /** The border whose hold it guards, by the dominion east of it, or -1 for one of a muster's own. */
    public int hold()
    {
        return hold;
    }

    /** Sends it out in a wave, to come back in at a place inside its camp's gate. */
    public void sendOut(BlockPos gate)
    {
        this.gate = gate.immutable();
        orderedAt = level().getGameTime();
    }

    public @Nullable BlockPos gate()
    {
        return gate;
    }

    /** Orders it, as its wave goes, to a place at a pace, or to hunt where it stands with no place given. */
    public void order(@Nullable Vec3 to, double speed)
    {
        order = to;
        orderSpeed = speed;
        orderedAt = level().getGameTime();
    }

    public @Nullable Vec3 ordered()
    {
        return order;
    }

    /** Whether it stands at its post with nobody to fight, as the army stands to attention; drilling, where its drill has it stand. */
    public boolean isAtPost()
    {
        var spot = spot();
        return spot != null && getTarget() == null && distanceToSqr(Vec3.atBottomCenterOf(spot)) <= AT_POST * AT_POST;
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (chore == null)
            chore = choreOf(level);
        drill = chore == Chore.DRILL && post != null && gate == null ? MusterStirring.drill(level, VoidShores.dominionAt(post.getX())) : MusterDrill.AT_EASE;
        boolean standing = isAtPost() && getNavigation().isDone();
        if (standing)
        {
            float yaw = Mth.approachDegrees(getYRot(), facing(), FACE_TURN);
            setYRot(yaw);
            yBodyRot = yaw;
        }
        entityData.set(DATA_BEARING, !standing ? AT_EASE : drill.present() ? PRESENTING : drill.stamp() ? STAMPING : AT_EASE);
        if (gate != null && level.getGameTime() - orderedAt > ORPHANED)
            goBackIn(level);
    }

    /** The chore of the post it was placed at by its muster, looked up for one placed before there were chores: the yard's companies drill. */
    private Chore choreOf(ServerLevel level)
    {
        if (post == null || level.dimension() != VoidShores.WORLD_KEY)
            return Chore.NONE;
        int dominion = VoidShores.dominionAt(post.getX());
        if (dominion < 0)
            return Chore.NONE;
        var army = ShoresPlan.of(level.getSeed()).army(dominion);
        if (army == null)
            return Chore.NONE;
        for (var placed : army.posts())
        {
            if (placed.x() != post.getX() || placed.y() != post.getY() || placed.z() != post.getZ())
                continue;
            return switch (placed.kind())
            {
                case YARD, STANDARD, NOVICE -> Chore.DRILL;
                case STOKER -> Chore.STOKE;
                default -> Chore.NONE;
            };
        }
        return Chore.NONE;
    }

    /** Sends it back in at its camp's gate now, its wave over. */
    public void returnIn()
    {
        orderedAt = Long.MIN_VALUE / 2;
        order = null;
        if (hasHome())
            clearHome();
    }

    /**
     * With no wave left to order it, it walks back to its camp's gate and goes in once nobody is near to see: out on the land, first onto the road before
     * the gatehouse, then up it.
     */
    private void goBackIn(ServerLevel level)
    {
        if (gate == null)
            return;
        if (hasHome())
            clearHome();
        orderSpeed = RETURN_SPEED;
        double inland = -getZ();
        double gateInland = -gate.getZ();
        boolean offRoad = Math.abs(getX() - (gate.getX() + 0.5)) > ON_ROAD;
        if (!ShoresMarch.inCamp(gate.getX(), getX(), inland) && (offRoad || inland < gateInland - BEFORE_GATE))
        {
            int z = gate.getZ() + BEFORE_GATE;
            order = offRoad
                    ? new Vec3(gate.getX() + 0.5, level.getHeight(Heightmap.Types.WORLD_SURFACE, gate.getX(), z), z + 0.5)
                    : Vec3.atBottomCenterOf(gate);
            return;
        }
        var at = Vec3.atBottomCenterOf(gate);
        order = at;
        if (distanceToSqr(at) < AT_GATE * AT_GATE && getTarget() == null && level.getNearestPlayer(this, GATE_UNSEEN) == null)
            discard();
    }

    /** Whether it may go back in at its gate now: it stands there with nobody near to see it go. */
    public boolean backAtGate(ServerLevel level)
    {
        return gate != null && distanceToSqr(Vec3.atBottomCenterOf(gate)) < AT_GATE * AT_GATE && level.getNearestPlayer(this, GATE_UNSEEN) == null;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        // Whoever strikes one of a hold's guards, or sets their pet on one, has refused its toll
        if (hold >= 0 && playerBehind(source.getEntity()) instanceof Player player && !player.isCreative())
            BorderHolds.refuse(level, player, hold);
        // A rune banner near takes most of a blow, short of what nothing wards against
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
        {
            var banner = RuneBanner.shieldAt(level, this);
            if (banner != null && damage > 0)
            {
                damage *= RuneBanner.SHIELDED;
                RuneBanner.showShield(level, banner, this);
            }
        }
        return super.hurtServer(level, source, damage);
    }

    @Override
    protected boolean restsUnwatched()
    {
        // A wave marches whether or not anyone is near to see it
        return gate == null && super.restsUnwatched();
    }

    /** It won't step into a burning avenue lamp's light, but turns along its edge, though it may always step out of it. */
    @Override
    public void move(MoverType type, Vec3 delta)
    {
        if (type == MoverType.SELF && (delta.x != 0 || delta.z != 0) && level() instanceof ServerLevel level && level.dimension() == VoidShores.WORLD_KEY)
            delta = AvenueLamps.keepOut(level, this, delta);
        super.move(type, delta);
    }

    /** The burning avenue lamp whose light it stands in, or null. */
    private double @Nullable [] inLampLight()
    {
        if (!(level() instanceof ServerLevel level) || level.dimension() != VoidShores.WORLD_KEY)
            return null;
        return AvenueLamps.lightAround(level, getX(), getZ());
    }

    /** How far in the tide of nothing has come, or 0 off the Shores or with the tide out. */
    protected double tideLine()
    {
        if (!(level() instanceof ServerLevel level) || level.dimension() != VoidShores.WORLD_KEY)
            return 0;
        return ShoresTide.line(level.getGameTime() + ShoresClocks.get(level.getServer()).tideShift());
    }

    /**
     * Nobody near the tide is its to fight, whether seen there, struck from there or followed into it, so it goes back to its post or orders; nor anyone
     * the sea-fret or a censer court's smoke hides from it.
     */
    @Override
    public boolean canAttack(LivingEntity target)
    {
        // A hold's guards leave be whoever hasn't refused its toll, and their pets
        if (hold >= 0 && playerBehind(target) instanceof Player player && (!(level() instanceof ServerLevel level) || !BorderHolds.refused(level, player, hold)))
            return false;
        return super.canAttack(target) && !ShoresMarch.nearTide(-target.getZ(), tideLine()) && seenThroughHaze(this, target);
    }

    /** Whether neither the sea-fret nor a censer court's smoke hides someone from a looker. */
    public static boolean seenThroughHaze(Entity looker, Entity target)
    {
        return seenThroughFret(looker, target) && CenserSmokes.seenThrough(looker, target);
    }

    /** Whether the sea-fret leaves someone in sight of a looker: near enough, or with neither of them deep in it. */
    public static boolean seenThroughFret(Entity looker, Entity target)
    {
        if (looker.distanceToSqr(target) <= FRET_SIGHT * FRET_SIGHT)
            return true;
        var level = looker.level();
        return !ShoresClocks.inFret(level, target.getX(), target.getEyeY(), target.getZ())
               && !ShoresClocks.inFret(level, looker.getX(), looker.getEyeY(), looker.getZ());
    }

    /** Walks toward a place, a leg at a time when it is too far to find a path to in one. */
    protected void travel(Vec3 to, double speed)
    {
        double dx = to.x - getX();
        double dz = to.z - getZ();
        double flat = Math.sqrt(dx * dx + dz * dz);
        BlockPos target;
        int accuracy;
        if (flat > LEG)
        {
            double k = LEG / flat;
            int x = Mth.floor(getX() + dx * k);
            int z = Mth.floor(getZ() + dz * k);
            target = new BlockPos(x, level().getHeight(Heightmap.Types.WORLD_SURFACE, x, z), z);
            accuracy = 2;
        }
        else
        {
            target = BlockPos.containing(to);
            accuracy = 0;
        }
        var path = getNavigation().createPath(target, accuracy);
        if (path != null)
            getNavigation().moveTo(path, speed);
        else
            getNavigation().moveTo(to.x, to.y, to.z, speed);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        if (post != null)
        {
            output.store("post", BlockPos.CODEC, post);
            output.putFloat("post_yaw", postYaw);
        }
        if (gate != null)
            output.store("gate", BlockPos.CODEC, gate);
        if (chore != null)
            output.putByte("chore", (byte) chore.ordinal());
        if (hold >= 0)
            output.putInt("hold", hold);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        post = input.read("post", BlockPos.CODEC).orElse(null);
        postYaw = input.getFloatOr("post_yaw", 0);
        gate = input.read("gate", BlockPos.CODEC).orElse(null);
        int saved = input.getByteOr("chore", (byte) -1);
        chore = saved >= 0 && saved < Chore.values().length ? Chore.values()[saved] : null;
        hold = input.getIntOr("hold", -1);
    }

    /** Back to its post once it has nobody left to fight. */
    private final class ReturnToPostGoal extends Goal
    {
        private static final int    REPATH_TICKS = 40;
        // A drill's paces are walked straight, short of a path
        private static final double LAST_STEPS   = MusterDrill.PACES + 0.5;
        /** How long a straight walk may go without closing on its spot by a little before a path around is sought. */
        private static final int    STALL_TICKS  = 20;
        private static final double PROGRESS     = 0.05;

        private int         repath;
        private @Nullable Vec3 walkingTo;
        private double      closest;
        private int         stalled;

        ReturnToPostGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            return post != null && getTarget() == null && !isAtPost();
        }

        @Override
        public boolean canContinueToUse()
        {
            return canUse();
        }

        @Override
        public void start()
        {
            repath = 0;
            walkingTo = null;
        }

        @Override
        public void tick()
        {
            var to = spot();
            if (to == null)
                return;
            var spot = Vec3.atBottomCenterOf(to);
            if (!spot.equals(walkingTo))
            {
                walkingTo = spot;
                closest = Double.MAX_VALUE;
                stalled = 0;
            }
            double away = Math.sqrt(distanceToSqr(spot));
            // The last steps straight onto the post, as a path ends anywhere on the post's block or beside it, unless something stands in the way
            if (away < LAST_STEPS && getNavigation().isDone() && stalled < STALL_TICKS)
            {
                if (away < closest - PROGRESS)
                {
                    closest = away;
                    stalled = 0;
                }
                else
                    stalled++;
                getMoveControl().setWantedPosition(spot.x, spot.y, spot.z, RETURN_SPEED);
                return;
            }
            if (stalled >= STALL_TICKS)
            {
                // Held up walking straight, so a path around it now, and straight again from wherever that ends
                closest = Double.MAX_VALUE;
                stalled = 0;
                repath = 0;
            }
            if (--repath > 0)
                return;
            repath = REPATH_TICKS;
            // A carrier's round may run further than a path reaches at once
            if (chore == Chore.CARRY)
                travel(spot, RETURN_SPEED);
            else
                getNavigation().moveTo(getNavigation().createPath(to, 0), RETURN_SPEED);
        }

        @Override
        public void stop()
        {
            getNavigation().stop();
        }
    }

    /** Out of the tide's way while it is in, inland of its line, whatever else it was about. */
    private final class KeepClearOfTideGoal extends Goal
    {
        private int repath;

        KeepClearOfTideGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            return ShoresMarch.nearTide(-getZ(), tideLine());
        }

        @Override
        public boolean canContinueToUse()
        {
            double line = tideLine();
            return line > 0 && -getZ() < line + ShoresMarch.KEEP_CLEAR + 1;
        }

        @Override
        public void start()
        {
            repath = 0;
        }

        @Override
        public void tick()
        {
            if (--repath > 0 && !getNavigation().isDone())
                return;
            repath = 20;
            double inland = tideLine() + ShoresMarch.KEEP_CLEAR + 2;
            int x = getBlockX();
            int z = Mth.floor(-inland);
            travel(new Vec3(x + 0.5, level().getHeight(Heightmap.Types.WORLD_SURFACE, x, z), z + 0.5), CHASE_SPEED);
        }

        @Override
        public void stop()
        {
            getNavigation().stop();
        }
    }

    /** Out of a burning avenue lamp's light, should one be kindled round it, whatever else it was about. */
    private final class KeepOutOfLampLightGoal extends Goal
    {
        /** How far past the light's edge it walks before turning back to whatever it was about. */
        private static final double CLEAR = 2;

        private int                 repath;
        private double @Nullable [] lamp;

        KeepOutOfLampLightGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            lamp = inLampLight();
            return lamp != null;
        }

        @Override
        public boolean canContinueToUse()
        {
            lamp = inLampLight();
            return lamp != null;
        }

        @Override
        public void start()
        {
            repath = 0;
        }

        @Override
        public void tick()
        {
            if (lamp == null || --repath > 0 && !getNavigation().isDone())
                return;
            repath = 10;
            double dx = getX() - lamp[0], dz = getZ() - lamp[1];
            double away = Math.hypot(dx, dz);
            if (away < 0.01)
            {
                dx = 1;
                dz = 0;
                away = 1;
            }
            double out = lamp[2] + CLEAR;
            int x = Mth.floor(lamp[0] + dx / away * out), z = Mth.floor(lamp[1] + dz / away * out);
            travel(new Vec3(x + 0.5, level().getHeight(Heightmap.Types.WORLD_SURFACE, x, z), z + 0.5), CHASE_SPEED);
        }

        @Override
        public void stop()
        {
            getNavigation().stop();
        }
    }

    /** Where its wave orders it: its place in the column, then its place round a sighting, then back to the gate. */
    private final class FollowOrderGoal extends Goal
    {
        private static final int    REPATH_TICKS = 10;
        /** How near its place it walks straight to it, keeping its rank, and how near counts as there. */
        private static final double CLOSE        = 2.5;
        private static final double THERE        = 0.3;

        private int repath;

        FollowOrderGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            return order != null && getTarget() == null;
        }

        @Override
        public boolean canContinueToUse()
        {
            return canUse();
        }

        @Override
        public void start()
        {
            repath = 0;
        }

        @Override
        public void tick()
        {
            var to = order;
            if (to == null)
                return;
            double dx = to.x - getX();
            double dz = to.z - getZ();
            double flat = dx * dx + dz * dz;
            if (flat < CLOSE * CLOSE && Math.abs(to.y - getY()) < 1.5)
            {
                if (!getNavigation().isDone())
                    getNavigation().stop();
                if (flat > THERE * THERE)
                    getMoveControl().setWantedPosition(to.x, to.y, to.z, orderSpeed);
                return;
            }
            if (--repath > 0 && !getNavigation().isDone())
                return;
            repath = REPATH_TICKS;
            travel(to, orderSpeed);
        }

        @Override
        public void stop()
        {
            getNavigation().stop();
        }
    }
}
