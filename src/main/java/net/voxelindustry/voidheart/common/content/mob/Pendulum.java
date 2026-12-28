package net.voxelindustry.voidheart.common.content.mob;

import com.mojang.serialization.Codec;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusPendulum.Well;
import net.voxelindustry.voidheart.common.world.daedalus.PendulumSwing;
import net.voxelindustry.voidheart.common.world.daedalus.PendulumSwing.Phase;
import net.voxelindustry.voidheart.common.world.daedalus.PendulumSwing.State;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

/**
 * The Stairwell's warden: a heavy bronze-and-voidstone bob with one eye, its arms folded at its sides, hung on a chain from a winch under the ceiling of an
 * atrium, over the middle of its well. It never leaves the atrium and only goes after those in it. It swings across the well in one plane and at each end
 * lashes over the walkway's rail, shoving whatever stands there, mobs too, toward the well; between strikes it winds to another walkway or turns to swing
 * across the other way, all by {@link PendulumSwing}. Its tell is the moment it hangs at the top of its back-swing, its eye turned toward the walkway it
 * will strike and its shadow falling there. Blows from a walkway only reach it while it is still at that end.
 */
public class Pendulum extends Automaton
{
    /** Its swing's phase, plane, end and the height of its walkway, packed: what the client draws its arms, eye, winch and shadow from. */
    private static final EntityDataAccessor<Integer>   DATA_STATE  = SynchedEntityData.defineId(Pendulum.class, EntityDataSerializers.INT);
    /** The point its chain hangs from. */
    private static final EntityDataAccessor<Vector3fc> DATA_ANCHOR = SynchedEntityData.defineId(Pendulum.class, EntityDataSerializers.VECTOR3);
    /** Half its well across x, the walkways' width, half its well across z. */
    private static final EntityDataAccessor<Vector3fc> DATA_SPAN   = SynchedEntityData.defineId(Pendulum.class, EntityDataSerializers.VECTOR3);
    /** The game time its swing's phase began, so a client that comes upon it partway draws it where it has got to. */
    private static final EntityDataAccessor<Long>      DATA_PHASE_START = SynchedEntityData.defineId(Pendulum.class, EntityDataSerializers.LONG);

    private static final int    EXPERIENCE  = 100;
    private static final double HEALTH      = 260;
    private static final double ARMOR       = 16;
    /** Every few ticks it looks again for who stands in its atrium. */
    private static final int    FOE_TICKS   = 10;
    /** Its chain and winch carry up and down the well: heard from this much farther than another mob. */
    private static final float  VOLUME      = 3;
    private static final float  LASH_VOLUME = 2.5F;
    /** The well it hangs over when none was given it: this far across, its winch this high over where it was set. */
    private static final int    LONE_HALF   = 4;
    private static final int    LONE_WINCH  = 12;

    private @Nullable Well well;
    private State state = State.resting(PendulumSwing.ALONG_X, 0);
    private boolean foeInAtrium;
    private boolean forceStrike;
    /** On the client: ticks since its swing last changed, so its arms and eye are timed from when this client saw it. */
    private int phaseAge;
    private int seenState = -1;

    public Pendulum(EntityType<? extends Pendulum> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
        noPhysics = true;
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, PendulumSwing.DAMAGE, 0)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_STATE, 0);
        builder.define(DATA_ANCHOR, new Vector3f());
        builder.define(DATA_SPAN, new Vector3f());
        builder.define(DATA_PHASE_START, 0L);
    }

    @Override
    protected void registerGoals()
    {
        // It is moved by its swing alone, and picks its foe from those in its atrium
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.PENDULUM;
    }

    @Override
    protected float getSoundVolume()
    {
        return VOLUME;
    }

    /**
     * Hangs it over a well, at rest over one of its walkways.
     */
    public void bind(Well well, int floor)
    {
        this.well = well;
        state = State.resting(PendulumSwing.ALONG_X, Math.clamp(floor, 0, well.floors().size() - 1));
        entityData.set(DATA_ANCHOR, new Vector3f((float) well.centreX(), (float) PendulumSwing.anchorY(well), (float) well.centreZ()));
        entityData.set(DATA_SPAN, new Vector3f((float) well.halfX(), well.ring(), (float) well.halfZ()));
        place();
    }

    public @Nullable Well well()
    {
        return well;
    }

    public State swing()
    {
        return state;
    }

    /**
     * Has it go after its target at once: still under its winch it does so anyway, and still for a beat at an end it cuts the beat short, for review.
     *
     * @return whether it will
     */
    public boolean strikeNow()
    {
        var target = getTarget();
        // Only a foe in its atrium, whom it would go after
        if (well == null || target == null || !well.holds(target.getX(), target.getY(), target.getZ()))
            return false;
        forceStrike = true;
        return true;
    }

    // ---- What the client draws from ----

    public Phase phase()
    {
        return Phase.values()[entityData.get(DATA_STATE) & 0xF];
    }

    public int axis()
    {
        return entityData.get(DATA_STATE) >> 4 & 1;
    }

    public int side()
    {
        return (entityData.get(DATA_STATE) >> 5 & 1) == 1 ? 1 : -1;
    }

    /** The height of the floor block of the walkway it swings over. */
    public int floorY()
    {
        // The rest of the packed state, its sign kept, since a Pendulum set down by hand may hang below 0 or above 255
        return entityData.get(DATA_STATE) >> 6;
    }

    public Vector3fc anchor()
    {
        return entityData.get(DATA_ANCHOR);
    }

    public Vector3fc span()
    {
        return entityData.get(DATA_SPAN);
    }

    /**
     * Ticks into its swing's phase: by the server's clock, so a client that comes upon it partway is not behind, or since this client saw it change
     * if its clock trails the server's.
     */
    public int phaseAge()
    {
        long byClock = level().getGameTime() - entityData.get(DATA_PHASE_START);
        return (int) Math.max(phaseAge, Math.min(byClock, Integer.MAX_VALUE));
    }

    // ---- Its swing ----

    @Override
    public void tick()
    {
        if (!level().isClientSide() && well != null && (tickCount + getId()) % FOE_TICKS == 0)
            foeInAtrium = !foesInAtrium().isEmpty();
        super.tick();
        if (level().isClientSide())
        {
            int packed = entityData.get(DATA_STATE);
            if (packed != seenState)
            {
                seenState = packed;
                phaseAge = 0;
            }
            else
                phaseAge++;
            effects();
        }
    }

    /** One with a foe somewhere in its tall atrium never rests, however far down the well it hangs from them. */
    @Override
    public boolean isResting()
    {
        return !foeInAtrium && super.isResting();
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (well == null)
            bindAlone();
        if ((tickCount + getId()) % FOE_TICKS == 0 || !keepsTarget())
            pickFoe();

        var before = state;
        var foe = foe();
        if (forceStrike && state.phase() == Phase.BEAT)
            state = new State(Phase.BEAT, PendulumSwing.BEAT_TICKS - 1, state.axis(), state.side(), state.floor(), state.toFloor());
        forceStrike = false;
        state = PendulumSwing.step(state, well, foe);
        if (state.phase() != before.phase())
            began(level, state);
        if (state.phase() == Phase.LASH && state.ticks() == PendulumSwing.LASH_HIT)
            lash(level);
        if (state.phase() == Phase.WINCH && state.ticks() > 0 && state.ticks() % PendulumSwing.WINCH_PER_FLOOR == 0)
            playSound(VoidHeartSounds.PENDULUM_WINCH, VOLUME, 0.9F + random.nextFloat() * 0.1F);
        place();
    }

    /** Hangs it where its swing has it, turning toward the way its swing faces it. */
    private void place()
    {
        if (well == null)
            return;
        var pose = PendulumSwing.pose(state, well, state.ticks());
        setPos(pose.x(), pose.feetY(), pose.z());
        setDeltaMovement(Vec3.ZERO);
        int facing = PendulumSwing.facing(state);
        if (facing >= 0)
            setYRot(Mth.approachDegrees(getYRot(), Compass.yaw(facing), PendulumSwing.TURN_RATE));
        yBodyRot = getYRot();
        yHeadRot = getYRot();
        entityData.set(DATA_STATE, state.phase().ordinal() | state.axis() << 4 | (state.side() > 0 ? 1 : 0) << 5
                                   | well.floors().get(state.floor()) << 6);
        // Steady through a phase, its ticks counting up with the clock, so it is only sent as one begins; at rest its ticks stand still, and nothing
        // is drawn from them
        if (state.phase() != Phase.REST)
            entityData.set(DATA_PHASE_START, level().getGameTime() - state.ticks());
    }

    /** It turns only on its chain, never by looking about. */
    @Override
    protected void tickHeadTurn(float yBodyRotT)
    {
        yBodyRot = getYRot();
        yHeadRot = getYRot();
    }

    private void began(ServerLevel level, State now)
    {
        switch (now.phase())
        {
            case SWING -> playSound(VoidHeartSounds.PENDULUM_SWING, VOLUME, 0.9F + random.nextFloat() * 0.15F);
            case TELL, TURN -> playSound(VoidHeartSounds.PENDULUM_TURN, VOLUME * 0.6F, 0.9F + random.nextFloat() * 0.1F);
            case WINCH -> playSound(VoidHeartSounds.PENDULUM_WINCH, VOLUME, 0.9F + random.nextFloat() * 0.1F);
            default ->
            {
                // The rest of its swing is heard through its chain
            }
        }
    }

    /** Its arms sweep the walkway at its end: whatever stands there, mob or player, is struck and shoved toward the well. */
    private void lash(ServerLevel level)
    {
        var zone = PendulumSwing.lashZone(well, state.axis(), state.side(), state.floor());
        var box = new AABB(zone[0], zone[1], zone[2], zone[3], zone[4], zone[5]);
        double[] shove = PendulumSwing.shove(state.axis(), state.side());
        level.playSound(null, getX(), getY() + 1, getZ(), VoidHeartSounds.PENDULUM_LASH, getSoundSource(), LASH_VOLUME, 0.85F + random.nextFloat() * 0.15F);
        for (var creature : level.getEntitiesOfClass(LivingEntity.class, box, creature -> creature != this && creature.isAlive() && !(creature instanceof Pendulum)))
        {
            if (creature instanceof Player player && (player.isCreative() || player.isSpectator()))
                continue;
            creature.hurtServer(level, damageSources().mobAttack(this), PendulumSwing.DAMAGE);
            // The arm shoves whether or not the blow was taken, as a shield stops the blow but not the arm behind it
            double hold = 1 - creature.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
            creature.setDeltaMovement(shove[0] * hold, shove[1] * Math.max(hold, 0.5), shove[2] * hold);
            creature.syncVelocity = true;
            creature.needsSync = true;
        }
        // The sweep across the walkway
        double edge = well.centre(state.axis()) + state.side() * well.half(state.axis());
        for (double out = 0.5; out < well.ring(); out += 1)
        {
            double along = edge + state.side() * out;
            double x = state.axis() == PendulumSwing.ALONG_X ? along : well.centreX();
            double z = state.axis() == PendulumSwing.ALONG_Z ? along : well.centreZ();
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, x, zone[1] + 1.2, z, 1, 0.6, 0.2, 0.6, 0);
        }
    }

    // ---- Its foe ----

    /** Those in its atrium it could go after: its players, or with none there, their pets. */
    private List<? extends LivingEntity> foesInAtrium()
    {
        var atrium = new AABB(well.minX() - well.ring(), well.groundY() + 1, well.minZ() - well.ring(), well.maxX() + 1 + well.ring(), well.topAir() + 1,
                well.maxZ() + 1 + well.ring());
        // Held to the same bounds as a foe it keeps, so one whose box only brushes the atrium is never picked
        var players = level().getEntitiesOfClass(Player.class, atrium, player -> canAttack(player) && !player.isCreative() && !player.isSpectator()
                                                                                 && well.holds(player.getX(), player.getY(), player.getZ()));
        if (!players.isEmpty())
            return players;
        return level().getEntitiesOfClass(Animal.class, atrium, pet -> isPet(pet) && canAttack(pet) && well.holds(pet.getX(), pet.getY(), pet.getZ()));
    }

    private boolean keepsTarget()
    {
        var target = getTarget();
        return target == null || target.isAlive() && well != null && well.holds(target.getX(), target.getY(), target.getZ()) && canAttack(target)
                                 && !(target instanceof Player player && (player.isCreative() || player.isSpectator()));
    }

    /**
     * Keeps after its foe while they stay in its atrium, and otherwise takes the nearest one there. A pet it went after for want of a player it leaves
     * for the first player to come in, though not one that struck it.
     */
    private void pickFoe()
    {
        if (!keepsTarget())
            setTarget(null);
        var target = getTarget();
        if (target instanceof Player || target != null && target == getLastHurtByMob())
            return;
        var foes = foesInAtrium();
        if (target != null && (foes.isEmpty() || !(foes.getFirst() instanceof Player)))
            return;
        foes.stream().min(Comparator.comparingDouble(this::distanceToSqr)).ifPresent(foe -> setTarget(foe));
    }

    private PendulumSwing.@Nullable Foe foe()
    {
        var target = getTarget();
        if (target == null || !keepsTarget())
            return null;
        return PendulumSwing.foeAt(well, target.getX(), target.getY(), target.getZ());
    }

    /** One set down by hand rather than written into an atrium swings over a small well about where it was set, its walkway under its feet. */
    private void bindAlone()
    {
        int x = getBlockX(), y = getBlockY(), z = getBlockZ();
        bind(new Well(x - LONE_HALF, z - LONE_HALF, x + LONE_HALF - 1, z + LONE_HALF - 1, y + LONE_WINCH, y - 2, List.of(y - 1), 4), 0);
    }

    // ---- Its fall ----

    /** Its chain snaps and it comes down on the walkway it is nearest, where what it carried falls. */
    @Override
    public void die(DamageSource source)
    {
        if (well != null && level() instanceof ServerLevel level && !isRemoved() && !dead)
        {
            int axis = state.axis();
            double offset = (axis == PendulumSwing.ALONG_X ? getX() : getZ()) - well.centre(axis);
            int side = offset >= 0 ? 1 : -1;
            double along = well.centre(axis) + side * (well.half(axis) + well.ring() / 2.0);
            double feet = well.floors().get(state.floor()) + 1;
            level.sendParticles(ParticleTypes.CRIT, getX(), getY() + PendulumSwing.HEIGHT, getZ(), 24, 0.3, 0.6, 0.3, 0.3);
            setPos(axis == PendulumSwing.ALONG_X ? along : well.centreX(), feet, axis == PendulumSwing.ALONG_Z ? along : well.centreZ());
            noPhysics = false;
            setNoGravity(false);
            level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.PENDULUM_WINCH, getSoundSource(), VOLUME, 0.6F);
        }
        super.die(source);
    }

    @Override
    public boolean isPushable()
    {
        return false;
    }

    @Override
    public void push(Entity entity)
    {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        if (well == null)
            return;
        output.store("Well", Codec.INT.listOf(), List.of(well.minX(), well.minZ(), well.maxX(), well.maxZ(), well.topAir(), well.groundY(), well.ring()));
        output.store("Floors", Codec.INT.listOf(), well.floors());
        output.store("Swing", Codec.INT.listOf(), List.of(state.phase().ordinal(), state.ticks(), state.axis(), state.side(), state.floor(), state.toFloor()));
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        var bounds = input.read("Well", Codec.INT.listOf()).orElse(List.of());
        var floors = input.read("Floors", Codec.INT.listOf()).orElse(List.of());
        if (bounds.size() != 7 || floors.isEmpty())
            return;
        bind(new Well(bounds.get(0), bounds.get(1), bounds.get(2), bounds.get(3), bounds.get(4), bounds.get(5), floors, bounds.get(6)), 0);
        var swing = input.read("Swing", Codec.INT.listOf()).orElse(List.of());
        // A saved swing whose walkways no longer fit is let go to rest, never trusted into a place it can't be
        if (swing.size() == 6 && swing.get(0) >= 0 && swing.get(0) < Phase.values().length && swing.get(4) >= 0 && swing.get(4) < floors.size()
            && swing.get(5) >= 0 && swing.get(5) < floors.size())
            state = new State(Phase.values()[swing.get(0)], Math.max(0, swing.get(1)), swing.get(2) & 1, swing.get(3) > 0 ? 1 : -1, swing.get(4), swing.get(5));
        place();
    }

    // ---- What is seen ----

    /** Its chain throws grit as it swings, and its winch sheds rust while it winds. */
    private void effects()
    {
        var phase = phase();
        if (phase == Phase.SWING && random.nextInt(3) == 0)
            level().addParticle(ParticleTypes.SMOKE, getX(), getY() + PendulumSwing.HEIGHT, getZ(), 0, 0.02, 0);
        if (phase == Phase.WINCH && random.nextInt(2) == 0)
        {
            var anchor = anchor();
            level().addParticle(ParticleTypes.ASH, anchor.x() + (random.nextDouble() - 0.5) * 1.2, anchor.y() - 0.2, anchor.z() + (random.nextDouble() - 0.5) * 1.2, 0, -0.05, 0);
        }
    }
}
