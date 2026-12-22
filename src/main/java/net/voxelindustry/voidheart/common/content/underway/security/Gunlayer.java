package net.voxelindustry.voidheart.common.content.underway.security;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.fight.FightParties;
import net.voxelindustry.voidheart.common.content.fight.FightParty;
import net.voxelindustry.voidheart.common.content.fight.PartyBoss;
import net.voxelindustry.voidheart.common.content.underway.RicochetPath;
import net.voxelindustry.voidheart.common.content.underway.SecurityBalance;
import net.voxelindustry.voidheart.common.content.underway.UnderwayBlasts;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A post's head unit: a tall, narrow gunner with a long steam rifle and a rangefinder of stacked amber lenses over one eye. While it hunts, a spotting
 * round rings off the ribs down the gallery every few seconds, a high ping and its echo, so it is heard before it is met.
 * <p>
 * Every six seconds it lays a shot at a player it knows of: one it sees, has seen or heard in the last four seconds, or one an eye of its section
 * reported. The round may glance off the fort's iron twice, ribs, plate, gates and armoured doors, while stonework swallows it (see {@link RicochetPath}),
 * so cover beside iron is not safe. For a second and a half its aiming line shows the whole way, bends and all, a faint ring of light on each rib it
 * will strike; for the last of it the line no longer follows, and stepping off it or behind stone dodges the round. The round passes armour, loses some
 * of its bite at each glance, and what it stops against, a cell case or a main, cooks or ruptures.
 * <p>
 * Close in, it clubs with its rifle's butt and backs off to lay again. It stands up to a party as the Mess does, and is never refitted, rebuilt or posted
 * in a wave.
 */
public class Gunlayer extends SecurityMob implements PartyBoss
{
    public static final float WIDTH = 0.8F;
    public static final float HEIGHT = 2.5F;
    public static final float EYE_HEIGHT = 2.25F;
    /** Where its rifle turns at its shoulder, over its feet, ahead and to its right, and how far ahead of that its muzzle stands, as GunlayerModel has them. */
    public static final double RIFLE_HEIGHT = 31 / 16.0;
    public static final double RIFLE_AHEAD = 2 / 16.0;
    public static final double RIFLE_RIGHT = 2 / 16.0;
    public static final double RIFLE_REACH = 24 / 16.0;
    /** How wide a round's way is to a body it passes. */
    private static final double ROUND_WIDTH = 0.2;
    /** The points of a body it may lay on, over its feet as shares of its height: its middle, its head and its knees. */
    private static final double[] AIM_POINTS = { 0.5, 0.85, 0.2 };
    /** How long a grid of the fort's iron is kept between lays, and how often the way is laid again while the line still follows. */
    private static final int GRID_KEPT = 40;
    private static final int RELAY_EVERY = 2;
    /** How often it tries again for a way to a player it knows of when it found none, moving meanwhile. */
    private static final int RETRY_TICKS = 10;
    /** How fast the sound of a spotting round travels, in blocks a tick, so its pings come back one after another. */
    private static final double RING_SPEED = 6;
    private static final double SPOT_RANGE = 28;
    private static final double SHOVE = 1.2;

    private static final EntityDataAccessor<Integer> DATA_BENDS = SynchedEntityData.defineId(Gunlayer.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Vector3fc> DATA_BEND_A = SynchedEntityData.defineId(Gunlayer.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Vector3fc> DATA_BEND_B = SynchedEntityData.defineId(Gunlayer.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Integer> DATA_CLUB = SynchedEntityData.defineId(Gunlayer.class, EntityDataSerializers.INT);

    private final FightParty fightParty = new FightParty();
    /** Until when it knows of each player it saw or heard. */
    private final Map<UUID, Long> known = new HashMap<>();
    private final List<Ring> rings = new ArrayList<>();
    private @Nullable IronGrid grid;
    private @Nullable Player laidOn;
    private RicochetPath.@Nullable Path laid;
    private int laying;
    private int nextLay = SecurityBalance.GUNLAYER_LAY_EVERY / 3;
    private int nextSpot = SecurityBalance.GUNLAYER_SPOT_EVERY / 2;
    private int backOff;
    // Set as its goals are registered, before any field here is initialised, so it must have no initialiser
    private KickGoal kickGoal;

    /** Kept by the client for show: how far its rifle is shouldered, and how far its rangefinder's lenses have turned. */
    public float shoulder;
    public float shoulderO;
    public float lenses;
    public float lensesO;

    /** A ring of a spotting round still to be heard, and how loud and high. */
    private record Ring(long at, Vec3 where, SoundEvent sound, float volume, float pitch)
    {
    }

    public Gunlayer(EntityType<? extends Gunlayer> type, Level level)
    {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, SecurityBalance.GUNLAYER_HEALTH)
                .add(Attributes.ATTACK_DAMAGE, SecurityBalance.GUNLAYER_CLUB_DAMAGE)
                .add(Attributes.ATTACK_KNOCKBACK, SecurityBalance.GUNLAYER_CLUB_KNOCKBACK)
                .add(Attributes.MOVEMENT_SPEED, SecurityBalance.GUNLAYER_SPEED)
                .add(Attributes.ARMOR, SecurityBalance.GUNLAYER_ARMOUR)
                .add(Attributes.ARMOR_TOUGHNESS, 6)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(Attributes.FOLLOW_RANGE, SecurityBalance.GUNLAYER_SIGHT)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    public FightParty fightParty()
    {
        return fightParty;
    }

    @Override
    public double healthPerMate()
    {
        return SecurityBalance.HEAD_HEALTH_PER_MATE;
    }

    @Override
    public int wakeTicks()
    {
        return SecurityBalance.GUNLAYER_WAKE_TICKS;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData)
    {
        super.defineSynchedData(entityData);
        entityData.define(DATA_BENDS, 0);
        entityData.define(DATA_BEND_A, new Vector3f());
        entityData.define(DATA_BEND_B, new Vector3f());
        entityData.define(DATA_CLUB, 0);
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(1, new ClubGoal());
        goalSelector.addGoal(2, new BackOffGoal());
        kickGoal = new KickGoal(this, false)
        {
            // It stands to lay, as in every goal it walks by
            @Override
            public boolean canUse()
            {
                return laying == 0 && super.canUse();
            }

            @Override
            public boolean canContinueToUse()
            {
                return laying == 0 && super.canContinueToUse();
            }
        };
        goalSelector.addGoal(3, kickGoal);
        goalSelector.addGoal(4, new HuntGoal());
        goalSelector.addGoal(5, new ReturnToPostGoal());
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** @return how many times the way it shows glances, 0 to 2: its aiming line while it lays, the streak of its last round after */
    public int bends()
    {
        return entityData.get(DATA_BENDS) & 3;
    }

    /** @return where the way it shows glances the n-th time */
    public Vec3 bend(int n)
    {
        return UnderwayShots.vec(entityData.get(n == 0 ? DATA_BEND_A : DATA_BEND_B));
    }

    /** @return the axis (0 x, 1 y, 2 z) of the face the n-th glance strikes */
    public int bendAxis(int n)
    {
        return (entityData.get(DATA_BENDS) >> (2 + n * 3)) & 3;
    }

    /** @return whether the face the n-th glance strikes looks the positive way along its axis */
    public boolean bendFacesPositive(int n)
    {
        return ((entityData.get(DATA_BENDS) >> (4 + n * 3)) & 1) != 0;
    }

    /** @return ticks left of its swing as it clubs, 0 when it does not */
    public int clubTicks()
    {
        return entityData.get(DATA_CLUB);
    }

    /** @return whether it is laying a shot */
    public boolean isLaying()
    {
        return laying > 0;
    }

    /** @return how many players it knows of now */
    public int knownCount()
    {
        return known.size();
    }

    /** Where its rifle turns at its shoulder, the way it faces: the way found leaves from here. */
    private Vec3 rifle()
    {
        var ahead = Vec3.directionFromRotation(0, yBodyRot);
        // Its right, as it faces
        return position().add(ahead.x * RIFLE_AHEAD - ahead.z * RIFLE_RIGHT, RIFLE_HEIGHT, ahead.z * RIFLE_AHEAD + ahead.x * RIFLE_RIGHT);
    }

    @Override
    public Vec3 muzzle()
    {
        return rifle().add(Vec3.directionFromRotation(getXRot(), getYHeadRot()).scale(RIFLE_REACH));
    }

    @Override
    protected Vec3 vent()
    {
        var back = Vec3.directionFromRotation(0, yBodyRot).scale(-0.3);
        return position().add(back.x, getBbHeight() * 0.7, back.z);
    }

    @Override
    protected void serverTick(ServerLevel level)
    {
        FightParties.tick(this);
        playRings(level);
        if (!isUnderPressure())
        {
            stopLay();
            known.clear();
            return;
        }
        if (backOff > 0)
            backOff--;
        if (tickCount % 5 == 0)
            listen(level);
        var target = knownTarget(level);
        if (target != null && getTarget() != target)
            setTarget(target);

        if (laying > 0)
        {
            lay(level);
            return;
        }
        if (clubTicks() > 0)
            return;
        if (--nextSpot <= 0)
        {
            nextSpot = SecurityBalance.GUNLAYER_SPOT_EVERY;
            spot(level, target);
        }
        // Once begun on a wall, it brings it down before it lays again
        if (target != null && --nextLay <= 0 && backOff <= 0 && !kickGoal.isKicking())
            nextLay = startLay(level, target) ? 0 : RETRY_TICKS;
    }

    /** Learns of every player it sees, and of every one near enough to hear who isn't sneaking, and of whom an eye of its section reports. */
    private void listen(ServerLevel level)
    {
        long now = level.getGameTime();
        known.values().removeIf(until -> until < now);
        double sight = SecurityBalance.GUNLAYER_SIGHT;
        for (var player : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(sight), EntitySelector.NO_CREATIVE_OR_SPECTATOR))
        {
            double distance = player.distanceTo(this);
            if (!player.isAlive() || distance > sight)
                continue;
            boolean heard = distance <= SecurityBalance.GUNLAYER_HEARING && !player.isDiscrete();
            if (heard || hasLineOfSight(player))
                know(player, now);
        }
        if (getTarget() instanceof Player player && hasLineOfSight(player))
            know(player, now);
        var reported = link().spotted(level, this, position());
        if (reported != null)
            know(reported, now);
    }

    private void know(Player player, long now)
    {
        known.put(player.getUUID(), now + SecurityBalance.GUNLAYER_KNOWS_FOR);
    }

    /** @return whom it lays on: whom it hunts if it still knows of them, else the nearest player it knows of */
    private @Nullable Player knownTarget(ServerLevel level)
    {
        if (getTarget() instanceof Player hunted && known.containsKey(hunted.getUUID()) && hunted.isAlive() && !hunted.isSpectator() && !hunted.isCreative())
            return hunted;
        Player nearest = null;
        for (var id : known.keySet())
        {
            var player = level.getPlayerByUUID(id);
            if (player != null && player.isAlive() && !player.isSpectator() && !player.isCreative() && (nearest == null || player.distanceToSqr(this) < nearest.distanceToSqr(this)))
                nearest = player;
        }
        return nearest;
    }

    private IronGrid grid(ServerLevel level)
    {
        if (grid == null || grid.isOlderThan(level, GRID_KEPT))
            grid = new IronGrid(level);
        return grid;
    }

    private static List<Vec3> aimPoints(Player player)
    {
        var points = new ArrayList<Vec3>(AIM_POINTS.length);
        for (double share : AIM_POINTS)
            points.add(player.position().add(0, player.getBbHeight() * share, 0));
        return points;
    }

    private RicochetPath.@Nullable Path wayTo(ServerLevel level, Player player)
    {
        return RicochetPath.find(grid(level), rifle(), aimPoints(player), SecurityBalance.GUNLAYER_GLANCES, SecurityBalance.GUNLAYER_RANGE);
    }

    /** @return whether it found a way to a player and started laying on it */
    private boolean startLay(ServerLevel level, Player player)
    {
        var way = wayTo(level, player);
        if (way == null)
            return false;
        laidOn = player;
        laid = way;
        laying = 1;
        getNavigation().stop();
        show(way);
        level.playSound(null, getX(), getY() + EYE_HEIGHT, getZ(), VoidHeartSounds.GUNLAYER_LAY, getSoundSource(), 1.2F, 1.0F);
        return true;
    }

    /** Holds its line on whom it lays on, laying it again as they move until the last of it, then fires along it. */
    private void lay(ServerLevel level)
    {
        getNavigation().stop();
        var target = laidOn;
        boolean follows = laying <= SecurityBalance.GUNLAYER_LAY_TICKS - SecurityBalance.GUNLAYER_LOCK_TICKS;
        if (follows && laying % RELAY_EVERY == 0 && target != null && target.isAlive() && !target.isSpectator() && !target.isCreative())
        {
            // Out of every way, it keeps its last line, which a quick step leaves empty
            var way = wayTo(level, target);
            if (way != null)
                laid = way;
        }
        if (laid != null)
            show(laid);
        if (++laying <= SecurityBalance.GUNLAYER_LAY_TICKS)
            return;
        if (laid != null)
            fire(level, laid);
        stopLay();
        nextLay = SecurityBalance.GUNLAYER_LAY_EVERY - SecurityBalance.GUNLAYER_LAY_TICKS;
    }

    /** Turns its rifle along a way's first leg and shows the whole way. */
    private void show(RicochetPath.Path way)
    {
        face(way.heading());
        showBends(way.glances());
        showAim(way.to(), laying);
    }

    private void face(Vec3 heading)
    {
        float yaw = (float) (Mth.atan2(heading.z, heading.x) * Mth.RAD_TO_DEG) - 90;
        float pitch = (float) -(Mth.atan2(heading.y, heading.horizontalDistance()) * Mth.RAD_TO_DEG);
        setYRot(yaw);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
        setXRot(pitch);
    }

    private void showBends(List<RicochetPath.Glance> glances)
    {
        int bends = Math.min(2, glances.size());
        int packed = bends;
        for (int n = 0; n < bends; n++)
        {
            var glance = glances.get(n);
            var at = glance.at();
            entityData.set(n == 0 ? DATA_BEND_A : DATA_BEND_B, new Vector3f((float) at.x, (float) at.y, (float) at.z));
            packed |= (glance.axis() | (glance.sign() > 0 ? 4 : 0)) << (2 + n * 3);
        }
        entityData.set(DATA_BENDS, packed);
    }

    private void stopLay()
    {
        laying = 0;
        laidOn = null;
        laid = null;
        if (aimTicks() > 0)
            showAim(Vec3.ZERO, 0);
    }

    /**
     * Fires along a way's first leg. The round flies as the fort's iron stands now, glancing as it may and losing some bite each time, strikes the first
     * player on its way, or else whatever it stops against, which cooks or ruptures.
     */
    private void fire(ServerLevel level, RicochetPath.Path way)
    {
        var flight = RicochetPath.fly(new IronGrid(level), way.from(), way.heading(), SecurityBalance.GUNLAYER_GLANCES, SecurityBalance.GUNLAYER_RANGE + 8);
        var points = flight.points();
        var source = damageSources().mobAttack(this);
        Vec3 end = flight.end();
        int legs = points.size() - 1;
        LivingEntity struck = null;
        int glances = 0;
        for (int leg = 0; leg < legs && struck == null; leg++)
        {
            var from = points.get(leg);
            var to = points.get(leg + 1);
            double nearest = Double.MAX_VALUE;
            for (var player : UnderwayShots.bodiesIn(level, new AABB(from, to).inflate(1)))
            {
                var hit = player.getBoundingBox().inflate(ROUND_WIDTH).clip(from, to);
                if (hit.isPresent() && hit.get().distanceToSqr(from) < nearest)
                {
                    nearest = hit.get().distanceToSqr(from);
                    struck = player;
                    end = hit.get();
                }
            }
            glances = leg;
            if (struck == null && leg < flight.glances().size())
                glance(level, flight.glances().get(leg));
        }
        showBends(flight.glances().subList(0, Math.min(glances, flight.glances().size())));
        showShot(end);
        var muzzle = muzzle();
        UnderwayShots.puff(level, muzzle);
        level.playSound(null, muzzle.x, muzzle.y, muzzle.z, VoidHeartSounds.GUNLAYER_SHOT, getSoundSource(), 2.5F, 1.0F);
        level.sendParticles(ParticleTypes.CRIT, end.x, end.y, end.z, 4, 0.05, 0.05, 0.05, 0.2);
        level.sendParticles(ParticleTypes.SMOKE, end.x, end.y, end.z, 2, 0.05, 0.05, 0.05, 0.01);
        if (struck != null)
        {
            float damage = SecurityBalance.GUNLAYER_ROUND - SecurityBalance.GUNLAYER_GLANCE_LOSS * glances;
            // The armour piercing type also passes shields, so a shield gets its say with an ordinary hit first
            if (struck.applyItemBlocking(level, source, damage) <= 0)
                struck.hurtServer(level, damageSources().source(UnderwayShots.DAMAGE, this), damage);
            return;
        }
        var stopped = flight.struck();
        if (stopped != null)
            UnderwayBlasts.shot(level, new BlockPos(stopped[0], stopped[1], stopped[2]));
    }

    /** Sparks fly where a round glances, with the whine of it going on. */
    private void glance(ServerLevel level, RicochetPath.Glance glance)
    {
        var at = glance.at();
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 8, 0.05, 0.05, 0.05, 0.25);
        level.playSound(null, at.x, at.y, at.z, VoidHeartSounds.GUNLAYER_GLANCE, getSoundSource(), 1.6F, 0.9F + random.nextFloat() * 0.3F);
    }

    /** Ranges with a harmless round that rings off the iron it meets, at whom it hunts or straight ahead, heard ping by ping and then its echo. */
    private void spot(ServerLevel level, @Nullable Player target)
    {
        var heading = target != null ? target.getBoundingBox().getCenter().subtract(rifle()) : Vec3.directionFromRotation(0, getYHeadRot());
        if (heading.lengthSqr() < 1.0E-4)
            return;
        var flight = RicochetPath.fly(grid(level), rifle(), heading.normalize(), SecurityBalance.GUNLAYER_GLANCES, SPOT_RANGE);
        long now = level.getGameTime();
        var muzzle = muzzle();
        rings.add(new Ring(now, muzzle, VoidHeartSounds.GUNLAYER_PING, 1.4F, 1.0F));
        double travelled = 0;
        var points = flight.points();
        for (int i = 1; i < points.size(); i++)
        {
            travelled += points.get(i - 1).distanceTo(points.get(i));
            long at = now + 1 + (long) (travelled / RING_SPEED);
            boolean last = i == points.size() - 1;
            if (!last || flight.struckKind() == RicochetPath.Kind.IRON)
                rings.add(new Ring(at, points.get(i), VoidHeartSounds.GUNLAYER_PING, 1.1F, 1.15F + 0.1F * i));
        }
        rings.add(new Ring(now + 4 + (long) (travelled / RING_SPEED), flight.end(), VoidHeartSounds.GUNLAYER_ECHO, 1.0F, 1.0F));
        for (var glance : flight.glances())
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, glance.at().x, glance.at().y, glance.at().z, 3, 0.03, 0.03, 0.03, 0.1);
    }

    private void playRings(ServerLevel level)
    {
        if (rings.isEmpty())
            return;
        long now = level.getGameTime();
        rings.removeIf(ring ->
        {
            if (ring.at() > now)
                return false;
            level.playSound(null, ring.where().x, ring.where().y, ring.where().z, ring.sound(), getSoundSource(), ring.volume(), ring.pitch());
            return true;
        });
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        boolean hurt = super.hurtServer(level, source, damage);
        // It knows of whoever struck it
        if (hurt && source.getEntity() instanceof Player player && !player.isCreative() && !player.isSpectator())
            know(player, level.getGameTime());
        return hurt;
    }

    @Override
    protected void wreck(ServerLevel level)
    {
        super.wreck(level);
        stopLay();
        // Its rangefinder's lenses burst
        var eye = getEyePosition();
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, eye.x, eye.y, eye.z, 16, 0.15, 0.15, 0.15, 0.25);
        level.playSound(null, eye.x, eye.y, eye.z, SoundEvents.GLASS_BREAK, getSoundSource(), 1.0F, 1.3F);
    }

    @Override
    protected void clientTick()
    {
        shoulderO = shoulder;
        lensesO = lenses;
        float laid = aimTicks() > 0 || tracer > 0 ? 1 : 0;
        shoulder += (laid - shoulder) * 0.3F;
        // Its lenses turn as it ranges, and settle once its line is laid
        boolean locked = aimTicks() > SecurityBalance.GUNLAYER_LAY_TICKS - SecurityBalance.GUNLAYER_LOCK_TICKS;
        if (aimTicks() > 0 && !locked)
            lenses += 0.35F;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.store("fight_party", FightParty.CODEC, fightParty);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        input.read("fight_party", FightParty.CODEC).ifPresent(fightParty::copyFrom);
    }

    /** Clubs whoever comes within reach with its rifle's butt, a shove behind the blow, then backs off. */
    private class ClubGoal extends Goal
    {
        private int swing;

        ClubGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            var target = getTarget();
            return target != null && target.isAlive() && laying == 0 && backOff <= 0 && distanceTo(target) <= SecurityBalance.GUNLAYER_CLUB_REACH + target.getBbWidth() / 2
                    && getSensing().hasLineOfSight(target);
        }

        @Override
        public boolean canContinueToUse()
        {
            return swing > 0;
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void start()
        {
            getNavigation().stop();
            faceTarget();
            swing = SecurityBalance.GUNLAYER_CLUB_TICKS;
            entityData.set(DATA_CLUB, swing);
            level().playSound(null, getX(), getY(), getZ(), VoidHeartSounds.GUNLAYER_LAY, getSoundSource(), 0.8F, 0.6F);
        }

        @Override
        public void tick()
        {
            // Running goals tick between the checks that would stop them, so a swing already over must not sync below 0
            if (swing <= 0)
                return;
            var target = getTarget();
            // It turns on whoever stepped up beside or behind it, so the blow and its throw go their way
            faceTarget();
            swing--;
            entityData.set(DATA_CLUB, swing);
            if (swing != SecurityBalance.GUNLAYER_CLUB_TICKS / 4 || target == null)
                return;
            Gunlayer.this.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
            var level = (ServerLevel) level();
            level.playSound(null, getX(), getY() + 1.4, getZ(), VoidHeartSounds.GUNLAYER_CLUB, getSoundSource(), 1.4F, 1.0F);
            if (distanceTo(target) > SecurityBalance.GUNLAYER_CLUB_REACH + target.getBbWidth() / 2 + 0.5)
                return;
            if (doHurtTarget(level, target))
            {
                var away = target.position().subtract(position()).horizontal().normalize().scale(SHOVE);
                target.push(away.x, 0.25, away.z);
                target.needsSync = true;
            }
        }

        private void faceTarget()
        {
            var target = getTarget();
            if (target == null)
                return;
            var heading = target.position().subtract(position()).horizontal();
            if (heading.lengthSqr() > 1.0E-4)
                face(heading);
        }

        @Override
        public void stop()
        {
            swing = 0;
            entityData.set(DATA_CLUB, 0);
            backOff = SecurityBalance.GUNLAYER_BACK_OFF_TICKS;
            // Backed off, it lays again at once
            nextLay = Math.min(nextLay, SecurityBalance.GUNLAYER_BACK_OFF_TICKS);
        }
    }

    /** Steps back from whom it clubbed, to lay on them from further off. */
    private class BackOffGoal extends Goal
    {
        BackOffGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            return backOff > 0 && laying == 0 && getTarget() != null;
        }

        @Override
        public boolean canContinueToUse()
        {
            return backOff > 0 && laying == 0 && !getNavigation().isDone();
        }

        @Override
        public void start()
        {
            var target = getTarget();
            var away = target == null ? null : DefaultRandomPos.getPosAway(Gunlayer.this, 8, 3, target.position());
            if (away != null)
                getNavigation().moveTo(away.x, away.y, away.z, 1.3);
        }

        @Override
        public void stop()
        {
            getNavigation().stop();
        }
    }

    /** Closes on whom it knows of while it has no way to them, and stands once it has. */
    private class HuntGoal extends Goal
    {
        private int repath;

        HuntGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            var target = getTarget();
            return target != null && target.isAlive() && laying == 0 && backOff <= 0 && clubTicks() == 0;
        }

        @Override
        public boolean canContinueToUse()
        {
            return canUse();
        }

        @Override
        public void tick()
        {
            var target = getTarget();
            if (target == null || --repath > 0)
                return;
            repath = RETRY_TICKS;
            // Seen and near enough, it stands and waits for its lay; else it closes in
            if (distanceTo(target) < SecurityBalance.GUNLAYER_HEARING && hasLineOfSight(target))
                getNavigation().stop();
            else
                getNavigation().moveTo(target, 1.0);
        }

        @Override
        public void stop()
        {
            getNavigation().stop();
        }
    }
}
