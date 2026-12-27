package net.voxelindustry.voidheart.common.content.palatine.keeper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
import net.voxelindustry.voidheart.common.content.daedalus.KnittingWalls;
import net.voxelindustry.voidheart.common.content.mob.WraithStain;
import net.voxelindustry.voidheart.common.content.palatine.mask.KeeperMask;
import net.voxelindustry.voidheart.common.content.scorpion.KernacianScorpion;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import static net.voxelindustry.voidheart.common.content.palatine.keeper.HandmaidenBalance.*;

/**
 * An attendant of the palatine halls that lives in their walls, and whose hands knit their stone. Nothing is seen of it but, now and then, six long hands come
 * out of a stain to go over a wall. It feels the stone taken: a block or two it comes to mend once whoever took them has gone on, more at once rouse it, and
 * then its hands come for the digger, close on them and press them to the stone while it shuts, until blows on them open them again. After each such try it
 * mends what was dug, and then alone is it out of the stone, its mask bent over its work and to be struck; enough of that sends it back in, unless salt lies
 * round its stain, which holds it out a while. With nothing to mend it never shows its mask, so whoever would slay it must dig.
 * <p>
 * Its own box is its mask; its hands are {@link KeeperPart}s. Everything lies by its {@link HandmaidenSeat}.
 */
public class Handmaiden extends PalatineKeeper
{
    public enum Phase
    {
        STONE, GO, TEND, WATCH, REACH, HOLD, MEND, SINK;

        private static final Phase[] VALUES = values();
    }

    public static final int DEATH_TICKS = 60;

    private static final EntityDataAccessor<Byte>      DATA_PHASE = SynchedEntityData.defineId(Handmaiden.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<BlockPos>  DATA_BLOCK = SynchedEntityData.defineId(Handmaiden.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Direction> DATA_FACE  = SynchedEntityData.defineId(Handmaiden.class, EntityDataSerializers.DIRECTION);
    private static final EntityDataAccessor<Direction> DATA_UP    = SynchedEntityData.defineId(Handmaiden.class, EntityDataSerializers.DIRECTION);
    private static final EntityDataAccessor<Integer>   DATA_HELD  = SynchedEntityData.defineId(Handmaiden.class, EntityDataSerializers.INT);

    private static final int    THINK_TICKS = 20;
    private static final int    HOME_AGAIN  = 200;
    private static final double SEAT_FAR = 13, HOME_FAR = 24;
    private static final float  STAIN = 2.6F, TIGHT_STAIN = 1;
    private static final int    STAIN_LINGERS = 400;
    private static final double SURE = 0.8;
    // How fast its hands go at each thing
    private static final double CALM_SPEED = 0.35, BUSY_SPEED = 0.8, HOME_SPEED = 1.4;
    private static final double RING = 1.5;
    private static final float  BARED_ENOUGH = 0.5F;
    /** How far ahead of somebody its hands close, in ticks of the way they go. */
    private static final double FORESIGHT = 3;

    private final KeeperGround ground;
    private final @Nullable KeeperPart[] parts = new KeeperPart[HANDS];
    private final Vec3[] hands = new Vec3[HANDS], rests = new Vec3[HANDS];

    private @Nullable HandmaidenSeat home;
    private Phase next = Phase.STONE;
    private int phaseTicks, travel, pause, anger, slap, slapping = -1;
    private float digs, gripped, taken;
    private long lastDug;
    private boolean owes;
    private Vec3 spot = Vec3.ZERO, before = Vec3.ZERO, drift = Vec3.ZERO, slapSpot = Vec3.ZERO;
    private @Nullable BlockPos work;
    private @Nullable WraithStain stain;

    /** Client only: when it last changed phase, by its own tick count. */
    public int phaseChangedTick = -1000;
    private float bared, lastBared, poise, lastPoise, grasp, lastGrasp, beg, lastBeg, busy, lastBusy;

    public Handmaiden(EntityType<? extends Handmaiden> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
        xpReward = EXPERIENCE;
        ground = new KeeperGround(level);
        for (int hand = 0; hand < HANDS; hand++)
            hands[hand] = rests[hand] = HandmaidenArms.shoulder(hand, 0);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, PRESS_DAMAGE, 0).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, (byte) Phase.STONE.ordinal());
        builder.define(DATA_BLOCK, BlockPos.ZERO);
        builder.define(DATA_FACE, Direction.SOUTH);
        builder.define(DATA_UP, Direction.UP);
        builder.define(DATA_HELD, -1);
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
        return VoidHeartSounds.HANDMAIDEN;
    }

    public Phase phase()
    {
        return Phase.VALUES[Mth.clamp(entityData.get(DATA_PHASE), 0, Phase.VALUES.length - 1)];
    }

    private void setPhase(Phase phase)
    {
        entityData.set(DATA_PHASE, (byte) phase.ordinal());
        phaseTicks = 0;
    }

    /** Where in the stone it is, and comes out of. */
    public HandmaidenSeat seat()
    {
        return new HandmaidenSeat(entityData.get(DATA_BLOCK), entityData.get(DATA_FACE), entityData.get(DATA_UP));
    }

    private void sit(HandmaidenSeat seat)
    {
        entityData.set(DATA_BLOCK, seat.block());
        entityData.set(DATA_FACE, seat.face());
        entityData.set(DATA_UP, seat.up());
        for (int hand = 0; hand < HANDS; hand++)
            hands[hand] = HandmaidenArms.shoulder(hand, 0);
        place();
    }

    /** Posts it in the stone, as the halls are written: nothing of the level may be read yet. */
    public void standIn(HandmaidenSeat seat)
    {
        home = seat;
        sit(seat);
    }

    public @Nullable HandmaidenSeat home()
    {
        return home;
    }

    /** The id of whoever its hands have closed on, or -1. */
    public int heldId()
    {
        return entityData.get(DATA_HELD);
    }

    public @Nullable LivingEntity held()
    {
        return heldId() >= 0 && level().getEntity(heldId()) instanceof LivingEntity living ? living : null;
    }

    /** Where the feet of whoever it holds are drawn to: up against the stone, off the floor where it is a wall. */
    public Vec3 grip()
    {
        var seat = seat();
        return seat.isWall() ? seat.place(0, -1.7, 0.7) : seat.middle();
    }

    public @Nullable KeeperPart part(int hand)
    {
        var part = parts[hand];
        return part == null || part.isRemoved() ? null : part;
    }

    @Override
    protected void partSeen(KeeperPart part)
    {
        if (part.slot() >= 0 && part.slot() < parts.length)
            parts[part.slot()] = part;
    }

    public boolean inStone()
    {
        return phase() == Phase.STONE || phase() == Phase.GO;
    }

    @Override
    public boolean isCalm()
    {
        return getTarget() == null;
    }

    @Override
    public float presence(float partialTicks)
    {
        if (deathTime > 0)
            return Mth.clamp(1 - (deathTime + partialTicks) / DEATH_TICKS, 0, 1);
        if (inStone())
            return 0;
        float since = level().isClientSide() ? tickCount - phaseChangedTick + partialTicks : phaseTicks;
        return phase() == Phase.SINK ? Mth.clamp(1.4F - since / SINK_TICKS, 0, 1) : 1;
    }

    @Override
    public Vec3 heart(float partialTicks)
    {
        return seat().place(0, 0, 2);
    }

    /** Its mask may still be in the stone, where it is dark. */
    @Override
    public Vec3 getLightProbePosition(float partialTicks)
    {
        return heart(partialTicks);
    }

    // As it is drawn, client only but for how far it is out of the stone

    /** How far its body is out of the stone, 0 to 1. */
    public float bared(float partialTicks)
    {
        return Mth.lerp(partialTicks, lastBared, bared);
    }

    /** How far its hands are open toward somebody. */
    public float poise(float partialTicks)
    {
        return Mth.lerp(partialTicks, lastPoise, poise);
    }

    /** How far they are closed round whoever it holds. */
    public float grasp(float partialTicks)
    {
        return Mth.lerp(partialTicks, lastGrasp, grasp);
    }

    /** How far they are held out, palms up, for a shard. */
    public float beg(float partialTicks)
    {
        return Mth.lerp(partialTicks, lastBeg, beg);
    }

    /** How much their fingers work, the threads drawn between them with it. */
    public float busy(float partialTicks)
    {
        return Mth.lerp(partialTicks, lastBusy, busy);
    }

    private void look()
    {
        var phase = phase();
        lastPoise = poise;
        lastGrasp = grasp;
        lastBeg = beg;
        lastBusy = busy;
        poise = Mth.approach(poise, phase == Phase.REACH && tickCount - phaseChangedTick > DRAW_TICKS ? 1 : 0, 0.16F);
        grasp = Mth.approach(grasp, phase == Phase.HOLD || phase == Phase.REACH && tickCount - phaseChangedTick > LAND_TICKS - 2 ? 1 : 0, 0.25F);
        beg = Mth.approach(beg, phase == Phase.WATCH ? 1 : 0, 0.06F);
        busy = Mth.approach(busy, phase == Phase.MEND ? 1 : phase == Phase.TEND ? 0.45F : 0, 0.05F);
        if (isAlive() && !inStone() && random.nextInt(3) == 0)
        {
            var at = seat().place((random.nextDouble() - 0.5) * 4, (random.nextDouble() - 0.5) * 4, 0.1);
            level().addParticle(ParticleTypes.SQUID_INK, at.x, at.y, at.z, 0, -0.02, 0);
        }
    }

    private void bare()
    {
        lastBared = bared;
        boolean out = phase() == Phase.MEND && (level().isClientSide() ? tickCount - phaseChangedTick : phaseTicks) > BARE_FROM && isAlive();
        bared = Mth.approach(bared, out || deathTime > 0 && deathTime < DEATH_TICKS / 2 ? 1 : 0, 1F / BARE_TICKS);
    }

    @Override
    public void tick()
    {
        super.tick();
        setYRot(seat().face().getAxis().isHorizontal() ? seat().face().toYRot() : seat().up().getOpposite().toYRot());
        yBodyRot = yHeadRot = getYRot();
        bare();
        if (level().isClientSide())
            look();
    }

    @Override
    protected void tickHeadTurn(float turn)
    {
    }

    @Override
    public void travel(Vec3 input)
    {
        setDeltaMovement(Vec3.ZERO);
    }

    /** Its own box is its mask, wherever that is. */
    private void place()
    {
        var seat = seat();
        setPos(seat.place(HandmaidenArms.mask(seat.isWall(), bared)).subtract(0, MASK / 2, 0));
    }

    // What it feels

    /** Told of a block of the halls' stone taken by somebody: the nearest one in reach feels it. */
    public static void dug(ServerLevel level, Player digger, BlockPos at)
    {
        nearest(level, Vec3.atCenterOf(at)).ifPresent(handmaiden -> handmaiden.feel(digger, at));
    }

    private static Optional<Handmaiden> nearest(ServerLevel level, Vec3 at)
    {
        return level.getEntities(KeeperContent.HANDMAIDEN, handmaiden -> handmaiden.isAlive() && handmaiden.reaches(at)).stream().map(Handmaiden.class::cast)
                .min(Comparator.comparingDouble(handmaiden -> handmaiden.distanceToSqr(at)));
    }

    private boolean reaches(Vec3 at)
    {
        return position().distanceTo(at) < FEEL_RANGE && (home == null || home.middle().distanceTo(at) < LEASH);
    }

    private void feel(Player digger, BlockPos at)
    {
        long time = level().getGameTime();
        digs = Math.max(0, digs - (float) (time - lastDug) / FADE_TICKS) + 1;
        lastDug = time;
        // The stone shivers under the pick, more the nearer it is to coming
        sound(VoidHeartSounds.HANDMAIDEN_FEEL, Vec3.atCenterOf(at), 0.6F + 0.5F * Math.min(digs, ROUSED_AT));
        if (getTarget() == digger)
        {
            anger = ANGER_TICKS;
            owes = true;
        }
        else if (digs > ROUSED_AT - 0.5F)
            provoke(digger);
    }

    /** Sets it on somebody. */
    public void provoke(Player foe)
    {
        if (!isFoe(foe) || !isAlive())
            return;
        anger = ANGER_TICKS;
        if (getTarget() == foe)
            return;
        setTarget(foe);
        before = foe.position();
        drift = Vec3.ZERO;
        pause = 0;
        sound(VoidHeartSounds.HANDMAIDEN_ROUSE, foe.position(), 3);
        if (phase() == Phase.TEND || phase() == Phase.WATCH || phase() == Phase.GO)
            sink();
    }

    @Override
    protected KeeperMask leaves()
    {
        return KeeperMask.HANDMAIDEN;
    }

    @Override
    public void robbed(Player thief)
    {
        provoke(thief);
    }

    @Override
    protected void calmDown()
    {
        setTarget(null);
        anger = 0;
        digs = 0;
        if (phase() == Phase.REACH || phase() == Phase.HOLD)
            sink();
    }

    private boolean lost(LivingEntity foe)
    {
        return !isFoe(foe) || foe.level() != level() || !reaches(foe.position());
    }

    /** Every hole in the halls' stone round a place that it could come to mend, nearest first. */
    private List<BlockPos> holes(Vec3 round, double reach)
    {
        return level() instanceof ServerLevel level && KnittingWalls.knits(level) ? KnittingWalls.openNear(level, round, reach) : List.of();
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (home == null)
            settle();
        phaseTicks++;
        var foe = getTarget();
        if (foe != null)
        {
            var moved = foe.position().subtract(before);
            before = foe.position();
            drift = moved.length() > 3 ? Vec3.ZERO : drift.lerp(moved, 0.4);
            if (lost(foe) || --anger <= 0)
                calmDown();
        }
        switch (phase())
        {
            case STONE -> decide(level);
            case GO -> go(level);
            case TEND -> tend();
            case WATCH -> watch();
            case REACH -> reach(level);
            case HOLD -> hold(level);
            case MEND -> mend(level);
            case SINK ->
            {
                for (int hand = 0; hand < HANDS; hand++)
                    hands[hand] = HandmaidenArms.toward(hands[hand], HandmaidenArms.shoulder(hand, 0), HOME_SPEED);
                if (phaseTicks >= SINK_TICKS)
                    setPhase(Phase.STONE);
            }
        }
        place();
        limbs(level);
    }

    /** One stood up where no post is keeps to the stone nearest it. */
    private void settle()
    {
        var near = HandmaidenSeat.near(ground, position(), HOME_FAR);
        standIn(near != null ? near : new HandmaidenSeat(blockPosition().below(), Direction.UP, Direction.fromYRot(getYRot()).getOpposite()));
    }

    // Through the stone

    private void decide(ServerLevel level)
    {
        if (pause > 0)
        {
            pause--;
            return;
        }
        var foe = getTarget();
        if (foe != null)
        {
            if (owes)
            {
                owes = false;
                if (goMend(holes(foe.position(), SEAT_FAR * 2), foe.position()))
                    return;
            }
            var seat = HandmaidenSeat.near(ground, foe.position(), SEAT_FAR);
            if (seat == null || !go(seat, Phase.REACH))
                pause = THINK_TICKS;
            return;
        }
        if (phaseTicks % THINK_TICKS != 0 || home == null)
            return;
        var bearer = watched();
        if (bearer != null)
        {
            var seat = HandmaidenSeat.near(ground, bearer.position(), WATCH_RANGE);
            if (seat != null && home.middle().distanceTo(seat.middle()) < LEASH)
                go(seat, Phase.WATCH);
            return;
        }
        // What was taken a while ago, by whoever since went on
        var open = holes(home.middle(), MEND_RANGE);
        var left = open.stream().filter(hole -> KnittingWalls.openFor(level, hole) >= LEFT_TICKS).toList();
        if (!left.isEmpty() && goMend(left, home.middle()))
            return;
        if (open.isEmpty() && random.nextInt(TEND_CHANCE) == 0 && level.getNearestPlayer(home.middle().x, home.middle().y, home.middle().z, TEND_RANGE, false) != null)
            goTend();
        else if (phaseTicks > HOME_AGAIN && !seat().equals(home))
            sit(home);
    }

    /** Whether salt lies round a stain, or on the floor under it. */
    private boolean salted(HandmaidenSeat seat)
    {
        return saltNear(level(), seat.middle(), SALT_REACH) || seat.isWall() && saltNear(level(), seat.place(0, -HandmaidenSeat.HIGH, 1), SALT_REACH);
    }

    private boolean go(HandmaidenSeat seat, Phase to)
    {
        if (salted(seat) || !level().isLoaded(seat.block()))
            return false;
        travel = (int) Mth.clamp(position().distanceTo(seat.middle()) / STONE_SPEED, 1, TRAVEL_MOST);
        next = to;
        sit(seat);
        setPhase(Phase.GO);
        return true;
    }

    /** Comes out over a wall by its post and goes over it with its hands. */
    public boolean goTend()
    {
        if (home == null || phase() != Phase.STONE)
            return false;
        int along = random.nextInt(25) - 12;
        var seat = new HandmaidenSeat(BlockPos.containing(home.place(along, 0, -0.5)), home.face(), home.up());
        return go(seat.faced(ground, 0, 0) && seat.room(ground) >= SURE ? seat : home, Phase.TEND);
    }

    private boolean goMend(List<BlockPos> holes, Vec3 near)
    {
        if (holes.isEmpty())
            return false;
        var seat = HandmaidenSeat.beside(ground, holes, near);
        if (seat == null || !go(seat, Phase.MEND))
            return false;
        work = holes.getFirst();
        return true;
    }

    /** Comes out by somebody as if to mend, whether there is anything to mend or not. */
    public boolean mendBy(Vec3 feet)
    {
        var seat = HandmaidenSeat.near(ground, feet, SEAT_FAR);
        if (seat == null)
            return false;
        leaveStain();
        letGo();
        work = null;
        setPhase(Phase.STONE);
        return go(seat, Phase.MEND);
    }

    private void go(ServerLevel level)
    {
        if (phaseTicks < travel)
            return;
        if (phaseTicks == travel)
        {
            // Whoever it goes for has moved on meanwhile
            if (next == Phase.REACH)
            {
                var foe = getTarget();
                var seat = foe == null ? null : HandmaidenSeat.near(ground, foe.position(), SEAT_FAR);
                if (seat == null || salted(seat))
                {
                    setPhase(Phase.STONE);
                    pause = THINK_TICKS;
                    return;
                }
                sit(seat);
            }
            var seat = seat();
            for (int hand = 0; hand < HANDS; hand++)
                rests[hand] = HandmaidenArms.rest(ground, seat, hand);
            float wide = seat.room(ground) >= HandmaidenSeat.ROOM ? STAIN : TIGHT_STAIN;
            stain = WraithStain.onFace(level, seat.middle(), seat.face(), wide, wide, STAIN_TICKS, STAIN_LINGERS);
            sound(VoidHeartSounds.HANDMAIDEN_STAIN, seat.middle(), 2);
        }
        if (phaseTicks < travel + STAIN_TICKS)
            return;
        taken = gripped = 0;
        slap = SLAP_EVERY / 2;
        slapping = -1;
        setPhase(next);
        sound(VoidHeartSounds.HANDMAIDEN_COME, seat().middle(), 2);
    }

    /** Draws back into the stone, letting go of whatever it had. */
    public void sink()
    {
        letGo();
        leaveStain();
        if (phase() == Phase.GO)
        {
            setPhase(Phase.STONE);
            return;
        }
        if (inStone() || phase() == Phase.SINK)
            return;
        sound(VoidHeartSounds.HANDMAIDEN_SINK, seat().middle(), 2);
        pause = isCalm() ? PAUSE_TICKS : owes ? BRIEF_TICKS : PAUSE_TICKS;
        setPhase(Phase.SINK);
    }

    private void leaveStain()
    {
        if (stain != null)
            stain.dryUp();
        stain = null;
    }

    // At its office

    /** Goes over the stone with its hands, slowly, each at its own round. */
    private void tend()
    {
        for (int hand = 0; hand < HANDS; hand++)
        {
            double turn = phaseTicks * 0.05 * HandmaidenArms.side(hand) + hand * 1.3;
            hands[hand] = HandmaidenArms.toward(hands[hand], rests[hand].add(Math.cos(turn) * 1.1, Math.sin(turn) * 1.1, 0), CALM_SPEED);
        }
        if (phaseTicks % 40 == 20)
            sound(sounds().ambient(), seat().middle(), 1.5F);
        if (phaseTicks >= TEND_TICKS || watched() != null)
            sink();
    }

    /** Holds its hands out for a shard, following whoever bears it. */
    private void watch()
    {
        var bearer = watched();
        var seat = seat();
        if (bearer == null || seat.middle().distanceTo(bearer.position()) > WATCH_RANGE + 4)
        {
            sink();
            return;
        }
        var way = seat.local(bearer.position().add(0, bearer.getBbHeight() / 2, 0));
        double far = Math.min(way.length() * 0.6, REACH * 0.6);
        var toward = way.normalize().scale(far);
        for (int hand = 0; hand < HANDS; hand++)
        {
            double breath = Math.sin(phaseTicks * 0.06 + hand) * 0.25;
            var out = toward.add(HandmaidenArms.side(hand) * (1.6 + HandmaidenArms.row(hand) * 0.9), (1 - HandmaidenArms.row(hand)) * 1.5 + breath, HandmaidenArms.row(hand) * 0.5);
            hands[hand] = HandmaidenArms.toward(hands[hand], new Vec3(out.x, out.y, Math.max(0.8, out.z)), CALM_SPEED);
        }
    }

    // At a digger

    private Vec3 middle(LivingEntity foe)
    {
        return foe.position().add(0, foe.getBbHeight() / 2, 0);
    }

    private void reach(ServerLevel level)
    {
        var foe = getTarget();
        if (foe == null)
        {
            sink();
            return;
        }
        var seat = seat();
        if (phaseTicks <= SET_TICKS)
            spot = middle(foe).add(drift.scale(FORESIGHT));
        var at = seat.local(spot);
        // Never further than its arms go
        if (at.length() > REACH)
            at = at.normalize().scale(REACH);
        for (int hand = 0; hand < HANDS; hand++)
        {
            double turn = hand * Math.PI / 3 + 0.4;
            var ring = new Vec3(Math.cos(turn), Math.sin(turn), 0);
            if (phaseTicks < DRAW_TICKS)
                hands[hand] = HandmaidenArms.toward(hands[hand], rests[hand], BUSY_SPEED);
            else if (phaseTicks < SET_TICKS)
                hands[hand] = HandmaidenArms.toward(hands[hand], at.scale(0.3).add(ring.scale(2.6)).add(0, 0, 0.6), BUSY_SPEED);
            else if (phaseTicks <= LAND_TICKS)
                hands[hand] = hands[hand].lerp(at.add(ring.scale(phaseTicks == LAND_TICKS ? 0.9 : RING)), 1.0 / (LAND_TICKS - phaseTicks + 1));
        }
        if (phaseTicks == SET_TICKS)
        {
            sound(VoidHeartSounds.HANDMAIDEN_REACH, seat.middle(), 3);
            double floor = ground.groundNear(spot.x, foe.getY(), spot.z, 3);
            if (!Double.isNaN(floor))
                WraithStain.under(level, new Vec3(spot.x, floor, spot.z), (float) CLOSE_WIDE, LAND_TICKS - SET_TICKS, 2);
        }
        if (phaseTicks == LAND_TICKS)
        {
            owes = true;
            var closed = seat.place(at);
            var caught = level.getEntitiesOfClass(Player.class, AABB.ofSize(closed, CLOSE_WIDE * 2, CLOSE_HIGH * 2, CLOSE_WIDE * 2), this::isFoe).stream()
                    .filter(player -> HandmaidenArms.closes(closed, middle(player)) && !HandmaidenHold.isHeld(HandmaidenHold.taken(player))).min(Comparator.comparingDouble(player -> middle(player).distanceTo(closed))).orElse(null);
            if (caught == null || saltNear(level, caught.position(), 1))
            {
                sound(VoidHeartSounds.HANDMAIDEN_MISS, closed, 2);
                return;
            }
            var held = HandmaidenHold.taken(caught);
            entityData.set(DATA_HELD, held.getId());
            HandmaidenHold.hold(held, this);
            gripped = 0;
            sound(VoidHeartSounds.HANDMAIDEN_SEIZE, closed, 2);
            setPhase(Phase.HOLD);
        }
        else if (phaseTicks >= LAND_TICKS + MISS_TICKS)
            sink();
    }

    private void hold(ServerLevel level)
    {
        var held = held();
        if (held == null || !isFoe(held) || held instanceof KernacianScorpion scorpion && !scorpion.isVehicle() || held.position().distanceTo(grip()) > SLIP)
        {
            sink();
            return;
        }
        var at = seat().local(middle(held));
        double wide = held.getBbWidth() / 2, high = held.getBbHeight() / 2;
        for (int hand = 0; hand < HANDS; hand++)
        {
            int side = HandmaidenArms.side(hand);
            // The middle pair has them, the upper bears down over them and the lower draws the stone in
            var to = switch (HandmaidenArms.row(hand))
            {
                case 0 -> at.add(side * (wide + 1), high + 0.6, 0.7);
                case 1 -> at.add(side * (wide + 0.8), -0.1, 0.3);
                default -> rests[hand].scale(1 - 0.4 * phaseTicks / HOLD_TICKS);
            };
            hands[hand] = HandmaidenArms.toward(hands[hand], to, HOME_SPEED);
        }
        if (phaseTicks % PRESS_TICKS == 0)
        {
            boolean last = phaseTicks >= HOLD_TICKS;
            sound(last ? VoidHeartSounds.HANDMAIDEN_CRUSH : VoidHeartSounds.HANDMAIDEN_PRESS, middle(held), 1.5F);
            level.sendParticles(ParticleTypes.SQUID_INK, held.getX(), held.getY(0.5), held.getZ(), 10, 0.4, 0.5, 0.4, 0.02);
            // The wall closes round them as they are pressed to it
            for (var hole : holes(held.position(), REACH))
            {
                if (KnittingWalls.close(level, hole))
                    break;
            }
            strike(level, held, PRESS_DAMAGE);
        }
        if (phase() == Phase.HOLD && phaseTicks >= HOLD_TICKS)
        {
            strike(level, held, CRUSH_DAMAGE);
            if (phase() == Phase.HOLD)
                sink();
            fling(held);
        }
    }

    private void letGo()
    {
        var held = held();
        if (held != null)
            HandmaidenHold.release(held, this);
        entityData.set(DATA_HELD, -1);
    }

    private void fling(LivingEntity foe)
    {
        var way = seat().out().scale(0.7).add(0, 0.25, 0);
        foe.setDeltaMovement(way);
        if (foe instanceof ServerPlayer player)
            player.syncVelocity = true;
        foe.needsSync = true;
    }

    // At its mending

    private void mend(ServerLevel level)
    {
        var seat = seat();
        var foe = getTarget();
        if (phaseTicks >= KNIT_FROM && phaseTicks % KNIT_EVERY == 0)
            knit(level, seat);
        var at = work == null ? new Vec3(0, seat.isWall() ? -1 : -4, 0.4) : seat.local(Vec3.atCenterOf(work)).multiply(1, 1, 0).add(0, 0, 0.5);
        for (int hand = 0; hand < HANDS; hand++)
        {
            int side = HandmaidenArms.side(hand), row = HandmaidenArms.row(hand);
            var to = rests[hand];
            if (row < 2 && phaseTicks > BARE_FROM)
            {
                // Two pairs at the hole's four corners, drawing the stone across it
                double draw = Math.sin(phaseTicks * 0.35 + row * 1.6) * 0.45;
                to = at.add(side * (1.7 + draw), row == 0 ? 1.4 : -1.2, 0.25 + Math.abs(draw));
            }
            if (hand == slapping)
                continue;
            hands[hand] = HandmaidenArms.toward(hands[hand], to, BUSY_SPEED);
        }
        slap(level, seat, foe);
        boolean enough = taken >= RECOIL;
        boolean done = phaseTicks >= MEND_MOST || phaseTicks >= MEND_LEAST && holes(seat.middle(), REACH).isEmpty();
        // Salt round its stain, or a sting in it, holds it out of the stone a while
        if ((enough || done) && !(phaseTicks < MEND_MOST + PINNED_TICKS && (salted(seat) || isPinned())))
        {
            if (enough)
                sound(VoidHeartSounds.HANDMAIDEN_RECOIL, seat.middle(), 3);
            sink();
        }
    }

    /** Shuts the hole it is at, or a few of many, and turns to the next. */
    private void knit(ServerLevel level, HandmaidenSeat seat)
    {
        var open = new ArrayList<>(holes(seat.middle(), REACH));
        // The deepest first, so whoever is in there is brought out and not walled in
        open.sort(Comparator.comparingDouble(hole -> seat.local(Vec3.atCenterOf(hole)).z));
        int left = 1 + open.size() / 8;
        for (var hole : open)
        {
            if (left > 0 && KnittingWalls.close(level, hole))
            {
                left--;
                work = hole;
            }
        }
        if (work != null)
            sound(VoidHeartSounds.HANDMAIDEN_KNIT, Vec3.atCenterOf(work), 1.5F);
    }

    /** Turns a hand from its work on whoever stands near it. */
    private void slap(ServerLevel level, HandmaidenSeat seat, @Nullable LivingEntity foe)
    {
        if (slapping < 0)
        {
            if (foe == null || phaseTicks < KNIT_FROM || --slap > 0 || middle(foe).distanceTo(seat.middle()) > SLAP_RANGE || saltNear(level, foe.position(), 1))
                return;
            slapSpot = middle(foe).add(drift.scale(FORESIGHT));
            slapping = seat.local(slapSpot).x < 0 ? 4 : 5;
            slap = 0;
            double floor = ground.groundNear(slapSpot.x, foe.getY(), slapSpot.z, 3);
            if (!Double.isNaN(floor))
                WraithStain.under(level, new Vec3(slapSpot.x, floor, slapSpot.z), (float) SLAP_WIDE, SLAP_RAISE, 2);
            sound(VoidHeartSounds.HANDMAIDEN_RAISE, seat.place(hands[slapping]), 2);
            return;
        }
        slap++;
        var on = seat.local(slapSpot);
        var over = seat.local(slapSpot.add(0, 4.5, 0));
        if (slap < SLAP_RAISE - 3)
            hands[slapping] = HandmaidenArms.toward(hands[slapping], over, BUSY_SPEED);
        else if (slap <= SLAP_RAISE)
            hands[slapping] = hands[slapping].lerp(on, 1.0 / (SLAP_RAISE - slap + 1));
        if (slap == SLAP_RAISE)
        {
            sound(VoidHeartSounds.HANDMAIDEN_SLAP, slapSpot, 2);
            level.sendParticles(ParticleTypes.SQUID_INK, slapSpot.x, slapSpot.y - 0.6, slapSpot.z, 24, 1, 0.2, 1, 0.08);
            for (var struck : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(slapSpot, SLAP_WIDE * 2, CLOSE_HIGH * 2, SLAP_WIDE * 2), this::isFoe))
            {
                if (Math.hypot(struck.getX() - slapSpot.x, struck.getZ() - slapSpot.z) <= SLAP_WIDE && strike(level, struck, SLAP_DAMAGE))
                    fling(struck);
            }
        }
        if (slap >= SLAP_TICKS)
        {
            slapping = -1;
            slap = SLAP_EVERY;
        }
    }

    /** Its hands, where they are to be struck. */
    private void limbs(ServerLevel level)
    {
        var seat = seat();
        for (int hand = 0; hand < HANDS; hand++)
        {
            var at = seat.place(hands[hand]).subtract(0, HAND / 2, 0);
            var part = part(hand);
            if (part == null)
                parts[hand] = part = makePart(level, hand, HAND, HAND, at);
            part.setPos(at);
        }
    }

    // Blows

    @Override
    protected boolean hurtPart(ServerLevel level, DamageSource source, float damage, int hand)
    {
        var at = seat().place(hands[hand]);
        var phase = phase();
        if (phase == Phase.MEND && bared >= BARED_ENOUGH)
            return hurtServer(level, source, damage * HAND_SHARE);
        if (source.getEntity() instanceof Player by && isFoe(by))
            provoke(by);
        level.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y, at.z, 8, 0.5, 0.5, 0.5, 0.06);
        sound(VoidHeartSounds.HANDMAIDEN_HAND, at, 1.5F);
        if (phase == Phase.HOLD)
        {
            gripped += damage;
            if (gripped >= GRIP)
            {
                sound(VoidHeartSounds.HANDMAIDEN_RELEASE, at, 3);
                sink();
            }
        }
        else if (phase == Phase.REACH && phaseTicks < LAND_TICKS && damage >= FLINCH)
        {
            owes = true;
            sink();
        }
        return true;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && (phase() != Phase.MEND || bared < BARED_ENOUGH))
            return false;
        var target = getTarget();
        float whole = getHealth();
        boolean hurt = super.hurtServer(level, source, damage);
        setTarget(target);
        if (!hurt || !isAlive())
            return hurt;
        taken += whole - getHealth();
        if (source.getEntity() instanceof Player by && isFoe(by) && (target == null || by == target))
            provoke(by);
        return hurt;
    }

    @Override
    public boolean isPickable()
    {
        return super.isPickable() && phase() == Phase.MEND && bared >= BARED_ENOUGH;
    }

    @Override
    protected boolean limbsOut()
    {
        return isAlive() && !inStone();
    }

    @Override
    public void die(DamageSource source)
    {
        super.die(source);
        letGo();
    }

    /** Slain, its hands slide down the wall as it runs to ink. */
    @Override
    protected void tickDeath()
    {
        deathTime++;
        if (level() instanceof ServerLevel level)
        {
            for (int hand = 0; hand < HANDS; hand++)
            {
                var limp = hands[hand].add(0, seat().isWall() ? -0.07 : 0, seat().isWall() ? 0 : -0.05);
                hands[hand] = new Vec3(limp.x, limp.y, Math.max(0.35, limp.z - 0.05));
            }
            limbs(level);
            if (deathTime % 3 == 0)
            {
                var at = seat().place(0, 0, 2);
                level.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y, at.z, 10, 1.5, 1.5, 1.5, 0.02);
            }
            if (deathTime == DEATH_TICKS)
                leaveStain();
        }
        if (deathTime >= DEATH_TICKS && !level().isClientSide() && !isRemoved())
            remove(RemovalReason.KILLED);
    }

    @Override
    protected float getSoundVolume()
    {
        return 3;
    }

    /** In the stone it makes no noise of its own. */
    @Override
    public void playAmbientSound()
    {
        if (!inStone())
            super.playAmbientSound();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        if (home == null)
            return;
        output.store("Home", BlockPos.CODEC, home.block());
        output.store("HomeFace", Direction.CODEC, home.face());
        output.store("HomeUp", Direction.CODEC, home.up());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        var block = input.read("Home", BlockPos.CODEC).orElse(null);
        // Whatever it was at it has left off, and is in the stone at its post
        if (block != null)
            standIn(new HandmaidenSeat(block, input.read("HomeFace", Direction.CODEC).orElse(Direction.SOUTH), input.read("HomeUp", Direction.CODEC).orElse(Direction.UP)));
    }
}
