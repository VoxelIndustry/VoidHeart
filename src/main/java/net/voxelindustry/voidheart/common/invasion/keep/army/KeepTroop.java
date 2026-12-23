package net.voxelindustry.voidheart.common.invasion.keep.army;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.voxelindustry.voidheart.common.invasion.keep.apostle.ApostleBalance;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.GlebeHewer;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBalance;
import net.voxelindustry.voidheart.common.content.salt.SaltWard;
import net.minecraft.world.level.pathfinder.PathType;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What every rank of a keep's army shares. Each stands at a post of its fortress, turning only its head, fights whoever comes near and walks back to its post
 * once it has nobody left to fight or has been drawn too far from it. Its keep counts it fallen when it dies ({@link KeepGarrisons}).
 */
public abstract class KeepTroop extends VoidMonster implements GlebeHewer
{
    /** Bits of its synced pose, read by its renderer. */
    public static final int AT_POST  = 1;
    public static final int GUARDING = 2;
    public static final int WINDING  = 4;
    public static final int RUSHING  = 8;
    /** Driven by the Apostle's sermon: faster, harder and heedless, its eyes burning. */
    public static final int FERVENT  = 16;
    /** Climbing out of the floor, raised by the Apostle. */
    public static final int RISING   = 32;
    /** One of the Apostle's false court, struck and coming apart into cloth and ash. */
    public static final int UNMADE   = 64;

    private static final Identifier ILLUSION_ID       = Identifier.fromNamespaceAndPath(MODID, "keep_illusion");
    private static final Identifier FERVOUR_SPEED_ID  = Identifier.fromNamespaceAndPath(MODID, "keep_fervour_speed");
    private static final Identifier FERVOUR_DAMAGE_ID = Identifier.fromNamespaceAndPath(MODID, "keep_fervour_damage");
    /** How far an illusion may stand from the one who sees it before it fades. */
    private static final double ILLUSION_REACH = 48;

    private static final EntityDataAccessor<Byte> DATA_POSE = SynchedEntityData.defineId(KeepTroop.class, EntityDataSerializers.BYTE);

    static final double CHASE_SPEED  = 1.1;
    static final double RETURN_SPEED = 0.9;
    /** How far from its post it follows a foe before it gives them up and walks back. */
    public static final double LEASH = 24;
    private static final double AT_POST_RANGE = 0.8;
    private static final float  FACE_TURN    = 12;
    /** How long it stands with nobody to fight, fighting on where it fell, before it takes up its post again. */
    static final int            FIGHT_ON_CALM = 100;

    private @Nullable BlockPos     post;
    private float                  postYaw;
    /** The post it takes up once it has fought on with nobody left to fight, unhorsed far from it, and how long it has stood idle. */
    private @Nullable BlockPos     postAfter;
    private int                    calmFor;
    private @Nullable SortieOrders orders;
    // Made as the goals are, before any field here is given its value, so it is given none
    private HewHeadsGoal           hewing;
    /** The way up the keep while it climbs to its top in a wave, and the stop it walks to next. */
    private @Nullable List<BlockPos> climb;
    private int                      climbNext;
    /** Unsaved: the one player who sees it, while it is one of the Apostle's false court. */
    private @Nullable UUID           seer;
    private int                      illusionLeft;
    private int                      unmaking;
    private int                      fervourLeft;
    private int                      risingLeft;
    /** Raised by the Apostle in its fight, so never saved, like its court. */
    private boolean                  raised;
    /** Client only: its own tick count when it was first seen coming apart or climbing out, or -1. */
    public int                       unmadeSeen = -1;
    public int                       risingSeen = -1;

    protected KeepTroop(EntityType<? extends KeepTroop> type, Level level)
    {
        super(type, level);
        setPathfindingMalus(PathType.DAMAGE_CAUTIOUS, SaltWard.FALLEN_MALUS);
    }

    /** Melee, its way back to its post and the foes it takes up, at the usual priorities; a rank adds its own move before them. */
    protected void addTroopGoals()
    {
        hewing = new HewHeadsGoal(this);
        goalSelector.addGoal(2, hewing);
        goalSelector.addGoal(3, new MeleeAttackGoal(this, CHASE_SPEED, true));
        goalSelector.addGoal(4, new SortieGoal());
        goalSelector.addGoal(4, new ClimbGoal());
        goalSelector.addGoal(5, new ReturnToPostGoal());
        addIdleGoals(6);
        targetSelector.addGoal(0, new HurtByTargetGoal(this));
        addPlayerTarget(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_POSE, (byte) 0);
    }

    public boolean hasPose(int bit)
    {
        return (entityData.get(DATA_POSE) & bit) != 0;
    }

    public void setPose(int bit, boolean on)
    {
        byte pose = entityData.get(DATA_POSE);
        byte next = (byte) (on ? pose | bit : pose & ~bit);
        if (next != pose)
            entityData.set(DATA_POSE, next);
    }

    /** Stands it at a post it keeps to between fights, facing a way. */
    public void setPost(BlockPos post, float yaw)
    {
        this.post = post.immutable();
        this.postYaw = yaw;
    }

    /**
     * Fights on where it is, with no post to hold it back, against a foe if it has one, and once it has stood a while with nobody to fight, takes up a post
     * it keeps to after.
     */
    public void fightOn(BlockPos after, float yaw, @Nullable LivingEntity foe)
    {
        post = null;
        postAfter = after.immutable();
        postYaw = yaw;
        calmFor = 0;
        if (foe != null && foe.isAlive() && canAttack(foe))
            setTarget(foe);
    }

    /** Whether it is fighting on, its post waiting until it has nobody to fight. */
    public boolean isFightingOn()
    {
        return postAfter != null;
    }

    public @Nullable BlockPos post()
    {
        return post;
    }

    /** Sends it out on a sortie, with no post to keep to. */
    public void setOrders(@Nullable SortieOrders orders)
    {
        this.orders = orders;
        if (orders != null)
            post = null;
    }

    public @Nullable SortieOrders orders()
    {
        return orders;
    }

    /** Sends it up the keep a stop at a time, in a wave climbing to its top, with no post to keep to. */
    public void setClimb(List<BlockPos> stops)
    {
        climb = List.copyOf(stops);
        climbNext = 0;
        post = null;
    }

    /** On a sortie, it turns on the glebe that struck it a while. A garrison keeps to its post, and one of the false court to its seer. */
    @Override
    public void struckByHead(BlockPos head)
    {
        if (orders != null && hewsHeads())
            hewing.provoke(head, level().getGameTime());
    }

    /** Whether it hews at a glebe's heads that strike it. */
    protected boolean hewsHeads()
    {
        return true;
    }

    /** Whether it is still on its way up the keep. */
    public boolean isClimbing()
    {
        return climb != null;
    }

    public boolean isAtPost()
    {
        return post != null && getTarget() == null && distanceToSqr(Vec3.atBottomCenterOf(post)) <= AT_POST_RANGE * AT_POST_RANGE;
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (seer != null && keepIllusion(level))
            return;
        if (fervourLeft > 0 && --fervourLeft == 0)
            calm();
        if (risingLeft > 0)
        {
            getNavigation().stop();
            setDeltaMovement(0, getDeltaMovement().y, 0);
            if (--risingLeft == 0)
                setPose(RISING, false);
        }
        if (orders != null)
            followOrders(level);
        if (postAfter != null)
            fightingOn();
        if (post != null && getTarget() != null && distanceToSqr(Vec3.atBottomCenterOf(post)) > LEASH * LEASH)
            setTarget(null);
        boolean atPost = isAtPost();
        if (atPost && getNavigation().isDone())
        {
            float yaw = Mth.approachDegrees(getYRot(), postYaw, FACE_TURN);
            setYRot(yaw);
            yBodyRot = yaw;
        }
        setPose(AT_POST, atPost);
    }

    /** Takes up its waiting post once nobody has been left to fight a while. */
    private void fightingOn()
    {
        var target = getTarget();
        if (target != null && (!target.isAlive() || !canAttack(target)))
        {
            setTarget(null);
            target = null;
        }
        calmFor = target != null ? 0 : calmFor + 1;
        if (calmFor < FIGHT_ON_CALM)
            return;
        post = postAfter;
        postAfter = null;
        calmFor = 0;
    }

    /** Turns from marching to fighting to going home as its sortie's clock and foes say. */
    private void followOrders(ServerLevel level)
    {
        long now = level.getGameTime();
        switch (orders.phase())
        {
            case OUT ->
            {
                if (now >= orders.until())
                    orders.fight(now);
            }
            case FIGHT ->
            {
                if (now >= orders.until())
                {
                    orders.goHome();
                    setTarget(null);
                    break;
                }
                var target = getTarget();
                if (target == null || !target.isAlive())
                {
                    var foe = KeepSortieMarch.foeNear(level, orders.target());
                    if (foe == null)
                    {
                        orders.goHome();
                        setTarget(null);
                    }
                    else
                        setTarget(foe);
                }
            }
            case HOME ->
            {
                if (getTarget() != null && getLastHurtByMob() != getTarget())
                    setTarget(null);
                if (orders.isHome())
                    discard();
            }
        }
    }

    // The Apostle's court

    /**
     * Makes it one of the Apostle's false court, seen by one player alone and going only for them, its blows landing at a share of the real thing's,
     * silent, never saved, and coming apart at the first blow on it.
     */
    public void makeIllusion(ServerPlayer seer)
    {
        this.seer = seer.getUUID();
        illusionLeft = ApostleBalance.ILLUSION_LASTS;
        post = null;
        setSilent(true);
        var attack = getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack != null)
            attack.addOrReplacePermanentModifier(new AttributeModifier(ILLUSION_ID, ApostleBalance.ILLUSION_HURTS - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        setTarget(seer);
    }

    public boolean isIllusion()
    {
        return seer != null;
    }

    public @Nullable UUID seer()
    {
        return seer;
    }

    /** Whether it is coming apart, struck as one of the false court. */
    public boolean isUnmade()
    {
        return hasPose(UNMADE);
    }

    /** Begins an illusion coming apart, as a blow shows it false. */
    public void unmake()
    {
        if (seer == null || isUnmade())
            return;
        setPose(UNMADE, true);
        unmaking = 0;
        setTarget(null);
        getNavigation().stop();
    }

    /**
     * Its days as an illusion: it fades once its seer is gone, far off or no longer fighting, or it has lasted its while, and once coming apart it is gone
     * after a moment.
     *
     * @return whether it is coming apart, so it does nothing else
     */
    private boolean keepIllusion(ServerLevel level)
    {
        if (isUnmade())
        {
            setDeltaMovement(0, getDeltaMovement().y, 0);
            if (++unmaking >= ApostleBalance.ILLUSION_UNMAKING)
                discard();
            return true;
        }
        var player = level.getPlayerByUUID(seer);
        if (--illusionLeft <= 0 || !(player instanceof ServerPlayer seen) || !seen.isAlive() || seen.isSpectator() || distanceToSqr(seen) > ILLUSION_REACH * ILLUSION_REACH)
        {
            unmake();
            return true;
        }
        if (getTarget() != seen && canAttack(seen))
            setTarget(seen);
        return false;
    }

    @Override
    public boolean broadcastToPlayer(ServerPlayer player)
    {
        return seer == null ? super.broadcastToPlayer(player) : seer.equals(player.getUUID());
    }

    @Override
    public boolean shouldBeSaved()
    {
        return seer == null && !raised && super.shouldBeSaved();
    }

    @Override
    public boolean canAttack(LivingEntity target)
    {
        return (seer == null || seer.equals(target.getUUID())) && super.canAttack(target);
    }

    /** An illusion takes no harm: the first blow from the player it shows itself to shows it false, and nothing else touches it. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        if (seer == null)
            return super.hurtServer(level, source, damage);
        if (source.getEntity() instanceof ServerPlayer striker && striker.getUUID().equals(seer))
            unmake();
        return false;
    }

    /** Drives it with the Apostle's sermon a while: faster and harder, its eyes burning. */
    public void drive(int ticks)
    {
        fervourLeft = Math.max(fervourLeft, ticks);
        var speed = getAttribute(Attributes.MOVEMENT_SPEED);
        // Transient, so a sermon cut short by the world closing never outlasts it
        if (speed != null && !speed.hasModifier(FERVOUR_SPEED_ID))
            speed.addTransientModifier(new AttributeModifier(FERVOUR_SPEED_ID, ApostleBalance.FERVOUR_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        var attack = getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack != null && !attack.hasModifier(FERVOUR_DAMAGE_ID))
            attack.addTransientModifier(new AttributeModifier(FERVOUR_DAMAGE_ID, ApostleBalance.FERVOUR_DAMAGE, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        setPose(FERVENT, true);
    }

    public boolean isFervent()
    {
        return hasPose(FERVENT);
    }

    private void calm()
    {
        var speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null)
            speed.removeModifier(FERVOUR_SPEED_ID);
        var attack = getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack != null)
            attack.removeModifier(FERVOUR_DAMAGE_ID);
        setPose(FERVENT, false);
    }

    /** Whether the Apostle raised it out of the floor, so it goes with its fight rather than being saved. */
    public boolean isRaised()
    {
        return raised;
    }

    /** Stands it climbing out of the floor, raised by the Apostle: it holds still until it is out. */
    public void raise()
    {
        raised = true;
        risingLeft = ApostleBalance.RAISING_TICKS;
        setPose(RISING, true);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (!level().isClientSide())
            return;
        if (isUnmade())
        {
            if (unmadeSeen < 0)
                unmadeSeen = tickCount;
            // Hood cloth and ash, on the seer's own client, the only one that has it
            for (int each = 0; each < 3; each++)
                level().addParticle(random.nextInt(3) == 0 ? ParticleTypes.WHITE_ASH : ParticleTypes.ASH, getRandomX(0.6), getRandomY(), getRandomZ(0.6),
                        0, 0.02, 0);
            if (tickCount == unmadeSeen)
                level().addParticle(ParticleTypes.LARGE_SMOKE, getX(), getY() + getBbHeight() / 2, getZ(), 0, 0.03, 0);
        }
        if (hasPose(RISING))
        {
            if (risingSeen < 0)
                risingSeen = tickCount;
        }
        else
            risingSeen = -1;
    }

    /**
     * Whether a blow comes from within a cone before it, as a shield held at its front meets it.
     *
     * @param halfAngle half the cone's width, in degrees
     */
    protected boolean comesFromFront(DamageSource source, double halfAngle)
    {
        if (source.is(DamageTypeTags.BYPASSES_SHIELD))
            return false;
        var from = source.getSourcePosition();
        if (from == null)
            return false;
        var toward = from.subtract(position()).multiply(1, 0, 1);
        if (toward.lengthSqr() < 1.0E-4)
            return false;
        var facing = Vec3.directionFromRotation(0, yBodyRot);
        return facing.dot(toward.normalize()) >= Math.cos(Math.toRadians(halfAngle));
    }

    /** A garrison rests at its posts with nobody near; a sortie never does, as it marches on whoever it saw from afar. */
    @Override
    protected boolean restsUnwatched()
    {
        // Never on the way back: a Knight fighting on toward its bay, or any troop still walking home to its post
        return orders == null && climb == null && postAfter == null && (post == null || isAtPost());
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        if (post != null)
        {
            output.store("keep_post", BlockPos.CODEC, post);
            output.putFloat("keep_post_yaw", postYaw);
        }
        if (postAfter != null)
        {
            output.store("keep_post_after", BlockPos.CODEC, postAfter);
            output.putFloat("keep_post_yaw", postYaw);
        }
        if (orders != null)
            output.store("keep_sortie", SortieOrders.CODEC, orders);
        if (climb != null)
        {
            output.store("keep_climb", BlockPos.CODEC.listOf(), climb);
            output.putInt("keep_climb_next", climbNext);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        post = input.read("keep_post", BlockPos.CODEC).orElse(null);
        postAfter = input.read("keep_post_after", BlockPos.CODEC).orElse(null);
        postYaw = input.getFloatOr("keep_post_yaw", 0);
        orders = input.read("keep_sortie", SortieOrders.CODEC).orElse(null);
        climb = input.read("keep_climb", BlockPos.CODEC.listOf()).orElse(null);
        climbNext = input.getIntOr("keep_climb_next", 0);
    }

    /** How fast it marches on a sortie's way. */
    protected double marchSpeed()
    {
        return 1;
    }

    /** Along its sortie's way, a stop at a time, whenever it has nobody to fight. */
    private final class SortieGoal extends Goal
    {
        private int repath;

        SortieGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            return orders != null && orders.phase() != SortieOrders.Phase.FIGHT && getTarget() == null;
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
            // Running goals tick between the checks that would stop them, so nothing may start once this goal is due to stop
            if (!canContinueToUse())
                return;
            if (!(level() instanceof ServerLevel level))
                return;
            var stop = orders.waypoint(level);
            if (stop == null)
            {
                if (orders.phase() == SortieOrders.Phase.OUT)
                    orders.fight(level.getGameTime());
                return;
            }
            double dx = stop.x - getX();
            double dz = stop.z - getZ();
            if (dx * dx + dz * dz <= KeepBalance.SORTIE_NEAR * KeepBalance.SORTIE_NEAR)
            {
                orders.reached();
                repath = 0;
                return;
            }
            if (--repath <= 0 || getNavigation().isDone())
            {
                getNavigation().moveTo(stop.x, stop.y, stop.z, marchSpeed());
                repath = 20;
            }
        }
    }

    /**
     * Up the keep, a stop at a time, whenever it has nobody to fight. Each stop is near the last, so its way is short enough to find; one it can't reach
     * after a while is passed over, so a wave never stands stuck on a stair.
     */
    private final class ClimbGoal extends Goal
    {
        private static final double NEAR      = 1.6;
        private static final int    GIVE_UP   = 20 * 12;
        private int repath;
        private int trying;

        ClimbGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            return climb != null && getTarget() == null;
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
        public void tick() // java_guard: ok, an extra tick only turns or moves it
        {
            // Ticked every tick, it may run once more after finishing its climb before the selector sees it done
            if (climb == null || climbNext >= climb.size())
            {
                climb = null;
                return;
            }
            var stop = climb.get(climbNext);
            double dx = stop.getX() + 0.5 - getX();
            double dz = stop.getZ() + 0.5 - getZ();
            if ((dx * dx + dz * dz <= NEAR * NEAR && Math.abs(stop.getY() - getY()) < 1.5) || ++trying > GIVE_UP)
            {
                climbNext++;
                repath = 0;
                trying = 0;
                return;
            }
            if (--repath <= 0 || getNavigation().isDone())
            {
                getNavigation().moveTo(stop.getX() + 0.5, stop.getY(), stop.getZ() + 0.5, marchSpeed());
                repath = 20;
            }
        }
    }

    /** Back to its post at a walk once it has nobody to fight. */
    private final class ReturnToPostGoal extends Goal
    {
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
        public void start()
        {
            getNavigation().moveTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, RETURN_SPEED);
        }

        @Override
        public boolean canContinueToUse()
        {
            return post != null && getTarget() == null && !isAtPost() && !getNavigation().isDone();
        }
    }
}
