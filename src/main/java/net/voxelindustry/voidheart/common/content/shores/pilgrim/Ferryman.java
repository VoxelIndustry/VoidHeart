package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.shores.ShoresTideEffects;
import net.voxelindustry.voidheart.common.content.shores.natives.Backwash;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.world.shores.ShoresCitadel;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The Ferryman, whose gift was the tide. It holds a long oar upright, blade high, and sweeps it down and round in a wide low arc that throws whoever it
 * strikes away, and sends a current of the tide down its hall that draws whoever stands in it toward it. From its first broken rune its hall's own tide
 * ebbs and floods in from the side walls ({@link FerrymanTide}), hurting and drawing wallward whoever stands in it, with Backwashes rising out of it at
 * its edge; the client draws it from the hall and the clock synced here.
 */
public class Ferryman extends Pilgrim
{
    public static final byte SWEEP   = 1;
    public static final byte CURRENT = 2;

    public static final float  OAR_DAMAGE = 12;
    /** How hard the oar throws whoever it strikes away from it, and up. */
    public static final double THROW      = 1.5;
    public static final double THROW_UP   = 0.45;
    /** How likely it turns to its other move rather than repeating the last. */
    private static final float SWITCH     = 0.7F;
    /** How long its hand stays raised once the current runs. */
    private static final int   AFTER      = 12;
    /** With its pattern grown, a second current runs this far round from the first, in radians, when nobody else is there to send it at. */
    private static final double SECOND_AWAY = 0.7;
    /** Surf thrown off the blade along its arc, each tick of a swing. */
    private static final int    SPRAY       = 10;
    private static final int    FOAM        = 0xD4D8F4;
    private static final int    DARK        = 0x0B0A14;

    private static final EntityDataAccessor<BlockPos> DATA_HALL_LOW  = SynchedEntityData.defineId(Ferryman.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<BlockPos> DATA_HALL_HIGH = SynchedEntityData.defineId(Ferryman.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Long>     DATA_TIDE_FROM = SynchedEntityData.defineId(Ferryman.class, EntityDataSerializers.LONG);

    /** Tagged on Backwashes risen out of its hall's tide, so a laid out fight sinks them. */
    public static final String HALL_BACKWASH = "voidheart_hall_backwash";
    /** How often it looks for someone at its tide's edge, how long between two rising for one of them, and how many may be near anyone. */
    private static final int    BACKWASH_EVERY = 40;
    private static final int    BACKWASH_GAP   = 8 * 20;
    private static final int    BACKWASH_MOST  = 2;
    private static final double BACKWASH_NEAR  = 10;
    /** How much of high water must stand for a risen Backwash to stay up. */
    private static final float  BACKWASH_STAYS = 0.3F;
    /** How close a Backwash may rise to anyone. */
    private static final double BACKWASH_CLEAR = 1.4;

    private final Map<UUID, Long> lastBackwash = new HashMap<>();
    private byte              lastMove = CURRENT;
    private final Set<UUID>   struck = new HashSet<>();
    private int               lastSwing = -1;
    /** How many runes had broken when its tide's clock last started, which sets the round that clock runs. */
    private int               tideBroken;

    public Ferryman(EntityType<? extends Ferryman> type, Level level)
    {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_HALL_LOW, BlockPos.ZERO);
        builder.define(DATA_HALL_HIGH, BlockPos.ZERO);
        builder.define(DATA_TIDE_FROM, -1L);
    }

    @Override
    public ShoresPilgrim kind()
    {
        return ShoresPilgrim.FERRYMAN;
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.PILGRIM;
    }

    @Override
    public boolean pointsWhile(byte move)
    {
        return move == CURRENT;
    }

    /** How many swings a sweep of its oar has with its pattern grown so far: a second, back the other way, from its third step. */
    public static int swings(int broken)
    {
        return PilgrimRunes.step(broken) >= 2 ? 2 : 1;
    }

    @Override
    protected byte chooseMove(ServerLevel level, int step, LivingEntity target)
    {
        byte other = lastMove == SWEEP ? CURRENT : SWEEP;
        lastMove = random.nextFloat() < SWITCH ? other : lastMove;
        // Its oar only reaches so far, so it draws the far off in first
        if (lastMove == SWEEP && distanceTo(target) > FerrymanPattern.REACH + 4)
            lastMove = CURRENT;
        struck.clear();
        lastSwing = -1;
        return lastMove;
    }

    @Override
    protected boolean tickMove(ServerLevel level, byte move, int ticks, @Nullable LivingEntity target)
    {
        if (move == CURRENT)
        {
            if (ticks == 1)
                currents(level, target);
            return ticks >= TELEGRAPH + AFTER;
        }
        int swings = swings(broken());
        if (ticks == TELEGRAPH)
            level.playSound(null, getX(), getY() + 2, getZ(), VoidHeartSounds.FERRYMAN_SWEEP, SoundSource.HOSTILE, 3, 0.8F);
        float bearing = FerrymanPattern.swingBearing(ticks, swings);
        if (!Float.isNaN(bearing))
        {
            int swing = FerrymanPattern.swingAt(ticks, swings);
            if (swing != lastSwing)
            {
                // Each swing strikes afresh, and a second sounds as it starts
                struck.clear();
                if (lastSwing >= 0)
                    level.playSound(null, getX(), getY() + 2, getZ(), VoidHeartSounds.FERRYMAN_SWEEP, SoundSource.HOSTILE, 3, 0.9F);
                lastSwing = swing;
            }
            float before = FerrymanPattern.swingBearing(Math.max(ticks - 1, TELEGRAPH), swings);
            if (Float.isNaN(before) || FerrymanPattern.swingAt(ticks - 1, swings) != swing)
                before = bearing;
            strike(level, before, bearing);
            spray(level, bearing);
        }
        return ticks >= FerrymanPattern.sweepTicks(swings);
    }

    /** Players its blade passed this tick, between two bearings, within its reach and under its sweep, each once a swing. */
    private void strike(ServerLevel level, float from, float to)
    {
        double reach = FerrymanPattern.REACH;
        double below = getY() - FerrymanPattern.SWEEP_BELOW, above = getY() + FerrymanPattern.SWEEP_ABOVE;
        var source = level.damageSources().mobAttack(this);
        for (Player player : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(reach + 1, 3, reach + 1)))
        {
            if (player.isSpectator() || player.isCreative() || !player.isAlive() || struck.contains(player.getUUID()))
                continue;
            double dx = player.getX() - getX();
            double dz = player.getZ() - getZ();
            if (dx * dx + dz * dz > reach * reach || player.getY() > above || player.getY() + player.getBbHeight() < below)
                continue;
            if (!FerrymanPattern.between(FerrymanPattern.bearing(dx, dz, getYRot()), from, to))
                continue;
            struck.add(player.getUUID());
            player.hurtServer(level, source, OAR_DAMAGE);
            var away = new Vec3(dx, 0, dz).normalize();
            player.push(new Vec3(away.x * THROW, THROW_UP, away.z * THROW));
            player.syncVelocity = true;
        }
    }

    /** Surf off the blade where it passes, pale foam and the dark it was dipped in. */
    private void spray(ServerLevel level, float bearing)
    {
        double reach = FerrymanPattern.REACH;
        double radians = getYRot() * Mth.DEG_TO_RAD;
        // Ahead and to the right of where it faces, as the bearing has them
        double aheadX = -Math.sin(radians), aheadZ = Math.cos(radians);
        double rightX = -Math.cos(radians), rightZ = -Math.sin(radians);
        double dirX = aheadX * Math.cos(bearing) + rightX * Math.sin(bearing);
        double dirZ = aheadZ * Math.cos(bearing) + rightZ * Math.sin(bearing);
        double y = getY() - FerrymanPattern.SWEEP_BELOW / 2;
        var foam = new DustParticleOptions(FOAM, 1.4F);
        var dark = new DustParticleOptions(DARK, 1.6F);
        for (int i = 0; i < SPRAY; i++)
        {
            double along = reach * (0.45 + 0.55 * random.nextDouble());
            level.sendParticles(i % 3 == 0 ? dark : foam, getX() + dirX * along, y + random.nextDouble() * 0.8, getZ() + dirZ * along, 1,
                    0.15, 0.15, 0.15, 0.05);
        }
    }

    /** Sends its current down its hall at whoever it fights, and with its pattern grown a second at another of them or beside the first. */
    private void currents(ServerLevel level, @Nullable LivingEntity target)
    {
        var citadel = citadel();
        if (citadel == null || target == null)
            return;
        int step = PilgrimRunes.step(broken());
        double first = Math.atan2(target.getZ() - getZ(), target.getX() - getX());
        FerrymanCurrent.run(level, this, citadel, first, step);
        if (step >= 2)
        {
            double second = first + (random.nextBoolean() ? SECOND_AWAY : -SECOND_AWAY);
            for (var other : fightersIn(level, citadel, false))
            {
                if (other != target)
                {
                    second = Math.atan2(other.getZ() - getZ(), other.getX() - getX());
                    break;
                }
            }
            FerrymanCurrent.run(level, this, citadel, second, step);
        }
        level.playSound(null, getX(), getY() + 2, getZ(), VoidHeartSounds.FERRYMAN_CALL, SoundSource.HOSTILE, 3, 0.8F);
    }

    /** How far into its hall's tide's clock it is, on either side, or -1 if its tide doesn't run. */
    public long tideAge()
    {
        long from = entityData.get(DATA_TIDE_FROM);
        if (from < 0 || !isAwake() || !hallKnown())
            return -1;
        return Math.max(0, level().getGameTime() - from);
    }

    /** How much of high water its hall's tide stands at, 0 out to 1. */
    public float tideLevel()
    {
        return FerrymanTide.level(tideAge(), broken());
    }

    /** Whether the client knows its hall yet. */
    public boolean hallKnown()
    {
        return !entityData.get(DATA_HALL_HIGH).equals(BlockPos.ZERO);
    }

    /** Its hall's open inside's corner low in x, y and z, y its floor's top; and {@link #hallHigh} its far corner, both inclusive. */
    public BlockPos hallLow()
    {
        return entityData.get(DATA_HALL_LOW);
    }

    public BlockPos hallHigh()
    {
        return entityData.get(DATA_HALL_HIGH);
    }

    /** Whether someone standing at a place stands in its hall's tide: over its floor, under its surface, where it has come in so far. */
    public boolean inTide(double x, double y, double z)
    {
        long age = tideAge();
        if (age < 0)
            return false;
        var low = hallLow();
        var high = hallHigh();
        if (x < low.getX() || x >= high.getX() + 1 || z < low.getZ() || z >= high.getZ() + 1)
            return false;
        if (y < low.getY() - 0.25 || y >= low.getY() + FerrymanTide.DEPTH - 0.05)
            return false;
        return FerrymanTide.covers(age, broken(), x, z, low.getX(), high.getX() + 1);
    }

    /** How its hall's tide draws a player toward the nearer side wall this tick, or null if they don't stand in it. */
    public @Nullable Vec3 tidePull(Player player)
    {
        if (player.isSpectator() || player.getAbilities().flying || !inTide(player.getX(), player.getY(), player.getZ()))
            return null;
        double middle = (hallLow().getX() + hallHigh().getX() + 1) / 2.0;
        return new Vec3(player.getX() < middle ? -ShoresTideEffects.PULL : ShoresTideEffects.PULL, 0, 0);
    }

    /** Sets its hall's tide so far into its round, for review: 0 out, 1 coming in, 2 high, 3 going out. */
    public boolean turnTide(int part)
    {
        if (!FerrymanTide.runs(broken()))
            return false;
        entityData.set(DATA_TIDE_FROM, level().getGameTime() - FerrymanTide.midst(part, broken()));
        return true;
    }

    @Override
    protected void runesBroken(ServerLevel level, ShoresCitadel citadel, int broken)
    {
        if (!FerrymanTide.runs(broken))
            return;
        long now = level.getGameTime();
        long age = tideAge();
        // Its tide starts at low water with its first rune, and each after it carries on from where it stood toward its new high water
        int was = age < 0 ? 0 : tideBroken;
        entityData.set(DATA_TIDE_FROM, now - FerrymanTide.restart(age, was, broken));
        tideBroken = broken;
        int[] hall = citadel.hall();
        level.playSound(null, (hall[0] + hall[3] + 1) / 2.0, hall[1] + 1, (hall[2] + hall[5] + 1) / 2.0, VoidHeartSounds.FERRYMAN_FLOOD,
                SoundSource.HOSTILE, 4, 0.7F);
    }

    @Override
    protected void tickFight(ServerLevel level, ShoresCitadel citadel)
    {
        int[] hall = citadel.hall();
        entityData.set(DATA_HALL_LOW, new BlockPos(hall[0], hall[1], hall[2]));
        entityData.set(DATA_HALL_HIGH, new BlockPos(hall[3], hall[4], hall[5]));
        long age = tideAge();
        if (age < 0)
            return;
        int broken = broken();
        tideBroken = broken;
        long now = level.getGameTime();
        if (FerrymanTide.rising(age, broken) && !FerrymanTide.rising(age - 1, broken))
            level.playSound(null, (hall[0] + hall[3] + 1) / 2.0, hall[1] + 1, (hall[2] + hall[5] + 1) / 2.0, VoidHeartSounds.FERRYMAN_FLOOD,
                    SoundSource.HOSTILE, 4, 0.8F);
        if (now % ShoresTideEffects.HURT_EVERY == 0)
        {
            var source = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(ShoresTideEffects.TIDE));
            for (var player : fightersIn(level, citadel, false))
                if (inTide(player.getX(), player.getY(), player.getZ()))
                    player.hurtServer(level, source, ShoresTideEffects.HURT);
        }
        if (now % BACKWASH_EVERY == 0)
            raiseBackwashes(level, citadel, age, broken, now);
    }

    /** Backwashes rise out of its hall's tide a little nearer the wall than whoever stands at its edge, never more than a couple near anyone. */
    private void raiseBackwashes(ServerLevel level, ShoresCitadel citadel, long age, int broken, long now)
    {
        if (FerrymanTide.level(age, broken) < FerrymanTide.BACKWASH_IN)
            return;
        int[] hall = citadel.hall();
        double west = hall[0], east = hall[3] + 1;
        var fighters = fightersIn(level, citadel, false);
        for (var player : fighters)
        {
            if (!FerrymanTide.reaches(age, broken, player.getX(), player.getZ(), west, east))
                continue;
            if (now - lastBackwash.getOrDefault(player.getUUID(), Long.MIN_VALUE / 2) < BACKWASH_GAP)
                continue;
            if (level.getEntitiesOfClass(Backwash.class, player.getBoundingBox().inflate(BACKWASH_NEAR)).size() >= BACKWASH_MOST)
                continue;
            double[] spot = FerrymanTide.spot(age, broken, player.getX(), player.getZ(), west, east, new java.util.Random(random.nextLong()));
            if (spot == null)
                continue;
            var at = BlockPos.containing(spot[0], hall[1], spot[1]);
            if (!openFloor(level, citadel, at) || !clearOf(fighters, at))
                continue;
            var backwash = VoidHeartEntities.BACKWASH.create(level, EntitySpawnReason.EVENT);
            if (backwash == null)
                continue;
            // From just under the sheet, so its base never shows, and drags toward the wall it came in from
            backwash.snapTo(at.getX() + 0.5, hall[1] + FerrymanTide.DEPTH - 0.5, at.getZ() + 0.5, random.nextFloat() * 360, 0);
            backwash.riseFrom(() -> isAlive() && tideLevel() >= BACKWASH_STAYS, new Vec3(spot[0] < (west + east) / 2 ? -1 : 1, 0, 0));
            backwash.addTag(HALL_BACKWASH);
            level.addFreshEntity(backwash);
            level.playSound(null, at.getX() + 0.5, hall[1] + FerrymanTide.DEPTH, at.getZ() + 0.5, VoidHeartSounds.BACKWASH_RISE, SoundSource.HOSTILE, 1, 0.9F);
            lastBackwash.put(player.getUUID(), now);
        }
    }

    private static boolean openFloor(ServerLevel level, ShoresCitadel citadel, BlockPos at)
    {
        return citadel.inHall(at.getX() + 0.5, at.getY(), at.getZ() + 0.5) && tideLiesOver(level, at);
    }

    /**
     * Whether its hall's tide lies over a block just over its floor: the floor under it and nothing in it standing out of the tide, so not a slab, a stair
     * or the dais, though blood pooled on the floor is.
     */
    public static boolean tideLiesOver(BlockGetter level, BlockPos at)
    {
        var below = at.below();
        if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP))
            return false;
        var shape = level.getBlockState(at).getCollisionShape(level, at);
        return shape.isEmpty() || shape.max(Direction.Axis.Y) < FerrymanTide.DEPTH - 0.01;
    }

    private static boolean clearOf(java.util.List<Player> fighters, BlockPos at)
    {
        var middle = Vec3.atBottomCenterOf(at);
        for (var fighter : fighters)
            if (fighter.position().distanceToSqr(middle) < BACKWASH_CLEAR * BACKWASH_CLEAR)
                return false;
        return true;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putLong("tide_from", entityData.get(DATA_TIDE_FROM));
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        entityData.set(DATA_TIDE_FROM, input.getLongOr("tide_from", -1L));
        tideBroken = broken();
    }

    @Override
    protected void clearMoves(ServerLevel level)
    {
        entityData.set(DATA_TIDE_FROM, -1L);
        tideBroken = 0;
        lastBackwash.clear();
        var citadel = citadel();
        if (citadel == null)
            return;
        int[] hall = citadel.hall();
        var box = new AABB(hall[0], hall[1] - 1, hall[2], hall[3] + 1, hall[4] + 1, hall[5] + 1);
        level.getEntitiesOfClass(FerrymanCurrent.class, box).forEach(FerrymanCurrent::discard);
        level.getEntitiesOfClass(Backwash.class, box, backwash -> backwash.entityTags().contains(HALL_BACKWASH)).forEach(Backwash::discard);
        lastMove = CURRENT;
        struck.clear();
        lastSwing = -1;
    }
}
