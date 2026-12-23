package net.voxelindustry.voidheart.common.content.palatine.keeper;

import net.minecraft.core.Direction;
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
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.WraithStain;
import net.voxelindustry.voidheart.common.content.palatine.mask.KeeperMask;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;

import static net.voxelindustry.voidheart.common.content.palatine.keeper.NightjarBalance.*;

/**
 * An attendant of the palatine halls that keeps their air: it hangs under a vault wrapped in its wings, three to a roost, and minds nobody on foot. Whoever
 * flies, by any means, wakes one, and more of the roost the longer they stay up. It lines up before them, hangs there with its mouth open, then goes
 * through them as ink, taking a third of their lift; with the last third gone they fall. Once they are down it goes back to its roost. Struck from the
 * ground it only draws back into the vault a while.
 * <p>
 * Its body is its own box; its head and wings are {@link KeeperPart}s.
 */
public class Nightjar extends PalatineKeeper
{
    public enum Phase
    {
        ROOST, WATCH, STIR, STALK, POISE, PASS, WHEEL, HOME, FOLD, SINK, AWAY, RISE;

        private static final Phase[] VALUES = values();
    }

    public static final int HEAD = 0, LEFT_WING = 1, RIGHT_WING = 2;
    private static final int PARTS = 3;
    public static final int DEATH_TICKS = 50;

    private static final EntityDataAccessor<Byte> DATA_PHASE = SynchedEntityData.defineId(Nightjar.class, EntityDataSerializers.BYTE);

    /** How much of it is left as it goes through somebody, and how quickly it runs to ink and back. */
    private static final float  INK = 0.6F;
    private static final float  INK_TICKS = 6;
    private static final int    THINK_TICKS = 5;
    private static final int    VAULT_REACH = 64;
    private static final double ALONE_HEIGHT = 16;
    // Lining up: how near its place it must be, how long until it makes do, and how often it looks for a better one
    private static final double LINED_UP = 5;
    private static final int    STALK_MOST = 140, LOOK_AGAIN = 25;
    private static final double SETTLES = 3;
    private static final double FLAP_VOLUME = 2;
    private static final int    SALT_REACH = 3;
    private static final float  STAIN = 2.6F;

    private final KeeperGround ground;
    private final @Nullable KeeperPart[] parts = new KeeperPart[PARTS];

    /** Where it hangs, and the way its back is turned there. */
    private @Nullable Vec3 roost;
    private float roostYaw;
    private Vec3 motion = Vec3.ZERO;
    private Vec3 heading = new Vec3(1, 0, 0);
    private Vec3 lineUp = Vec3.ZERO;
    private Vec3 before = Vec3.ZERO, drift = Vec3.ZERO;
    private double passLeft;
    private int phaseTicks;
    private final Set<Entity> passed = new HashSet<>();

    /** Client only: when it last changed phase, by its own tick count. */
    public int phaseChangedTick = -1000;
    private float folded = 1, lastFolded = 1, gape, lastGape, raised, lastRaised, bank, lastBank, flap, lastFlap, beat, lastBeat, ink, lastInk;

    public Nightjar(EntityType<? extends Nightjar> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
        xpReward = EXPERIENCE;
        ground = new KeeperGround(level);
        // Vanilla's levels its gaze every tick, and so the whole of it
        lookControl = new LookControl(this)
        {
            @Override
            public void tick()
            {
            }
        };
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, PASS_DAMAGE, 0).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, (byte) Phase.ROOST.ordinal());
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
        return VoidHeartSounds.NIGHTJAR;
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

    /** Whether it hangs from its vault, wrapped in its wings. */
    public boolean hangs()
    {
        return switch (phase())
        {
            case ROOST, WATCH, SINK, AWAY, RISE -> true;
            default -> false;
        };
    }

    @Override
    public boolean isCalm()
    {
        return hangs() || phase() == Phase.HOME || phase() == Phase.FOLD;
    }

    private boolean isAway()
    {
        return phase() == Phase.SINK || phase() == Phase.AWAY || phase() == Phase.RISE;
    }

    /** Where it hangs. */
    public @Nullable Vec3 roost()
    {
        return roost;
    }

    public Vec3 middle()
    {
        return position().add(0, BODY / 2, 0);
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
            case AWAY -> 0;
            case RISE -> Mth.clamp(since / RISE_TICKS, 0, 1);
            default -> 1 - (1 - INK) * Mth.lerp(partialTicks, lastInk, ink);
        };
    }

    @Override
    public Vec3 heart(float partialTicks)
    {
        return getPosition(partialTicks).add(0, BODY / 2, 0);
    }

    // As it is drawn, client only

    /** How far its wings are wrapped round it, 0 open to 1. */
    public float folded(float partialTicks)
    {
        return Mth.lerp(partialTicks, lastFolded, folded);
    }

    /** How far its mouth is open under its mask, 0 shut to 1. */
    public float gape(float partialTicks)
    {
        return Mth.lerp(partialTicks, lastGape, gape);
    }

    /** How far its wings are raised, as it hangs poised. */
    public float raised(float partialTicks)
    {
        return Mth.lerp(partialTicks, lastRaised, raised);
    }

    /** How far it leans into a turn, in degrees. */
    public float bank(float partialTicks)
    {
        return Mth.lerp(partialTicks, lastBank, bank);
    }

    /** How far through its wings' beats it is. */
    public float flap(float partialTicks)
    {
        return Mth.lerp(partialTicks, lastFlap, flap);
    }

    /** How much its wings beat rather than lie flat, 0 to 1. */
    public float beat(float partialTicks)
    {
        return Mth.lerp(partialTicks, lastBeat, beat);
    }

    private void look()
    {
        lastFolded = folded;
        lastGape = gape;
        lastRaised = raised;
        lastBank = bank;
        lastFlap = flap;
        lastBeat = beat;
        lastInk = ink;
        var phase = phase();
        boolean wraps = hangs() || phase == Phase.FOLD && tickCount - phaseChangedTick > FOLD_TICKS / 3;
        // One that watches parts its wings enough to look out of them
        folded = Mth.approach(folded, wraps ? phase == Phase.WATCH ? 0.8F : 1 : 0, wraps ? 0.05F : 0.06F);
        gape = Mth.clamp(gape + (phase == Phase.POISE || phase == Phase.PASS ? 0.12F : -0.08F), 0, 1);
        raised = Mth.clamp(raised + (phase == Phase.POISE ? 0.1F : -0.2F), 0, 1);
        ink = Mth.clamp(ink + (phase == Phase.PASS ? 1 / INK_TICKS : -1 / INK_TICKS), 0, 1);
        beat = Mth.lerp(0.2F, beat, phase == Phase.PASS ? 0 : phase == Phase.POISE ? 0.35F : 1);
        float turned = Mth.wrapDegrees(getYRot() - yRotO);
        bank = Mth.lerp(0.18F, bank, Mth.clamp(turned * 7, -55, 55));
        double climb = getY() - yo;
        flap += switch (phase)
        {
            case POISE -> 0.5F;
            case PASS -> 0.02F;
            case HOME, WHEEL -> 0.14F + (float) Mth.clamp(climb * 0.2, -0.08, 0.2);
            default -> 0.26F + (float) Mth.clamp(climb * 0.2, -0.1, 0.2);
        };
        if (phase == Phase.PASS)
        {
            for (int n = 0; n < 4; n++)
            {
                double aside = (random.nextDouble() * 2 - 1) * PASS_ASIDE, yaw = Math.toRadians(getYRot());
                level().addParticle(ParticleTypes.SQUID_INK, getX() + Math.cos(yaw) * aside, getY() + BODY / 2, getZ() + Math.sin(yaw) * aside, 0, 0, 0);
            }
        }
    }

    @Override
    public void tick()
    {
        super.tick();
        yBodyRot = yHeadRot = getYRot();
        if (level().isClientSide())
            look();
    }

    /** It faces the way it flies, and nothing else turns it. */
    @Override
    protected void tickHeadTurn(float turn)
    {
    }

    @Override
    public void travel(Vec3 input)
    {
        setDeltaMovement(Vec3.ZERO);
    }

    @Override
    protected KeeperMask leaves()
    {
        return KeeperMask.NIGHTJAR;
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
        if (!isCalm())
            setPhase(Phase.HOME);
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (roost == null)
            settle();
        phaseTicks++;
        minds();
        switch (phase())
        {
            case ROOST ->
            {
                if (watched() != null)
                    setPhase(Phase.WATCH);
            }
            case WATCH ->
            {
                if (watched() == null)
                    setPhase(Phase.ROOST);
            }
            case STIR -> stir();
            case STALK -> stalk();
            case POISE -> poise();
            case PASS -> pass(level);
            case WHEEL -> wheel();
            case HOME -> home(level);
            case FOLD -> fold();
            case SINK ->
            {
                if (phaseTicks >= SINK_TICKS)
                    setPhase(Phase.AWAY);
            }
            case AWAY ->
            {
                if (phaseTicks >= AWAY_TICKS && !saltNear(level, vault(), SALT_REACH))
                {
                    setPhase(Phase.RISE);
                    stain(level, RISE_TICKS / 2);
                }
            }
            case RISE ->
            {
                if (phaseTicks >= RISE_TICKS)
                    setPhase(Phase.ROOST);
            }
        }
        limbs(level);
    }

    // Its roost

    /** Takes the vault over it for its roost, or the air where there is none. */
    private void settle()
    {
        int x = Mth.floor(getX()), z = Mth.floor(getZ());
        int vault = NightjarRoost.vaultOver(ground, x, Mth.floor(getY() + 0.5), z, VAULT_REACH);
        roost = new Vec3(x + 0.5, vault == Integer.MIN_VALUE ? getY() + ALONE_HEIGHT : vault - HANG, z + 0.5);
        roostYaw = getYRot();
        if (position().distanceTo(roost) < 1.5)
        {
            setPos(roost);
            hang();
        }
        else
            setPhase(Phase.HOME);
    }

    private void hang()
    {
        setRot(roostYaw, 90);
        motion = Vec3.ZERO;
    }

    private Vec3 vault()
    {
        return roost == null ? position() : roost.add(0, HANG, 0);
    }

    private void stain(ServerLevel level, int ticks)
    {
        var vault = vault();
        if (ground.solid(Mth.floor(vault.x), Mth.floor(vault.y + 0.5), Mth.floor(vault.z)))
            WraithStain.onFace(level, vault, Direction.DOWN, STAIN, STAIN, ticks, ticks);
        sound(VoidHeartSounds.NIGHTJAR_SINK, vault, 2);
    }

    /** Draws back into its vault, if it hangs there. */
    public boolean drawBack()
    {
        if (phase() != Phase.ROOST && phase() != Phase.WATCH || !(level() instanceof ServerLevel level) || saltNear(level, vault(), SALT_REACH))
            return false;
        setPhase(Phase.SINK);
        stain(level, SINK_TICKS);
        return true;
    }

    // Whom it minds

    private void minds()
    {
        if ((tickCount + getId()) % THINK_TICKS != 0)
            return;
        var target = getTarget();
        if (target != null)
        {
            if (!(target instanceof Player player) || !isFoe(player) || FlightWatch.aloft(player) == 0 || !inReach(player))
                calmDown();
            return;
        }
        if (isAway() || !isCalm())
            return;
        level().players().stream().filter(player -> isFoe(player) && feels(player) && FlightWatch.aloft(player) >= NOTICE_TICKS + hunters(player) * JOIN_TICKS)
                .min(Comparator.comparingDouble(this::distanceToSqr)).ifPresent(player ->
                {
                    if (hunters(player) < ROOST)
                        setOn(player);
                });
    }

    private boolean feels(Player player)
    {
        return Math.hypot(player.getX() - getX(), player.getZ() - getZ()) < FEEL_RANGE && Math.abs(player.getY() - getY()) < FEEL_HEIGHT;
    }

    private boolean inReach(Player player)
    {
        return roost == null || Math.hypot(player.getX() - roost.x, player.getZ() - roost.z) < LEASH;
    }

    /** How many are after somebody already. */
    private int hunters(Player player)
    {
        return level().getEntitiesOfClass(Nightjar.class, player.getBoundingBox().inflate(LEASH), jar -> jar != this && jar.isAlive() && jar.getTarget() == player).size();
    }

    /** Sets it on somebody, as if they flew. It still lets go of them once they are down. */
    public void setOn(Player foe)
    {
        if (isAway() || !isFoe(foe) || !isCalm())
            return;
        setTarget(foe);
        drift = Vec3.ZERO;
        before = foe.position();
        boolean hung = hangs();
        setPhase(hung ? Phase.STIR : Phase.STALK);
        lineUp = Vec3.ZERO;
        sound(VoidHeartSounds.NIGHTJAR_STIR, middle(), 4);
    }

    // Its flight

    /** Turns its motion toward a place, as fast as {@code speed} and no faster than it takes to stop there. */
    private void fly(Vec3 to, double speed, Vec3 along)
    {
        var way = to.subtract(position());
        double far = way.length();
        var wanted = far < 1e-6 ? along : way.scale(Math.min(speed, far * 0.25) / far).add(along);
        var change = wanted.subtract(motion);
        double much = change.length();
        motion = much <= TURN ? wanted : motion.add(change.scale(TURN / much));
        go();
        if (motion.length() > 0.2)
            face(motion, 9);
    }

    private void go()
    {
        setPos(position().add(motion));
    }

    /** Turns toward the way something lies, so many degrees at most. */
    private void face(Vec3 way, float most)
    {
        if (way.lengthSqr() < 1e-6)
            return;
        float pitch = (float) Math.toDegrees(-Math.atan2(way.y, way.horizontalDistance()));
        float yaw = way.horizontalDistance() < 0.05 ? getYRot() : (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        setRot(Mth.approachDegrees(getYRot(), yaw, most), Mth.approachDegrees(getXRot(), pitch, most * 0.7F));
    }

    /** Where its foe is and is heading, by where they were. */
    private @Nullable Vec3 foe()
    {
        var target = getTarget();
        if (target == null)
            return null;
        var at = target.position();
        var moved = at.subtract(before);
        before = at;
        // Someone taken elsewhere at once isn't flying there
        drift = moved.length() > 6 ? Vec3.ZERO : drift.lerp(moved, 0.3);
        return at.add(0, target.getBbHeight() / 2, 0);
    }

    private void stir()
    {
        foe();
        // It lets go of the vault halfway and drops from it head first
        if (phaseTicks > STIR_TICKS * 0.6)
        {
            motion = motion.add(0, -0.12, 0);
            go();
        }
        if (phaseTicks >= STIR_TICKS)
            setPhase(Phase.STALK);
    }

    private void stalk()
    {
        var foe = foe();
        if (foe == null)
        {
            calmDown();
            return;
        }
        if (lineUp == Vec3.ZERO || phaseTicks % LOOK_AGAIN == 0)
            lineUp = NightjarStoop.lineUp(ground, foe, drift, middle());
        var place = foe.add(lineUp).subtract(0, BODY / 2, 0);
        double behind = place.distanceTo(position());
        if (phaseTicks % 14 == 0)
            sound(sounds().step(), middle(), (float) FLAP_VOLUME);
        boolean near = behind < LINED_UP || phaseTicks > STALK_MOST && middle().distanceTo(foe) < LEAD * 1.5;
        if (near)
        {
            setPhase(Phase.POISE);
            sound(VoidHeartSounds.NIGHTJAR_CRY, middle(), 5);
            return;
        }
        fly(place, Math.min(HASTE_SPEED, CRUISE_SPEED + behind * CATCH_UP), drift);
    }

    private void poise()
    {
        var foe = foe();
        if (foe == null)
        {
            calmDown();
            return;
        }
        // It keeps its place before them, so they see it whichever way they go, drawing back a little
        var place = foe.add(lineUp.scale(1 + 0.12 * phaseTicks / POISE_TICKS)).subtract(0, BODY / 2, 0);
        var way = place.subtract(position());
        motion = way.length() > HASTE_SPEED ? way.normalize().scale(HASTE_SPEED) : way;
        go();
        face(foe.subtract(middle()), 14);
        if (phaseTicks < POISE_TICKS)
            return;
        heading = NightjarStoop.heading(middle(), foe, drift);
        passLeft = middle().distanceTo(foe) + PAST;
        motion = heading.scale(PASS_SPEED);
        passed.clear();
        setPhase(Phase.PASS);
        sound(VoidHeartSounds.NIGHTJAR_PASS, middle(), 4);
    }

    private void pass(ServerLevel level)
    {
        foe();
        var from = middle();
        double gone = Math.min(PASS_SPEED, passLeft);
        for (var foe : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, from.add(heading.scale(gone + HEAD_AHEAD))).inflate(PASS_ASIDE + 1), this::isFoe))
        {
            if (!passed.contains(foe) && NightjarStoop.passes(from, heading, gone, foe.position().add(0, foe.getBbHeight() / 2, 0), foe.getBbHeight() / 2))
                through(level, foe);
        }
        motion = heading.scale(PASS_SPEED);
        go();
        face(heading, 30);
        passLeft -= gone;
        if (passLeft <= 0)
            setPhase(getTarget() == null ? Phase.HOME : Phase.WHEEL);
    }

    /** Goes through somebody. Nobody on their feet has anything it wants. */
    private void through(ServerLevel level, LivingEntity foe)
    {
        var flyer = foe instanceof Player player ? player : foe.getControllingPassenger() instanceof Player rider ? rider : null;
        if (flyer == null || !isFoe(flyer) || !FlightWatch.flies(flyer) || passed.contains(flyer))
            return;
        passed.add(foe);
        passed.add(flyer);
        StolenLift.take(flyer);
        var at = flyer.position().add(0, flyer.getBbHeight() / 2, 0);
        level.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y, at.z, 40, 0.8, 0.8, 0.8, 0.12);
        sound(StolenLift.dropped(flyer) ? VoidHeartSounds.NIGHTJAR_DROP : VoidHeartSounds.NIGHTJAR_THROUGH, at, 2);
        strike(level, flyer, PASS_DAMAGE);
    }

    /** Pulls out of a pass on a wide climbing turn, in reach a while. */
    private void wheel()
    {
        var foe = foe();
        if (foe == null)
        {
            calmDown();
            return;
        }
        var aside = new Vec3(-heading.z, 0, heading.x);
        double turn = phaseTicks * 0.045;
        var way = heading.multiply(1, 0, 1).scale(Math.cos(turn)).add(aside.scale(Math.sin(turn) * (getId() % 2 == 0 ? 1 : -1))).add(0, 0.25, 0);
        fly(position().add(way.scale(20)), WHEEL_SPEED, Vec3.ZERO);
        if (phaseTicks < WHEEL_TICKS)
            return;
        lineUp = Vec3.ZERO;
        setPhase(Phase.STALK);
    }

    private void home(ServerLevel level)
    {
        if (roost == null)
            return;
        double left = roost.distanceTo(position());
        // Salt on its vault keeps it off, going round under it
        if (left < 24 && saltNear(level, vault(), SALT_REACH))
        {
            double turn = tickCount * 0.04;
            fly(roost.add(Math.cos(turn) * 12, -6, Math.sin(turn) * 12), HOME_SPEED, Vec3.ZERO);
            return;
        }
        fly(roost.add(0, left < 12 ? -2 : -6, 0), HOME_SPEED + Math.max(0, left - 40) * CATCH_UP, Vec3.ZERO);
        if (left < SETTLES + 1)
            setPhase(Phase.FOLD);
    }

    private void fold()
    {
        if (roost == null)
            return;
        motion = roost.subtract(position()).scale(0.15);
        go();
        setRot(Mth.approachDegrees(getYRot(), roostYaw, 8), Mth.approachDegrees(getXRot(), 90, 5));
        if (phaseTicks < FOLD_TICKS)
            return;
        setPos(roost);
        hang();
        setPhase(Phase.ROOST);
    }

    /** Its head and its wings, where they are to be struck. */
    private void limbs(ServerLevel level)
    {
        var ahead = Vec3.directionFromRotation(getXRot(), getYRot());
        double yaw = Math.toRadians(getYRot());
        var aside = new Vec3(Math.cos(yaw), 0, Math.sin(yaw)).scale(hangs() || phase() == Phase.STIR ? BODY / 2 : WING_ASIDE);
        for (int slot = 0; slot < PARTS; slot++)
        {
            var off = slot == HEAD ? ahead.scale(HEAD_AHEAD) : slot == LEFT_WING ? aside : aside.scale(-1);
            float width = slot == HEAD ? 2.4F : 4, height = slot == HEAD ? 2.4F : 2.2F;
            var at = middle().add(off).subtract(0, height / 2, 0);
            var part = part(slot);
            if (part == null)
                parts[slot] = part = makePart(level, slot, width, height, at);
            part.setPos(at);
        }
    }

    // Blows

    @Override
    protected boolean hurtPart(ServerLevel level, DamageSource source, float damage, int slot)
    {
        float share = slot != HEAD ? WING_SHARE : phase() == Phase.POISE || phase() == Phase.PASS ? MOUTH_SHARE : 1;
        return hurtServer(level, source, damage * share);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        boolean always = source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
        if (isAway() && !always)
            return false;
        var target = getTarget();
        if (hangs() && !always)
            damage *= FOLDED_SHARE;
        boolean hurt = super.hurtServer(level, source, damage);
        // Whom it is after is its own to choose, not whoever strikes it
        setTarget(target);
        if (!hurt || !isAlive())
            return hurt;
        if (phase() == Phase.POISE && damage >= FLINCH)
        {
            sound(VoidHeartSounds.NIGHTJAR_FLINCH, middle(), 3);
            level.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + BODY / 2, getZ(), 30, 1.5, 1, 1.5, 0.1);
            heading = middle().subtract(before).normalize();
            setPhase(Phase.WHEEL);
        }
        else if (hangs() && source.getEntity() instanceof Player by)
        {
            if (FlightWatch.flies(by))
                setOn(by);
            else
                drawBack();
        }
        return hurt;
    }

    @Override
    public boolean isPickable()
    {
        return super.isPickable() && !isAway();
    }

    @Override
    protected boolean limbsOut()
    {
        return isAlive() && !isAway();
    }

    /** Slain, it runs to ink as it falls. */
    @Override
    protected void tickDeath()
    {
        deathTime++;
        setPos(position().add(0, -0.02 * deathTime, 0));
        if (level() instanceof ServerLevel level && deathTime % 3 == 0)
            level.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + BODY / 2, getZ(), 10, 3, 0.8, 3, 0.02);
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
        output.storeNullable("Roost", Vec3.CODEC, roost);
        output.putFloat("RoostYaw", roostYaw);
        output.putBoolean("Hangs", hangs());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        roost = input.read("Roost", Vec3.CODEC).orElse(null);
        roostYaw = input.getFloatOr("RoostYaw", 0);
        // Whatever it was at in the air it has let go of, and goes home from
        if (roost != null)
            setPhase(input.getBooleanOr("Hangs", true) ? Phase.ROOST : Phase.HOME);
    }
}
