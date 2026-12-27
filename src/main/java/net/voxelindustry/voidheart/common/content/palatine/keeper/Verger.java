package net.voxelindustry.voidheart.common.content.palatine.keeper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.WraithStain;
import net.voxelindustry.voidheart.common.content.palatine.mask.KeeperMask;
import net.voxelindustry.voidheart.common.content.salt.SaltWard;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static net.voxelindustry.voidheart.common.content.palatine.keeper.VergerBalance.*;

/**
 * An attendant of the palatine halls still tending the lines on their piers: a plated body as long as a hall is wide, wound round one and going over it
 * with hundreds of small hands. It faces whoever comes near and lets them go by; come up to its pier, or strike it, and it comes down on them from above,
 * a stain marking the place first, its mask then lying in reach a while. It changes piers by stretching over the floor between two, throwing aside
 * whoever is in its way and barring it after. Its plates lie shut while it holds to a pier and turn nearly every blow; they gape wherever it doesn't.
 * <p>
 * Its position is the foot of the pier it holds; its body is {@link KeeperPart}s along it, {@link #MASK} first.
 */
public class Verger extends PalatineKeeper
{
    public enum Phase
    {
        TEND, WATCH, ROUSE, HUNT, CROSS, BAR, STRIKE, SINK, RISE;

        private static final Phase[] VALUES = values();
    }

    public static final int MASK = 0;
    public static final int DEATH_TICKS = 70;

    private static final EntityDataAccessor<Byte> DATA_PHASE = SynchedEntityData.defineId(Verger.class, EntityDataSerializers.BYTE);
    /** The foot of the pier it stretches to, while it holds two. */
    private static final EntityDataAccessor<Optional<BlockPos>> DATA_NEXT = SynchedEntityData.defineId(Verger.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);

    /** Where nothing stands to hold to, it coils round the air as tall as this. */
    private static final int    ALONE_HEIGHT = 29;
    // Its head as it faces somebody: how far from the pier's middle, how many joints off it and how quickly it leans out
    private static final double LEAN = 11, LEAN_SPEED = 0.05;
    private static final int    LEAN_MOST = 5;
    private static final float  BARE_SPEED = 0.08F;
    private static final double REAR_OVER = 13;
    private static final int    LIFT_TICKS = 7;
    private static final int    THINK_TICKS = 5;
    private static final double NEARER = 10;
    private static final int    MARK_SALT = 2;
    private static final int    SALT_REACH = 6;
    private static final int    HANDS_TICKS = 90;

    private final KeeperGround ground;
    private final BodyTrail trail = new BodyTrail(LENGTH);
    private final double[][] joints = new double[JOINTS][];
    private final @Nullable KeeperPart[] parts = new KeeperPart[JOINTS];

    private @Nullable Pier pier, next;
    private @Nullable PierCrossing crossing;
    private @Nullable BlockPos home;
    /** How far along the track of the pier its head is on, or, stretching over, of the way it stretches. */
    private double along;
    private boolean over;
    /** How far it has come onto the second pier. */
    private double joined;
    private int barLeft;

    private int phaseTicks;
    private int strikeRest, crossRest, sinkRest;
    private int strikes;
    private int outOfReach;
    private int forget;

    // Its head off the pier: the joint still holding, the way the rest lies and how much of the way it has come
    private int holding;
    private double[] @Nullable [] reaching;
    private double out;
    private double[] rear = new double[3], mark = new double[3];
    private final Set<Entity> struck = new HashSet<>();
    private @Nullable Pier riseOn;

    /** Client only: when it last changed phase, by its own tick count. */
    public int phaseChangedTick = -1000;
    private float bared, lastBared;

    public Verger(EntityType<? extends Verger> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
        xpReward = EXPERIENCE;
        ground = new KeeperGround(level);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, STRIKE_DAMAGE, 0).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, (byte) Phase.TEND.ordinal());
        builder.define(DATA_NEXT, Optional.empty());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key)
    {
        super.onSyncedDataUpdated(key);
        if (DATA_PHASE.equals(key) && level().isClientSide())
            phaseChangedTick = tickCount;
    }

    @Override
    protected void registerGoals()
    {
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.VERGER;
    }

    public Phase phase()
    {
        return Phase.VALUES[Mth.clamp(entityData.get(DATA_PHASE), 0, Phase.VALUES.length - 1)];
    }

    /** One of its joints as this side knows it, its {@link #MASK} first, or null if it isn't there. */
    public @Nullable KeeperPart part(int slot)
    {
        var part = parts[slot];
        return part == null || part.isRemoved() ? null : part;
    }

    @Override
    protected void partSeen(KeeperPart part)
    {
        if (part.slot() >= 0 && part.slot() < parts.length)
            parts[part.slot()] = part;
    }

    /** How far its plates gape at a place along it, 0 shut to 1, as it lies on a pier there or doesn't. */
    public double gape(double x, double z)
    {
        double off = Math.hypot(x - getX(), z - getZ());
        var to = entityData.get(DATA_NEXT);
        if (to.isPresent())
            off = Math.min(off, Math.hypot(x - to.get().getX(), z - to.get().getZ()));
        return Mth.clamp((off - GAPE_FROM) / (GAPE_WHOLE - GAPE_FROM), 0, 1);
    }

    /** The foot of the second pier while it holds two at once, or is on its way to. */
    public @Nullable BlockPos nextFoot()
    {
        return entityData.get(DATA_NEXT).orElse(null);
    }

    @Override
    public boolean isCalm()
    {
        return phase() == Phase.TEND || phase() == Phase.WATCH || phase() == Phase.ROUSE;
    }

    private boolean isAway()
    {
        return phase() == Phase.SINK || phase() == Phase.RISE;
    }

    @Override
    public float presence(float partialTicks)
    {
        if (deathTime > 0)
            return Mth.clamp(1 - (deathTime + partialTicks) / DEATH_TICKS, 0, 1);
        float since = level().isClientSide() ? tickCount - phaseChangedTick + partialTicks : phaseTicks;
        return switch (phase())
        {
            case SINK -> Mth.clamp(1 - since / SINK_TICKS, 0, 1);
            case RISE -> Mth.clamp(since / RISE_TICKS, 0, 1);
            default -> 1;
        };
    }

    @Override
    public Vec3 heart(float partialTicks)
    {
        var mask = part(MASK);
        return mask == null ? position() : mask.getPosition(partialTicks);
    }

    /** Client only: how far its fingers are drawn off its mask, 0 while it is about its office to 1. */
    public float bared(float partialTicks)
    {
        return Mth.lerp(partialTicks, lastBared, bared);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (!level().isClientSide())
            return;
        lastBared = bared;
        bared = Mth.clamp(bared + (phase() == Phase.TEND || isAway() ? -BARE_SPEED : BARE_SPEED), 0, 1);
    }

    @Override
    public void travel(Vec3 input)
    {
        setDeltaMovement(Vec3.ZERO);
    }

    private void setPhase(Phase phase)
    {
        entityData.set(DATA_PHASE, (byte) phase.ordinal());
        phaseTicks = 0;
    }

    @Override
    protected KeeperMask leaves()
    {
        return KeeperMask.VERGER;
    }

    @Override
    public void robbed(Player thief)
    {
        setOn(thief);
    }

    @Override
    protected void calmDown()
    {
        setTarget(null);
        forget = 0;
        outOfReach = 0;
        // What it has begun is finished with first, but for a way over it hasn't come to yet
        if (phase() != Phase.HUNT)
            return;
        if (crossing != null && joined < 0)
            stopShort();
        setPhase(Phase.TEND);
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (pier == null)
            take(pierHere(), along);
        phaseTicks++;
        strikeRest = Math.max(0, strikeRest - 1);
        crossRest = Math.max(0, crossRest - 1);
        sinkRest = Math.max(0, sinkRest - 1);
        minds();
        if (isCalm() && next != null)
            startOver();
        else switch (phase())
        {
            case TEND -> tend();
            case WATCH -> watch();
            case ROUSE -> rouse();
            case HUNT -> hunt(level);
            case CROSS -> cross();
            case BAR -> bar(level);
            case STRIKE -> strike(level);
            case SINK -> sink(level);
            case RISE ->
            {
                if (phaseTicks >= RISE_TICKS)
                    setPhase(getTarget() == null ? Phase.TEND : Phase.HUNT);
            }
        }
        lie(level);
        if (!isCalm() && !isAway())
            press(level);
    }

    /** The pier it stands by, or the air as if there were one. */
    private Pier pierHere()
    {
        var here = Pier.at(ground, Pier.gridNear(getX()), Pier.gridNear(getZ()), getY());
        if (here != null && here.distance(getX(), getZ()) < 12)
            return here;
        int x = Mth.floor(getX() + 0.5), y = Mth.floor(getY() + 0.5), z = Mth.floor(getZ() + 0.5);
        return new Pier(x, z, y, y + ALONE_HEIGHT);
    }

    /** Lays the whole of it round a pier. */
    private void take(Pier pier, double along)
    {
        this.pier = pier;
        this.along = along;
        next = null;
        crossing = null;
        over = false;
        entityData.set(DATA_NEXT, Optional.empty());
        setPos(pier.x(), pier.base(), pier.z());
        if (home == null)
            home = blockPosition();
        trail.lie(pier.track(), along);
        trail.joints(SPACING, joints);
    }

    private void stopShort()
    {
        next = null;
        crossing = null;
        entityData.set(DATA_NEXT, Optional.empty());
    }

    /** The pier its head is on. */
    private Pier held()
    {
        return next != null && over ? next : pier;
    }

    // Its body

    /** Its head goes on so far and the rest of it follows, off one pier and onto the next where it is on its way there. */
    private void go(double speed)
    {
        double left = speed;
        // Short of a joint's width at a time, so its trail keeps the shape of the way
        while (left > 1e-6)
        {
            double step = Math.min(0.5, left);
            left -= step;
            along += step;
            if (crossing != null && !over && joined < 0 && along >= crossing.leave)
            {
                along -= crossing.leave;
                joined = 0;
            }
            else if (crossing != null && !over && joined == 0 && along >= crossing.length())
            {
                along = crossing.join + along - crossing.length();
                over = true;
            }
            else if (over)
                joined += step;
            trail.lead(crossing != null && !over && joined == 0 ? crossing.at(along) : held().track().at(along));
        }
    }

    /** Sets its limbs where its body now lies. */
    private void lie(ServerLevel level)
    {
        trail.joints(SPACING, joints);
        if (reaching != null && out > 0)
            VergerNeck.lay(joints, holding, held().x(), held().z(), reaching, smooth(out));
        for (int slot = 0; slot < JOINTS; slot++)
        {
            var at = new Vec3(joints[slot][0], joints[slot][1] - THICK / 2, joints[slot][2]);
            var part = part(slot);
            if (part == null)
                parts[slot] = part = makePart(level, slot, THICK, THICK, at);
            part.setPos(at);
        }
    }

    private static double smooth(double t)
    {
        return t * t * (3 - 2 * t);
    }

    private Vec3 joint(int slot)
    {
        return new Vec3(joints[slot][0], joints[slot][1], joints[slot][2]);
    }

    // Its office

    private void tend()
    {
        out = Math.max(0, out - LEAN_SPEED);
        go(TEND_SPEED);
        if (phaseTicks % HANDS_TICKS == HANDS_TICKS - 1)
            sound(sounds().step(), joint(random.nextInt(JOINTS)), 1.5F);
    }

    private void watch()
    {
        var bearer = watched();
        if (bearer == null)
            setPhase(Phase.TEND);
        else
            face(bearer);
    }

    private void rouse()
    {
        var near = nearest(LEAVE_RANGE);
        if (near == null)
            setPhase(Phase.TEND);
        else
            face(near);
    }

    /** Winds on until its head comes round to somebody's side of the pier, then leans it out toward them. */
    private void face(Entity whom)
    {
        var pier = held();
        // Its neck leaves the pier along the coil itself, not along where it leant last
        trail.joints(SPACING, joints);
        double bearing = Math.atan2(whom.getZ() - pier.z(), whom.getX() - pier.x());
        double height = Mth.clamp(whom.getEyeY() + 5, pier.track().low() + 1, pier.track().high());
        var goal = new double[] { pier.x() + Math.cos(bearing) * LEAN, height, pier.z() + Math.sin(bearing) * LEAN };
        if (out <= 0)
        {
            holding = VergerNeck.reach(joints, pier.x(), pier.z(), goal, LEAN_MOST);
            if (holding == 0)
            {
                go(PROWL_SPEED);
                return;
            }
        }
        // Gone too far round, or out of its neck's reach, it lies back down and winds on
        var held = joints[holding];
        boolean behind = Math.abs(VergerNeck.turn(Math.atan2(held[2] - pier.z(), held[0] - pier.x()), bearing)) > Math.toRadians(100)
                || !VergerNeck.reaches(held, holding, goal);
        out = Mth.clamp(out + (behind ? -LEAN_SPEED : LEAN_SPEED), 0, 1);
        if (!behind)
            reaching = VergerNeck.curve(joints, holding, goal, PierTrack.between(goal, new double[] { whom.getX(), whom.getEyeY(), whom.getZ() }));
    }

    /** What it minds and what it no longer does. */
    private void minds()
    {
        if (phase() == Phase.TEND && watched() != null)
            setPhase(Phase.WATCH);
        if ((tickCount + getId()) % THINK_TICKS != 0)
            return;
        if (isCalm())
        {
            var near = nearest(ROUSE_RANGE);
            if (near == null)
                return;
            if (pier != null && pier.distance(near.getX(), near.getZ()) < NEAR_RANGE)
                setOn(near);
            else if (phase() == Phase.TEND)
            {
                setPhase(Phase.ROUSE);
                sound(VoidHeartSounds.VERGER_ROUSE, joint(MASK), 3);
            }
            return;
        }
        var target = getTarget();
        boolean gone = target == null || !target.isAlive() || !isFoe(target);
        forget = gone || position().distanceTo(target.position()) > FOLLOW_RANGE ? forget + THINK_TICKS : 0;
        if (gone || forget > FORGET_TICKS)
            calmDown();
    }

    private @Nullable Player nearest(double range)
    {
        return level().getNearestPlayer(getX(), getY(), getZ(), range + STOREY_REACH, entity -> entity instanceof Player player && isFoe(player)
                && Math.hypot(player.getX() - getX(), player.getZ() - getZ()) < range && onStorey(player));
    }

    private boolean onStorey(Entity entity)
    {
        return pier != null && entity.getY() > pier.base() - 3 && entity.getY() < pier.top();
    }

    /** Sets it on somebody, as if they had struck it. */
    public void setOn(LivingEntity foe)
    {
        if (isAway() || !isFoe(foe))
            return;
        setTarget(foe);
        forget = 0;
        if (!isCalm())
            return;
        setPhase(Phase.HUNT);
        strikeRest = Math.max(strikeRest, 10);
        // Struck before it has once lain down, it has no head yet to sound from
        if (joints[MASK] != null)
            sound(VoidHeartSounds.VERGER_REAR, joint(MASK), 4);
    }

    // What it does to whoever it is after

    private void hunt(ServerLevel level)
    {
        out = Math.max(0, out - LEAN_SPEED);
        go(PROWL_SPEED);
        var target = getTarget();
        if (target == null)
        {
            calmDown();
            return;
        }
        if (crossing != null || out > 0)
        {
            if (crossing != null && joined >= 0)
                setPhase(Phase.CROSS);
            return;
        }
        if (strikeRest == 0 && strikes < STRIKES && rearOver(level, target))
            return;
        if ((tickCount + getId()) % THINK_TICKS != 0)
            return;
        boolean reached = onStorey(target) && held().distance(target.getX(), target.getZ()) < STRIKE_REACH;
        if (crossRest == 0 && (!reached || strikes >= STRIKES) && crossToward(target.position(), reached))
            return;
        // Nowhere to go over to, it strikes on from here
        if (strikes >= STRIKES && crossRest == 0)
            strikes = 0;
        outOfReach = reached ? 0 : outOfReach + THINK_TICKS;
        if (outOfReach >= NO_WAY_TICKS)
        {
            outOfReach = 0;
            sinkToward(target.position());
        }
    }

    /** Draws its head back over somebody it can come down on, if its coils lie right for it and no salt keeps it off. */
    private boolean rearOver(ServerLevel level, LivingEntity target)
    {
        var pier = held();
        double floor = ground.groundNear(target.getX(), target.getY(), target.getZ(), 4);
        if (Double.isNaN(floor) || joints[0] == null || pier.distance(target.getX(), target.getZ()) > STRIKE_REACH)
            return false;
        // Whoever stands against the pier is come down on just clear of it
        double off = Math.max(COIL + THICK / 2, pier.distance(target.getX(), target.getZ()));
        double bearing = Math.atan2(target.getZ() - pier.z(), target.getX() - pier.x());
        var goal = new double[] { pier.x() + Math.cos(bearing) * off, floor + THICK / 2, pier.z() + Math.sin(bearing) * off };
        int from = VergerNeck.reach(joints, pier.x(), pier.z(), goal, REACH_JOINTS);
        if (from == 0)
            return false;
        var anchor = joints[from];
        double span = from * SPACING * 0.7;
        var up = PierTrack.between(anchor, new double[] { goal[0], Math.min(goal[1] + REAR_OVER, pier.track().high()), goal[2] });
        var back = new double[] { anchor[0] + up[0] * span, Math.min(anchor[1] + up[1] * span, pier.track().high()), anchor[2] + up[2] * span };
        var down = VergerNeck.curve(joints, from, goal, PierTrack.between(back, goal));
        if (!clearAhead(down) || !clearAhead(VergerNeck.curve(joints, from, back, PierTrack.between(back, goal))))
            return false;
        var at = new Vec3(goal[0], floor, goal[2]);
        if (saltNear(level, at, MARK_SALT))
        {
            if (tickCount % 20 == 0)
                SaltWard.crackle(level, BlockPos.containing(at));
            return false;
        }
        holding = from;
        mark = goal;
        rear = back;
        out = 0;
        struck.clear();
        setPhase(Phase.STRIKE);
        WraithStain.under(level, at, (float) STRIKE_RADIUS, WINDUP_TICKS - 4, HOLD_TICKS + DRAW_TICKS);
        sound(VoidHeartSounds.VERGER_REAR, joint(MASK), 3);
        return true;
    }

    /** Whether nothing stands in its head's way, but for the floor it comes down on and the pier it holds. */
    private boolean clearAhead(double[][] curve)
    {
        for (int i = 2; i < curve.length - 4; i++)
        {
            if (ground.solid(Mth.floor(curve[i][0]), Mth.floor(curve[i][1]), Mth.floor(curve[i][2])))
                return false;
        }
        return true;
    }

    private void strike(ServerLevel level)
    {
        int down = phaseTicks - WINDUP_TICKS, drawn = down - LUNGE_TICKS - HOLD_TICKS;
        var toward = PierTrack.between(rear, mark);
        trail.joints(SPACING, joints);
        if (down <= 0)
        {
            out = Math.min(1, phaseTicks / (WINDUP_TICKS * 0.7));
            reaching = VergerNeck.curve(joints, holding, rear, toward);
        }
        else if (drawn <= 0)
        {
            double t = Math.min(1, (double) down / LUNGE_TICKS);
            out = 1;
            // Once down it lifts its face off the floor to look out along it
            double lifted = Mth.clamp((double) (down - LUNGE_TICKS) / LIFT_TICKS, 0, 1);
            var flat = Math.hypot(toward[0], toward[2]) < 0.1 ? new double[] { mark[0] - held().x(), 0, mark[2] - held().z() } : new double[] { toward[0], 0, toward[2] };
            var ahead = PierTrack.between(new double[3], flat);
            reaching = VergerNeck.curve(joints, holding, PierCrossing.lerp(rear, mark, t * t), PierTrack.between(new double[3], PierCrossing.lerp(toward, ahead, smooth(lifted))));
            if (down == LUNGE_TICKS)
                land(level);
        }
        else
            out = Math.max(0, 1 - (double) drawn / DRAW_TICKS);
        if (drawn < DRAW_TICKS)
            return;
        reaching = null;
        strikes++;
        strikeRest = getHealth() < getMaxHealth() / 2 ? HURT_REST_TICKS : REST_TICKS;
        setPhase(next != null ? Phase.BAR : Phase.HUNT);
    }

    private void land(ServerLevel level)
    {
        var at = new Vec3(mark[0], mark[1] - THICK / 2, mark[2]);
        sound(VoidHeartSounds.VERGER_STRIKE, at, 4);
        var floor = level.getBlockState(BlockPos.containing(at.x, at.y - 0.5, at.z));
        if (!floor.isAir())
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, floor), at.x, at.y + 0.2, at.z, 60, STRIKE_RADIUS * 0.5, 0.2, STRIKE_RADIUS * 0.5, 0.15);
        var box = new AABB(at.x - STRIKE_RADIUS - 1, at.y - 1, at.z - STRIKE_RADIUS - 1, at.x + STRIKE_RADIUS + 1, at.y + THICK, at.z + STRIKE_RADIUS + 1);
        for (var foe : level.getEntitiesOfClass(LivingEntity.class, box, this::isFoe))
        {
            if (Math.hypot(foe.getX() - at.x, foe.getZ() - at.z) <= STRIKE_RADIUS + foe.getBbWidth() / 2 && struck.add(foe) && strike(level, foe, STRIKE_DAMAGE))
                shove(foe, foe.position().subtract(at), 0.8, 0.35);
        }
    }

    private static void shove(LivingEntity foe, Vec3 away, double power, double up)
    {
        var flat = away.multiply(1, 0, 1).normalize().scale(power);
        foe.push(flat.x, up, flat.z);
        foe.syncVelocity = true;
    }

    /** What its body does to whoever it lies against: thrown out of its way as it stretches over, pushed off it otherwise. */
    private void press(ServerLevel level)
    {
        boolean sweeps = phase() == Phase.CROSS && joined >= 0;
        for (int slot = 0; slot < JOINTS; slot++)
        {
            // Its head has a blow of its own
            if (phase() == Phase.STRIKE && slot <= holding)
                continue;
            var at = joint(slot);
            boolean free = gape(at.x, at.z) > 0;
            if (!sweeps && (tickCount + slot) % TOUCH_TICKS != 0)
                continue;
            var box = AABB.ofSize(at, THICK, THICK, THICK).inflate(0.2);
            for (var foe : level.getEntitiesOfClass(LivingEntity.class, box, this::isFoe))
            {
                boolean thrown = sweeps && free;
                if (thrown && !struck.add(foe) || sweeps && !free && tickCount % TOUCH_TICKS != 0)
                    continue;
                if (!strike(level, foe, thrown ? SWEEP_DAMAGE : TOUCH_DAMAGE))
                    continue;
                var ahead = slot == 0 ? joint(0).subtract(joint(1)) : joint(slot - 1).subtract(at);
                var side = new Vec3(-ahead.z, 0, ahead.x).normalize();
                double which = foe.position().subtract(at).dot(side) < 0 ? -1 : 1;
                shove(foe, free ? side.scale(which) : foe.position().subtract(position()), thrown ? 1.1 : 0.5, thrown ? 0.4 : 0.15);
            }
        }
    }

    // From pier to pier

    /** Begins the way to the pier that brings it nearest a place, or, reaching it already, to the one that bars the most of the way there. */
    public boolean crossToward(Vec3 place, boolean any)
    {
        if (pier == null || next != null)
            return false;
        var choices = new ArrayList<Pier>();
        for (var side : Pier.SIDES)
        {
            var to = Pier.at(ground, pier.x() + side[0] * Palatine.DECK_PIER_GRID,
                    pier.z() + side[1] * Palatine.DECK_PIER_GRID, pier.base());
            if (to == null || !pier.levelWith(to) || home != null && to.distance(home.getX(), home.getZ()) > LEASH)
                continue;
            if (any || to.distance(place.x, place.z) < pier.distance(place.x, place.z) - NEARER)
                choices.add(to);
        }
        choices.sort(Comparator.comparingDouble(to -> to.distance(place.x, place.z)));
        for (var to : choices)
        {
            var way = PierCrossing.find(ground, pier.track(), along, to.track(), to.base() + BAR_HEIGHT);
            if (way == null)
                continue;
            next = to;
            crossing = way;
            over = false;
            joined = -1;
            struck.clear();
            entityData.set(DATA_NEXT, Optional.of(new BlockPos(to.x(), to.base(), to.z())));
            return true;
        }
        return false;
    }

    /** Sent over while about its office, it draws its head in and winds on until that comes off the pier. */
    private void startOver()
    {
        out = Math.max(0, out - LEAN_SPEED);
        go(PROWL_SPEED);
        if (joined >= 0)
            setPhase(Phase.CROSS);
    }

    private void cross()
    {
        out = 0;
        // Taken hold of on its way over, it gets no further
        if (isSeized())
            return;
        if (phaseTicks == 1)
            sound(VoidHeartSounds.VERGER_CROSS, joint(MASK), 5);
        go(over ? PULL_SPEED : CROSS_SPEED);
        if (over && joined >= BAR_WRAP)
        {
            barLeft = BAR_TICKS;
            strikes = 0;
            setPhase(Phase.BAR);
        }
    }

    /** Stretched between two piers it lies still, striking from the second, then draws its tail over. */
    private void bar(ServerLevel level)
    {
        var target = getTarget();
        // Held, it strikes on from the second pier, and what is left of its lying there waits
        if (joined < BAR_WRAP + 1 && target != null && (isSeized() || barLeft-- > 0))
        {
            if (strikeRest == 0)
                rearOver(level, target);
            return;
        }
        if (isSeized())
            return;
        go(PULL_SPEED);
        if (joined < LENGTH + 2 || next == null)
            return;
        pier = next;
        next = null;
        crossing = null;
        over = false;
        entityData.set(DATA_NEXT, Optional.empty());
        setPos(pier.x(), pier.base(), pier.z());
        crossRest = CROSS_REST;
        strikes = 0;
        setPhase(target == null ? Phase.TEND : Phase.HUNT);
    }

    // Through the stone

    /** Begins to sink, to rise again round the pier nearest a place, if it has rested since the last time and no salt holds it. */
    public boolean sinkToward(Vec3 place)
    {
        if (sinkRest > 0 || isPinned() || pier == null || next != null || isAway() || !(level() instanceof ServerLevel level) || saltNear(level, position(), SALT_REACH + (int) COIL))
            return false;
        Pier best = null;
        int grid = Palatine.DECK_PIER_GRID;
        for (int dz = -1; dz <= 1; dz++)
        {
            for (int dx = -1; dx <= 1; dx++)
            {
                var to = Pier.at(ground, Pier.gridNear(place.x) + dx * grid, Pier.gridNear(place.z) + dz * grid, place.y);
                if (to == null || to.equals(pier) || home != null && to.distance(home.getX(), home.getZ()) > LEASH
                        || saltNear(level, new Vec3(to.x(), to.base(), to.z()), SALT_REACH + (int) COIL))
                    continue;
                if (best == null || to.distance(place.x, place.z) < best.distance(place.x, place.z))
                    best = to;
            }
        }
        if (best == null || best.distance(place.x, place.z) > FOLLOW_RANGE)
            return false;
        riseOn = best;
        sinkRest = SINK_REST;
        reaching = null;
        out = 0;
        setPhase(Phase.SINK);
        sound(VoidHeartSounds.VERGER_SINK, position().add(0, 8, 0), 3);
        return true;
    }

    private void sink(ServerLevel level)
    {
        if (phaseTicks < SINK_TICKS || riseOn == null)
            return;
        take(riseOn, along);
        riseOn = null;
        setPhase(Phase.RISE);
        WraithStain.under(level, position(), 8, RISE_TICKS / 2, RISE_TICKS / 2);
        sound(VoidHeartSounds.VERGER_SINK, position().add(0, 8, 0), 3);
    }

    // Blows

    /** Its body can be taken hold of where it is off its piers, its plates gaping. */
    @Override
    protected int holdable(int slot)
    {
        if (slot == MASK || next == null || phase() != Phase.CROSS && phase() != Phase.BAR && phase() != Phase.STRIKE || phase() == Phase.STRIKE && slot <= holding)
            return 0;
        return gape(joints[slot][0], joints[slot][2]) > 0.5 ? SEIZED_TICKS : 0;
    }

    @Override
    protected void roused(LivingEntity by)
    {
        setOn(by);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        if (isAway() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
            return false;
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && isAlive() && source.getEntity() instanceof LivingEntity by)
            setOn(by);
        return hurt;
    }

    @Override
    protected boolean hurtPart(ServerLevel level, DamageSource source, float damage, int slot)
    {
        var at = parts[slot] == null ? position() : parts[slot].position();
        double gape = gape(at.x, at.z);
        double share = slot == MASK ? MASK_SHARE : PLATE_SHARE + (1 - PLATE_SHARE) * gape;
        boolean hurt = hurtServer(level, source, (float) (damage * share));
        if (hurt && slot != MASK && gape < 0.5)
            sound(VoidHeartSounds.VERGER_TURNED, at, 1.5F);
        return hurt;
    }

    /** What stands at its position is only the pier; its limbs are what can be struck. */
    @Override
    public boolean isPickable()
    {
        return false;
    }

    @Override
    protected boolean limbsOut()
    {
        return isAlive() && !isAway();
    }

    @Override
    public boolean canBeHitByProjectile()
    {
        return false;
    }

    /** It is lit as its mask is, its own position being inside stone. */
    @Override
    public Vec3 getLightProbePosition(float partialTicks)
    {
        return heart(partialTicks).add(0, THICK / 2, 0);
    }

    /** Its ink runs back into the pier. */
    @Override
    protected void tickDeath()
    {
        if (deathTime == 0 && level() instanceof ServerLevel level)
            WraithStain.under(level, position(), 8, DEATH_TICKS / 3, DEATH_TICKS);
        deathTime++;
        if (deathTime >= DEATH_TICKS && !level().isClientSide() && !isRemoved())
            remove(RemovalReason.KILLED);
    }

    @Override
    protected float getSoundVolume()
    {
        return 3;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.storeNullable("Home", BlockPos.CODEC, home);
        output.putDouble("Along", over || joined < 0 || crossing == null ? along : crossing.leave);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        home = input.read("Home", BlockPos.CODEC).orElse(null);
        along = input.getDoubleOr("Along", 0);
    }
}
