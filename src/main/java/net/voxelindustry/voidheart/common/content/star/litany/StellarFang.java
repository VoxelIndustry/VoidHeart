package net.voxelindustry.voidheart.common.content.star.litany;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.kleinstar.KleinStar;
import net.voxelindustry.voidheart.common.content.kleinstar.KleinStarTargeting;
import net.voxelindustry.voidheart.common.content.rune.RuneAct;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * One of the Stellar Fangs ({@link StellarFangsLitany}): a splinter of a star that rises by the head of its caster's staff, hangs there a beat, then hunts. It
 * goes for a foe in sight, another than its fellows' while there are enough, strikes it in passing, overshoots, loops and comes back ({@link FangFlight}),
 * through creatures but never through blocks, which it skims. It is gone once it has struck as often as it can or hunted as long. Never saved.
 */
public class StellarFang extends Entity
{
    /** One cast's fangs, and what they share. */
    static final class Volley
    {
        private final RuneAct           act;
        private final Player            caster;
        private final FangMaking        making;
        private final KillTab           kills;
        private final long              castAt;
        private final List<StellarFang> fangs = new ArrayList<>();

        Volley(RuneAct act, Player caster, UUID star, FangMaking making, long castAt)
        {
            this.act = act;
            this.caster = caster;
            this.making = making;
            this.kills = new KillTab(caster, star, making.mends(), making.givesBack(), making.draws());
            this.castAt = castAt;
        }

        FangMaking making()
        {
            return making;
        }

        /** Whether a blow since the cast broke it, as a star that bears Pride suffers none. */
        private boolean broken(ServerLevel level)
        {
            return making.pride() > 0 && StarDraw.unhurt(caster) < level.getGameTime() - castAt;
        }

        private int after(LivingEntity prey, StellarFang but)
        {
            int others = 0;
            for (var fang : fangs)
            {
                if (fang != but && fang.prey == prey && !fang.isRemoved())
                    others++;
            }
            return others;
        }
    }

    // Whose staff it hangs round and in which hand, so each client keeps it there between ticks
    private static final EntityDataAccessor<Integer> DATA_CASTER = SynchedEntityData.defineId(StellarFang.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_RIGHT  = SynchedEntityData.defineId(StellarFang.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_CANNON = SynchedEntityData.defineId(StellarFang.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_SLOT   = SynchedEntityData.defineId(StellarFang.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FANGS  = SynchedEntityData.defineId(StellarFang.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_RISEN  = SynchedEntityData.defineId(StellarFang.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_LEFT   = SynchedEntityData.defineId(StellarFang.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float>   DATA_HEAT   = SynchedEntityData.defineId(StellarFang.class, EntityDataSerializers.FLOAT);

    public static final float SIZE = 0.3F;

    /** Ticks between two looks round it for the best foe to go after. */
    private static final int    LOOKS_EVERY = 4;
    private static final double BACK_OFF    = 0.1;
    /** How many of its last places each client keeps for its trail. */
    private static final int    TRAIL       = 10;

    private @Nullable Volley       volley;
    private @Nullable LivingEntity prey;
    private int                    struckLast = -1;
    private int                    strikes;
    private int                    hunted;
    private Vec3                   flies = Vec3.ZERO;
    /** Which way its caster looked as it left, where it goes with nobody in sight. */
    private Vec3                   bound = Vec3.ZERO;
    /** When it last struck each foe, by its id. */
    private final Map<Integer, Integer> struck = new HashMap<>();

    // Each client's own: its last places, ticks since it saw it rise and leave, and for its renderer how it was last drawn hanging: how far off its place, which
    // the caster's own eyes see it at, and where it pointed
    private final List<Vec3> trail    = new ArrayList<>();
    private int              risenFor;
    private int              leftFor;
    public Vec3              shownOff = Vec3.ZERO;
    public Vec3              pointed  = new Vec3(0, 1, 0);

    public StellarFang(EntityType<? extends StellarFang> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    StellarFang(ServerLevel level, Volley volley, int slot, boolean right, boolean cannon, float heat)
    {
        this(VoidHeartEntities.STELLAR_FANG, level);
        this.volley = volley;
        volley.fangs.add(this);
        entityData.set(DATA_CASTER, volley.caster.getId());
        entityData.set(DATA_RIGHT, right);
        entityData.set(DATA_CANNON, cannon);
        entityData.set(DATA_SLOT, slot);
        entityData.set(DATA_FANGS, volley.making.fangs());
        entityData.set(DATA_HEAT, heat);
        moveCenterTo(hangs(volley.caster, 1));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_CASTER, -1);
        builder.define(DATA_RIGHT, true);
        builder.define(DATA_CANNON, false);
        builder.define(DATA_SLOT, 0);
        builder.define(DATA_FANGS, 1);
        builder.define(DATA_RISEN, false);
        builder.define(DATA_LEFT, false);
        builder.define(DATA_HEAT, 0F);
    }

    /** Whether it shows yet, those of a cast rising one after another. */
    public boolean risen()
    {
        return entityData.get(DATA_RISEN);
    }

    /** Whether it has left the staff to hunt. */
    public boolean left()
    {
        return entityData.get(DATA_LEFT);
    }

    /** Its star's heat, from cold, -1, to hot, 1. */
    public float heat()
    {
        return entityData.get(DATA_HEAT);
    }

    /** How large it is beside an even star's, one of few being heavier. */
    public float heft()
    {
        return (float) Math.sqrt((double) FangMaking.FANGS / Math.max(1, entityData.get(DATA_FANGS)));
    }

    public int casterId()
    {
        return entityData.get(DATA_CASTER);
    }

    /** Ticks since this client saw it rise, 0 until then. */
    public int risenFor()
    {
        return risenFor;
    }

    /** Ticks since this client saw it leave, 0 until then. */
    public int leftFor()
    {
        return leftFor;
    }

    /** Where it stands among its fellows, from the first of them, -1, to the last, 1. */
    public double across()
    {
        int fangs = entityData.get(DATA_FANGS);
        return fangs < 2 ? 0 : 2D * entityData.get(DATA_SLOT) / (fangs - 1) - 1;
    }

    /** The way from the staff's head to where it hangs. */
    public Vec3 outward(float partialTicks)
    {
        return level().getEntity(casterId()) instanceof Player caster ? hangsFrom(caster, partialTicks).normalize() : pointed;
    }

    public Vec3 center()
    {
        return position().add(0, getBbHeight() / 2, 0);
    }

    /** Where to draw it between ticks: by the staff's head while it hangs, so it never lags behind its caster. */
    public Vec3 center(float partialTicks)
    {
        if (leftFor == 0 && level().getEntity(casterId()) instanceof Player caster && caster.isAlive())
            return hangs(caster, partialTicks);
        return getPosition(partialTicks).add(0, getBbHeight() / 2, 0);
    }

    /** Where it was at each of its last ticks in flight, the latest first. Known to clients alone. */
    public List<Vec3> trail()
    {
        return trail;
    }

    private Vec3 hangs(Player caster, float partialTicks)
    {
        var head = entityData.get(DATA_CANNON) ? KleinStar.muzzle(level(), caster, partialTicks) : KleinStar.tip(level(), caster, entityData.get(DATA_RIGHT), partialTicks);
        var wanted = head.add(hangsFrom(caster, partialTicks));
        var hit = level().clip(new ClipContext(head, wanted, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        return hit.getType() == HitResult.Type.MISS ? wanted : off(hit);
    }

    private Vec3 hangsFrom(Player caster, float partialTicks)
    {
        return FangFlight.hangsAt(entityData.get(DATA_SLOT), entityData.get(DATA_FANGS), Vec3.directionFromRotation(0, caster.getPreciseBodyRotation(partialTicks) + 90));
    }

    private static Vec3 off(BlockHitResult hit)
    {
        return hit.getLocation().add(hit.getDirection().getUnitVec3().scale(BACK_OFF));
    }

    private void moveCenterTo(Vec3 center)
    {
        setPos(center.x, center.y - getBbHeight() / 2, center.z);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (!(level() instanceof ServerLevel level))
        {
            if (risen())
                risenFor++;
            if (left())
            {
                leftFor++;
                if (trail.isEmpty())
                    trail.add(new Vec3(xo, yo + getBbHeight() / 2, zo));
                trail.addFirst(center());
                if (trail.size() > TRAIL)
                    trail.removeLast();
            }
            return;
        }
        // Loaded from nowhere, or left behind by its caster
        if (volley == null || volley.caster.isRemoved() || volley.caster.level() != level)
        {
            discard();
            return;
        }
        int rises = entityData.get(DATA_SLOT) * volley.making.riseEvery() + 1;
        if (tickCount < rises + FangFlight.HANGS)
        {
            hang(level, tickCount >= rises);
            return;
        }
        if (!left())
            leave();
        if (hunted++ >= volley.making.lifeTicks())
        {
            discard();
            return;
        }
        hunt(level);
        fly(level);
    }

    private void hang(ServerLevel level, boolean risen)
    {
        if (!volley.caster.isAlive() || volley.broken(level))
        {
            if (risen())
                play(VoidHeartSounds.STELLAR_FANG_GUTTERS);
            discard();
            return;
        }
        moveCenterTo(hangs(volley.caster, 1));
        if (!risen || risen())
            return;
        entityData.set(DATA_RISEN, true);
        play(VoidHeartSounds.STELLAR_FANG_RISES);
    }

    private void leave()
    {
        bound = volley.caster.getLookAngle();
        flies = bound.add(hangsFrom(volley.caster, 1)).normalize().scale(FangFlight.SPEED);
        entityData.set(DATA_LEFT, true);
        play(VoidHeartSounds.STELLAR_FANG_LEAVES);
    }

    private void play(SoundEvent sound)
    {
        level().playSound(null, getX(), getY(), getZ(), sound, SoundSource.PLAYERS, 1, 0.9F + random.nextFloat() * 0.2F);
    }

    // Hunting

    /** Whether it goes after a creature: any foe of its caster's, and players only where the world and their teams let its caster harm them. */
    private boolean hunts(LivingEntity living)
    {
        if (!volley.act.reaches(living))
            return false;
        if (living instanceof Player player)
            return player != volley.caster && !player.getAbilities().invulnerable && !volley.act.allied(player);
        return volley.act.foe(living);
    }

    private boolean clear(LivingEntity living)
    {
        var at = struck.get(living.getId());
        return at == null || hunted - at >= FangFlight.CLEAR;
    }

    /** Settles on whom it goes after. With nobody in sight it keeps to the one it had, on its way round whatever hid them. */
    private void hunt(ServerLevel level)
    {
        if (prey != null && (!prey.isAlive() || prey.level() != level || prey.distanceToSqr(this) > 4 * FangFlight.SIGHT * FangFlight.SIGHT || !hunts(prey)))
            prey = null;
        if (prey != null && prey.getId() != struckLast && (hunted + getId()) % LOOKS_EVERY != 0)
            return;
        var from = center();
        var seen = level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(from, FangFlight.SIGHT * 2, FangFlight.SIGHT * 2, FangFlight.SIGHT * 2),
                living -> hunts(living) && middle(living).closerThan(from, FangFlight.SIGHT) && KleinStarTargeting.sees(level, from, middle(living), this));
        int best = FangFlight.pick(seen.stream()
                .map(living -> new FangFlight.Prey(middle(living).distanceTo(from), volley.after(living, this), clear(living), living.getId() == struckLast)).toList());
        if (best >= 0)
            prey = seen.get(best);
    }

    private static Vec3 middle(LivingEntity living)
    {
        return living.getBoundingBox().getCenter();
    }

    private void fly(ServerLevel level)
    {
        var from = center();
        flies = prey != null ? FangFlight.steer(from, flies, middle(prey)) : FangFlight.turn(flies, bound);
        var to = from.add(flies);
        var hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (hit.getType() != HitResult.Type.MISS)
        {
            to = off(hit);
            var face = hit.getDirection().getUnitVec3();
            flies = FangFlight.skim(flies, face);
            // Thrown off a wall with nobody to go after, it goes on the way it was thrown rather than back at the wall
            if (prey == null)
                bound = flies;
        }
        // Past where the world goes on it would only hang there, struck still
        if (!level.isPositionEntityTicking(BlockPos.containing(to)))
        {
            discard();
            return;
        }
        moveCenterTo(to);
        strike(level, from, to);
    }

    /** Strikes every foe it went through, the nearest first. */
    private void strike(ServerLevel level, Vec3 from, Vec3 to)
    {
        var met = level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(FangFlight.GRAZE * 2), living ->
        {
            var body = living.getBoundingBox().inflate(FangFlight.GRAZE);
            return (body.contains(from) || body.clip(from, to).isPresent()) && clear(living) && hunts(living);
        });
        met.sort(Comparator.comparingDouble(living -> living.distanceToSqr(from)));
        for (var living : met)
        {
            strike(level, living, from);
            if (++strikes >= FangMaking.STRIKES)
            {
                discard();
                return;
            }
        }
    }

    private void strike(ServerLevel level, LivingEntity living, Vec3 from)
    {
        struck.put(living.getId(), hunted);
        struckLast = living.getId();
        var act = volley.act;
        var caster = volley.caster;
        float damage = volley.making.damageFor(caster.getHealth() / caster.getMaxHealth(), StarDraw.unhurt(caster));
        // A volley lands within a few ticks, and each strike must tell whatever grace the last one left
        var landed = new boolean[1];
        RuneAct.followingBlow(living, () -> landed[0] = act.lands(living, this, damage));
        if (!landed[0])
            return;
        play(VoidHeartSounds.STELLAR_FANG_STRIKES);
        var shown = new FangStrikePayload(living.getBoundingBox().clip(from, middle(living)).orElse(from), flies, heat());
        PlayerLookup.tracking(this).forEach(viewer -> ServerPlayNetworking.send(viewer, shown));
        if (!living.isAlive())
        {
            volley.kills.killed(level);
            return;
        }
        act.ignite(living, volley.making.burnSeconds());
        act.afflict(living, new MobEffectInstance(VoidHeartEffects.RADIANT, FangMaking.RADIANT_TICKS));
        if (volley.making.slowTicks() > 0)
            act.afflict(living, new MobEffectInstance(MobEffects.SLOWNESS, volley.making.slowTicks(), 1));
        if (volley.making.bleeds())
            act.afflict(living, new MobEffectInstance(RuneContent.BLEEDING, RuneBalance.BLEED_TICKS));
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

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
    }
}
