package net.voxelindustry.voidheart.common.content.monastery;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.FloatingEye;
import net.voxelindustry.voidheart.common.content.monastery.LammergeierFlight.Phase;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * The Windward Monastery's Lammergeier: a bone-white bearded vulture circling between the pillars. It looks down for whoever stands in the open, lines up
 * high over them, swoops, seizes them in its talons, carries them up and lets them fall, as these birds drop bones on rock, and now and then carries its
 * catch out over the void instead. Then it lands by what it dropped to feed, slow and open to blows, before it takes off again.
 * <p>
 * A gust is its tailwind: it lines up upwind and dives faster with it. Whatever shelters from a gust keeps it off too, a roof overhead or a wall on the side
 * it comes from. A blow while it carries someone makes it let go at once, wherever it is.
 * <p>
 * Its catch rides it, hanging under it, so the client keeps the carried player where it should be; a carried player can't let go by sneaking.
 */
public class Lammergeier extends FloatingEye implements net.voxelindustry.voidheart.common.content.mob.Talons
{
    public static final float WIDTH = 1.4F;
    public static final float HEIGHT = 1.0F;

    private static final EntityDataAccessor<Byte> DATA_PHASE = SynchedEntityData.defineId(Lammergeier.class, EntityDataSerializers.BYTE);

    private static final double ARMOR = 4;
    private static final double KNOCKBACK_RESISTANCE = 0.8;
    private static final int EXPERIENCE = 25;
    private static final double TURN_RATE = 0.12;
    private static final double DIVE_TURN_RATE = 0.3;
    private static final double WALL_REACH = 1.0;
    private static final int FLOOR_SCAN = 6;
    /** How often a dive checks its prey is still in the open. */
    private static final int SHELTER_CHECK = 5;
    /** How long a carry may stall against something before it lets go there. */
    private static final int STALL_TICKS = 20;
    private static final double STALL_SPEED = 0.03;
    /** How far beside its catch it lands, and how close it stays while it feeds. */
    private static final double FEED_STAND = 1.6;
    private static final double PECK_REACH = 2.4;
    /** How far its pick box grows while it carries, to take in its catch's eyes hanging under it. */
    private static final float CARRIED_PICK_RADIUS = 0.5F;
    /** How steeply its body pitches in a dive and in any other flight, and how fast it turns to face its way. */
    private static final float DIVE_PITCH = 70;
    private static final float FLIGHT_PITCH = 28;
    private static final float FACE_DEGREES = 10;
    /** Slower across than this, it keeps its heading. */
    private static final double HEADING_SPEED = 0.02;
    /** Its cry carries across the cube. */
    private static final float CRY_VOLUME = 4;
    private static final int CRY_INTERVAL = 220;

    private Vec3 home = Vec3.ZERO;
    private boolean homeSet;
    private int phaseTicks;
    private long restUntil;
    private @Nullable UUID preyId;
    private Vec3 diveStart = Vec3.ZERO;
    private boolean withGust;
    private Vec3 seized = Vec3.ZERO;
    private Vec3 dropAt = Vec3.ZERO;
    private boolean overVoid;
    private @Nullable UUID catchId;
    private boolean landed;
    private int stalled;
    private @Nullable Boolean voidChoice;
    private double floorY = Double.NaN;
    private long seed;

    public Lammergeier(EntityType<? extends Lammergeier> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return eyeAttributes(LammergeierFlight.HEALTH, LammergeierFlight.PECK_DAMAGE, LammergeierFlight.CIRCLE_SPEED)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK_RESISTANCE)
                .add(Attributes.FOLLOW_RANGE, LammergeierFlight.SIGHT * 1.5);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, (byte) Phase.CIRCLE.ordinal());
    }

    @Override
    protected void registerGoals()
    {
        // It picks its own prey from on high, by what stands in the open
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.LAMMERGEIER;
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData data)
    {
        setHome(position());
        return super.finalizeSpawn(level, difficulty, reason, data);
    }

    // State --------------------------------------------------------------------------------------------------------------

    public Phase phase()
    {
        return Phase.values()[entityData.get(DATA_PHASE)];
    }

    private void setPhase(Phase phase)
    {
        entityData.set(DATA_PHASE, (byte) phase.ordinal());
        phaseTicks = 0;
        stalled = 0;
    }

    /** The middle of the circle it keeps over its terraces, at the height it circles. */
    public Vec3 home()
    {
        return home;
    }

    public void setHome(Vec3 home)
    {
        this.home = home;
        homeSet = true;
    }

    public @Nullable LivingEntity carried()
    {
        return getFirstPassenger() instanceof LivingEntity living ? living : null;
    }

    /** Sets it on someone at once, for commands and tests: it lines up its dive on them now. */
    public void hunt(LivingEntity prey)
    {
        restUntil = 0;
        lineUp(prey);
    }

    /** Lets it dive again at once, for commands and tests. */
    public void rested()
    {
        restUntil = 0;
    }

    /** Settles whether its next catch goes out over the void, where there is void near, instead of leaving it to chance; for commands and tests. */
    public void chooseVoid(@Nullable Boolean overVoid)
    {
        voidChoice = overVoid;
    }

    /** Where its present dive started from. */
    public Vec3 diveStart()
    {
        return diveStart;
    }

    /** Whether its present dive comes with a gust behind it. */
    public boolean withGust()
    {
        return withGust;
    }

    /** Whether it chose to carry its present catch out over the void. */
    public boolean carriesOverVoid()
    {
        return overVoid;
    }

    public Vec3 dropAt()
    {
        return dropAt;
    }

    // Riding -------------------------------------------------------------------------------------------------------------

    /** Whatever rides it hangs in its talons: it takes nothing else. */
    @Override
    public boolean holdsInTalons(Entity passenger)
    {
        return true;
    }

    /** Nothing climbs onto it: it only takes its catch itself, by a forced ride that doesn't ask. */
    @Override
    protected boolean canAddPassenger(Entity passenger)
    {
        return false;
    }

    /**
     * Never counted as one player's mount, so a catch that logs out or a server that stops mid-carry leaves it in its monastery instead of saving it
     * into that player's data, out of the dungeon until they come back. The player is let go where they hung.
     */
    @Override
    public boolean hasExactlyOnePlayerPassenger()
    {
        return false;
    }

    /** Its catch never steers it, even a mob that would steer what it rides. */
    @Override
    public @Nullable LivingEntity getControllingPassenger()
    {
        return null;
    }

    /** Its catch hangs under it, head to its talons. */
    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale)
    {
        return new Vec3(0, -passenger.getBbHeight() - 0.05 + passenger.getVehicleAttachmentPoint(this).y, 0);
    }

    /** Let go, its catch falls from where it hung, not set down somewhere safe. */
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger)
    {
        return passenger.position();
    }

    // Blows --------------------------------------------------------------------------------------------------------------

    /**
     * A rider only picks its own vehicle from inside it, so while it carries, its pick box reaches down round its catch's eyes: looking up, they can strike it.
     */
    @Override
    public float getPickRadius()
    {
        return phase() == Phase.CARRY ? CARRIED_PICK_RADIUS : 0;
    }

    @Override
    public boolean canBePickedFromInside()
    {
        return phase() == Phase.CARRY;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        boolean hurt = super.hurtServer(level, source, amount);
        // A blow while it carries someone makes it let go, wherever it is
        if (hurt && phase() == Phase.CARRY && (source.getEntity() != null || source.getDirectEntity() != null))
            letGo(level);
        return hurt;
    }

    @Override
    public void die(DamageSource source)
    {
        if (level() instanceof ServerLevel server && carried() != null)
            letGo(server);
        super.die(source);
    }

    // Ticking ------------------------------------------------------------------------------------------------------------

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (!homeSet)
            setHome(position());
        if (seed == 0)
            seed = getUUID().getLeastSignificantBits() | 1;
        phaseTicks++;
        if ((tickCount + getId()) % FLOOR_SCAN == 0 || Double.isNaN(floorY))
            floorY = floorUnder();

        switch (phase())
        {
            case CIRCLE -> circle(level);
            case LINE_UP -> lineUp(level);
            case DIVE -> dive(level);
            case CARRY -> carry(level);
            case FEED -> feed(level);
            case RISE -> rise();
        }
    }

    private void circle(ServerLevel level)
    {
        // A catch it still holds after a reload is let go at once
        if (carried() != null)
        {
            letGo(level);
            return;
        }
        var heading = LammergeierFlight.circle(position(), home, LammergeierFlight.CIRCLE_RADIUS);
        fly(heading.scale(LammergeierFlight.CIRCLE_SPEED), TURN_RATE, true);
        if ((tickCount + getId()) % CRY_INTERVAL == 0)
            playSound(VoidHeartSounds.LAMMERGEIER_CRY, CRY_VOLUME, 0.9F + random.nextFloat() * 0.2F);

        if (level.getGameTime() < restUntil || (tickCount + getId()) % LammergeierFlight.LOOK_INTERVAL != 0)
            return;
        var prey = spotPrey(level);
        if (prey != null)
            lineUp(prey);
    }

    /**
     * The nearest player in sight below it standing in the open, the last to strike it first, player or player's creature; with no player there, the
     * nearest pet.
     */
    private @Nullable LivingEntity spotPrey(ServerLevel level)
    {
        if (getLastHurtByMob() instanceof LivingEntity striker && (striker instanceof Player || isPlayersCreature(striker)) && isPrey(striker))
            return striker;
        LivingEntity best = null;
        double nearest = Double.MAX_VALUE;
        for (var player : level.players())
        {
            if (!isPrey(player))
                continue;
            double distance = player.distanceToSqr(this);
            if (distance < nearest)
            {
                nearest = distance;
                best = player;
            }
        }
        if (best != null)
            return best;
        var below = getBoundingBox().inflate(LammergeierFlight.SIGHT, 0, LammergeierFlight.SIGHT).expandTowards(0, -LammergeierFlight.SIGHT_BELOW, 0);
        for (var pet : level.getEntitiesOfClass(Animal.class, below, pet -> isPet(pet) && isPrey(pet)))
        {
            double distance = pet.distanceToSqr(this);
            if (distance < nearest)
            {
                nearest = distance;
                best = pet;
            }
        }
        return best;
    }

    private boolean isPrey(LivingEntity prey)
    {
        if (!prey.isAlive() || prey.isSpectator() || prey instanceof Player player && player.isCreative() || isRiding(prey) || !canAttack(prey))
            return false;
        double dy = getY() - prey.getY();
        if (dy <= 0 || dy > LammergeierFlight.SIGHT_BELOW || Math.hypot(getX() - prey.getX(), getZ() - prey.getZ()) > LammergeierFlight.SIGHT)
            return false;
        if (!prey.onGround() || !getSensing().hasLineOfSight(prey))
            return false;
        var start = LammergeierFlight.diveStart(prey.position(), position(), BellYokeTile.gustOver(level(), prey.position()));
        return exposed(prey, start);
    }

    /** Whether it is a rider or a mount carrying one, which would take its rider up with it: neither is ever seized. */
    private static boolean isRiding(LivingEntity prey)
    {
        return prey.isPassenger() || !(prey instanceof Player) && prey.isVehicle();
    }

    private boolean exposed(LivingEntity prey, Vec3 from)
    {
        var at = prey.blockPosition();
        return LammergeierFlight.exposed((x, y, z) -> isSolid(level(), x, y, z), at.getX(), at.getY(), at.getZ(),
                LammergeierFlight.approach(from, prey.position()));
    }

    private static boolean isSolid(BlockGetter level, int x, int y, int z)
    {
        var pos = new BlockPos(x, y, z);
        var state = level.getBlockState(pos);
        return state.isCollisionShapeFullBlock(level, pos) || state.getBlock() instanceof WallBlock;
    }

    private void lineUp(LivingEntity prey)
    {
        preyId = prey.getUUID();
        setTarget(prey);
        var wind = BellYokeTile.gustOver(level(), prey.position());
        withGust = wind != null;
        diveStart = LammergeierFlight.diveStart(prey.position(), position(), wind);
        setPhase(Phase.LINE_UP);
    }

    private @Nullable LivingEntity prey(ServerLevel level)
    {
        return preyId != null && level.getEntity(preyId) instanceof LivingEntity living && living.isAlive() ? living : null;
    }

    private void lineUp(ServerLevel level)
    {
        var prey = prey(level);
        if (prey == null || phaseTicks > LammergeierFlight.LINE_UP_TICKS)
        {
            giveUp(level, LammergeierFlight.MISSED_COOLDOWN_TICKS);
            return;
        }
        // Its prey moves: the start stays as far back and as high over it
        var wind = BellYokeTile.gustOver(level, prey.position());
        withGust = wind != null;
        diveStart = LammergeierFlight.diveStart(prey.position(), withGust ? diveStart : position(), wind);
        var toward = diveStart.subtract(position());
        if (toward.length() < LammergeierFlight.LINED_UP)
        {
            playSound(VoidHeartSounds.LAMMERGEIER_DIVE, CRY_VOLUME, 0.9F + random.nextFloat() * 0.2F);
            setPhase(Phase.DIVE);
            return;
        }
        fly(toward.normalize().scale(LammergeierFlight.LINE_UP_SPEED), TURN_RATE, true);
    }

    private void dive(ServerLevel level)
    {
        var prey = prey(level);
        if (prey == null || phaseTicks > LammergeierFlight.DIVE_TICKS || !canAttack(prey) || isRiding(prey))
        {
            giveUp(level, LammergeierFlight.MISSED_COOLDOWN_TICKS);
            return;
        }
        if (phaseTicks % SHELTER_CHECK == 0 && !exposed(prey, position()))
        {
            giveUp(level, LammergeierFlight.MISSED_COOLDOWN_TICKS);
            return;
        }
        var aim = prey.position().add(0, prey.getBbHeight() * 0.8, 0);
        var toward = aim.subtract(getBoundingBox().getCenter());
        if (toward.length() <= LammergeierFlight.GRAB_REACH)
        {
            seize(level, prey);
            return;
        }
        fly(toward.normalize().scale(LammergeierFlight.diveSpeed(withGust)), DIVE_TURN_RATE, false);
    }

    private void seize(ServerLevel level, LivingEntity prey)
    {
        prey.hurtServer(level, damageSources().mobAttack(this), LammergeierFlight.GRAB_DAMAGE);
        if (!prey.isAlive())
        {
            giveUp(level, LammergeierFlight.COOLDOWN_TICKS);
            return;
        }
        boolean held = prey.startRiding(this, true, true);
        if (!held)
        {
            giveUp(level, LammergeierFlight.MISSED_COOLDOWN_TICKS);
            return;
        }
        playSound(VoidHeartSounds.LAMMERGEIER_SEIZE, 1.5F, 0.9F + random.nextFloat() * 0.2F);
        seized = prey.position();
        boolean toVoid = voidChoice != null ? voidChoice : random.nextDouble() < LammergeierFlight.VOID_CHANCE;
        var voidSpot = toVoid ? voidNear(level, seized) : null;
        overVoid = voidSpot != null;
        // It flies its talons up to the drop, so its catch's feet hang there, not its own
        dropAt = LammergeierFlight.dropPoint(seized, voidSpot, LammergeierFlight.climb(seed + level.getGameTime())).add(0, prey.getBbHeight() + 0.05, 0);
        catchId = prey.getUUID();
        setPhase(Phase.CARRY);
    }

    /** Carries its catch where it will drop it, letting go once there, or once something stops it on the way. */
    private void carry(ServerLevel level)
    {
        var held = carried();
        if (held == null)
        {
            giveUp(level, LammergeierFlight.COOLDOWN_TICKS);
            return;
        }
        var toward = dropAt.subtract(position());
        if (toward.length() < LammergeierFlight.CARRY_ARRIVED || phaseTicks > LammergeierFlight.CARRY_TICKS)
        {
            letGo(level);
            return;
        }
        stalled = getDeltaMovement().length() < STALL_SPEED && phaseTicks > STALL_TICKS ? stalled + 1 : 0;
        if (stalled > STALL_TICKS)
        {
            letGo(level);
            return;
        }
        fly(toward.normalize().scale(LammergeierFlight.CARRY_SPEED), TURN_RATE, true);
    }

    /** Opens its talons: its catch falls from where it hangs, and it goes down to feed on it, unless it fell to the void. */
    public void letGo(ServerLevel level)
    {
        var held = carried();
        if (held != null)
        {
            held.stopRiding();
            held.setDeltaMovement(getDeltaMovement().multiply(0.5, 0, 0.5));
            held.needsSync = true;
            // A player's motion is their own client's: tell it it is let go before handing it the drift, or the ride zeroes it
            if (held instanceof ServerPlayer player)
            {
                player.connection.send(new ClientboundSetPassengersPacket(this));
                player.connection.send(new ClientboundSetEntityMotionPacket(player));
            }
            playSound(VoidHeartSounds.LAMMERGEIER_CRY, CRY_VOLUME, 1.15F);
        }
        landed = false;
        if (held != null && !overVoid)
            setPhase(Phase.FEED);
        else
            giveUp(level, LammergeierFlight.COOLDOWN_TICKS);
    }

    /** Goes down by what it dropped, lands, and feeds on it a while, pecking it if it stands up within reach. */
    private void feed(ServerLevel level)
    {
        var meal = catchId != null && level.getEntity(catchId) instanceof LivingEntity living ? living : null;
        if (phaseTicks > LammergeierFlight.FEED_TICKS || meal != null && meal.distanceTo(this) > LammergeierFlight.FEED_REACH
            || !landed && phaseTicks > LammergeierFlight.LANDING_WAIT && (meal == null || !meal.onGround()))
        {
            setPhase(Phase.RISE);
            return;
        }
        if (meal != null && !meal.onGround() && !landed)
        {
            fly(Vec3.ZERO, TURN_RATE, true);
            return;
        }

        var spot = meal != null ? meal.position() : position();
        var across = new Vec3(getX() - spot.x, 0, getZ() - spot.z);
        var stand = across.lengthSqr() < 1.0E-4 ? spot.add(FEED_STAND, 0, 0) : spot.add(across.normalize().scale(FEED_STAND));
        double ground = Double.isNaN(floorY) ? getY() - 1 : floorY;
        if (!landed)
        {
            var toward = new Vec3(stand.x - getX(), ground - getY(), stand.z - getZ());
            if (getY() - ground < 0.15)
            {
                landed = true;
                phaseTicks = 0;
            }
            else
            {
                // Coming down to land, the floor is no wall to keep off
                fly(toward.normalize().scale(LammergeierFlight.RISE_SPEED), TURN_RATE, false);
                return;
            }
        }

        // On the ground it walks, slowly, and stays by its meal
        var walk = new Vec3(stand.x - getX(), 0, stand.z - getZ());
        var wanted = walk.length() > 0.3 ? walk.normalize().scale(LammergeierFlight.WALK_SPEED) : Vec3.ZERO;
        setDeltaMovement(wanted.x, Mth.clamp(ground - getY(), -0.2, 0.05), wanted.z);
        if (meal != null)
            faceAlong(meal.position().subtract(position()).multiply(1, 0, 1));
        if (meal != null && meal.isAlive() && phaseTicks % LammergeierFlight.PECK_INTERVAL == 0 && meal.distanceTo(this) <= PECK_REACH && canAttack(meal))
        {
            doHurtTarget(level, meal);
            playSound(VoidHeartSounds.LAMMERGEIER_PECK, 1, 0.9F + random.nextFloat() * 0.2F);
        }
    }

    private void rise()
    {
        var toward = new Vec3(home.x - getX(), home.y - getY(), home.z - getZ());
        if (Math.abs(toward.y) < 2 || phaseTicks > LammergeierFlight.LINE_UP_TICKS * 2)
        {
            setPhase(Phase.CIRCLE);
            return;
        }
        fly(new Vec3(toward.x * 0.05, Math.signum(toward.y), toward.z * 0.05).normalize().scale(LammergeierFlight.RISE_SPEED), TURN_RATE, true);
    }

    private void giveUp(ServerLevel level, int rest)
    {
        preyId = null;
        setTarget(null);
        restUntil = level.getGameTime() + rest;
        setPhase(getY() < home.y - 2 ? Phase.RISE : Phase.CIRCLE);
    }

    private void fly(Vec3 wanted, double turnRate, boolean avoidWalls)
    {
        if (avoidWalls)
            wanted = wanted.add(wallPush(WALL_REACH).scale(LammergeierFlight.CIRCLE_SPEED * 0.5));
        steer(wanted, turnRate);
        face(getDeltaMovement());
    }

    /**
     * Turns to the way it flies, but holds its body near level climbing or sinking, as a bird beating up with a load does, and only stoops steeply in a dive.
     * Going straight up or down it keeps its heading.
     */
    private void face(Vec3 motion)
    {
        if (motion.lengthSqr() < 1.0E-4)
            return;
        double across = motion.horizontalDistance();
        if (across > HEADING_SPEED)
            setYRot(Mth.approachDegrees(getYRot(), (float) (Mth.atan2(motion.z, motion.x) * Mth.RAD_TO_DEG) - 90, FACE_DEGREES));
        float most = phase() == Phase.DIVE ? DIVE_PITCH : FLIGHT_PITCH;
        float pitch = Mth.clamp((float) (-Mth.atan2(motion.y, across) * Mth.RAD_TO_DEG), -most, most);
        setXRot(Mth.approachDegrees(getXRot(), pitch, FACE_DEGREES));
        yBodyRot = getYRot();
        yHeadRot = getYRot();
    }

    /** A spot within reach, level with where it seized its catch, over a column that falls away to the void. */
    private @Nullable Vec3 voidNear(ServerLevel level, Vec3 from)
    {
        Vec3 best = null;
        double nearest = Double.MAX_VALUE;
        for (int step = 0; step < 16; step++)
        {
            double angle = step * Math.PI / 8;
            for (int reach = 4; reach <= LammergeierFlight.VOID_REACH; reach += 2)
            {
                double x = from.x + Math.cos(angle) * reach;
                double z = from.z + Math.sin(angle) * reach;
                if (fallsToVoid(level, BlockPos.containing(x, from.y + 1, z)))
                {
                    if (reach < nearest)
                    {
                        nearest = reach;
                        best = new Vec3(x, from.y, z);
                    }
                    break;
                }
            }
        }
        return best;
    }

    private static boolean fallsToVoid(ServerLevel level, BlockPos top)
    {
        var pos = top.mutable();
        for (int down = 0; down < LammergeierFlight.VOID_DEPTH; down++)
        {
            if (pos.getY() < level.getMinY())
                return true;
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty())
                return false;
            pos.move(0, -1, 0);
        }
        return true;
    }

    /** The top of the floor under it, or NaN when there is none within reach. */
    private double floorUnder()
    {
        var pos = BlockPos.containing(getX(), getY() + 0.5, getZ()).mutable();
        for (int down = 0; down < FLOOR_SCAN; down++)
        {
            pos.move(0, -1, 0);
            var shape = level().getBlockState(pos).getCollisionShape(level(), pos);
            if (!shape.isEmpty())
                return pos.getY() + shape.max(Direction.Axis.Y);
        }
        return Double.NaN;
    }

    // Saving -------------------------------------------------------------------------------------------------------------

    @Override
    public void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        // Not yet settled, as one summoned with no AI: left unsaved, it takes where it is once it flies, not the world's origin
        if (!homeSet)
            return;
        output.putDouble("HomeX", home.x);
        output.putDouble("HomeY", home.y);
        output.putDouble("HomeZ", home.z);
    }

    @Override
    public void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        double y = input.getDoubleOr("HomeY", Double.NaN);
        if (!Double.isNaN(y))
            setHome(new Vec3(input.getDoubleOr("HomeX", getX()), y, input.getDoubleOr("HomeZ", getZ())));
    }

    @Override
    public boolean isPushable()
    {
        return false;
    }

    /** Seen circling high over the terraces from far off. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance)
    {
        return distance < 128 * 128;
    }
}
