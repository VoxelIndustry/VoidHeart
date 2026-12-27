package net.voxelindustry.voidheart.common.content.star.litany;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.content.kleinstar.RadiantCover;
import net.voxelindustry.voidheart.common.content.mob.VoidFireBeam;
import net.voxelindustry.voidheart.common.content.rune.AssaultStaff;
import net.voxelindustry.voidheart.common.content.rune.RuneAct;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCasting;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.RuneStaffItem;
import net.voxelindustry.voidheart.common.content.rune.RuneWard;
import net.voxelindustry.voidheart.common.content.saltpits.FiredampTile;
import net.voxelindustry.voidheart.common.content.star.StarLook;
import net.voxelindustry.voidheart.common.content.star.Stars;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The mouth of a Furious Sun Mouth ({@link FuriousSunMouthLitany}): it opens before the head of a staff held level in both hands, then pours a beam of the star
 * on what its caster looks at, turning after their gaze no faster than {@link MouthMaking#TURN}. The beam burns every creature it crosses but its caster and
 * stops at the first block, and the faces round where it lands are left lit ({@link RadiantCover}), which spares nobody. It shuts early when its caster dies,
 * leaves or lets go of the staff, or is hurt under a star that bears Pride. Each client keeps it on the staff between ticks. Never saved.
 */
public class SunMouth extends Entity
{
    public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "furious_sun_mouth"));

    /** Where a beam lands, and the face of a block it lands on, or null at the end of its reach. */
    public record Landing(Vec3 at, @Nullable Direction face)
    {
        public boolean onBlock()
        {
            return face != null;
        }
    }

    private static final int OPENING = 0;
    private static final int POURING = 1;
    private static final int SHUTTING = 2;

    private static final EntityDataAccessor<Integer>   DATA_CASTER  = SynchedEntityData.defineId(SunMouth.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean>   DATA_RIGHT   = SynchedEntityData.defineId(SunMouth.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean>   DATA_CANNON  = SynchedEntityData.defineId(SunMouth.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer>   DATA_STATE   = SynchedEntityData.defineId(SunMouth.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer>   DATA_OPENS   = SynchedEntityData.defineId(SunMouth.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float>     DATA_RADIUS  = SynchedEntityData.defineId(SunMouth.class, EntityDataSerializers.FLOAT);
    // Its star as it shows through it: heat, weight and voice, how bright it is, and its size and sins as StarLook packs them, its seed over those
    private static final EntityDataAccessor<Vector3fc> DATA_TRAITS  = SynchedEntityData.defineId(SunMouth.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Float>     DATA_BRIGHT  = SynchedEntityData.defineId(SunMouth.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer>   DATA_MARKS   = SynchedEntityData.defineId(SunMouth.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Vector3fc> DATA_HEADING = SynchedEntityData.defineId(SunMouth.class, EntityDataSerializers.VECTOR3);

    public static final float SIZE = 0.3F;
    /** Ticks it takes to shut. */
    public static final int   SHUTS = 10;

    /**
     * Where it stands before whoever holds the staff level: from a share of their height up, a little to the side of the hand further back on the staff, and
     * past the staff's head.
     */
    private static final double GRIP_HEIGHT  = 0.56;
    private static final double GRIP_ASIDE   = 0.09;
    private static final double STAFF_AHEAD  = 1.45;
    private static final double MUZZLE_AHEAD = 0.5;
    private static final double BACK_OFF     = 0.1;
    /** Looked at from nearer than this the beam runs along the gaze rather than toward what is looked at, which may be behind the mouth. */
    private static final double TOO_NEAR     = 2.5;

    // The light it leaves: laid anew where the beam has moved this far, or stayed this long, each a hair off the face it lands on
    private static final double LIGHTS_BEYOND = 0.6;
    private static final int    LIGHTS_AGAIN  = 20;
    private static final double LIGHT_OFF     = 0.4;
    private static final int    ROARS_EVERY   = 14;
    private static final int    SEARS_EVERY   = 8;
    private static final int    LOOKS_AGAIN   = 10;

    private static final int SEEDS   = 127;
    private static final int SEED_AT = 20;

    /** On each client, the mouth each caster holds open, by their id. */
    private static final Map<Integer, SunMouth> SEEN = new HashMap<>();

    private @Nullable RuneAct     act;
    private @Nullable Player      caster;
    private @Nullable UUID        star;
    private @Nullable MouthMaking making;
    private @Nullable KillTab     kills;
    private int                   blows;
    private int                   ticks;
    private Vec3                  lastLit = Vec3.ZERO;
    private int                   litAt   = -LIGHTS_AGAIN;

    // Each client's own: which way it pointed a tick ago and points now, and ticks since it saw it open, pour and shut
    private Vec3 headingBefore = Vec3.ZERO;
    private Vec3 headingNow    = Vec3.ZERO;
    private int  openFor;
    private int  poursFor;
    private int  shutFor;

    public SunMouth(EntityType<? extends SunMouth> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    SunMouth(ServerLevel level, RuneAct act, Player caster, UUID star, MouthMaking making, InteractionHand hand, boolean cannon, StarLook look)
    {
        this(VoidHeartEntities.SUN_MOUTH, level);
        this.act = act;
        this.caster = caster;
        this.star = star;
        this.making = making;
        kills = new KillTab(caster, star, making.mends(), making.givesBack(), making.draws());
        blows = StarDraw.blows(caster);
        entityData.set(DATA_CASTER, caster.getId());
        entityData.set(DATA_RIGHT, (hand == InteractionHand.MAIN_HAND) == (caster.getMainArm() == HumanoidArm.RIGHT));
        entityData.set(DATA_CANNON, cannon);
        entityData.set(DATA_OPENS, making.opensFor());
        entityData.set(DATA_RADIUS, (float) making.radius());
        show(look);
        head(caster.getLookAngle());
        moveCenterTo(center(1));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_CASTER, -1);
        builder.define(DATA_RIGHT, true);
        builder.define(DATA_CANNON, false);
        builder.define(DATA_STATE, OPENING);
        builder.define(DATA_OPENS, 1);
        builder.define(DATA_RADIUS, 0.5F);
        builder.define(DATA_TRAITS, new Vector3f());
        builder.define(DATA_BRIGHT, 1F);
        builder.define(DATA_MARKS, 0);
        builder.define(DATA_HEADING, new Vector3f(0, 0, 1));
    }

    /** The mouth this one holds open, on their client's side, or null. One shutting has let its caster go. */
    public static @Nullable SunMouth heldBy(Entity caster)
    {
        var mouth = SEEN.get(caster.getId());
        return mouth != null && !mouth.isRemoved() && mouth.level() == caster.level() && !mouth.shutting() ? mouth : null;
    }

    public static void forget()
    {
        SEEN.clear();
    }

    /** Let go of with its level, which it would otherwise keep until its caster opens another. */
    @Override
    public void onClientRemoval()
    {
        super.onClientRemoval();
        SEEN.remove(casterId(), this);
    }

    public int casterId()
    {
        return entityData.get(DATA_CASTER);
    }

    /** Whether the hand further back on the staff is the right one. */
    public boolean inRightHand()
    {
        return entityData.get(DATA_RIGHT);
    }

    public boolean onCannon()
    {
        return entityData.get(DATA_CANNON);
    }

    public boolean pouring()
    {
        return entityData.get(DATA_STATE) == POURING;
    }

    public boolean shutting()
    {
        return entityData.get(DATA_STATE) == SHUTTING;
    }

    /** Half the beam's width, in blocks. */
    public float radius()
    {
        return entityData.get(DATA_RADIUS);
    }

    private void show(StarLook look)
    {
        entityData.set(DATA_TRAITS, new Vector3f(look.heat(), look.weight(), look.voice()));
        entityData.set(DATA_BRIGHT, look.brightness());
        entityData.set(DATA_MARKS, look.marks() | (star.hashCode() & SEEDS) << SEED_AT);
    }

    /** Its star as it shows through it. */
    public StarLook look()
    {
        var traits = entityData.get(DATA_TRAITS);
        return StarLook.lit(traits.x(), traits.y(), traits.z(), entityData.get(DATA_BRIGHT), entityData.get(DATA_MARKS) & (1 << SEED_AT) - 1);
    }

    /** What tells its star's face from another's, as at its nursery, 0 to 1. */
    public float starSeed()
    {
        return (entityData.get(DATA_MARKS) >> SEED_AT & SEEDS) / (float) SEEDS;
    }

    /** Ticks it takes to open. */
    public int opensFor()
    {
        return entityData.get(DATA_OPENS);
    }

    /** Ticks this client has seen it held open. */
    public float heldFor(float partialTicks)
    {
        return Math.max(0, openFor - 1 + partialTicks);
    }

    /** Ticks this client has seen it pour, 0 until it does and as many as it did once it shuts. */
    public float poursFor(float partialTicks)
    {
        return poursFor == 0 ? 0 : poursFor - 1 + (shutFor > 0 ? 1 : partialTicks);
    }

    /** Ticks this client has seen it shutting, 0 until it does. */
    public float shutFor(float partialTicks)
    {
        return shutFor == 0 ? 0 : shutFor - 1 + partialTicks;
    }

    /** Which way it points. */
    public Vec3 heading(float partialTicks)
    {
        if (!level().isClientSide() || headingNow == Vec3.ZERO)
            return new Vec3(entityData.get(DATA_HEADING));
        return headingBefore.lerp(headingNow, partialTicks).normalize();
    }

    private void head(Vec3 heading)
    {
        entityData.set(DATA_HEADING, heading.toVector3f());
    }

    /** Its middle: before the staff's head as it is held between ticks, or as far that way as the room lets it. */
    public Vec3 center(float partialTicks)
    {
        if (!(level().getEntity(casterId()) instanceof Player bearer) || !bearer.isAlive() || shutting())
            return getPosition(partialTicks).add(0, getBbHeight() / 2, 0);
        var heading = heading(partialTicks);
        var wanted = onCannon() ? AssaultStaff.muzzle(bearer, heading, AssaultStaff.REACH + MUZZLE_AHEAD, partialTicks) : held(bearer, heading, partialTicks);
        return inSight(bearer, wanted, partialTicks);
    }

    /** That place, or just short of whatever stands between it and the eyes of whoever holds this. */
    public Vec3 inSight(Entity bearer, Vec3 wanted, float partialTicks)
    {
        var eyes = bearer.getEyePosition(partialTicks);
        var hit = level().clip(new ClipContext(eyes, wanted, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, bearer));
        return hit.getType() == HitResult.Type.MISS ? wanted : hit.getLocation().add(eyes.subtract(wanted).normalize().scale(BACK_OFF));
    }

    private Vec3 held(Player bearer, Vec3 heading, float partialTicks)
    {
        var aside = Vec3.directionFromRotation(0, bearer.getPreciseBodyRotation(partialTicks) + 90);
        return bearer.getPosition(partialTicks).add(0, bearer.getBbHeight() * GRIP_HEIGHT, 0).add(aside.scale(inRightHand() ? GRIP_ASIDE : -GRIP_ASIDE)).add(heading.scale(STAFF_AHEAD));
    }

    /** Where a beam from there lands now: on what lies along its heading from its caster's eyes, or on whatever stands between. */
    public Landing lands(Vec3 from, float partialTicks)
    {
        var heading = heading(partialTicks);
        var toward = heading;
        if (level().getEntity(casterId()) instanceof Player bearer)
        {
            var eyes = bearer.getEyePosition(partialTicks);
            var looked = VoidFireBeam.end(level(), this, eyes, heading, MouthMaking.REACH);
            if (looked.distanceTo(eyes) > TOO_NEAR)
                toward = looked.subtract(from).normalize();
        }
        var hit = level().clip(new ClipContext(from, from.add(toward.scale(MouthMaking.REACH)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return new Landing(hit.getLocation(), hit.getType() == HitResult.Type.MISS ? null : hit.getDirection());
    }

    private void moveCenterTo(Vec3 center)
    {
        setPos(center.x, center.y - getBbHeight() / 2, center.z);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (level() instanceof ServerLevel level)
            tickServer(level);
        else
            tickClient();
    }

    private void tickClient()
    {
        SEEN.put(casterId(), this);
        var synced = new Vec3(entityData.get(DATA_HEADING));
        headingBefore = headingNow == Vec3.ZERO ? synced : headingNow;
        headingNow = synced;
        if (!shutting())
            openFor++;
        if (pouring())
        {
            // Come upon while it already pours, it is open
            openFor = Math.max(openFor, entityData.get(DATA_OPENS) + 1);
            poursFor++;
        }
        if (shutting())
            shutFor++;
    }

    private void tickServer(ServerLevel level)
    {
        // Loaded from nowhere, or left behind by its caster
        if (caster == null || caster.isRemoved() || caster.level() != level)
        {
            discard();
            return;
        }
        ticks++;
        if (shutting())
        {
            if (ticks > SHUTS)
                discard();
            return;
        }
        if (!caster.isAlive() || !holds() || broken())
        {
            shut(VoidHeartSounds.SUN_MOUTH_BREAKS);
            return;
        }
        if (ticks % LOOKS_AGAIN == 0)
        {
            var seen = Stars.get(level.getServer()).of(star);
            if (seen != null)
                show(StarLook.of(seen, Stars.now(level.getServer())));
        }
        head(MouthMaking.turned(heading(1), caster.getLookAngle(), pouring() ? MouthMaking.TURN : MouthMaking.OPENING_TURN));
        moveCenterTo(center(1));
        if (!pouring())
        {
            for (int jerk = 0; jerk < MouthTear.jerks(); jerk++)
                if (Mth.ceil(MouthTear.jerk(jerk, making.opensFor())) == ticks)
                    play(VoidHeartSounds.SUN_MOUTH_TEARS, 0.8F + 0.08F * jerk);
            if (ticks < making.opensFor())
                return;
            entityData.set(DATA_STATE, POURING);
            ticks = 0;
            play(VoidHeartSounds.SUN_MOUTH_BURSTS, 1);
            if (caster instanceof ServerPlayer player)
                Milestone.FURIOUS_SUN_MOUTH.reach(player);
            return;
        }
        if (ticks > making.pours())
        {
            shut(VoidHeartSounds.SUN_MOUTH_SHUTS);
            return;
        }
        pour(level);
    }

    /** Whether its caster still holds a staff that answers to its star. */
    private boolean holds()
    {
        if (onCannon())
        {
            var cannon = AssaultStaff.armed(caster) ? AssaultStaff.staff(caster) : null;
            return cannon != null && cannon.star() != null && cannon.star().owner().equals(star);
        }
        var held = caster.getItemInHand(inRightHand() == (caster.getMainArm() == HumanoidArm.RIGHT) ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
        var link = held.get(VoidHeartDataComponents.STAR_LINK);
        return held.getItem() instanceof RuneStaffItem && link != null && link.owner().equals(star);
    }

    /** Whether a blow since the cast broke it, as a star that bears Pride suffers none. */
    private boolean broken()
    {
        return making.pride() > 0 && StarDraw.blows(caster) != blows;
    }

    private void shut(SoundEvent sound)
    {
        entityData.set(DATA_STATE, SHUTTING);
        ticks = 0;
        play(sound, 1);
    }

    private void play(SoundEvent sound, float pitch)
    {
        level().playSound(null, getX(), getY(), getZ(), sound, SoundSource.PLAYERS, 1, pitch);
    }

    private void pour(ServerLevel level)
    {
        var from = center(1);
        var landing = lands(from, 1);
        var to = landing.at();
        // A ward against it on the line stops it there and is quenched, as with a plain Beam
        var quench = RuneWard.firstOpposedOn(level, from, to, act.element());
        if (quench != null)
        {
            to = quench.at();
            quench.ward().quench();
        }
        else if (landing.onBlock())
            light(level, from, to);
        if (ticks % ROARS_EVERY == 1)
            play(VoidHeartSounds.SUN_MOUTH_POURS, 0.95F + random.nextFloat() * 0.1F);
        if (ticks % SEARS_EVERY == 1 && (quench != null || landing.onBlock()))
            level.playSound(null, to.x, to.y, to.z, VoidHeartSounds.SUN_MOUTH_SEARS, SoundSource.PLAYERS, 1, 0.9F + random.nextFloat() * 0.2F);
        if (ticks % MouthMaking.BURNS_EVERY == 1)
            burn(level, from, to);
    }

    private void light(ServerLevel level, Vec3 from, Vec3 to)
    {
        if (ticks - litAt < LIGHTS_AGAIN && to.distanceTo(lastLit) < LIGHTS_BEYOND)
            return;
        lastLit = to;
        litAt = ticks;
        RadiantCover.light(level, to.add(from.subtract(to).normalize().scale(LIGHT_OFF)), making.radius() + MouthMaking.LIGHTS);
    }

    private void burn(ServerLevel level, Vec3 from, Vec3 to)
    {
        FiredampTile.lineThrough(level, from, to);
        double wide = making.radius();
        float damage = making.damageFor(caster.getHealth() / caster.getMaxHealth(), StarDraw.unhurt(caster)) * RuneBalance.CAST_DAMAGE_SCALE;
        var source = level.damageSources().source(DAMAGE, this, caster);
        for (var living : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(wide + 1), living -> living != caster && living.isAlive() && !living.isSpectator()))
        {
            var body = living.getBoundingBox();
            if (!RuneCasting.crosses(body, wide, from, to) || !RuneCasting.inSight(level, from, body))
                continue;
            // Whatever grace another blow left it, or its own fire, the beam burns through
            int grace = living.damageCooldownTime;
            living.damageCooldownTime = 0;
            if (!living.hurtServer(level, source, damage))
            {
                living.damageCooldownTime = grace;
                continue;
            }
            if (act.foe(living))
                caster.setLastHurtMob(living);
            if (!living.isAlive())
            {
                kills.killed(level);
                continue;
            }
            living.igniteForSeconds(making.burnSeconds());
            living.addEffect(new MobEffectInstance(VoidHeartEffects.RADIANT, MouthMaking.RADIANT_TICKS), caster);
            if (making.slowTicks() > 0)
                living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, making.slowTicks(), 1), caster);
            if (making.bleeds())
                living.addEffect(new MobEffectInstance(RuneContent.BLEEDING, RuneBalance.BLEED_TICKS), caster);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        return false;
    }

    @Override
    public boolean isPickable()
    {
        return false;
    }

    /** Its beam runs far past it, so it is drawn from as far as it is told of. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance)
    {
        return true;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
    }
}
