package net.voxelindustry.voidheart.common.content.atelier.mess;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.atelier.AtelierStarFloorBlock;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessTactics.Action;
import net.voxelindustry.voidheart.common.content.mob.Automaton;
import net.voxelindustry.voidheart.common.content.underway.security.UnderwayShots;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.atelier.AtelierPlan;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.content.atelier.mess.AtelierBalance.*;

/**
 * The Kernacian Mess, the last automaton Kernacien left to keep his atelier: a tall frame of the Dragoons' void metal with four arms, each of a
 * different build, holding two swords, a steam arbalest and a steam hammer. It stands dormant on the star chart until someone steps onto it, and
 * never leaves it. Its choices come from {@link MessTactics} and the floor's breaking from {@link MessFloor}; this plays them out.
 */
public class KernacianMess extends Automaton
{
    /** Scalding steam from a broken tile: armour doesn't stop it, Protection does. */
    public static final ResourceKey<DamageType> STEAM = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "atelier_steam"));
    public static final ResourceKey<DamageType> BOLT = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "mess_bolt"));

    /** The entity event that tells clients a bolt flew, to the spot synced with it. */
    public static final byte LOOSED = 71;

    private static final EntityDataAccessor<Integer> DATA_ACTION = SynchedEntityData.defineId(KernacianMess.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Vector3fc> DATA_SPOT = SynchedEntityData.defineId(KernacianMess.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Integer> DATA_RELOAD = SynchedEntityData.defineId(KernacianMess.class, EntityDataSerializers.INT);

    /** Where its arbalest's bolt leaves, as right, up and forward from its feet. */
    private static final double[] MUZZLE = { 0.55, 2.4, 1.2 };
    private static final double TARGET_REACH = 36;
    private static final double STAND_REACH = 2.5;
    private static final int STEAM_PUFFS = 6;

    private final ServerBossEvent bossEvent = new ServerBossEvent(UUID.randomUUID(), getDisplayName(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
    private final LongOpenHashSet broken = new LongOpenHashSet();
    private final Set<UUID> caughtByRing = new HashSet<>();

    private int actionTicks;
    private @Nullable Vec3 centre;
    private int floorY = Integer.MIN_VALUE;
    private int twinCutCooldown;
    private int hammerCooldown;
    private int sinceLeap;
    private int leapInterval = LEAP_INTERVAL_MIN;
    private int outOfReach;
    private boolean favourHammer;
    private Vec3 leapFrom = Vec3.ZERO;
    private Vec3 leapTo = Vec3.ZERO;

    /** On the client: when it saw its action last change, by its own tick count, so poses run from what it saw. */
    public int actionSeenAt;
    public int loosedSeenAt = Integer.MIN_VALUE;
    /** When it saw a hammer blow or a landing end, from which its hammer cools. */
    public int cooledSeenAt = -100_000;
    private Action seenAction = Action.DORMANT;

    public KernacianMess(EntityType<? extends KernacianMess> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
        bossEvent.setVisible(false);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, TWIN_CUT_DAMAGE, SPEED)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.ARMOR_TOUGHNESS, TOUGHNESS)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.STEP_HEIGHT, 1.05)
                .add(Attributes.FOLLOW_RANGE, TARGET_REACH);
    }

    /**
     * Stands it dormant over the middle of a star chart.
     *
     * @param centre the middle of the star chart, over its floor
     */
    public void standDormant(Vec3 centre, int floorY, float yaw)
    {
        this.centre = centre;
        this.floorY = floorY;
        snapTo(centre.x, floorY + 1, centre.z, yaw, 0);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
        act(Action.DORMANT);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_ACTION, Action.DORMANT.ordinal());
        builder.define(DATA_SPOT, new Vector3f());
        builder.define(DATA_RELOAD, 0);
    }

    @Override
    protected void registerGoals()
    {
    }

    @Override
    protected VoidHeartSounds.MobSounds sounds()
    {
        return VoidHeartSounds.KERNACIAN_DRAGOON;
    }

    public Action action()
    {
        return Action.values()[entityData.get(DATA_ACTION)];
    }

    /** @return where its hammer will fall, where it will land, or where it aims, as the action it is in has it */
    public Vec3 spot()
    {
        var spot = entityData.get(DATA_SPOT);
        return new Vec3(spot.x(), spot.y(), spot.z());
    }

    public int reloadTicks()
    {
        return entityData.get(DATA_RELOAD);
    }

    public LongOpenHashSet brokenTiles()
    {
        return broken;
    }

    public int floorY()
    {
        return floorY;
    }

    private void act(Action action)
    {
        actionTicks = 0;
        entityData.set(DATA_ACTION, action.ordinal());
    }

    private void spot(Vec3 spot)
    {
        entityData.set(DATA_SPOT, new Vector3f((float) spot.x, (float) spot.y, (float) spot.z));
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor)
    {
        super.onSyncedDataUpdated(accessor);
        if (DATA_ACTION.equals(accessor))
        {
            if (seenAction == Action.HAMMER || seenAction == Action.WEDGED)
                cooledSeenAt = tickCount;
            seenAction = action();
            actionSeenAt = tickCount;
        }
    }

    @Override
    public void handleEntityEvent(byte event)
    {
        if (event == LOOSED)
            loosedSeenAt = tickCount;
        else
            super.handleEntityEvent(event);
    }

    /** Forces an action for review, as if it had chosen it against its current target. */
    public void perform(Action action)
    {
        if (!(level() instanceof ServerLevel level))
            return;
        if (action == Action.WAKING || action == Action.DORMANT)
        {
            act(action);
            return;
        }
        var target = target(level);
        if (target != null)
            start(level, action, target);
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (centre == null)
        {
            centre = position();
            floorY = getBlockY() - 1;
        }
        if (twinCutCooldown > 0)
            twinCutCooldown--;
        if (hammerCooldown > 0)
            hammerCooldown--;
        if (reloadTicks() > 0)
            entityData.set(DATA_RELOAD, reloadTicks() - 1);
        sinceLeap++;
        actionTicks++;
        vent(level);

        var target = target(level);
        setTarget(target);
        var action = action();
        switch (action)
        {
            case DORMANT -> dormant(level);
            case WAKING ->
            {
                if (actionTicks == 1 || actionTicks % 20 == 0)
                    steam(level, STEAM_PUFFS);
                if (actionTicks >= WAKE_TICKS)
                    act(Action.STALKING);
            }
            case STALKING -> stalk(level, target);
            case TWIN_CUT -> twinCut(level, target);
            case HAMMER -> hammer(level);
            case ARBALEST -> arbalest(level, target);
            case CROUCH -> crouch(level, target);
            case LEAP -> leap(level);
            case WEDGED ->
            {
                if (actionTicks >= WEDGED_TICKS)
                    act(Action.STALKING);
            }
        }
        keepOnTheChart();
        bossEvent.setProgress(getHealth() / getMaxHealth());
        bossEvent.setVisible(action != Action.DORMANT);
    }

    private void dormant(ServerLevel level)
    {
        getNavigation().stop();
        for (var player : level.getEntitiesOfClass(Player.class, new AABB(centre, centre).inflate(AtelierPlan.ARENA_RADIUS, 4, AtelierPlan.ARENA_RADIUS), this::wakesIt))
        {
            act(Action.WAKING);
            level.playSound(null, blockPosition(), SoundEvents.PISTON_EXTEND, SoundSource.HOSTILE, 2, 0.5F);
            return;
        }
    }

    /** @return whether someone treads the star chart, which wakes it */
    private boolean wakesIt(Player player)
    {
        return !player.isCreative() && !player.isSpectator() && onTheChart(player.position()) && player.getY() < floorY + 4;
    }

    private void stalk(ServerLevel level, @Nullable LivingEntity target)
    {
        if (target == null)
        {
            getNavigation().stop();
            return;
        }
        getLookControl().setLookAt(target, 30, 30);
        boolean onFloor = onTheChart(target.position()) && target.getY() < floorY + 4;
        double distance = horizontal(target);
        boolean reachable = onFloor && distance <= LEAP_FAR && target.getY() < getY() + 2;
        outOfReach = reachable ? 0 : outOfReach + 1;
        var next = MessTactics.choose(new MessTactics.Situation(distance, onFloor, sinceLeap, leapInterval, outOfReach, twinCutCooldown == 0, hammerCooldown == 0,
                reloadTicks() == 0, favourHammer));
        if (next != Action.STALKING)
        {
            start(level, next, target);
            return;
        }
        var goal = clamp(target.position());
        if (horizontalTo(goal) > STAND_REACH)
            getNavigation().moveTo(goal.x, floorY + 1, goal.z, 1);
        else
            getNavigation().stop();
    }

    private void start(ServerLevel level, Action action, LivingEntity target)
    {
        getNavigation().stop();
        act(action);
        switch (action)
        {
            case HAMMER ->
            {
                favourHammer = false;
                var way = new Vec3(target.getX() - getX(), 0, target.getZ() - getZ());
                way = way.lengthSqr() < 1.0E-4 ? getLookAngle() : way.normalize();
                spot(clamp(position().add(way.scale(HAMMER_SPOT))).with(net.minecraft.core.Direction.Axis.Y, floorY + 1));
                faceTowards(target);
                caughtByRing.clear();
            }
            case TWIN_CUT ->
            {
                favourHammer = true;
                faceTowards(target);
            }
            case ARBALEST -> spot(target.getBoundingBox().getCenter());
            case CROUCH -> steam(level, STEAM_PUFFS);
            default ->
            {
            }
        }
    }

    private void twinCut(ServerLevel level, @Nullable LivingEntity target)
    {
        if (actionTicks < TWIN_CUT_WINDUP && target != null)
            faceTowards(target);
        if (actionTicks == TWIN_CUT_WINDUP || actionTicks == TWIN_CUT_WINDUP + TWIN_CUT_SECOND_BLADE)
        {
            level.playSound(null, blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.5F, 0.6F);
            for (var body : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(TWIN_CUT_REACH, 1, TWIN_CUT_REACH), this::canStrike))
            {
                if (!MessTactics.inCut(getYRot(), body.getX() - getX(), body.getZ() - getZ()))
                    continue;
                // Both blades can land: the second isn't lost to the moment of grace after the first
                body.damageCooldownTime = 0;
                body.hurtServer(level, damageSources().mobAttack(this), TWIN_CUT_DAMAGE);
            }
        }
        if (actionTicks >= MessTactics.duration(Action.TWIN_CUT))
        {
            twinCutCooldown = TWIN_CUT_COOLDOWN;
            act(Action.STALKING);
        }
    }

    private void hammer(ServerLevel level)
    {
        var spot = spot();
        if (actionTicks == HAMMER_WINDUP)
        {
            level.playSound(null, BlockPos.containing(spot), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 2, 0.5F);
            level.sendParticles(ParticleTypes.EXPLOSION, spot.x, spot.y, spot.z, 1, 0, 0, 0, 0);
            for (var body : level.getEntitiesOfClass(LivingEntity.class, new AABB(spot, spot).inflate(HAMMER_HIT_RADIUS, 2, HAMMER_HIT_RADIUS), this::canStrike))
            {
                if (horizontal(body, spot) <= HAMMER_HIT_RADIUS)
                {
                    if (body.hurtServer(level, damageSources().mobAttack(this), HAMMER_DAMAGE))
                        body.igniteForSeconds(HAMMER_BURN_SECONDS);
                    caughtByRing.add(body.getUUID());
                }
            }
            crack(level, Mth.floor(spot.x), Mth.floor(spot.z), 1);
        }
        int sinceSlam = actionTicks - HAMMER_WINDUP;
        if (sinceSlam > 0)
        {
            for (var body : level.getEntitiesOfClass(LivingEntity.class, new AABB(spot, spot).inflate(SHOCKWAVE_RADIUS + 1, 2, SHOCKWAVE_RADIUS + 1), this::canStrike))
            {
                if (body.onGround() && !caughtByRing.contains(body.getUUID()) && MessTactics.caughtByRing(horizontal(body, spot), sinceSlam))
                {
                    caughtByRing.add(body.getUUID());
                    body.hurtServer(level, damageSources().mobAttack(this), SHOCKWAVE_DAMAGE);
                }
            }
        }
        if (actionTicks >= MessTactics.duration(Action.HAMMER))
        {
            hammerCooldown = HAMMER_COOLDOWN;
            act(Action.STALKING);
        }
    }

    private void arbalest(ServerLevel level, @Nullable LivingEntity target)
    {
        if (actionTicks < ARBALEST_AIM && target != null)
        {
            faceTowards(target);
            spot(target.getBoundingBox().getCenter());
        }
        if (actionTicks == ARBALEST_AIM)
            loose(level);
        if (actionTicks >= MessTactics.duration(Action.ARBALEST))
            act(Action.STALKING);
    }

    /** Looses a bolt along the line it showed. A raised shield stops it but is knocked out of use for a moment. */
    private void loose(ServerLevel level)
    {
        var muzzle = muzzle();
        var aim = spot();
        level.playSound(null, BlockPos.containing(muzzle), SoundEvents.CROSSBOW_SHOOT, SoundSource.HOSTILE, 2, 0.5F);
        UnderwayShots.puff(level, muzzle);
        var way = aim.subtract(muzzle);
        var reach = muzzle.add(way.normalize().scale(ARBALEST_MAX + 4));
        var end = level.clip(new net.minecraft.world.level.ClipContext(muzzle, reach, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, this)).getLocation();
        Player struck = null;
        double nearest = Double.MAX_VALUE;
        for (var player : level.getEntitiesOfClass(Player.class, new AABB(muzzle, end).inflate(1), this::canStrike))
        {
            var hit = player.getBoundingBox().inflate(ARBALEST_BOLT_WIDTH).clip(muzzle, end);
            if (hit.isPresent() && hit.get().distanceToSqr(muzzle) < nearest)
            {
                nearest = hit.get().distanceToSqr(muzzle);
                struck = player;
                end = hit.get();
            }
        }
        spot(end);
        level.broadcastEntityEvent(this, LOOSED);
        entityData.set(DATA_RELOAD, ARBALEST_RELOAD + ARBALEST_RECOVER);
        if (struck == null)
            return;
        var source = damageSources().source(BOLT, this);
        if (struck.applyItemBlocking(level, source, ARBALEST_DAMAGE) > 0)
        {
            var shield = struck.getItemBlockingWith();
            var blocks = shield == null ? null : shield.get(DataComponents.BLOCKS_ATTACKS);
            if (blocks != null)
                blocks.disable(level, struck, ARBALEST_SHIELD_SECONDS, shield);
            return;
        }
        struck.hurtServer(level, source, ARBALEST_DAMAGE);
    }

    private void crouch(ServerLevel level, @Nullable LivingEntity target)
    {
        if (target != null)
        {
            faceTowards(target);
            spot(clamp(target.position()).with(net.minecraft.core.Direction.Axis.Y, floorY + 1));
        }
        if (actionTicks % 6 == 0)
            steam(level, 2);
        if (actionTicks < LEAP_CROUCH)
            return;
        leapFrom = position();
        leapTo = spot();
        level.playSound(null, blockPosition(), SoundEvents.PISTON_EXTEND, SoundSource.HOSTILE, 2, 0.4F);
        steam(level, STEAM_PUFFS * 2);
        noPhysics = true;
        act(Action.LEAP);
    }

    private void leap(ServerLevel level)
    {
        double t = Math.min(1, actionTicks / (double) LEAP_FLIGHT);
        var at = leapFrom.lerp(leapTo, t).add(0, MessTactics.leapHeight(t), 0);
        setDeltaMovement(at.subtract(position()));
        setPos(at);
        if (t < 1)
            return;
        noPhysics = false;
        setDeltaMovement(Vec3.ZERO);
        setPos(leapTo);
        land(level);
        sinceLeap = 0;
        outOfReach = 0;
        leapInterval = LEAP_INTERVAL_MIN + getRandom().nextInt(LEAP_INTERVAL_SPREAD + 1);
        act(Action.WEDGED);
    }

    /** It comes down hammer first: those near it are struck, those farther thrown back, and the tiles round it crack. */
    private void land(ServerLevel level)
    {
        level.playSound(null, blockPosition(), SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.HOSTILE, 2, 0.6F);
        level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 2, 0.5, 0, 0.5, 0);
        for (var body : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(LEAP_KNOCKBACK_RADIUS, 2, LEAP_KNOCKBACK_RADIUS), this::canStrike))
        {
            double distance = horizontal(body);
            if (distance > LEAP_KNOCKBACK_RADIUS)
                continue;
            if (distance <= LEAP_HIT_RADIUS && body.hurtServer(level, damageSources().mobAttack(this), LEAP_DAMAGE))
                body.igniteForSeconds(HAMMER_BURN_SECONDS);
            body.knockback(LEAP_KNOCKBACK, getX() - body.getX(), getZ() - body.getZ(), damageSources().mobAttack(this), LEAP_DAMAGE);
            if (body instanceof ServerPlayer player)
                player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(player));
        }
        for (var crack : MessFloor.landing(getX(), getZ()).entrySet())
            crack(level, MessFloor.unpackX(crack.getKey()), MessFloor.unpackZ(crack.getKey()), crack.getValue());
    }

    /** Worsens a tile of the star chart, if one lies there. A tile that breaks starts to vent. */
    private void crack(ServerLevel level, int x, int z, int by)
    {
        var pos = new BlockPos(x, floorY, z);
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof AtelierStarFloorBlock))
            return;
        int was = state.getValue(AtelierStarFloorBlock.CRACK);
        int now = MessFloor.worsen(was, by);
        if (now == was)
            return;
        level.setBlock(pos, state.setValue(AtelierStarFloorBlock.CRACK, now), Block.UPDATE_CLIENTS);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), x + 0.5, floorY + 1, z + 0.5, 12, 0.3, 0.1, 0.3, 0.1);
        if (now == MessFloor.BROKEN)
            broken.add(MessFloor.pack(x, z));
    }

    /** Each broken tile hisses a warning, then jets scalding steam three blocks high, on a beat of its own. Its own steam doesn't harm it. */
    private void vent(ServerLevel level)
    {
        long time = level.getGameTime();
        for (long tile : broken)
        {
            int x = MessFloor.unpackX(tile), z = MessFloor.unpackZ(tile);
            var phase = MessFloor.vent(x, z, time);
            if (phase == MessFloor.Vent.IDLE)
                continue;
            if (MessFloor.startsHiss(x, z, time))
            {
                level.playSound(null, new BlockPos(x, floorY, z), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 0.7F);
                level.sendParticles(ParticleTypes.POOF, x + 0.5, floorY + 0.8, z + 0.5, 3, 0.2, 0.05, 0.2, 0.01);
            }
            if (phase != MessFloor.Vent.JET)
                continue;
            if (time % 2 == 0)
                level.sendParticles(ParticleTypes.CLOUD, x + 0.5, floorY + 0.6, z + 0.5, 0, 0, 1, 0, 0.35);
            if (!MessFloor.scalds(x, z, time))
                continue;
            var column = new AABB(x, floorY, z, x + 1, floorY + 1 + VENT_HEIGHT, z + 1);
            for (var body : level.getEntitiesOfClass(LivingEntity.class, column, body -> body != this && body.isAlive()))
                body.hurtServer(level, damageSources().source(STEAM), VENT_DAMAGE);
        }
    }

    private boolean canStrike(LivingEntity body)
    {
        return body != this && body.isAlive() && !(body instanceof Player player && (player.isCreative() || player.isSpectator()));
    }

    private @Nullable LivingEntity target(ServerLevel level)
    {
        if (centre == null)
            return null;
        var current = getTarget();
        if (current instanceof Player player && valid(player))
            return current;
        Player nearest = null;
        double best = Double.MAX_VALUE;
        for (var player : level.getEntitiesOfClass(Player.class, new AABB(centre, centre).inflate(AtelierPlan.BALCONY_RADIUS + 2, TARGET_REACH, AtelierPlan.BALCONY_RADIUS + 2),
                this::valid))
        {
            double distance = player.distanceToSqr(this);
            if (distance < best)
            {
                best = distance;
                nearest = player;
            }
        }
        return nearest;
    }

    private boolean valid(Player player)
    {
        return player.isAlive() && !player.isCreative() && !player.isSpectator() && centre != null
               && Math.hypot(player.getX() - centre.x, player.getZ() - centre.z) <= AtelierPlan.BALCONY_RADIUS + 2 && player.getY() >= floorY;
    }

    private void faceTowards(LivingEntity target)
    {
        float yaw = (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    private Vec3 muzzle()
    {
        double yaw = Math.toRadians(getYRot());
        double forwardX = -Math.sin(yaw), forwardZ = Math.cos(yaw);
        return new Vec3(getX() + forwardX * MUZZLE[2] - forwardZ * MUZZLE[0], getY() + MUZZLE[1], getZ() + forwardZ * MUZZLE[2] + forwardX * MUZZLE[0]);
    }

    /** @return whether a place lies on the star chart, where it may stand */
    public boolean onTheChart(Vec3 at)
    {
        return centre != null && Math.hypot(at.x - centre.x, at.z - centre.z) <= AtelierPlan.ARENA_RADIUS;
    }

    /** @return the nearest place to a point it may stand on, inside the star chart's rim */
    private Vec3 clamp(Vec3 at)
    {
        if (centre == null)
            return at;
        double limit = AtelierPlan.ARENA_RADIUS - RIM_MARGIN;
        var offset = new Vec3(at.x - centre.x, 0, at.z - centre.z);
        if (offset.length() <= limit)
            return at;
        offset = offset.normalize().scale(limit);
        return new Vec3(centre.x + offset.x, at.y, centre.z + offset.z);
    }

    private void keepOnTheChart()
    {
        if (centre == null || action() == Action.LEAP)
            return;
        var kept = clamp(position());
        if (kept.distanceToSqr(position()) > 1.0E-4)
            setPos(kept.x, getY(), kept.z);
    }

    private double horizontal(LivingEntity body)
    {
        return Math.hypot(body.getX() - getX(), body.getZ() - getZ());
    }

    private static double horizontal(LivingEntity body, Vec3 from)
    {
        return Math.hypot(body.getX() - from.x, body.getZ() - from.z);
    }

    private double horizontalTo(Vec3 at)
    {
        return Math.hypot(at.x - getX(), at.z - getZ());
    }

    private void steam(ServerLevel level, int puffs)
    {
        double yaw = Math.toRadians(getYRot());
        double backX = Math.sin(yaw) * 0.5, backZ = -Math.cos(yaw) * 0.5;
        level.sendParticles(ParticleTypes.CLOUD, getX() + backX, getY() + 3.2, getZ() + backZ, puffs, 0.25, 0.2, 0.25, 0.04);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        // Held in its gantry it can't be harmed, nor by the steam it breaks loose
        if (action() == Action.DORMANT || source.is(STEAM))
            return false;
        return super.hurtServer(level, source, damage);
    }

    @Override
    public boolean causeFallDamage(double fallDistance, float multiplier, DamageSource source)
    {
        return false;
    }

    @Override
    public boolean isPushable()
    {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance)
    {
        return false;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player)
    {
        super.startSeenByPlayer(player);
        bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player)
    {
        super.stopSeenByPlayer(player);
        bossEvent.removePlayer(player);
    }

    public boolean isBossBarShownTo(ServerPlayer player)
    {
        return bossEvent.isVisible() && bossEvent.getPlayers().contains(player);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putInt("mess_action", action().ordinal());
        output.putInt("action_ticks", actionTicks);
        if (centre != null)
        {
            output.putDouble("centre_x", centre.x);
            output.putDouble("centre_y", centre.y);
            output.putDouble("centre_z", centre.z);
            output.putInt("floor_y", floorY);
        }
        output.putInt("since_leap", sinceLeap);
        output.putInt("leap_interval", leapInterval);
        output.store("broken", com.mojang.serialization.Codec.LONG.listOf(), java.util.List.copyOf(broken));
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        var action = Action.values()[Mth.clamp(input.getIntOr("mess_action", 0), 0, Action.values().length - 1)];
        // Caught in the air or mid-swing, it picks up from standing
        entityData.set(DATA_ACTION, (action == Action.DORMANT || action == Action.WAKING ? action : Action.STALKING).ordinal());
        actionTicks = input.getIntOr("action_ticks", 0);
        floorY = input.getIntOr("floor_y", Integer.MIN_VALUE);
        if (floorY != Integer.MIN_VALUE)
            centre = new Vec3(input.getDoubleOr("centre_x", getX()), input.getDoubleOr("centre_y", getY()), input.getDoubleOr("centre_z", getZ()));
        sinceLeap = input.getIntOr("since_leap", 0);
        leapInterval = input.getIntOr("leap_interval", LEAP_INTERVAL_MIN);
        broken.clear();
        input.read("broken", com.mojang.serialization.Codec.LONG.listOf()).ifPresent(broken::addAll);
    }
}
