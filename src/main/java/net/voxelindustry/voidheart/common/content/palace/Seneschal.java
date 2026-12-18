package net.voxelindustry.voidheart.common.content.palace;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.Automaton;
import net.voxelindustry.voidheart.common.content.palace.SeneschalDuel.Move;
import net.voxelindustry.voidheart.common.content.palace.SeneschalDuel.Stance;
import net.voxelindustry.voidheart.common.content.saltpits.SaltPitsContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/**
 * The Palace's keeper of keys, a masked steward in gilded scale with a halberd. It walks its palace's trapped rooms, stopping to look into each, and seeing a
 * player in the trapped room it stands in it strikes the floor and every gate of the room drops and stays down until it dies or {@link SeneschalSeal}'s
 * time runs out. It duels by {@link SeneschalDuel}: in guard it parries what comes at its front and ripostes, it attacks in runs of up to three swings, and
 * after a run it stands open. Its death raises the gates and its keys disarm the room's trapped coffers.
 * <p>
 * Its body always faces as its yaw does, on both sides, so the front it parries is the front that is drawn; it turns slowly in guard, so a player who
 * circles it can reach its flank.
 */
public class Seneschal extends Automaton
{
    public static final float WIDTH = 0.8F;
    public static final float HEIGHT = 2.4F;

    private static final EntityDataAccessor<Integer> DATA_STANCE = SynchedEntityData.defineId(Seneschal.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_MOVE = SynchedEntityData.defineId(Seneschal.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SLAM = SynchedEntityData.defineId(Seneschal.class, EntityDataSerializers.INT);

    public static final int HEALTH = 110;
    public static final float HALBERD_DAMAGE = 9;
    public static final double ARMOR = 8;
    private static final int EXPERIENCE = 30;
    private static final double SPEED = 0.25;
    private static final double FOLLOW_RANGE = 32;

    /** Degrees a tick it turns to keep its front on its target in guard: slower than a sprinting player circles it close in. */
    private static final float GUARD_TURN = 5;
    /** Degrees a tick it turns while winding up a swing or a riposte. */
    private static final float WINDUP_TURN = 12;
    /** How near it closes on its target in guard before it stands its ground. */
    private static final double GUARD_DISTANCE = 2.6;
    private static final int REPATH_TICKS = 10;
    /** How long it stands in each room of its route, looking round, before it walks on. */
    private static final int LOOK_TICKS = 60;
    private static final double PATROL_SPEED = 0.75;
    private static final int PARRY_SPARKS = 8;

    private final SeneschalDuel duel = new SeneschalDuel();
    private @Nullable List<SeneschalSeal.Room> rooms;
    private List<SeneschalSeal.Room> route = List.of();
    private @Nullable Vec3 home;
    private long sealedUntil;
    private long cooldownUntil;
    private final List<BlockPos> sealed = new ArrayList<>();
    private @Nullable LivingEntity riposteAt;

    /** On the client, what it last saw of its stance and move, and since when, to time their poses from. */
    private int seenPose = -1;
    private int seenAt;

    public Seneschal(EntityType<? extends Seneschal> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, HALBERD_DAMAGE, SPEED)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(Attributes.FOLLOW_RANGE, FOLLOW_RANGE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_STANCE, Stance.GUARD.ordinal());
        builder.define(DATA_MOVE, -1);
        builder.define(DATA_SLAM, 0);
    }

    public Stance stance()
    {
        return Stance.values()[Mth.clamp(entityData.get(DATA_STANCE), 0, Stance.values().length - 1)];
    }

    public @Nullable Move move()
    {
        int move = entityData.get(DATA_MOVE);
        return move < 0 || move >= Move.values().length ? null : Move.values()[move];
    }

    /** @return ticks into its strike on the floor that seals a room, or 0 */
    public int slamTicks()
    {
        return entityData.get(DATA_SLAM);
    }

    /** On the client, ticks since its stance or move last changed as this client saw it. */
    public int poseTicks()
    {
        // A change synced since its last tick has only just begun
        return poseKey() == seenPose ? tickCount - seenAt : 0;
    }

    private int poseKey()
    {
        return entityData.get(DATA_STANCE) * 8 + entityData.get(DATA_MOVE) + 1;
    }

    /** The way its body faces, which its parries and blows follow. */
    public float facing()
    {
        return getYRot();
    }

    public boolean isSealing()
    {
        return !sealed.isEmpty();
    }

    /** Its duel, for commands and tests to set it moving; what it does is synced on its next tick. */
    public SeneschalDuel duel()
    {
        return duel;
    }

    @Override
    protected BodyRotationControl createBodyControl()
    {
        // The body is turned with its yaw, and nothing else turns it
        return new BodyRotationControl(this)
        {
            @Override
            public void clientTick()
            {
                Seneschal.this.yBodyRot = Seneschal.this.getYRot();
            }
        };
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(2, new FightGoal());
        goalSelector.addGoal(5, new PatrolGoal());
        addIdleGoals(6);
        addPlayerTarget(true);
    }

    @Override
    protected MobSounds sounds()
    {
        return PalaceSounds.SENESCHAL;
    }

    @Override
    public void tick()
    {
        super.tick();
        if (level() instanceof ServerLevel server)
            tickServer(server);
        else
        {
            int pose = poseKey();
            if (pose != seenPose)
            {
                seenPose = pose;
                seenAt = tickCount;
            }
        }
    }

    private void tickServer(ServerLevel level)
    {
        if (home == null)
            home = position();
        if (rooms == null)
        {
            rooms = loadRooms(level);
            route = SeneschalSeal.route(rooms, home.x, home.y, home.z);
        }
        if (isDormant())
            return;

        long now = level.getGameTime();
        tickSeal(level, now);

        var event = duel.tick();
        switch (event)
        {
            case STRIKE -> strike(level, duel.move());
            case RIPOSTE -> riposte(level);
            case OPENED -> playSound(PalaceSounds.SENESCHAL_OPEN, 0.9F, 0.9F + random.nextFloat() * 0.2F);
            default ->
            {
            }
        }
        syncDuel();
    }

    private void syncDuel()
    {
        entityData.set(DATA_STANCE, duel.stance().ordinal());
        var move = duel.move();
        entityData.set(DATA_MOVE, move == null ? -1 : move.ordinal());
    }

    // The seal ---------------------------------------------------------------------------------------------------------

    /**
     * The trapped rooms of the palace it stands in, from its plan, or none outside a palace.
     */
    private List<SeneschalSeal.Room> loadRooms(ServerLevel level)
    {
        if (level.dimension() != VoidDungeons.WORLD_KEY)
            return List.of();
        var address = DungeonAddress.at(getBlockX(), getBlockZ());
        if (address == null)
            return List.of();
        var plan = VoidDungeons.plan(level.getSeed(), address);
        var origin = address.origin();
        var loaded = new ArrayList<SeneschalSeal.Room>();
        for (var room : plan.gatedRooms())
        {
            loaded.add(new SeneschalSeal.Room(origin.getX() + room.minX(), origin.getY() + room.minY(), origin.getZ() + room.minZ(),
                    origin.getX() + room.maxX(), origin.getY() + room.maxY(), origin.getZ() + room.maxZ(),
                    room.housings().stream().map(cell -> origin.offset(cell[0], cell[1], cell[2])).toList(),
                    room.coffers().stream().map(cell -> origin.offset(cell[0], cell[1], cell[2])).toList()));
        }
        return loaded;
    }

    private void tickSeal(ServerLevel level, long now)
    {
        int slam = slamTicks();
        if (slam > 0)
        {
            if (slam == SeneschalSeal.SLAM_STRIKE)
                seal(level, now);
            entityData.set(DATA_SLAM, slam >= SeneschalSeal.SLAM_TICKS ? 0 : slam + 1);
        }

        if (!sealed.isEmpty())
        {
            if (now < sealedUntil)
            {
                if (now % SeneschalSeal.HOLD_EVERY == 0)
                    sealed.forEach(housing -> PortcullisHousingBlock.hold(level, housing));
            }
            else
                release(level, now);
        }
        else if (slam == 0 && duel.stance() == Stance.GUARD && getTarget() instanceof Player player && mayTrap(player)
                && SeneschalSeal.canSeal(now, sealedUntil, cooldownUntil))
        {
            var room = roomHere();
            if (room != null && room.contains(player.getX(), player.getY(), player.getZ()) && hasLineOfSight(player))
                startSlam();
        }
    }

    private static boolean mayTrap(Player player)
    {
        return player.isAlive() && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(player);
    }

    private SeneschalSeal.@Nullable Room roomHere()
    {
        return rooms == null ? null : SeneschalSeal.roomAt(rooms, getX(), getY(), getZ());
    }

    /** Raises its halberd to strike the floor; the room's gates start down on the blow. */
    public void startSlam()
    {
        if (slamTicks() > 0)
            return;
        duel.reset();
        getNavigation().stop();
        entityData.set(DATA_SLAM, 1);
    }

    private void seal(ServerLevel level, long now)
    {
        var room = roomHere();
        playSound(PalaceSounds.SENESCHAL_SLAM, 1.6F, 0.9F + random.nextFloat() * 0.1F);
        if (room == null)
            return;
        sealed.clear();
        sealed.addAll(room.housings());
        sealedUntil = now + SeneschalSeal.SEAL_TICKS;
        sealed.forEach(housing -> PortcullisHousingBlock.hold(level, housing));
    }

    /** Lets its room's gates rise, and waits out its cooldown before it seals again. */
    private void release(ServerLevel level, long now)
    {
        sealed.forEach(housing -> PortcullisHousingBlock.release(level, housing));
        sealed.clear();
        sealedUntil = Math.min(sealedUntil, now);
        cooldownUntil = now + SeneschalSeal.COOLDOWN_TICKS;
    }

    @Override
    public void die(DamageSource source)
    {
        super.die(source);
        if (!(level() instanceof ServerLevel level))
            return;
        release(level, level.getGameTime());
        // Its keys open the coffers of the room it fell in without springing them
        var room = roomHere();
        if (room != null)
        {
            for (var coffer : room.coffers())
            {
                if (level.getBlockEntity(coffer) instanceof PalaceTrapTile tile)
                    tile.disarm();
            }
        }
    }

    @Override
    public void remove(RemovalReason reason)
    {
        // Taken away other than by dying, it lets go at once rather than leaving its gates to notice
        if (reason.shouldDestroy() && level() instanceof ServerLevel level && !sealed.isEmpty())
            release(level, level.getGameTime());
        super.remove(reason);
    }

    // The duel ---------------------------------------------------------------------------------------------------------

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        if (isParried(source))
        {
            parry(level, source);
            return false;
        }
        return super.hurtServer(level, source, damage);
    }

    /** A hit or an arrow at its front while it stands in guard is met by its halberd. */
    private boolean isParried(DamageSource source)
    {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || slamTicks() > 0)
            return false;
        boolean blow = source.is(DamageTypeTags.IS_PROJECTILE) || source.getDirectEntity() instanceof LivingEntity;
        var from = source.getSourcePosition();
        return blow && from != null && duel.parries(facing(), from.x - getX(), from.z - getZ());
    }

    private void parry(ServerLevel level, DamageSource source)
    {
        playSound(PalaceSounds.SENESCHAL_PARRY, 1.2F, 0.9F + random.nextFloat() * 0.2F);
        double radians = Math.toRadians(facing());
        double x = getX() - Math.sin(radians) * 0.8;
        double z = getZ() + Math.cos(radians) * 0.8;
        level.sendParticles(SaltPitsContent.SPARK_PARTICLE, x, getY() + 1.5, z, PARRY_SPARKS, 0.15, 0.15, 0.15, 0.12);
        if (source.getEntity() instanceof LivingEntity attacker)
            riposteAt = attacker;
        duel.parry();
        syncDuel();
    }

    private void riposte(ServerLevel level)
    {
        var target = riposteAt;
        riposteAt = null;
        playSound(PalaceSounds.SENESCHAL_RIPOSTE, 1.2F, 0.9F + random.nextFloat() * 0.2F);
        if (target == null || !target.isAlive() || distanceTo(target) > SeneschalDuel.RIPOSTE_REACH
                || !SeneschalDuel.isWithin(facing(), target.getX() - getX(), target.getZ() - getZ(), SeneschalDuel.FRONT_HALF_ANGLE) || !hasLineOfSight(target))
            return;
        doHurtTarget(level, target);
    }

    /** A swing's blow: everyone in its sweep is struck, not only its target. */
    private void strike(ServerLevel level, @Nullable Move move)
    {
        if (move == null)
            return;
        playSound(PalaceSounds.SENESCHAL_SWING, 1.1F, move == Move.OVERHEAD ? 0.8F : 1);
        var area = new AABB(position(), position()).inflate(move.reach, 1, move.reach).expandTowards(0, getBbHeight(), 0);
        var base = getAttributeValue(Attributes.ATTACK_DAMAGE);
        for (var victim : level.getEntitiesOfClass(LivingEntity.class, area,
                entity -> entity != this && entity.isAlive() && (entity == getTarget() || entity instanceof Player) && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(entity)))
        {
            if (!SeneschalDuel.inSweep(move, facing(), victim.getX() - getX(), victim.getZ() - getZ()) || !hasLineOfSight(victim))
                continue;
            var source = damageSources().mobAttack(this);
            if (victim.hurtServer(level, source, (float) base * move.damage))
                net.minecraft.world.item.enchantment.EnchantmentHelper.doPostAttackEffects(level, victim, source);
        }
    }

    /** Turns its body and head toward a point by at most {@code most} degrees. */
    private void turnToward(LivingEntity target, float most)
    {
        float want = (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90;
        float yaw = Mth.approachDegrees(getYRot(), want, most);
        setYRot(yaw);
        setYBodyRot(yaw);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        if (home != null)
            output.store("home", Vec3.CODEC, home);
        output.putLong("sealed_until", sealedUntil);
        output.putLong("cooldown_until", cooldownUntil);
        if (!sealed.isEmpty())
            output.store("sealed", BlockPos.CODEC.listOf(), sealed);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        home = input.read("home", Vec3.CODEC).orElse(null);
        sealedUntil = input.getLongOr("sealed_until", 0);
        cooldownUntil = input.getLongOr("cooldown_until", 0);
        sealed.clear();
        input.read("sealed", BlockPos.CODEC.listOf()).ifPresent(list -> list.stream()
                .filter(pos -> pos.distSqr(blockPosition()) < 64 * 64).limit(PalaceTrapTile.MOST_HOUSINGS).forEach(sealed::add));
    }

    /**
     * Walks its route through the trapped rooms, standing a while in each, looking round.
     */
    private final class PatrolGoal extends Goal
    {
        private int stop;
        private int looking;
        private boolean walking;

        private PatrolGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            return getTarget() == null && !route.isEmpty() && slamTicks() == 0;
        }

        @Override
        public boolean canContinueToUse()
        {
            return canUse();
        }

        @Override
        public void start()
        {
            walking = false;
            looking = 0;
        }

        @Override
        public void tick()
        {
            if (looking > 0)
            {
                if (--looking == 0)
                    stop = (stop + 1) % route.size();
                return;
            }
            var room = route.get(stop % route.size());
            if (!walking)
            {
                walking = getNavigation().moveTo(room.middleX(), room.minY() + 1, room.middleZ(), PATROL_SPEED);
                if (!walking)
                    looking = LOOK_TICKS;
                return;
            }
            if (getNavigation().isDone())
            {
                walking = false;
                looking = LOOK_TICKS;
            }
        }

        @Override
        public void stop()
        {
            getNavigation().stop();
            walking = false;
        }
    }

    private final class FightGoal extends Goal
    {
        private int repathDelay;

        private FightGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            var target = getTarget();
            return target != null && target.isAlive();
        }

        @Override
        public boolean canContinueToUse()
        {
            return canUse();
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void start()
        {
            setAggressive(true);
            repathDelay = 0;
        }

        @Override
        public void stop()
        {
            setAggressive(false);
            getNavigation().stop();
            duel.reset();
            syncDuel();
        }

        @Override
        public void tick()
        {
            // Running goals tick between the checks that would stop them, so nothing may start once this goal is due to stop
            if (!canContinueToUse())
                return;
            var target = getTarget();
            if (target == null)
                return;
            getLookControl().setLookAt(target, 30, 30);
            if (slamTicks() > 0)
                return;

            double distance = distanceTo(target);
            switch (duel.stance())
            {
                case SWING ->
                {
                    getNavigation().stop();
                    var move = duel.move();
                    if (move != null && duel.ticks() < move.windup)
                        turnToward(target, WINDUP_TURN);
                }
                case RIPOSTE ->
                {
                    getNavigation().stop();
                    if (riposteAt != null && duel.ticks() < SeneschalDuel.RIPOSTE_TICKS)
                        turnToward(riposteAt, WINDUP_TURN);
                }
                // Winded, it stands where it is and lets itself be circled
                case OPEN -> getNavigation().stop();
                case GUARD ->
                {
                    if (distance > GUARD_DISTANCE)
                    {
                        if (--repathDelay <= 0)
                        {
                            repathDelay = REPATH_TICKS;
                            getNavigation().moveTo(target, 1);
                        }
                    }
                    else
                    {
                        getNavigation().stop();
                        turnToward(target, GUARD_TURN);
                    }
                    if (duel.canAttack() && hasLineOfSight(target)
                            && SeneschalDuel.isWithin(facing(), target.getX() - getX(), target.getZ() - getZ(), SeneschalDuel.FRONT_HALF_ANGLE))
                    {
                        var moves = SeneschalDuel.run(getRandom(), distance);
                        if (distance <= moves.getFirst().reach && duel.attack(moves))
                        {
                            getNavigation().stop();
                            syncDuel();
                        }
                    }
                }
            }
        }
    }
}
