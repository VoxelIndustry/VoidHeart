package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Set;

/**
 * A one-eyed moth of petals an overgrowth sends after a creature of a kind it lacks. Its wings take that creature's hide as it comes up to it; it circles
 * its head shedding dust until its eyes fall shut, then leads it to a pod. A blow has it drop whatever it was about and go home. Never saved: one gone with
 * its ground has whoever followed it wake.
 */
public class Suitor extends Mob implements Enemy
{
    /** What it is about. */
    public enum Errand
    {
        /** On its way to a creature or a plant. */
        OUT,
        /** Circling a creature's head, or hung over a plant. */
        DUSTS,
        /** Ahead of a creature it leads. */
        LEADS,
        /** Over a pod until it is shut. */
        TUCKS,
        HOME
    }

    private static final EntityDataAccessor<Integer> DATA_ERRAND = SynchedEntityData.defineId(Suitor.class, EntityDataSerializers.INT);
    /** The kind it goes after, a plant's after a mark, or nothing before it takes that one's looks. */
    private static final EntityDataAccessor<String>  DATA_COAT   = SynchedEntityData.defineId(Suitor.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_FEEDS  = SynchedEntityData.defineId(Suitor.class, EntityDataSerializers.INT);
    /** What it dusts, by its id, or -1. */
    private static final EntityDataAccessor<Integer> DATA_CATCH  = SynchedEntityData.defineId(Suitor.class, EntityDataSerializers.INT);
    private static final String PLANT = "+";

    /** How long its wings take over their looks, and it over coming out of its flower or going back in, in ticks. */
    public static final int COATS = 40, COMES = 20;

    /** How fast it flies out, home and struck, and how quickly it turns that way, in blocks a tick. */
    private static final double FLIES = 0.36, FLEES = 0.55, TURNS = 0.14;
    /** How high it flies over whatever is ahead of it, how far ahead it looks, and from how near it comes down, in blocks. */
    private static final double OVER = 4, NEARS = 9;
    private static final int[]  LOOKS_AHEAD = { 0, 4, 8, 13 };
    /** From how near it takes its catch's looks, in blocks. */
    private static final double SHOWS = 14;
    /** How wide it circles a head, over the creature's own width, and how fast, in radians a tick. */
    private static final double CIRCLES = 0.9, ROUND = 0.16;
    /** How far ahead of its catch it keeps, how far behind that may fall before it waits, and how high it flies over its eyes. */
    private static final double KEEPS_AHEAD = 3.2, WAITS = 6.5, OVER_EYES = 0.9;
    /** From how far off a bed its pod opens, and from how near its catch lies down in it. */
    private static final double OPENS = 9, LIES = 1.1;
    /** How high it goes through a door, how often it looks for another way round to a creature it has lost sight of, in ticks, and from how near. */
    private static final double THROUGH = 0.55, OUT_OF_SIGHT = 12;
    private static final int    LOOKS_ROUND = 30;
    /** How far under it a floor is looked for, in blocks. */
    private static final int    FOOTING = 6;
    /** How long it takes over coming to a creature and over a catch that gets no nearer before it gives up, in ticks. */
    private static final int    TRIES = 1200, GIVES_UP = 500;
    /** From how near it stops to look at somebody, for how long, and how long it then doesn't, in blocks and ticks. */
    private static final double REGARDS = 9;
    private static final int    HANGS = 45, REGARDS_AGAIN = 400;
    private static final int    FLEES_FOR = 80, FLUTTERS_EVERY = 26;

    // What it is about, on the server alone
    private BlockPos home = BlockPos.ZERO;
    private KindTally.@Nullable Kind after;
    private @Nullable Mob  creature;
    private @Nullable BlockPos plant, bed;
    private @Nullable SleeperPod pod;
    private final ArrayDeque<Vec3> way = new ArrayDeque<>();
    private int     about, held, hangs, regards = 60, flees;
    private double  nearest;
    private boolean pollen;
    private @Nullable Vec3 faces;

    // Of its look, on clients alone
    private @Nullable WingBeat beat;
    private int      coated;
    private String   told = "";
    private KindTally.@Nullable Petal coat;
    private float    tilt, tiltBefore;
    private Vec3     trails = Vec3.ZERO, trailsBefore = Vec3.ZERO;

    public Suitor(EntityType<? extends Suitor> type, Level level)
    {
        super(type, level);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, SuitorRules.HEALTH).add(Attributes.FOLLOW_RANGE, 32);
    }

    private static Suitor out(ServerLevel level, OvergrowthState.Overgrowth overgrowth, KindTally.Kind after)
    {
        var suitor = new Suitor(InvasionContent.SUITOR, level);
        suitor.home = overgrowth.spot;
        suitor.after = after;
        int feeds = 0;
        for (int i = 0; i < 3; i++)
            feeds |= (Allele.of(Locus.FEED).indexOf(overgrowth.strains.get(Math.min(i, overgrowth.strains.size() - 1)).expressed(Locus.FEED)) & 0xFF) << i * 8;
        suitor.entityData.set(DATA_FEEDS, feeds);
        var flower = overgrowth.flower();
        float yaw = flower == null ? 0 : ((Entity) flower).getYRot();
        var from = flower != null ? flower.headAt() : Vec3.atBottomCenterOf(overgrowth.spot).add(0, 5, 0);
        var ahead = Vec3.directionFromRotation(0, yaw);
        suitor.snapTo(from.add(ahead.scale(0.6)), yaw, 0);
        suitor.setDeltaMovement(ahead.scale(0.25).add(0, 0.05, 0));
        level.addFreshEntity(suitor);
        suitor.sound(VoidHeartSounds.SUITOR_FLUTTERS, 0.8F);
        return suitor;
    }

    /** @param way how to come to it from the open, outermost first */
    static Suitor after(ServerLevel level, OvergrowthState.Overgrowth overgrowth, Mob creature, List<Vec3> way)
    {
        var suitor = out(level, overgrowth, Sleepwalkers.kind(creature));
        suitor.creature = creature;
        suitor.way.addAll(way);
        return suitor;
    }

    static Suitor after(ServerLevel level, OvergrowthState.Overgrowth overgrowth, BlockPos plant, KindTally.Kind kind)
    {
        var suitor = out(level, overgrowth, kind);
        suitor.plant = plant;
        return suitor;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_ERRAND, 0);
        builder.define(DATA_COAT, "");
        builder.define(DATA_FEEDS, 0);
        builder.define(DATA_CATCH, -1);
    }

    public Errand errand()
    {
        return Errand.values()[Math.clamp(entityData.get(DATA_ERRAND), 0, Errand.values().length - 1)];
    }

    private void turn(Errand to)
    {
        entityData.set(DATA_ERRAND, to.ordinal());
        entityData.set(DATA_CATCH, to != Errand.HOME && to != Errand.OUT && creature != null ? creature.getId() : -1);
        about = 0;
        held = 0;
        nearest = Double.MAX_VALUE;
    }

    KindTally.@Nullable Kind after()
    {
        return after;
    }

    /** The creature it is after, or null. */
    @Nullable Mob sought()
    {
        return creature;
    }

    /** Where it leads that one, once it does. */
    @Nullable BlockPos bed()
    {
        return creature == null ? null : bed;
    }

    /** Whether it still has its creature ahead of it, or asleep behind it, on the way to a pod. */
    boolean courts()
    {
        return creature != null && errand() != Errand.HOME && errand() != Errand.TUCKS;
    }

    // What it does

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        about++;
        faces = null;
        var overgrowth = OvergrowthState.get(level).founded(home);
        if (overgrowth == null)
        {
            // Nothing left to go home to
            drop();
            wither(level);
            discard();
            return;
        }
        if (flees > 0)
            flees--;
        switch (errand())
        {
            case OUT -> goesOut(level);
            case DUSTS -> dusts(level, overgrowth);
            case LEADS -> leads(level, overgrowth);
            case TUCKS -> tucks();
            case HOME -> goesHome(level, overgrowth);
        }
        var motion = getDeltaMovement();
        if (faces != null)
            face(faces.subtract(position()));
        else if (motion.horizontalDistanceSqr() > 0.0016)
            face(motion);
        if (tickCount % FLUTTERS_EVERY == 0)
            sound(VoidHeartSounds.SUITOR_FLUTTERS, 0.45F);
    }

    private void face(Vec3 to)
    {
        float yaw = Mth.approachDegrees(getYRot(), (float) Math.toDegrees(Math.atan2(-to.x, to.z)), 14);
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    private void goesOut(ServerLevel level)
    {
        if (about > TRIES || creature != null && !Sleepwalkers.courted(creature) || plant != null && !Suitors.bears(level.getBlockState(plant)))
        {
            // Another overgrowth's may lead it by now, and isn't to lose it as this one goes in
            creature = null;
            turn(Errand.HOME);
            return;
        }
        if (about == TRIES / 2 && creature != null && Sleepwalkers.open(level, creature.blockPosition()))
            way.clear();
        if (regards(level))
            return;
        var to = creature != null ? creature.getEyePosition().add(0, OVER_EYES, 0) : Vec3.atCenterOf(plant).add(0, 0.8, 0);
        if (distanceToSqr(to) < SHOWS * SHOWS && entityData.get(DATA_COAT).isEmpty())
            entityData.set(DATA_COAT, (after.plant() ? PLANT : "") + after.id());
        // It moved on indoors since, or out again: seen through a door, but not to be flown to over its lintel
        if (way.isEmpty() && creature != null && about % LOOKS_ROUND == 0 && distanceToSqr(to) < OUT_OF_SIGHT * OUT_OF_SIGHT && (horizontalCollision || !hasLineOfSight(creature)))
        {
            var round = Sleepwalkers.way(creature, Set.of(footing(level)));
            if (round != null)
                way.addAll(round);
        }
        if (!way.isEmpty())
        {
            var next = way.peekFirst().add(0, THROUGH, 0);
            if (distanceToSqr(next) < 0.8)
                way.removeFirst();
            else if (position().multiply(1, 0, 1).distanceTo(next.multiply(1, 0, 1)) > NEARS && distanceToSqr(to) > NEARS * NEARS)
                cruise(level, next, FLIES);
            else
                fly(next, FLIES * 0.7);
            return;
        }
        if (distanceToSqr(to) < 2.2)
        {
            if (creature != null)
            {
                Sleepwalkers.dust(level, creature, this);
                sound(VoidHeartSounds.SUITOR_DUSTS, 0.9F);
            }
            turn(Errand.DUSTS);
            return;
        }
        cruise(level, to, FLIES);
    }

    /** The floor under it, which a way on foot leads to. */
    private BlockPos footing(ServerLevel level)
    {
        var at = blockPosition().mutable();
        for (int i = 0; i < FOOTING && level.getBlockState(at.below()).getCollisionShape(level, at.below()).isEmpty(); i++)
            at.move(Direction.DOWN);
        return at.immutable();
    }

    private void dusts(ServerLevel level, OvergrowthState.Overgrowth overgrowth)
    {
        if (creature != null)
        {
            if (lost())
                return;
            double round = about * ROUND + getId(), far = creature.getBbWidth() / 2 + CIRCLES;
            var head = creature.getEyePosition();
            fly(head.add(Math.cos(round) * far, 0.35 + Math.sin(about * 0.11) * 0.25, Math.sin(round) * far), FLIES * 0.8);
            faces = head;
            if (about < SuitorRules.DUSTS)
                return;
            bed = Suitors.bed(level, overgrowth, creature);
            if (bed == null)
            {
                drop();
                turn(Errand.HOME);
            }
            else
                turn(Errand.LEADS);
            return;
        }
        var over = Vec3.atCenterOf(plant).add(0, 0.75 + Math.sin(about * 0.13) * 0.1, 0);
        fly(over, 0.1);
        level.sendParticles(VoidHeart.SUITOR_DUST_PARTICLE, plant.getX() + 0.5, plant.getY() + 0.6, plant.getZ() + 0.5, 1, 0.2, 0.15, 0.2, 0);
        if (about == 1)
            sound(VoidHeartSounds.SUITOR_DUSTS, 0.9F);
        if (about >= SuitorRules.DUSTS)
        {
            // Another may have been set in its place since
            var stands = level.getBlockState(plant);
            pollen = Suitors.bears(stands) && Suitors.plant(stands).equals(after);
            turn(Errand.HOME);
        }
    }

    /** Whether its creature woke or was lost some other way, which sends it home. */
    private boolean lost()
    {
        if (creature != null && creature.isAlive() && creature.level() == level() && Sleepwalkers.holds(creature) && !Sleepwalkers.wakes(creature))
            return false;
        creature = null;
        turn(Errand.HOME);
        return true;
    }

    private void leads(ServerLevel level, OvergrowthState.Overgrowth overgrowth)
    {
        if (lost())
            return;
        var to = Vec3.atBottomCenterOf(bed);
        double far = creature.position().distanceTo(to);
        if (far < nearest - 1)
        {
            nearest = far;
            held = 0;
        }
        else if (++held > GIVES_UP)
        {
            drop();
            turn(Errand.HOME);
            return;
        }
        if (pod == null && far < OPENS)
            pod = SleeperPod.open(level, overgrowth, bed, creature);
        if (pod != null && (pod.isRemoved() || pod.phase() == SleeperPod.Phase.PARTING))
        {
            // Beaten down or cut open before it was come to
            drop();
            turn(Errand.HOME);
            return;
        }
        if (pod != null && creature.position().subtract(to).horizontalDistance() < LIES && Math.abs(creature.getY() - to.y) < 1.5)
        {
            pod.tuck(creature);
            turn(Errand.TUCKS);
            return;
        }
        Sleepwalkers.lead(creature, to);
        if (distanceTo(creature) > WAITS)
        {
            fly(creature.getEyePosition().add(0, OVER_EYES, 0), FLIES * 0.6);
            faces = creature.getEyePosition();
            return;
        }
        var path = creature.getNavigation().getPath();
        var next = path != null && !path.isDone() ? Vec3.atBottomCenterOf(path.getNodePos(Math.min(path.getNextNodeIndex() + 2, path.getNodeCount() - 1))) : to;
        var ahead = next.subtract(creature.position()).multiply(1, 0, 1);
        double on = Math.min(KEEPS_AHEAD, Math.max(far - 0.5, 0));
        var by = ahead.lengthSqr() < 0.01 ? to.subtract(creature.position()).normalize() : ahead.normalize();
        fly(new Vec3(creature.getX() + by.x * on, Math.max(creature.getEyeY(), next.y + 1) + OVER_EYES + Math.sin(tickCount * 0.12) * 0.3, creature.getZ() + by.z * on), FLIES * 0.8);
    }

    private void tucks()
    {
        if (pod == null || pod.isRemoved() || pod.phase() != SleeperPod.Phase.WAITING && pod.phase() != SleeperPod.Phase.SHUTTING)
        {
            // Its pod's from here on, or going in at its flower would wake it
            creature = null;
            pod = null;
            turn(Errand.HOME);
            return;
        }
        double round = about * 0.07 + getId();
        fly(pod.position().add(Math.cos(round) * 1.7, 2.1 + Math.sin(about * 0.09) * 0.3, Math.sin(round) * 1.7), FLIES * 0.5);
        faces = pod.position();
    }

    private void goesHome(ServerLevel level, OvergrowthState.Overgrowth overgrowth)
    {
        if (overgrowth.flower() == null || about > TRIES * 2)
        {
            discard();
            return;
        }
        if (flees == 0 && regards(level))
            return;
        var to = overgrowth.flower().headAt();
        if (distanceToSqr(to) < 1.6)
        {
            if (pollen && after != null)
                Suitors.bring(level, overgrowth, after);
            sound(VoidHeartSounds.SUITOR_FLUTTERS, 0.5F);
            discard();
            return;
        }
        cruise(level, to, flees > 0 ? FLEES : FLIES);
    }

    /** Hangs where it is as it looks at somebody come near, now and then. */
    private boolean regards(ServerLevel level)
    {
        if (hangs > 0)
        {
            hangs--;
            var by = level.getNearestPlayer(this, REGARDS * 1.6);
            if (by != null)
                faces = by.getEyePosition();
            setDeltaMovement(getDeltaMovement().scale(0.8).add(0, Math.sin(hangs * 0.3) * 0.004, 0));
            return true;
        }
        if (regards > 0)
        {
            regards--;
            return false;
        }
        var near = level.getNearestPlayer(getX(), getY(), getZ(), REGARDS, player -> !player.isSpectator());
        if (near == null || !hasLineOfSight(near))
            return false;
        hangs = HANGS;
        regards = REGARDS_AGAIN;
        return true;
    }

    /** Lets its catch go, which wakes where it stands. */
    void drop()
    {
        if (creature != null && errand() != Errand.TUCKS)
            Sleepwalkers.wake(creature);
        if (pod != null && errand() == Errand.LEADS)
            pod.part();
        creature = null;
        pod = null;
        pollen = false;
    }

    // How it flies

    private void cruise(ServerLevel level, Vec3 to, double speed)
    {
        var flat = to.subtract(position()).multiply(1, 0, 1);
        double far = flat.length();
        if (far < NEARS)
        {
            // Down onto it no steeper than it goes across, or it would come through a canopy beside it
            fly(to, speed * Mth.clamp(far / 4 + 0.35, 0.35, 1));
            return;
        }
        double over = Double.NEGATIVE_INFINITY;
        for (int ahead : LOOKS_AHEAD)
        {
            var at = BlockPos.containing(position().add(flat.scale(Math.min(ahead, far) / far)));
            if (level.isLoaded(at))
                over = Math.max(over, level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ()));
        }
        double up = over == Double.NEGATIVE_INFINITY ? getY() : over + OVER + Math.sin(tickCount * 0.06 + getId()) * 0.8;
        fly(position().add(flat.scale(6 / far)).with(Direction.Axis.Y, getY() + Mth.clamp(up - getY(), -4, 7)), speed);
    }

    private void fly(Vec3 to, double speed)
    {
        var by = to.subtract(position());
        double far = by.length();
        var wants = far < 1.0E-3 ? Vec3.ZERO : by.scale(Math.min(speed, far * 0.25) / far);
        // No two of its wingbeats carry it the same
        wants = wants.add(Math.sin(tickCount * 0.37 + getId()) * 0.012, Math.sin(tickCount * 0.53) * 0.02, Math.cos(tickCount * 0.29 + getId()) * 0.012);
        setDeltaMovement(getDeltaMovement().lerp(wants, TURNS));
    }

    /** Leaves part for it, which nothing else does: it goes round whatever else is in its way one side at a time. */
    @Override
    public void travel(Vec3 input)
    {
        if (!(level() instanceof ServerLevel level))
            return;
        var motion = getDeltaMovement();
        var box = getBoundingBox();
        double x = motion.x, y = motion.y, z = motion.z;
        if (y != 0 && !free(level, box.move(0, y, 0)))
            y = 0;
        box = box.move(0, y, 0);
        if (x != 0 && !free(level, box.move(x, 0, 0)))
            x = 0;
        box = box.move(x, 0, 0);
        if (z != 0 && !free(level, box.move(0, 0, z)))
            z = 0;
        horizontalCollision = x != motion.x || z != motion.z;
        // Up over what stops it
        setDeltaMovement(x, horizontalCollision && way.isEmpty() && y >= 0 ? Math.max(y, 0.12) : y, z);
        setPos(getX() + x, getY() + y, getZ() + z);
    }

    private static boolean free(ServerLevel level, AABB box)
    {
        for (var at : BlockPos.betweenClosed(box))
        {
            var state = level.getBlockState(at);
            if (state.isAir() || state.is(BlockTags.LEAVES))
                continue;
            for (var part : state.getCollisionShape(level, at).toAabbs())
                if (part.move(at).intersects(box))
                    return false;
        }
        return true;
    }

    // What is done to it

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        if (!super.hurtServer(level, source, amount))
            return false;
        if (source.getEntity() instanceof ServerPlayer player)
            OvergrowthTruce.get(level).breaks(player);
        drop();
        if (isAlive())
        {
            turn(Errand.HOME);
            flees = FLEES_FOR;
            hangs = 0;
            regards = REGARDS_AGAIN;
            var from = source.getSourcePosition();
            var away = from == null ? Vec3.ZERO : position().subtract(from).multiply(1, 0, 1).normalize();
            setDeltaMovement(away.scale(0.35).add(0, 0.3, 0));
        }
        return true;
    }

    /** It comes apart rather than lies there. */
    @Override
    protected void tickDeath()
    {
        if (level() instanceof ServerLevel level)
        {
            wither(level);
            remove(RemovalReason.KILLED);
        }
    }

    private void wither(ServerLevel level)
    {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PALE_OAK_LEAVES.defaultBlockState()), getX(), getY(0.6), getZ(), 14, 0.4, 0.3, 0.4, 0.04);
        level.sendParticles(VoidHeart.SUITOR_DUST_PARTICLE, getX(), getY(0.6), getZ(), 24, 0.35, 0.3, 0.35, 0.05);
    }

    @Override
    public void remove(RemovalReason reason)
    {
        if (level() instanceof ServerLevel && !isRemoved())
            drop();
        super.remove(reason);
    }

    private void sound(SoundEvent sound, float loud)
    {
        level().playSound(null, getX(), getY(), getZ(), sound, getSoundSource(), loud, 0.9F + random.nextFloat() * 0.25F);
    }

    @Override
    public SoundEvent getHurtSound(DamageSource source)
    {
        return VoidHeartSounds.SUITOR_STRUCK;
    }

    @Override
    public SoundEvent getDeathSound()
    {
        return VoidHeartSounds.SUITOR_FALLS;
    }

    // What is seen of it

    @Override
    public void tick()
    {
        super.tick();
        if (!level().isClientSide())
            return;
        var moved = position().subtract(xOld, yOld, zOld);
        // Its id, which sets its beat apart, is only given it after it is made
        if (beat == null)
            beat = new WingBeat(getId());
        beat.tick((float) Math.min(1, moved.horizontalDistance() / 0.25));
        tiltBefore = tilt;
        tilt = Mth.lerp(0.15F, tilt, (float) Math.min(1, moved.horizontalDistance() / 0.4));
        trailsBefore = trails;
        trails = trails.lerp(moved.yRot(getYRot() * Mth.DEG_TO_RAD), 0.18);
        var line = entityData.get(DATA_COAT);
        if (!line.equals(told))
        {
            told = line;
            boolean plant = line.startsWith(PLANT);
            coat = line.isEmpty() ? null : new KindTally.Petal(List.of(plant ? line.substring(PLANT.length()) : line), plant);
            // One seen for the first time with its looks on has had them a while
            coated = tickCount <= 2 ? COATS : 0;
        }
        else if (coated < COATS && coat != null)
            coated++;
        shed();
    }

    private void shed()
    {
        if (random.nextInt(3) == 0)
            level().addParticle(VoidHeart.SUITOR_DUST_PARTICLE, getRandomX(0.6), getY() + 0.2, getRandomZ(0.6), 0, 0, 0);
        if (errand() != Errand.DUSTS || !(level().getEntity(entityData.get(DATA_CATCH)) instanceof Mob on))
            return;
        for (int i = 0; i < 3; i++)
            level().addParticle(VoidHeart.SUITOR_DUST_PARTICLE, on.getRandomX(0.7), on.getEyeY() + 0.1 + random.nextFloat() * 0.7, on.getRandomZ(0.7), 0, 0, 0);
    }

    /** What its wings have taken the looks of, or null while they are pale. */
    public KindTally.@Nullable Petal coat()
    {
        return coat;
    }

    /** How far those have come along its wings, from 0 to 1. */
    public float coated(float partialTicks)
    {
        return coat == null ? 0 : coated >= COATS ? 1 : (coated + partialTicks) / COATS;
    }

    public float wings(float partialTicks)
    {
        return beat == null ? WingBeat.OPEN : beat.angle(partialTicks);
    }

    /** How fast it goes, from 0 to 1, which leans it ahead. */
    public float tilt(float partialTicks)
    {
        return Mth.lerp(partialTicks, tiltBefore, tilt);
    }

    /** How it has been moving, as it faces itself: what hangs from it lags behind that. */
    public Vec3 trails(float partialTicks)
    {
        return trailsBefore.lerp(trails, partialTicks);
    }

    /** The feed of one of the three strains its flower came of. */
    public Allele feed(int strain)
    {
        var feeds = Allele.of(Locus.FEED);
        return feeds.get(Math.min(entityData.get(DATA_FEEDS) >> strain * 8 & 0xFF, feeds.size() - 1));
    }

    // Its body

    @Override
    public boolean isPushable()
    {
        return false;
    }

    @Override
    protected void doPush(Entity other)
    {
    }

    @Override
    public boolean isAffectedByFluids()
    {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance)
    {
        return false;
    }

    @Override
    public boolean shouldBeSaved()
    {
        return false;
    }

    @Override
    public boolean canBeLeashed()
    {
        return false;
    }
}
