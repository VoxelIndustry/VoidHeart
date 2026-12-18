package net.voxelindustry.voidheart.common.content.blight;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.WraithStain;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A mob slain by the scythe blight, raised as a wraith for its wielder. It takes the dead mob's shape and size, rises out of a stain of ink under the
 * corpse, glides through blocks at whatever its wielder last struck or whatever struck its wielder, and sinks back into the ground when its time is
 * up. What it kills counts as its wielder's kill. Never kept with the world.
 * One raised by the warp scythe is harder, and called to the Gathering it stoops on the foe its wielder looked at, holding it still while it waits its
 * turn, passes through it and sinks into its shadow, spent.
 */
public class HarvestWraith extends Mob
{
    public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "harvest_wraith"));
    /** A warp wraith passing through the foe of the Gathering, through armor. */
    public static final ResourceKey<DamageType> GATHERING = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "harvest_gathering"));
    /** Mobs that never rise, bosses above all. */
    public static final TagKey<EntityType<?>>   UNHARVESTABLE = TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "unharvestable"));

    private static final EntityDataAccessor<String>  DATA_SOURCE = SynchedEntityData.defineId(HarvestWraith.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Float>   DATA_SINK   = SynchedEntityData.defineId(HarvestWraith.class, EntityDataSerializers.FLOAT);
    /** The game time it was raised at, so every client counts its age alike, however late it began tracking it. */
    private static final EntityDataAccessor<Long>    DATA_RAISED = SynchedEntityData.defineId(HarvestWraith.class, EntityDataSerializers.LONG);
    /** The id of the foe of the Gathering it was called to, or -1, so clients flare its rim, lean it and hold the foe in ink hands. */
    private static final EntityDataAccessor<Integer> DATA_STOOP  = SynchedEntityData.defineId(HarvestWraith.class, EntityDataSerializers.INT);

    /** How far beside its target it stops, past both their sides. */
    private static final double STAND_OFF    = 0.25;
    /** How close to its wielder it stays when there is nothing to fight. */
    private static final double HEEL         = 3.5;
    /** How much of the wanted speed it takes each tick, so it glides rather than snaps. */
    private static final double STEER        = 0.3;
    /**
     * How far a wraith waiting its turn in the Gathering lifts over where it was called, give or take half the spread, and how much of the way there it
     * goes each tick.
     */
    private static final double HANG_LIFT    = 1.5;
    private static final double HANG_SPREAD  = 0.5;
    private static final double HANG_PULL    = 0.25;
    /** How far its dive bows aside at most and at least, as a share of the dive's length, either way. */
    private static final double BOW_MIN      = 0.1;
    private static final double BOW_MAX      = 0.22;
    /** How far past the foe's far side it comes out, and the ink it splashes there: how many drops, how fast, how widely, and how many pale glints. */
    private static final double EXIT_OUT     = 0.35;
    private static final int    SPLASH_DROPS = 10;
    private static final double SPLASH_SPEED = 0.22;
    private static final double SPLASH_FAN   = 0.45;
    private static final int    PASS_GLINTS  = 3;

    private boolean                warp;
    /** The foe of the Gathering it was called to, and the game time it stoops at. */
    private @Nullable LivingEntity stoopFoe;
    private long                   stoopAt;
    private int                    stoopFlown;
    /** Where it hangs while it waits, and its dive: where it left from, its bow aside, how long it is and how far along it is from 0 to 1. */
    private @Nullable Vec3         hangAt;
    private @Nullable Vec3         diveFrom;
    private Vec3                   diveBow = Vec3.ZERO;
    private double                 diveShare;
    private double                 diveLength;

    /** How long each hold of the Gathering's slows its foe for, renewed every tick it lasts, and how hard: enough to stop any walk. */
    private static final int    HOLD_TICKS    = 3;
    private static final int    HOLD_SLOWNESS = 9;

    private @Nullable UUID         owner;
    private @Nullable LivingEntity target;
    private int                    attackCooldown;

    public HarvestWraith(EntityType<? extends HarvestWraith> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, BlightBalance.WRAITH_HEALTH)
                .add(Attributes.ATTACK_DAMAGE, BlightBalance.WRAITH_DAMAGE)
                .add(Attributes.FOLLOW_RANGE, BlightBalance.WRAITH_REACH);
    }

    /** Raises the slain mob as its slayer's void wraith. */
    public static void raise(ServerLevel level, LivingEntity slain, Player slayer)
    {
        raise(level, slain, slayer, false);
    }

    /** Raises the slain mob as its slayer's wraith, sending back that slayer's oldest if they already keep the most. */
    public static void raise(ServerLevel level, LivingEntity slain, Player slayer, boolean warp)
    {
        var mine = level.getEntities(VoidHeartEntities.HARVEST_WRAITH, wraith -> wraith.isAlive() && slayer.getUUID().equals(wraith.owner) && !wraith.isSinking());
        for (var old : Harvest.toRetire(mine, HarvestWraith::age, Harvest.most(warp)))
            old.beginSinking();

        var wraith = new HarvestWraith(VoidHeartEntities.HARVEST_WRAITH, level);
        wraith.owner = slayer.getUUID();
        if (warp)
        {
            wraith.warp = true;
            wraith.getAttribute(Attributes.MAX_HEALTH).setBaseValue(BlightBalance.WARP_WRAITH_HEALTH);
            wraith.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(BlightBalance.WARP_WRAITH_DAMAGE);
            wraith.setHealth(BlightBalance.WARP_WRAITH_HEALTH);
        }
        wraith.entityData.set(DATA_SOURCE, BuiltInRegistries.ENTITY_TYPE.getKey(slain.getType()).toString());
        wraith.entityData.set(DATA_RAISED, level.getGameTime());
        wraith.refreshDimensions();
        wraith.snapTo(slain.getX(), slain.getY(), slain.getZ(), slain.getYRot(), 0);
        wraith.yBodyRot = slain.yBodyRot;
        wraith.yHeadRot = slain.yHeadRot;
        level.addFreshEntity(wraith);
        wraith.stain(BlightBalance.WRAITH_STAIN_TICKS + BlightBalance.WRAITH_RISE_TICKS);
        level.playSound(null, slain.getX(), slain.getY(), slain.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.2F, 0.6F);
    }

    /** The kind of mob it was raised from, which it is drawn and sized as. */
    public Optional<EntityType<?>> source()
    {
        var id = Identifier.tryParse(entityData.get(DATA_SOURCE));
        return id == null ? Optional.empty() : BuiltInRegistries.ENTITY_TYPE.getOptional(id);
    }

    /** Ticks since it was raised, by the world's clock, which the server and every client share. */
    public int age()
    {
        long raised = entityData.get(DATA_RAISED);
        return raised < 0 ? tickCount : (int) Math.max(0, level().getGameTime() - raised);
    }

    /** The {@link #age()} its sink counts from, or {@link Harvest#NOT_SINKING}. */
    public float sinkStart()
    {
        return entityData.get(DATA_SINK);
    }

    public boolean isSinking()
    {
        return sinkStart() != Harvest.NOT_SINKING;
    }

    public Harvest.Phase phase()
    {
        return Harvest.phase(age(), sinkStart());
    }

    public @Nullable UUID owner()
    {
        return owner;
    }

    /** Raised by the warp scythe: harder, raising what it kills, and answering the Gathering. */
    public boolean isWarp()
    {
        return warp;
    }

    /** One wielder's wraiths that can answer the Gathering: up out of the ground, not sinking and not called already. */
    public static List<HarvestWraith> gatherable(ServerLevel level, Player wielder)
    {
        return new ArrayList<>(level.getEntities(VoidHeartEntities.HARVEST_WRAITH, wraith -> wraith.isAlive() && wraith.warp && wielder.getUUID().equals(wraith.owner)
                                                                                         && wraith.phase() == Harvest.Phase.FIGHTING && wraith.stoopFoe == null));
    }

    /** Calls it to the Gathering: it lifts and hangs over where it was, holding the foe still until this game time, then stoops on it. */
    public void stoop(LivingEntity foe, long at)
    {
        stoopFoe = foe;
        stoopAt = at;
        stoopFlown = 0;
        hangAt = position().add(0, HANG_LIFT + (getRandom().nextDouble() - 0.5) * HANG_SPREAD, 0);
        diveFrom = null;
        entityData.set(DATA_STOOP, foe.getId());
    }

    /** The id of the foe of the Gathering it is called to, as clients see it, or -1. */
    public int stoopFoeId()
    {
        return entityData.get(DATA_STOOP);
    }

    /** The foe of the Gathering it was called to, if it still waits or flies. */
    public @Nullable LivingEntity stoopFoe()
    {
        return stoopFoe;
    }

    public void beginSinking()
    {
        if (isSinking())
            return;
        letGo();
        entityData.set(DATA_SINK, Harvest.sinkStartAt(age()));
        setDeltaMovement(Vec3.ZERO);
        stain(BlightBalance.WRAITH_SINK_TICKS);
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 0.8F, 0.45F);
    }

    private void stain(int lingerTicks)
    {
        if (level() instanceof ServerLevel level)
            WraithStain.under(level, position(), Math.max(0.5F, getBbWidth() * 0.9F), BlightBalance.WRAITH_STAIN_TICKS, lingerTicks);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_SOURCE, "");
        builder.define(DATA_SINK, Harvest.NOT_SINKING);
        builder.define(DATA_RAISED, -1L);
        builder.define(DATA_STOOP, -1);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor)
    {
        super.onSyncedDataUpdated(accessor);
        if (DATA_SOURCE.equals(accessor))
            refreshDimensions();
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose)
    {
        return source().map(EntityType::getDimensions).orElseGet(() -> super.getDefaultDimensions(pose));
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        if (attackCooldown > 0)
            attackCooldown--;

        switch (phase())
        {
            case GONE ->
            {
                discard();
                return;
            }
            case STAIN, RISING, SINKING ->
            {
                setDeltaMovement(Vec3.ZERO);
                return;
            }
            default ->
            {
            }
        }

        var wielder = owner == null ? null : level.getPlayerByUUID(owner);
        // Called to the Gathering, it sees it through even past its time
        if (stoopFoe != null && stoopOn(level, wielder, stoopFoe))
            return;
        if (wielder == null || !wielder.isAlive() || wielder.level() != level || Harvest.isSpent(age()))
        {
            beginSinking();
            return;
        }

        target = chooseTarget(wielder);
        if (target != null)
            fight(level, wielder, target);
        else
            heel(wielder);
    }

    /** Whatever its wielder last struck, otherwise whatever struck its wielder, otherwise what it was already after. */
    private @Nullable LivingEntity chooseTarget(Player wielder)
    {
        for (var candidate : new LivingEntity[] { wielder.getLastHurtMob(), wielder.getLastHurtByMob(), target })
        {
            if (isFoe(wielder, candidate))
                return candidate;
        }
        return null;
    }

    private boolean isFoe(Player wielder, @Nullable LivingEntity candidate)
    {
        return candidate != null && candidate.isAlive() && candidate != this && !(candidate instanceof Player) && !(candidate instanceof HarvestWraith)
               && candidate.level() == level() && candidate.distanceToSqr(wielder) < BlightBalance.WRAITH_REACH * BlightBalance.WRAITH_REACH;
    }

    private void fight(ServerLevel level, Player wielder, LivingEntity foe)
    {
        var away = new Vec3(getX() - foe.getX(), 0, getZ() - foe.getZ());
        if (away.lengthSqr() < 1.0E-4)
            away = new Vec3(1, 0, 0);
        double standOff = foe.getBbWidth() / 2 + getBbWidth() / 2 + STAND_OFF;
        glideTo(foe.position().add(away.normalize().scale(standOff)), foe.position());

        double reach = standOff + 0.6;
        if (attackCooldown <= 0 && distanceToSqr(foe) < reach * reach)
        {
            attackCooldown = BlightBalance.WRAITH_ATTACK_TICKS;
            swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
            foe.hurtServer(level, damageSources().source(DAMAGE, this, wielder), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
        }
    }

    /**
     * Its part in the Gathering: holding the foe still while it waits its turn, then straight at it through anything, striking as it reaches its middle
     * and sinking there into its shadow. A foe already gone lets it go back to fighting.
     *
     * @return whether it is still about the Gathering this tick
     */
    private boolean stoopOn(ServerLevel level, @Nullable Player wielder, LivingEntity foe)
    {
        if (!foe.isAlive() || foe.level() != level)
        {
            letGo();
            return false;
        }
        hold(foe);
        var center = foe.getBoundingBox().getCenter();
        face(center);
        if (level.getGameTime() < stoopAt)
        {
            var hang = hangAt == null ? position() : hangAt;
            setDeltaMovement(hang.subtract(position()).scale(HANG_PULL));
            return true;
        }

        var body = getBoundingBox().getCenter();
        if (diveFrom == null)
        {
            diveFrom = body;
            diveLength = Math.max(center.distanceTo(body), 1.0E-3);
            var across = new Vec3(center.z - body.z, 0, body.x - center.x);
            double bow = Mth.lerp(getRandom().nextDouble(), BOW_MIN, BOW_MAX) * diveLength * (getRandom().nextBoolean() ? 1 : -1);
            diveBow = across.lengthSqr() < 1.0E-6 ? Vec3.ZERO : across.normalize().scale(bow);
            diveShare = 0;
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.PHANTOM_SWOOP, SoundSource.PLAYERS, 1, 0.7F);
        }
        diveShare += BlightBalance.GATHERING_SPEED / diveLength;
        if (diveShare >= 1 || ++stoopFlown > BlightBalance.GATHERING_FLIGHT_TICKS)
        {
            passThrough(level, wielder, foe);
            return true;
        }
        setDeltaMovement(dive(diveFrom, diveFrom.add(center).scale(0.5).add(diveBow), center, diveShare).subtract(body));
        return true;
    }

    /** A point along its bowed dive, a curve from where it left through its bow to the foe's middle. */
    private static Vec3 dive(Vec3 from, Vec3 bow, Vec3 to, double share)
    {
        double rest = 1 - share;
        return from.scale(rest * rest).add(bow.scale(2 * rest * share)).add(to.scale(share * share));
    }

    /** Lets the Gathering go, so it fights or heels again. */
    private void letGo()
    {
        stoopFoe = null;
        hangAt = null;
        diveFrom = null;
        entityData.set(DATA_STOOP, -1);
    }

    /**
     * Strikes the foe through armor without knocking it back, its blows a moment before never shielding it, then comes out its far side as a splash of
     * ink and sinks there, spent.
     */
    private void passThrough(ServerLevel level, @Nullable Player wielder, LivingEntity foe)
    {
        var from = diveFrom == null ? getBoundingBox().getCenter() : diveFrom;
        letGo();

        var center = foe.getBoundingBox().getCenter();
        var through = new Vec3(center.x - from.x, 0, center.z - from.z);
        through = through.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : through.normalize();
        var out = foe.position().add(through.scale(foe.getBbWidth() / 2 + EXIT_OUT));
        var random = getRandom();
        for (int drop = 0; drop < SPLASH_DROPS; drop++)
            level.sendParticles(BlightParticles.INK, out.x, center.y, out.z, 0,
                    through.x + (random.nextDouble() - 0.5) * SPLASH_FAN, -random.nextDouble() * SPLASH_FAN, through.z + (random.nextDouble() - 0.5) * SPLASH_FAN,
                    SPLASH_SPEED);
        for (int glint = 0; glint < PASS_GLINTS; glint++)
            level.sendParticles(BlightParticles.GLINT, out.x, center.y, out.z, 0,
                    through.x + (random.nextDouble() - 0.5) * SPLASH_FAN, (random.nextDouble() - 0.5) * SPLASH_FAN, through.z + (random.nextDouble() - 0.5) * SPLASH_FAN,
                    SPLASH_SPEED * 0.4);

        setDeltaMovement(Vec3.ZERO);
        setPos(out.x, foe.getY(), out.z);
        // Spent before it strikes, so a foe it kills rises without sending back another of the pack in its place
        beginSinking();
        foe.hurtServer(level, damageSources().source(GATHERING, this, wielder == null ? this : wielder), BlightBalance.GATHERING_DAMAGE);
        level.playSound(null, foe.getX(), foe.getY(), foe.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.2F, 0.5F);
    }

    /** Keeps the foe of the Gathering, or a mob Cinch binds, where it stands: its own steps stopped, never lifted. */
    static void hold(LivingEntity foe)
    {
        foe.setDeltaMovement(0, Math.min(0, foe.getDeltaMovement().y), 0);
        foe.needsSync = true;
        if (foe instanceof Mob mob)
            mob.getNavigation().stop();
        foe.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, HOLD_TICKS, HOLD_SLOWNESS, false, false, false));
    }

    private void heel(Player wielder)
    {
        if (distanceToSqr(wielder) > HEEL * HEEL)
            glideTo(wielder.position().add(new Vec3(getX() - wielder.getX(), 0, getZ() - wielder.getZ()).normalize().scale(HEEL * 0.7)), wielder.position());
        else
            setDeltaMovement(getDeltaMovement().scale(0.6));
    }

    /** Straight at the point through whatever is in the way, slowing as it arrives, facing where it looks. */
    private void glideTo(Vec3 point, Vec3 look)
    {
        var to = point.subtract(position());
        double distance = to.length();
        var wanted = distance < 1.0E-3 ? Vec3.ZERO : to.scale(Math.min(BlightBalance.WRAITH_SPEED, distance * 0.5) / distance);
        setDeltaMovement(getDeltaMovement().lerp(wanted, STEER));

        face(look);
    }

    private void face(Vec3 look)
    {
        var facing = look.subtract(position());
        if (facing.horizontalDistanceSqr() > 1.0E-4)
        {
            float yaw = (float) (Mth.atan2(facing.z, facing.x) * Mth.RAD_TO_DEG) - 90;
            setYRot(yaw);
            yBodyRot = yaw;
            yHeadRot = yaw;
        }
    }

    @Override
    public void tick()
    {
        super.tick();
        // Glides through blocks: it moves itself, outside of the AI's walking
        if (!level().isClientSide() && phase() == Harvest.Phase.FIGHTING)
            move(MoverType.SELF, getDeltaMovement());
    }

    @Override
    public void travel(Vec3 input)
    {
        // Its glide is its own: no walking, falling or friction
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        if (phase() != Harvest.Phase.FIGHTING)
            return false;
        // Its own wielder's swings pass through it, and their covenant's
        if (owner != null && source.getEntity() != null && owner.equals(source.getEntity().getUUID()))
            return false;
        if (owner != null && source.getEntity() instanceof net.minecraft.world.entity.player.Player mate && net.voxelindustry.voidheart.common.content.covenant.Allies.allied(mate, owner))
            return false;
        if (amount >= getHealth())
        {
            // Struck down, it sinks back into the ground rather than lying dead
            playHurtSound(source);
            beginSinking();
            return true;
        }
        return super.hurtServer(level, source, amount);
    }

    @Override
    public boolean isPushable()
    {
        return false;
    }

    @Override
    protected void doPush(Entity entity)
    {
    }

    @Override
    public boolean canBeSeenAsEnemy()
    {
        return phase() == Harvest.Phase.FIGHTING && super.canBeSeenAsEnemy();
    }

    @Override
    public boolean isPickable()
    {
        return phase() == Harvest.Phase.FIGHTING && super.isPickable();
    }

    @Override
    public boolean removeWhenFarAway(double distance)
    {
        return false;
    }

    @Override
    public boolean isAffectedByPotions()
    {
        return false;
    }
}
