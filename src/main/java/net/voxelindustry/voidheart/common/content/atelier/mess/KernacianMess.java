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
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessCatch.Arm;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessCatch.Phase;
import net.voxelindustry.voidheart.common.content.fight.FightParties;
import net.voxelindustry.voidheart.common.content.fight.FightParty;
import net.voxelindustry.voidheart.common.content.fight.PartyBoss;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.projectile.Projectile;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.atelier.AtelierArena;
import net.voxelindustry.voidheart.common.content.kleinstar.KleinStar;
import net.voxelindustry.voidheart.common.content.kleinstar.StarCatcher;
import net.voxelindustry.voidheart.common.content.underway.security.BreachPath;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.voxelindustry.voidheart.common.content.atelier.AtelierDrawnPropTile;
import net.voxelindustry.voidheart.common.content.atelier.AtelierMachineTile;
import net.voxelindustry.voidheart.common.content.atelier.AtelierOrreryTile;
import net.voxelindustry.voidheart.common.content.atelier.AtelierPropBlock;
import net.voxelindustry.voidheart.common.world.atelier.AtelierProp;
import java.util.ArrayList;
import java.util.List;
import net.voxelindustry.voidheart.common.world.atelier.AtelierSite;
import net.voxelindustry.voidheart.common.content.atelier.AtelierStarFloorBlock;
import net.voxelindustry.voidheart.common.content.mob.VoidFireBeam;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessTactics.Action;
import net.voxelindustry.voidheart.common.content.mob.Automaton;
import net.voxelindustry.voidheart.common.content.underway.security.UnderwayShots;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.atelier.AtelierPlan;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.content.atelier.mess.AtelierBalance.*;

/**
 * The Kernacian Mess, the last automaton Kernacien left to keep his atelier: a tall frame of the Dragoons' void metal with four arms, each of a
 * different build, holding two swords, a steam arbalest and a steam hammer. It stands dormant on the star chart until someone has stayed on it
 * through the hall's alarm ({@link MessAlarm}), and never leaves it. At half its health its chest opens on its core, which fires the Dragoon's
 * beam and takes double damage from blows that find it while its iris stands open: as it beams and vents, and wedged after a leap. Its choices
 * come from {@link MessTactics}, the floor's breaking from {@link MessFloor} and its core's place from {@link MessCore}; this plays them out. A Klein
 * Star sent at it or an anvil dropped on it, one at a time, it takes out of the air with a free arm and throws, see {@link MessCatch}.
 */
public class KernacianMess extends Automaton implements PartyBoss, StarCatcher
{
    /** Scalding steam from a broken tile: armour doesn't stop it, Protection does. */
    public static final ResourceKey<DamageType> STEAM = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "atelier_steam"));
    /** Its blades, its hammer and its landings, which a worn frame soaks far less of than other blows. */
    public static final ResourceKey<DamageType> BLOW = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "mess_blow"));
    public static final ResourceKey<DamageType> BOLT = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "mess_bolt"));

    /** The entity event that tells clients a bolt flew, to the spot synced with it. */
    public static final byte LOOSED = 71;
    /** As {@link #LOOSED}, for a bolt loosed aside at a second fighter while its other arms were at work. */
    public static final byte LOOSED_ASIDE = 73;

    /** What it does, and past the first byte its place in a chain of blows, so that a cut following a cut is still told to clients. */
    private static final EntityDataAccessor<Integer> DATA_ACTION = SynchedEntityData.defineId(KernacianMess.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Vector3fc> DATA_SPOT = SynchedEntityData.defineId(KernacianMess.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Integer> DATA_RELOAD = SynchedEntityData.defineId(KernacianMess.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_CORE_OPEN = SynchedEntityData.defineId(KernacianMess.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_VENTING = SynchedEntityData.defineId(KernacianMess.class, EntityDataSerializers.INT);
    /** The middle of the star chart it keeps to, over its floor, which clients find its vents round; far below the world until known. */
    private static final EntityDataAccessor<Vector3fc> DATA_CHART = SynchedEntityData.defineId(KernacianMess.class, EntityDataSerializers.VECTOR3);
    /** Whether its arbalest is out aside at a second fighter, and where that line ends. */
    private static final EntityDataAccessor<Boolean> DATA_ASIDE = SynchedEntityData.defineId(KernacianMess.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Vector3fc> DATA_ASIDE_SPOT = SynchedEntityData.defineId(KernacianMess.class, EntityDataSerializers.VECTOR3);
    /** Which of its arms is at catching something and how far it is with it, as {@link MessCatch} has them. */
    private static final EntityDataAccessor<Integer> DATA_CATCH = SynchedEntityData.defineId(KernacianMess.class, EntityDataSerializers.INT);
    /** The way what it catches came from, from that arm's shoulder, and the place it throws it at. */
    private static final EntityDataAccessor<Vector3fc> DATA_CATCH_FROM = SynchedEntityData.defineId(KernacianMess.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Vector3fc> DATA_CATCH_TO = SynchedEntityData.defineId(KernacianMess.class, EntityDataSerializers.VECTOR3);
    /** The anvil in its hand. A star there is still the star's own to draw. */
    private static final EntityDataAccessor<Optional<BlockState>> DATA_HELD_ANVIL = SynchedEntityData.defineId(KernacianMess.class, EntityDataSerializers.OPTIONAL_BLOCK_STATE);
    private static final int ARM_SHIFT = 4, PHASE_MASK = 0xF;
    /** How far off it looks for stars, how high over it for anvils, and how far past its sides one may fall and still be on it. */
    private static final double STARS_WITHIN = 24, ANVILS_WITHIN = 16, ANVIL_ASIDE = 0.6;
    /** Where it throws what it caught with no one to throw it at, in blocks from it. */
    private static final double THROWN_AWAY = 12;
    private static final Vector3f UNKNOWN_CHART = new Vector3f(0, -10000, 0);
    private static final int LINK_SHIFT = 8, ACTION_MASK = 0xFF;
    /** The health it stood at before the hall had guns. */
    private static final double HEALTH_BEFORE_GUNS = 900;
    /** The entity event that tells clients a landing set every broken tile venting at once. */
    public static final byte BURST = 72;
    /** Where on it sparks fly from as it falls, as right, up and forward from its feet. */
    private static final double[][] JOINTS = { { 0.8, 4, 0 }, { -0.8, 4, 0 }, { 0.7, 2.9, 0 }, { -0.7, 2.9, 0 }, { 0.3, 1, -0.2 }, { -0.3, 1, -0.2 }, { 0, 2.2, 0 } };

    /** Where its arbalest's bolt leaves, as right, up and forward from its feet. */
    /** Where the arbalest's bolt leaves it, ahead of its feet, to its side and over them, in blocks: the drawn aim line starts there too. */
    public static final double MUZZLE_AHEAD = 2.6, MUZZLE_SIDE = 0.7, MUZZLE_HEIGHT = 3.0;
    private static final double TARGET_REACH = 36;
    /** How high over it the alarm's bell tolls, under the orrery, so it carries to the balcony as to the floor. */
    private static final int ALARM_BELL_HEIGHT = 12;
    private static final double STAND_REACH = 2.5;
    private static final int STEAM_PUFFS = 6;
    private static final int LANDING_DUST_RAYS = 40;
    /** How often clients look for the chart's broken tiles, and the odds of an idle vent's wisp each tick. */
    private static final int VENT_LOOK_EVERY = 20, VENT_WISP_EVERY = 20;
    /** How long a dropped weapon takes to reach the floor as it falls, in ticks. */
    public static final int DROP_FALL_TICKS = 8;
    /** How long its slumped body lingers over its wreck under the dust, so clients have the wreck drawn before the body goes. */
    private static final int WRECK_OVERLAP = 3;
    /** How far its gantry's beam runs either side of where it stood dormant, and how deep it is, in blocks. */
    private static final double GANTRY_HALF_SPAN = 2.5, GANTRY_HALF_DEPTH = 5 / 16D;
    /** How far past the beam it steps out before it leaps, so the path's end isn't still under it. */
    private static final double GANTRY_CLEARANCE = 1.5;

    /** Who fights it, so its health stands up to a party; its health modifier is saved with it, the party alongside. */
    private final FightParty fightParty = new FightParty();

    @Override
    public FightParty fightParty()
    {
        return fightParty;
    }

    @Override
    public double healthPerMate()
    {
        return AtelierBalance.HEALTH_PER_MATE;
    }

    private final ServerBossEvent bossEvent = new ServerBossEvent(UUID.randomUUID(), getDisplayName(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
    private final LongOpenHashSet broken = new LongOpenHashSet();
    private final Set<UUID> caughtByRing = new HashSet<>();
    /** Whom its spin has struck this half turn, so running round with a blade isn't struck by it twice. */
    private final Set<UUID> cutThisHalfTurn = new HashSet<>();

    private int actionTicks;
    private @Nullable Vec3 centre;
    private int floorY = Integer.MIN_VALUE;
    /** How long it still stands spent after a chain of blows, neither its blades nor its hammer ready. */
    private int rest;
    /** How long until the hall's guns next come out. */
    private int gunsIn = GUNS_FIRST;
    private int sinceLeap;
    private int leapInterval = LEAP_INTERVAL_MIN;
    private int outOfReach;
    private boolean favourHammer;
    /** How long it has walked without getting anywhere, and from where. */
    private int held;
    private Vec3 heldAt = Vec3.ZERO;
    /** Whether its blades clear what is built all round it, as its way out may lie round its gantry rather than straight at its target. */
    private boolean cutsRound;
    /** Whom its arbalest is out aside at, and for how many ticks it has been. */
    private @Nullable Player asideTarget;
    private int asideTicks;
    /** What its arm is out for, a star or an anvil, and then the star in its hand; whom it throws it at; and how long it has been at it. */
    private @Nullable Entity incoming;
    private @Nullable LivingEntity thrownAt;
    private int catchTicks;
    private Vec3 leapFrom = Vec3.ZERO;
    private Vec3 leapTo = Vec3.ZERO;
    private int beamCooldown;
    private Vec3 beamDirection = Vec3.ZERO;
    /** When a landing with its core bare made every broken tile vent at once. */
    private long burstAt = Long.MIN_VALUE / 2;
    /** A landing's cracks still to run out: each tile packed, how far it worsens, and the game tick it does. */
    private final List<long[]> pendingCracks = new ArrayList<>();
    /** On the client: when it saw a landing set every vent going at once, by the level's game time. */
    public long burstSeenAt = Long.MIN_VALUE / 2;
    /** On the client: the broken tiles of its star chart, found by looking now and then, which it draws venting. */
    public final it.unimi.dsi.fastutil.longs.LongArrayList ventsSeen = new it.unimi.dsi.fastutil.longs.LongArrayList();
    private float dormantYaw;
    /** How long the star chart has had no one on it while it fights. */
    private int emptyTicks;
    /** How far the alarm's count has run. */
    private int alarm;
    /** How far open its ribs and iris stand on its core, and a tick before, from 0 to 1: kept by each side from what is synced. */
    private float iris, irisBefore;
    private @Nullable AtelierSite site;

    /** On the client: when it saw its action last change, by its own tick count, so poses run from what it saw. */
    public int actionSeenAt;
    public int loosedSeenAt = Integer.MIN_VALUE;
    /** Whether the bolt it last saw fly went aside, and when it saw the arbalest go out aside, by its own tick count. */
    public boolean loosedAside;
    public int asideSeenAt;
    /** When it saw an arm go out to catch, and when it saw that arm's phase last change, by its own tick count. */
    public int catchSeenAt, catchPhaseSeenAt;
    /** Where its renderer last drew the middle of what its hand holds, and when, so that a star held there is drawn in it. */
    public @Nullable Vec3 handDrawn;
    public int handDrawnAt;
    /** When it saw a hammer blow or a landing end, from which its hammer cools. */
    public int cooledSeenAt = -100_000;
    private Action seenAction = Action.DORMANT;
    private Phase seenCatching = Phase.NONE;
    /** The blow its present one follows in a chain, which its pose starts from. */
    public Action linkedFrom = Action.STALKING;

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
        dormantYaw = yaw;
        entityData.set(DATA_CHART, new Vector3f((float) centre.x, floorY + 1, (float) centre.z));
        if (level() instanceof ServerLevel server)
            letGo(server);
        if (level() instanceof ServerLevel level && gantry(level) instanceof AtelierMachineTile gantry)
            gantry.sleep();
        alarm = 0;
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
        builder.define(DATA_CORE_OPEN, false);
        builder.define(DATA_VENTING, 0);
        builder.define(DATA_CHART, UNKNOWN_CHART);
        builder.define(DATA_ASIDE, false);
        builder.define(DATA_ASIDE_SPOT, new Vector3f());
        builder.define(DATA_CATCH, 0);
        builder.define(DATA_CATCH_FROM, new Vector3f(0, 1, 0));
        builder.define(DATA_CATCH_TO, new Vector3f());
        builder.define(DATA_HELD_ANVIL, Optional.empty());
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
        return Action.values()[entityData.get(DATA_ACTION) & ACTION_MASK];
    }

    /** @return its blow's place in a chain, 0 for the first and for whatever isn't one */
    public int link()
    {
        return entityData.get(DATA_ACTION) >> LINK_SHIFT;
    }

    /** @return where its hammer will fall, where it will land, or where it aims, as the action it is in has it */
    public Vec3 spot()
    {
        var spot = entityData.get(DATA_SPOT);
        return new Vec3(spot.x(), spot.y(), spot.z());
    }

    /** @return whether its arbalest is out aside at a second fighter */
    public boolean aimsAside()
    {
        return entityData.get(DATA_ASIDE);
    }

    /** @return where its line aside ends, or where the bolt it loosed along it struck */
    public Vec3 asideSpot()
    {
        var spot = entityData.get(DATA_ASIDE_SPOT);
        return new Vec3(spot.x(), spot.y(), spot.z());
    }

    public int reloadTicks()
    {
        return entityData.get(DATA_RELOAD);
    }

    /** @return whether its chest's doors stand open, from half its health on; its core is only bare while its iris is open too */
    public boolean coreOpen()
    {
        return entityData.get(DATA_CORE_OPEN);
    }

    /** @return whether its core can be struck, its iris standing at least half open on it */
    public boolean coreBare()
    {
        return coreOpen() && iris >= 0.5F;
    }

    /** @return how far open its ribs and iris stand on its core, from 0 to 1 */
    public float iris(float partialTicks)
    {
        return Mth.lerp(partialTicks, irisBefore, iris);
    }

    /** Opens the iris on the core or shuts it over it, with a click of its leaves as it starts to. */
    private void moveIris()
    {
        irisBefore = iris;
        boolean bares = coreOpen() && (isDeadOrDying() || MessTactics.baresCore(action(), venting() > 0));
        iris = MessTactics.iris(iris, bares);
        // Opening its chest for the first time has sounds of its own
        if (level().isClientSide() || !coreOpen() || action() == Action.OPENING || isDeadOrDying())
            return;
        if (irisBefore == 0 && iris > 0 || irisBefore == 1 && iris < 1)
            level().playSound(null, blockPosition(), SoundEvents.LODESTONE_COMPASS_LOCK, SoundSource.HOSTILE, 1.5F, bares ? 1.3F : 0.8F);
    }

    /** @return how many ticks of its venting after a beam are left */
    public int venting()
    {
        return entityData.get(DATA_VENTING);
    }

    /** @return the middle of the star chart it keeps to, over its floor, or null while no one knows */
    public @Nullable Vec3 chart()
    {
        var chart = entityData.get(DATA_CHART);
        return chart.y() < -1000 ? null : new Vec3(chart.x(), chart.y(), chart.z());
    }

    /** @return where its core's middle is, in the pose its action puts it in */
    public Vec3 core(float partialTicks)
    {
        var at = getPosition(partialTicks);
        float age = level().isClientSide() ? tickCount - actionSeenAt + partialTicks : actionTicks;
        double crouched = action() == Action.CROUCH ? Math.min(1, age / windup(Action.CROUCH)) : 0;
        var core = MessCore.centre(at.x, at.y, at.z, Mth.rotLerp(partialTicks, yBodyRotO, yBodyRot), action(), crouched);
        return new Vec3(core[0], core[1], core[2]);
    }

    private int windup(Action action)
    {
        return MessTactics.windup(action, coreOpen());
    }

    public LongOpenHashSet brokenTiles()
    {
        return broken;
    }

    public int floorY()
    {
        return floorY;
    }

    /** @return how long the blow it is in winds up, in its place in the chain */
    private int blowWindup()
    {
        return MessTactics.windup(action(), coreOpen(), link() > 0);
    }

    private void act(Action action)
    {
        act(action, 0);
    }

    private void act(Action action, int link)
    {
        actionTicks = 0;
        entityData.set(DATA_ACTION, action.ordinal() | link << LINK_SHIFT);
    }

    private void spot(Vec3 spot)
    {
        entityData.set(DATA_SPOT, new Vector3f((float) spot.x, (float) spot.y, (float) spot.z));
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor)
    {
        super.onSyncedDataUpdated(accessor);
        if (DATA_ASIDE.equals(accessor) && aimsAside())
            asideSeenAt = tickCount;
        if (DATA_CATCH.equals(accessor))
        {
            // What is already in its grasp as it comes is held without its arm having been seen to go out for it
            if (catching() == Phase.REACHING || catching() == Phase.HOLDING && seenCatching != Phase.REACHING)
                catchSeenAt = tickCount;
            seenCatching = catching();
            catchPhaseSeenAt = tickCount;
        }
        if (DATA_ACTION.equals(accessor))
        {
            if (seenAction == Action.HAMMER || seenAction == Action.WEDGED)
                cooledSeenAt = tickCount;
            linkedFrom = link() > 0 ? seenAction : Action.STALKING;
            seenAction = action();
            actionSeenAt = tickCount;
        }
    }

    @Override
    public void tick()
    {
        super.tick();
        moveIris();
        if (level().isClientSide())
            ventEffects();
        if (!level().isClientSide() || action() != Action.BEAM)
            return;
        int ticks = tickCount - actionSeenAt + 1;
        float yaw = yBodyRot * Mth.DEG_TO_RAD;
        if (VoidFireBeam.isFiring(ticks))
            VoidFireBeam.firing(level(), random, core(1), spot(), ticks);
        else
            VoidFireBeam.charging(level(), random, core(1), new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw)), ticks);
    }

    /**
     * On the client: looks for the chart's broken tiles every second, and gives each vent its wisps while it idles, puffs at its lip as it
     * hisses, and steam and droplets thrown from the top of its jet.
     */
    private void ventEffects()
    {
        var chart = chart();
        if (chart == null)
            return;
        int floor = (int) Math.floor(chart.y) - 1;
        if (tickCount % VENT_LOOK_EVERY == 0)
        {
            ventsSeen.clear();
            int reach = (int) Math.ceil(AtelierPlan.ARENA_RADIUS);
            for (int dz = -reach; dz <= reach; dz++)
                for (int dx = -reach; dx <= reach; dx++)
                {
                    int x = (int) Math.floor(chart.x) + dx, z = (int) Math.floor(chart.z) + dz;
                    var state = level().getBlockState(new BlockPos(x, floor, z));
                    if (state.getBlock() instanceof AtelierStarFloorBlock && state.getValue(AtelierStarFloorBlock.CRACK) == MessFloor.BROKEN)
                        ventsSeen.add(MessFloor.pack(x, z));
                }
        }
        long time = level().getGameTime();
        for (long tile : ventsSeen)
        {
            int x = MessFloor.unpackX(tile), z = MessFloor.unpackZ(tile);
            switch (MessFloor.vent(x, z, time, time - burstSeenAt))
            {
                case IDLE ->
                {
                    if (random.nextInt(VENT_WISP_EVERY) == 0)
                        level().addParticle(ParticleTypes.WHITE_SMOKE, x + 0.3 + random.nextFloat() * 0.4, floor + 1, z + 0.3 + random.nextFloat() * 0.4, 0, 0.03, 0);
                }
                case HISS ->
                {
                    if (time % 3 == 0)
                        level().addParticle(ParticleTypes.POOF, x + 0.5, floor + 1, z + 0.5, (random.nextFloat() - 0.5) * 0.06, 0.04, (random.nextFloat() - 0.5) * 0.06);
                }
                case JET ->
                {
                    double top = floor + 1 + VENT_HEIGHT * 0.9;
                    if (time % 2 == 0)
                        level().addParticle(ParticleTypes.CLOUD, x + 0.5, top, z + 0.5, (random.nextFloat() - 0.5) * 0.1, 0.05, (random.nextFloat() - 0.5) * 0.1);
                    double angle = random.nextDouble() * Math.PI * 2;
                    level().addParticle(ParticleTypes.SPLASH, x + 0.5 + Math.cos(angle) * 0.3, top, z + 0.5 + Math.sin(angle) * 0.3, Math.cos(angle) * 0.12, 0.1,
                            Math.sin(angle) * 0.12);
                }
            }
        }
    }

    @Override
    public void handleEntityEvent(byte event)
    {
        if (event == BURST)
            burstSeenAt = level().getGameTime();
        else if (event == LOOSED || event == LOOSED_ASIDE)
        {
            loosedSeenAt = tickCount;
            loosedAside = event == LOOSED_ASIDE;
        }
        else
            super.handleEntityEvent(event);
    }

    /** Forces an action for review, as if it had chosen it against its current target. @return whether it took the action up */
    public boolean perform(Action action)
    {
        if (!(level() instanceof ServerLevel level))
            return false;
        boolean strike = action != Action.WAKING && action != Action.DORMANT && action != Action.OPENING && action != Action.STIRRING;
        if (action == Action.BEAM && !coreOpen())
            return false;
        var target = strike ? target(level) : null;
        if (strike && target == null)
            return false;
        // Only once the action is sure to be taken up, which leaves the leap behind
        endFlight();
        // Its alarm cut short, the hall shuts as if it had woken, or opens again if it is put back dormant
        if (action() == Action.STIRRING && action != Action.STIRRING && site(level) != null)
        {
            AtelierArena.lockdown(level, site, action != Action.DORMANT);
            AtelierArena.brakeOrrery(level, site, false);
        }
        if (action == Action.OPENING)
            open(level);
        else if (strike)
            start(level, action, target);
        else
            act(action);
        return true;
    }

    /** A leap cut short sets it down where it meant to land, solid again. */
    private void endFlight()
    {
        if (action() != Action.LEAP)
            return;
        noPhysics = false;
        setDeltaMovement(Vec3.ZERO);
        setPos(leapTo);
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (isDeadOrDying())
            return;
        if (centre == null)
        {
            centre = position();
            floorY = getBlockY() - 1;
            dormantYaw = getYRot();
        }
        if (entityData.get(DATA_CHART).y() < -1000)
            entityData.set(DATA_CHART, new Vector3f((float) centre.x, floorY + 1, (float) centre.z));
        crackOnward(level);
        if (rest > 0)
            rest--;
        if (reloadTicks() > 0)
            entityData.set(DATA_RELOAD, reloadTicks() - 1);
        if (beamCooldown > 0)
            beamCooldown--;
        if (venting() > 0)
        {
            entityData.set(DATA_VENTING, venting() - 1);
            if (venting() % 4 == 0)
                chestSteam(level, 2);
        }
        sinceLeap++;
        actionTicks++;
        vent(level);
        if (!coreOpen() && getHealth() <= getMaxHealth() * CORE_OPENS_AT && opensNow(action()))
            open(level);

        var target = target(level);
        setTarget(target);
        var action = action();
        switch (action)
        {
            case DORMANT -> dormant(level);
            case STIRRING -> stirring(level);
            case WAKING ->
            {
                if (actionTicks == 1 && site(level) != null)
                {
                    AtelierArena.lockdown(level, site, true);
                    AtelierArena.brakeOrrery(level, site, false);
                }
                if (actionTicks == CLAMPS_RELEASE)
                {
                    if (gantry(level) instanceof AtelierMachineTile gantry)
                        gantry.wake(level.getGameTime());
                    level.playSound(null, blockPosition(), SoundEvents.IRON_DOOR_OPEN, SoundSource.HOSTILE, 2, 0.5F);
                    steam(level, STEAM_PUFFS * 3);
                }
                if (actionTicks == 1 || actionTicks % 20 == 0)
                    steam(level, STEAM_PUFFS);
                if (actionTicks >= WAKE_TICKS)
                    act(Action.STALKING);
            }
            case STALKING -> stalk(level, target);
            case TWIN_CUT -> twinCut(level, target);
            case SPIN_CUT -> spinCut(level, target);
            case HAMMER -> hammer(level, target);
            case ARBALEST -> arbalest(level, target);
            case CROUCH -> crouch(level, target);
            case LEAP -> leap(level);
            case WEDGED ->
            {
                if (actionTicks >= WEDGED_TICKS)
                    act(Action.STALKING);
            }
            case OPENING -> opening(level);
            case BEAM -> beam(level, target);
            case RETURNING -> returning();
        }
        shootAside(level, target);
        workItsCatch(level);
        workTheGuns(level);
        watchTheChart(level);
        keepOnTheChart();
        FightParties.tick(this);
        // Its bar fills as the alarm runs, so what is coming shows before the hall shuts
        bossEvent.setProgress(action() == Action.STIRRING ? alarm / (float) ALARM_TICKS : getHealth() / getMaxHealth());
        bossEvent.setVisible(action() != Action.DORMANT);
    }

    private void dormant(ServerLevel level)
    {
        getNavigation().stop();
        if (!isChartTrodden(level))
            return;
        alarm = 0;
        act(Action.STIRRING);
    }

    /**
     * Someone treads the star chart: bells toll, the orrery slows to a stand and the grilles come down over the ways out a row at a time. Left in
     * time, it all runs back and it goes on standing dormant; stayed on through it, the chart wakes it.
     */
    private void stirring(ServerLevel level)
    {
        getNavigation().stop();
        boolean trodden = isChartTrodden(level);
        alarm = MessAlarm.next(alarm, trodden);
        if (site(level) != null)
        {
            // Asked every tick rather than as it changes, so an alarm loaded with no one on the chart lets go of the orrery too
            AtelierArena.brakeOrrery(level, site, trodden);
            AtelierArena.alarm(level, site, MessAlarm.grilleSteps(alarm));
        }
        if (trodden && MessAlarm.tolls(alarm))
        {
            level.playSound(null, blockPosition().above(ALARM_BELL_HEIGHT), SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 4, 0.6F);
            steam(level, 2);
        }
        if (MessAlarm.isOver(alarm))
        {
            act(Action.WAKING);
            level.playSound(null, blockPosition(), SoundEvents.PISTON_EXTEND, SoundSource.HOSTILE, 2, 0.5F);
        }
        else if (alarm == 0)
            act(Action.DORMANT);
    }

    private boolean isChartTrodden(ServerLevel level)
    {
        return !level.getEntitiesOfClass(Player.class, new AABB(centre, centre).inflate(AtelierPlan.ARENA_RADIUS, 4, AtelierPlan.ARENA_RADIUS), this::wakesIt).isEmpty();
    }

    /** @return whether a player treads the star chart, which sounds the alarm and then wakes it */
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
        boolean onFloor = isOnFloor(target);
        double distance = horizontal(target);
        noteHeld(target);
        boolean reachable = onFloor && distance <= LEAP_FAR && target.getY() < getY() + 2;
        outOfReach = reachable ? 0 : outOfReach + 1;
        var next = MessTactics.choose(new MessTactics.Situation(distance, onFloor, sinceLeap, leapInterval, outOfReach, rest == 0, rest == 0 && !isCatchingWith(Arm.LOWER_RIGHT),
                reloadTicks() == 0 && !isCatchingWith(Arm.LOWER_LEFT), favourHammer, coreOpen(), beamCooldown == 0, venting() > 0, underGantry(), isBarred(level, target), held >= SHUT_IN_TICKS));
        if (next == Action.TWIN_CUT && isSurrounded(level, target))
            next = Action.SPIN_CUT;
        if (next != Action.STALKING)
        {
            start(level, next, target);
            return;
        }
        // A leap due under its gantry waits until it has stepped out of it, on its target's side
        if (onFloor && underGantry() && (sinceLeap >= leapInterval || outOfReach >= LEAP_OUT_OF_REACH))
        {
            var out = outOfGantry(target.position());
            getNavigation().moveTo(out.x, floorY + 1, out.z, 1);
            return;
        }
        var goal = clamp(target.position());
        if (horizontalTo(goal) > STAND_REACH)
            getNavigation().moveTo(goal.x, floorY + 1, goal.z, 1);
        else
            getNavigation().stop();
    }

    private boolean isOnFloor(LivingEntity target)
    {
        return onTheChart(target.position()) && target.getY() < floorY + 4;
    }

    /** @return whether it stands under its gantry's beam, where a leap would carry it up through it, so it walks out first */
    public boolean underGantry()
    {
        if (centre == null)
            return false;
        double yaw = Math.toRadians(dormantYaw), dx = getX() - centre.x, dz = getZ() - centre.z;
        double across = Math.cos(yaw) * dx + Math.sin(yaw) * dz, ahead = -Math.sin(yaw) * dx + Math.cos(yaw) * dz;
        double half = getBbWidth() / 2;
        return Math.abs(across) < GANTRY_HALF_SPAN + half && Math.abs(ahead) < GANTRY_HALF_DEPTH + half;
    }

    /** @return where it stands clear of its gantry's beam, straight ahead or behind of where it is, on the side toward a point */
    private Vec3 outOfGantry(Vec3 toward)
    {
        double yaw = Math.toRadians(dormantYaw);
        var ahead = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        double side = ahead.dot(toward.subtract(centre)) < 0 ? -1 : 1;
        double now = ahead.dot(position().subtract(centre));
        return position().add(ahead.scale(side * (GANTRY_HALF_DEPTH + getBbWidth() / 2 + GANTRY_CLEARANCE) - now));
    }

    /** Counts how long it has been walking at its target without getting anywhere. */
    private void noteHeld(LivingEntity target)
    {
        boolean moves = position().distanceToSqr(heldAt) > 0.25;
        if (moves || horizontalTo(clamp(target.position())) <= STAND_REACH)
        {
            held = 0;
            heldAt = position();
        }
        else
            held++;
    }

    /**
     * @return whether something built stands in its way that its blades bring down: close ahead of it and too high to step on, round it once it has got
     * nowhere for a moment, or under a target perched out of its reach
     */
    private boolean isBarred(ServerLevel level, LivingEntity target)
    {
        if (centre == null || !level.getGameRules().get(GameRules.MOB_GRIEFING))
            return false;
        var goal = clamp(target.position());
        var way = new Vec3(goal.x - getX(), 0, goal.z - getZ());
        var body = getBoundingBox();
        var ahead = new AABB(body.minX, floorY + 2.1, body.minZ, body.maxX, body.maxY, body.maxZ);
        if (way.horizontalDistance() > STAND_REACH && isBuiltIn(level, ahead.expandTowards(way.normalize().scale(BARRED_AHEAD))))
            return true;
        // Once held, even what it might have stepped over, such as a fence
        if (held >= HELD_TICKS && isBuiltIn(level, ahead.setMinY(floorY + 1.1).inflate(BARRED_AHEAD, 0, BARRED_AHEAD)))
            return true;
        // No higher than its blades fell, or what they leave standing would have it cut at nothing for good
        double top = Math.min(target.getY() - 0.1, floorY + FELL_MOST + 0.9);
        return target.getY() >= getY() + 2 && onTheChart(target.position()) && horizontal(target) <= TWIN_CUT_REACH - 0.5
               && isBuiltIn(level, new AABB(target.getX() - 0.3, floorY + 1.1, target.getZ() - 0.3, target.getX() + 0.3, top, target.getZ() + 0.3));
    }

    /**
     * @return whether a block was put up by someone and gives to it. The hall itself is unbreakable but for its loose furnishings, which it leaves be:
     * all of them off the star chart, and on it those the hall was furnished with, as the lamps round the drum
     */
    private boolean isBuilt(ServerLevel level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        return pos.getY() > floorY && BreachPath.gives(level, pos, state)
               && !(state.getBlock() instanceof AtelierPropBlock && (!onTheChart(Vec3.atCenterOf(pos)) || isFurnished(level, pos)));
    }

    /** @return whether the hall was laid out with a prop at a place */
    private boolean isFurnished(ServerLevel level, BlockPos pos)
    {
        var site = site(level);
        return site != null && AtelierPlan.get().prop(site.planX(pos.getX(), pos.getZ()), pos.getY() - UnderwayLevels.MIN_Y, site.planZ(pos.getX(), pos.getZ())) != AtelierPlan.NO_PROP;
    }

    private boolean isBuiltIn(ServerLevel level, AABB box)
    {
        for (var pos : BlockPos.betweenClosed(Mth.floor(box.minX), Mth.floor(box.minY), Mth.floor(box.minZ), Mth.floor(box.maxX), Mth.floor(box.maxY), Mth.floor(box.maxZ)))
            if (isBuilt(level, pos))
                return true;
        return false;
    }

    /** Breaks a built block, dropping it, where mobs may. @return whether it went */
    private boolean smash(ServerLevel level, BlockPos pos)
    {
        return level.getGameRules().get(GameRules.MOB_GRIEFING) && isBuilt(level, pos) && level.destroyBlock(pos, true, this, Block.UPDATE_LIMIT);
    }

    /** Clears what is built over the floor within a radius of a spot, up to a height. */
    private void smashRound(ServerLevel level, Vec3 spot, double radius, int height)
    {
        int reach = Mth.ceil(radius);
        for (var pos : BlockPos.betweenClosed(Mth.floor(spot.x) - reach, floorY + 1, Mth.floor(spot.z) - reach, Mth.floor(spot.x) + reach, floorY + height, Mth.floor(spot.z) + reach))
            if (Math.hypot(pos.getX() + 0.5 - spot.x, pos.getZ() + 0.5 - spot.z) <= radius + 0.5)
                smash(level, pos);
    }

    /** Its blades take whatever is built within their sweep, or all round it once it has been held, higher the higher its target stands on it. */
    private void fell(ServerLevel level, @Nullable LivingEntity target)
    {
        int reach = Mth.ceil(TWIN_CUT_REACH);
        int height = target == null ? FELL_LEAST : Mth.clamp(Mth.ceil(target.getY()) - floorY, FELL_LEAST, FELL_MOST);
        for (var pos : BlockPos.betweenClosed(getBlockX() - reach, floorY + 1, getBlockZ() - reach, getBlockX() + reach, floorY + height, getBlockZ() + reach))
        {
            double dx = pos.getX() + 0.5 - getX(), dz = pos.getZ() + 0.5 - getZ();
            if (cutsRound ? Math.hypot(dx, dz) <= TWIN_CUT_REACH : MessTactics.inCut(getYRot(), dx, dz))
                smash(level, pos);
        }
    }

    private void start(ServerLevel level, Action action, LivingEntity target)
    {
        start(level, action, target, 0);
    }

    private void start(ServerLevel level, Action action, LivingEntity target, int link)
    {
        getNavigation().stop();
        cutsRound = held >= HELD_TICKS || action == Action.SPIN_CUT;
        // A shot or a beam gets it no further out of what holds it, and a hammer blow only clears what lies ahead, so the next cut still goes all round
        if (action != Action.ARBALEST && action != Action.BEAM && action != Action.HAMMER)
            held = 0;
        act(action, link);
        switch (action)
        {
            case HAMMER ->
            {
                favourHammer = link > 0 && favourHammer;
                var way = new Vec3(target.getX() - getX(), 0, target.getZ() - getZ());
                way = way.lengthSqr() < 1.0E-4 ? getLookAngle() : way.normalize();
                spot(clamp(position().add(way.scale(HAMMER_SPOT))).with(net.minecraft.core.Direction.Axis.Y, floorY + 1));
                faceTowards(target);
                caughtByRing.clear();
            }
            case TWIN_CUT ->
            {
                // Its chains open with the hammer and the blades by turns
                favourHammer = link == 0 || favourHammer;
                faceTowards(target);
            }
            case SPIN_CUT ->
            {
                favourHammer = link == 0 || favourHammer;
                faceTowards(target);
                level.playSound(null, blockPosition(), SoundEvents.PISTON_CONTRACT, SoundSource.HOSTILE, 2, 0.4F);
            }
            case ARBALEST -> spot(target.getBoundingBox().getCenter());
            case CROUCH -> steam(level, STEAM_PUFFS);
            case BEAM ->
            {
                faceTowards(target);
                beamDirection = Vec3.ZERO;
                playSound(VoidHeartSounds.DRAGOON_CHARGE, 2, 0.8F);
            }
            default ->
            {
            }
        }
    }

    /** Goes from the blow it has struck into the next of its chain, if its target still keeps near. @return whether it did */
    private boolean goOn(ServerLevel level, @Nullable LivingEntity target)
    {
        // While its core vents it is worn out, and strikes one blow at a time
        if (actionTicks != MessTactics.linksAt(action(), coreOpen(), link() > 0) || target == null || venting() > 0)
            return false;
        var next = MessTactics.follow(action(), link(), horizontal(target), isOnFloor(target), coreOpen(), isSurrounded(level, target));
        if (next == Action.STALKING)
            return false;
        if (next == Action.HAMMER && isCatchingWith(Arm.LOWER_RIGHT))
            next = Action.TWIN_CUT;
        start(level, next, target, link() + 1);
        return true;
    }

    /** The chain is over: it stands spent a moment before its blades or its hammer are ready again. */
    private void endChain()
    {
        rest = CHAIN_REST;
        act(Action.STALKING);
    }

    /** A blow of its own arms. None of them is lost to the moment of grace after another, nor after a round of the hall's guns. */
    private boolean strike(ServerLevel level, LivingEntity body, float damage)
    {
        body.damageCooldownTime = 0;
        return body.hurtServer(level, damageSources().source(BLOW, this), damage);
    }

    private void twinCut(ServerLevel level, @Nullable LivingEntity target)
    {
        int windup = blowWindup();
        boolean linked = link() > 0;
        if (actionTicks < windup - (linked ? CHAIN_LOCK : 0) && target != null)
        {
            faceTowards(target);
            if (linked && horizontal(target) > CHAIN_NEAR)
            {
                var way = new Vec3(target.getX() - getX(), 0, target.getZ() - getZ()).normalize().scale(CHAIN_STRIDE);
                setDeltaMovement(way.x, getDeltaMovement().y, way.z);
            }
        }
        // With an arm still at what it caught it cuts with the other blade alone
        if (actionTicks == windup || actionTicks == windup + TWIN_CUT_SECOND_BLADE && !isCatchingWith(Arm.UPPER_LEFT))
        {
            level.playSound(null, blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.5F, 0.6F);
            fell(level, target);
            for (var body : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(TWIN_CUT_REACH, 1, TWIN_CUT_REACH), this::canStrike))
            {
                if (!MessTactics.inCut(getYRot(), body.getX() - getX(), body.getZ() - getZ()))
                    continue;
                strike(level, body, TWIN_CUT_DAMAGE);
            }
        }
        if (!goOn(level, target) && actionTicks >= MessTactics.duration(Action.TWIN_CUT, coreOpen(), linked))
            endChain();
    }

    /**
     * @return whether someone else fighting it stands in its blades' reach where a cut at its target would miss them. While its core vents it is
     * worn out, and only cuts ahead, as it does with a hand full.
     */
    private boolean isSurrounded(ServerLevel level, LivingEntity target)
    {
        if (venting() > 0 || catching() != Phase.NONE)
            return false;
        float yaw = yawTo(target);
        return !level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(TWIN_CUT_REACH, 1, TWIN_CUT_REACH), player -> player != target && valid(player)
                && horizontal(player) <= TWIN_CUT_REACH && !MessTactics.inCut(yaw, player.getX() - getX(), player.getZ() - getZ())).isEmpty();
    }

    /** Swords held straight out, it turns all the way round at the waist. It faces where it did as it began, so stepping back is the way out. */
    private void spinCut(ServerLevel level, @Nullable LivingEntity target)
    {
        int turning = actionTicks - blowWindup();
        if (turning == 1)
            fell(level, target);
        if (turning >= 1 && turning <= SPIN_TICKS)
        {
            if (turning % (SPIN_TICKS / 2) == 1)
            {
                cutThisHalfTurn.clear();
                level.playSound(null, blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 2, 0.5F);
            }
            for (var body : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(TWIN_CUT_REACH, 1, TWIN_CUT_REACH), this::canStrike))
            {
                if (!MessTactics.passedBySpin(getYRot(), body.getX() - getX(), body.getZ() - getZ(), turning) || !cutThisHalfTurn.add(body.getUUID()))
                    continue;
                strike(level, body, TWIN_CUT_DAMAGE);
            }
        }
        if (actionTicks >= MessTactics.duration(Action.SPIN_CUT, coreOpen(), link() > 0))
            endChain();
    }

    /**
     * Against a party its arbalest arm works on its own: as its swords or its hammer start on one of them, it goes out aside at another, shows its
     * line, holds it still a moment and looses. It lets the shot go once the blow it goes with is over or broken off, or once its line lies where
     * that arm can't turn.
     */
    private void shootAside(ServerLevel level, @Nullable LivingEntity target)
    {
        boolean striking = action() == Action.TWIN_CUT || action() == Action.HAMMER;
        if (asideTicks == 0)
        {
            if (!striking || actionTicks > 1 || target == null || reloadTicks() > 0 || fightParty().size() < ASIDE_PARTY || isCatchingWith(Arm.LOWER_LEFT))
                return;
            asideTarget = asideTarget(level, target);
            if (asideTarget == null)
                return;
            level.playSound(null, blockPosition(), SoundEvents.CROSSBOW_LOADING_END.value(), SoundSource.HOSTILE, 2, 0.6F);
            asideSpot(asideTarget.getBoundingBox().getCenter());
            entityData.set(DATA_ASIDE, true);
        }
        asideTicks++;
        boolean aiming = asideTicks <= ARBALEST_AIM;
        if (asideTicks <= ARBALEST_AIM - ASIDE_LOCK && asideTarget != null)
            asideSpot(asideTarget.getBoundingBox().getCenter());
        var line = asideSpot().subtract(position());
        if (!striking || asideTicks > ARBALEST_AIM + ARBALEST_RECOVER
            || aiming && (asideTarget == null || !valid(asideTarget) || !MessTactics.inArbalestArc(getYRot(), line.x, line.z)))
        {
            asideTicks = 0;
            asideTarget = null;
            entityData.set(DATA_ASIDE, false);
            return;
        }
        if (asideTicks == ARBALEST_AIM)
        {
            asideSpot(loose(level, position().add(asideMuzzleOffset(getYRot(), asideSpot().subtract(position()))), asideSpot()));
            level.broadcastEntityEvent(this, LOOSED_ASIDE);
        }
    }

    /** @return the farthest other fighter its arbalest arm can turn to and see, as those hanging back are safe from the rest of it */
    private @Nullable Player asideTarget(ServerLevel level, LivingEntity target)
    {
        var players = level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(ARBALEST_MAX), player -> player != target && valid(player)
                && horizontal(player) >= ARBALEST_OFF_FLOOR_MIN && horizontal(player) <= ARBALEST_MAX
                && MessTactics.inArbalestArc(getYRot(), player.getX() - getX(), player.getZ() - getZ()) && hasLineOfSight(player));
        return players.stream().max(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
    }

    private void asideSpot(Vec3 spot)
    {
        entityData.set(DATA_ASIDE_SPOT, new Vector3f((float) spot.x, (float) spot.y, (float) spot.z));
    }

    /** @return how far it is with catching something */
    public Phase catching()
    {
        return Phase.values()[entityData.get(DATA_CATCH) & PHASE_MASK];
    }

    /** @return the arm that is at it, or was last */
    public Arm catchArm()
    {
        return Arm.values()[entityData.get(DATA_CATCH) >> ARM_SHIFT];
    }

    private boolean isCatchingWith(Arm arm)
    {
        return catching() != Phase.NONE && catchArm() == arm;
    }

    /** @return the anvil in its hand, or null */
    public @Nullable BlockState heldAnvil()
    {
        return entityData.get(DATA_HELD_ANVIL).orElse(null);
    }

    /** @return the place it throws what it holds at */
    public Vec3 catchTo()
    {
        var to = entityData.get(DATA_CATCH_TO);
        return new Vec3(to.x(), to.y(), to.z());
    }

    /** @return which way its catching arm points, so many ticks into the phase it is in, facing {@code yaw} from {@code at} */
    public Vec3 catchWay(Vec3 at, float yaw, double ticks)
    {
        var from = entityData.get(DATA_CATCH_FROM);
        var to = catchTo().subtract(at.add(MessCatch.shoulder(yaw, catchArm())));
        return MessCatch.way(catching(), ticks, new Vec3(from.x(), from.y(), from.z()), to.lengthSqr() < 1.0E-4 ? new Vec3(0, 1, 0) : to.normalize());
    }

    @Override
    public Vec3 hand(float partialTicks)
    {
        if (handDrawn != null && level().isClientSide() && tickCount - handDrawnAt <= 1)
            return handDrawn;
        var at = getPosition(partialTicks);
        float yaw = Mth.rotLerp(partialTicks, yBodyRotO, yBodyRot);
        double ticks = level().isClientSide() ? tickCount - catchPhaseSeenAt + partialTicks : catchTicks;
        return at.add(MessCatch.shoulder(yaw, catchArm())).add(catchWay(at, yaw, ticks).scale(MessCatch.REACH));
    }

    private void catching(Phase phase, Arm arm)
    {
        catchTicks = 0;
        entityData.set(DATA_CATCH, phase.ordinal() | arm.ordinal() << ARM_SHIFT);
    }

    /** Points its catching arm at something, or turns it back up if that is on its very shoulder. */
    private void reachFor(Vec3 thing)
    {
        var way = thing.subtract(position().add(MessCatch.shoulder(yBodyRot, catchArm())));
        way = way.lengthSqr() < 0.01 ? new Vec3(0, 1, 0) : way.normalize();
        entityData.set(DATA_CATCH_FROM, way.toVector3f());
    }

    /**
     * An arm of its own for what is thrown at it, beside whatever the rest of it does: it goes out for a Klein Star that will come within its reach or
     * an anvil falling on it, takes it, winds back and throws it, a star back at whoever sent it, an anvil at the nearest player. It has one hand for
     * this, so whatever comes while that is full gets through.
     */
    private void workItsCatch(ServerLevel level)
    {
        catchTicks++;
        switch (catching())
        {
            case NONE -> watchTheAir(level);
            case REACHING ->
            {
                if (incoming == null || incoming.isRemoved() || catchTicks > MessCatch.GIVE_UP)
                {
                    incoming = null;
                    catching(Phase.NONE, catchArm());
                }
                else if (incoming instanceof FallingBlockEntity anvil)
                    grab(level, anvil);
            }
            case HOLDING ->
            {
                if (heldAnvil() == null && (incoming == null || incoming.isRemoved()))
                    catching(Phase.NONE, catchArm());
                else
                    windBack(level);
            }
            case THROWN ->
            {
                if (catchTicks >= MessCatch.RECOVER)
                    catching(Phase.NONE, catchArm());
            }
        }
    }

    private void watchTheAir(ServerLevel level)
    {
        if (!MessCatch.catches(action(), venting() > 0))
            return;
        var arm = MessCatch.arm(action(), aimsAside());
        var shoulder = position().add(MessCatch.shoulder(yBodyRot, arm));
        for (var star : level.getEntitiesOfClass(KleinStar.class, getBoundingBox().inflate(STARS_WITHIN), KleinStar::catchable))
        {
            if (star.comesWithin(shoulder, MessCatch.GRASP, MessCatch.LEAD) < 0)
                continue;
            incoming = star;
            catching(Phase.REACHING, arm);
            reachFor(star.center());
            star.divert(level, this);
            return;
        }
        var over = getBoundingBox().inflate(ANVIL_ASIDE, 0, ANVIL_ASIDE).setMinY(getY() + getBbHeight() / 2).expandTowards(0, ANVILS_WITHIN, 0);
        for (var anvil : level.getEntitiesOfClass(FallingBlockEntity.class, over, falling -> falling.getBlockState().is(BlockTags.ANVIL)))
        {
            double fall = -anvil.getDeltaMovement().y;
            if (fall <= 0 || anvil.getY() - fall * MessCatch.LEAD > shoulder.y + MessCatch.REACH)
                continue;
            incoming = anvil;
            catching(Phase.REACHING, arm);
            grab(level, anvil);
            return;
        }
    }

    /** Follows a falling anvil with its hand and takes it once it has come down to it. */
    private void grab(ServerLevel level, FallingBlockEntity anvil)
    {
        var middle = anvil.getBoundingBox().getCenter();
        reachFor(middle);
        double off = middle.distanceTo(position().add(MessCatch.shoulder(yBodyRot, catchArm())));
        if (off > MessCatch.REACH + Math.max(0.3, -anvil.getDeltaMovement().y / 2))
            return;
        entityData.set(DATA_HELD_ANVIL, Optional.of(anvil.getBlockState()));
        anvil.discard();
        incoming = null;
        thrownAt = null;
        catching(Phase.HOLDING, catchArm());
        level.playSound(null, BlockPos.containing(middle), SoundEvents.ANVIL_PLACE, SoundSource.HOSTILE, 1.5F, 0.6F);
        level.sendParticles(ParticleTypes.CRIT, middle.x, middle.y - 0.4, middle.z, 10, 0.3, 0.1, 0.3, 0.2);
    }

    @Override
    public boolean takes(KleinStar star)
    {
        if (star != incoming || catching() != Phase.REACHING || isDeadOrDying())
            return false;
        thrownAt = star.owner();
        catching(Phase.HOLDING, catchArm());
        level().playSound(null, BlockPos.containing(star.center()), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.HOSTILE, 2, 0.7F);
        return true;
    }

    @Override
    public boolean holds(KleinStar star)
    {
        return star == incoming && catching() == Phase.HOLDING && isAlive();
    }

    /** With something in its hand: settles on where to throw it, and once its arm has swung throws it there, or sooner if it is about to be in the air. */
    private void windBack(ServerLevel level)
    {
        var star = incoming instanceof KleinStar held ? held : null;
        if (catchTicks <= (star != null ? MessCatch.STAR_LOCK : MessCatch.ANVIL_LOCK))
        {
            if (thrownAt == null || !mayThrowAt(thrownAt))
                thrownAt = nearestToThrowAt(level);
            var to = thrownAt == null ? position().add(getLookAngle().multiply(1, 0, 1).normalize().scale(THROWN_AWAY))
                                      : star != null ? thrownAt.getBoundingBox().getCenter() : thrownAt.position();
            entityData.set(DATA_CATCH_TO, to.toVector3f());
        }
        if (catchTicks < MessCatch.HOLD && action() != Action.LEAP)
            return;
        var hand = hand(1);
        if (star != null)
            star.hurl(level, this, catchTo());
        else
        {
            HurledAnvil.hurl(level, this, heldAnvil(), hand, catchTo());
            level.playSound(null, BlockPos.containing(hand), SoundEvents.TRIDENT_THROW.value(), SoundSource.HOSTILE, 2, 0.5F);
        }
        entityData.set(DATA_HELD_ANVIL, Optional.empty());
        incoming = null;
        thrownAt = null;
        catching(Phase.THROWN, catchArm());
    }

    private boolean mayThrowAt(LivingEntity body)
    {
        return body != this && body.isAlive() && !body.isSpectator() && body.level() == level() && distanceToSqr(body) < TARGET_REACH * TARGET_REACH;
    }

    /** @return the player nearest it that it fights, or failing any the nearest who only looks on, or null */
    private @Nullable LivingEntity nearestToThrowAt(ServerLevel level)
    {
        return level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(TARGET_REACH), this::mayThrowAt).stream()
                .min(java.util.Comparator.<Player, Boolean>comparing(player -> !valid(player)).thenComparingDouble(this::distanceToSqr)).orElse(null);
    }

    /** What its hand holds falls out of it: an anvil to the floor, while a star bursts where it is. */
    private void letGo(ServerLevel level)
    {
        var anvil = heldAnvil();
        if (anvil != null && level.getGameRules().get(GameRules.ENTITY_DROPS))
            spawnAtLocation(level, anvil.getBlock());
        entityData.set(DATA_HELD_ANVIL, Optional.empty());
        incoming = null;
        thrownAt = null;
        catching(Phase.NONE, catchArm());
    }

    private void hammer(ServerLevel level, @Nullable LivingEntity target)
    {
        var spot = spot();
        int windup = blowWindup();
        if (actionTicks == windup)
        {
            level.playSound(null, BlockPos.containing(spot), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 2, 0.5F);
            level.sendParticles(ParticleTypes.EXPLOSION, spot.x, spot.y, spot.z, 1, 0, 0, 0, 0);
            for (var body : level.getEntitiesOfClass(LivingEntity.class, new AABB(spot, spot).inflate(HAMMER_HIT_RADIUS, 2, HAMMER_HIT_RADIUS), this::canStrike))
            {
                if (horizontal(body, spot) <= HAMMER_HIT_RADIUS)
                {
                    if (strike(level, body, HAMMER_DAMAGE))
                        body.igniteForSeconds(HAMMER_BURN_SECONDS);
                    caughtByRing.add(body.getUUID());
                }
            }
            smashRound(level, spot, HAMMER_HIT_RADIUS, FELL_LEAST);
            crack(level, Mth.floor(spot.x), Mth.floor(spot.z), 1);
        }
        int sinceSlam = actionTicks - windup;
        if (sinceSlam > 0)
        {
            for (var body : level.getEntitiesOfClass(LivingEntity.class, new AABB(spot, spot).inflate(SHOCKWAVE_RADIUS + 1, 2, SHOCKWAVE_RADIUS + 1), this::canStrike))
            {
                if (body.onGround() && !caughtByRing.contains(body.getUUID()) && MessTactics.caughtByRing(horizontal(body, spot), sinceSlam))
                {
                    caughtByRing.add(body.getUUID());
                    strike(level, body, SHOCKWAVE_DAMAGE);
                }
            }
        }
        if (!goOn(level, target) && actionTicks >= MessTactics.duration(Action.HAMMER, coreOpen(), link() > 0))
            endChain();
    }

    private void arbalest(ServerLevel level, @Nullable LivingEntity target)
    {
        if (actionTicks < ARBALEST_AIM && target != null)
        {
            faceTowards(target);
            spot(target.getBoundingBox().getCenter());
        }
        if (actionTicks == ARBALEST_AIM)
        {
            spot(loose(level, muzzle(), spot()));
            level.broadcastEntityEvent(this, LOOSED);
        }
        if (actionTicks >= MessTactics.duration(Action.ARBALEST, coreOpen()))
            act(Action.STALKING);
    }

    /**
     * Looses a bolt along the line it showed, which goes through a built wall's first blocks. A raised shield stops it but is knocked out of use for
     * a moment.
     *
     * @return where the bolt stopped
     */
    private Vec3 loose(ServerLevel level, Vec3 muzzle, Vec3 aim)
    {
        level.playSound(null, BlockPos.containing(muzzle), SoundEvents.CROSSBOW_SHOOT, SoundSource.HOSTILE, 2, 0.5F);
        UnderwayShots.puff(level, muzzle);
        var way = aim.subtract(muzzle);
        var reach = muzzle.add(way.normalize().scale(ARBALEST_MAX + 4));
        var hit = clip(level, muzzle, reach);
        for (int shattered = 0; shattered < BOLT_SHATTERS && hit.getType() == HitResult.Type.BLOCK && smash(level, hit.getBlockPos()); shattered++)
            hit = clip(level, muzzle, reach);
        var end = hit.getLocation();
        Player struck = null;
        double nearest = Double.MAX_VALUE;
        for (var player : level.getEntitiesOfClass(Player.class, new AABB(muzzle, end).inflate(1), this::canStrike))
        {
            var met = player.getBoundingBox().inflate(ARBALEST_BOLT_WIDTH).clip(muzzle, end);
            if (met.isPresent() && met.get().distanceToSqr(muzzle) < nearest)
            {
                nearest = met.get().distanceToSqr(muzzle);
                struck = player;
                end = met.get();
            }
        }
        entityData.set(DATA_RELOAD, ARBALEST_RELOAD + ARBALEST_RECOVER);
        if (struck == null)
            return end;
        var source = damageSources().source(BOLT, this);
        if (struck.applyItemBlocking(level, source, ARBALEST_DAMAGE) > 0)
        {
            var shield = struck.getItemBlockingWith();
            var blocks = shield == null ? null : shield.get(DataComponents.BLOCKS_ATTACKS);
            if (blocks != null)
                blocks.disable(level, struck, ARBALEST_SHIELD_SECONDS, shield);
            return end;
        }
        struck.hurtServer(level, source, ARBALEST_DAMAGE);
        return end;
    }

    private BlockHitResult clip(ServerLevel level, Vec3 from, Vec3 to)
    {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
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
        if (actionTicks % 4 == 0)
            for (double side : new double[] { -0.35, 0.35 })
            {
                var knee = at(side, 1.0, -0.2);
                level.sendParticles(ParticleTypes.CLOUD, knee.x, knee.y, knee.z, 1, 0.05, 0.05, 0.05, 0.02);
            }
        if (actionTicks < windup(Action.CROUCH))
            return;
        // With no one to leap at it has no fresh landing spot either
        if (target == null)
        {
            act(Action.STALKING);
            return;
        }
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(BlockPos.containing(getX(), floorY, getZ()))), getX(), floorY + 1.05, getZ(), 30,
                0.8, 0.05, 0.8, 0.15);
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

    /** The hall's guns come out of the drum's wall at regular intervals while it fights, more of them the more players there are to rake. */
    private void workTheGuns(ServerLevel level)
    {
        if (!worksGuns() || action() == Action.OPENING || --gunsIn > 0)
            return;
        // With no one in sight of a port it tries again shortly rather than let the volley go
        gunsIn = volley(level) > 0 ? GunStrafe.interval(coreOpen()) : GUNS_RETRY;
    }

    /** @return whether it is awake and fighting, which keeps the hall's guns out */
    public boolean worksGuns()
    {
        var action = action();
        return isAlive() && action != Action.DORMANT && action != Action.STIRRING && action != Action.WAKING && action != Action.RETURNING;
    }

    /** Has a volley of the hall's guns come out at the players in it. @return how many did */
    public int volley(ServerLevel level)
    {
        if (centre == null || site(level) == null)
            return 0;
        var players = level.getEntitiesOfClass(Player.class,
                new AABB(centre, centre).inflate(AtelierPlan.BALCONY_RADIUS + 2, TARGET_REACH, AtelierPlan.BALCONY_RADIUS + 2), this::valid);
        return AtelierGun.volley(level, this, centre.with(net.minecraft.core.Direction.Axis.Y, floorY + 1), players);
    }

    private @Nullable AtelierSite site(ServerLevel level)
    {
        if (site == null && centre != null)
            site = AtelierArena.site(level, BlockPos.containing(centre));
        return site;
    }

    /** With no one on the star chart for a minute, the fight is laid out again: it heals, its chest shuts and it walks back to where it stood. */
    private void watchTheChart(ServerLevel level)
    {
        var action = action();
        if (action == Action.DORMANT || action == Action.STIRRING || action == Action.RETURNING || centre == null)
        {
            emptyTicks = 0;
            return;
        }
        // Someone on the chart keeps the fight going, and so does anyone fighting it still alive in the hall, wherever they took cover
        var engaged = fightParty().engagedAt(level.getGameTime());
        boolean anyone = !level.getEntitiesOfClass(Player.class, new AABB(centre, centre).inflate(AtelierPlan.ARENA_RADIUS, 4, AtelierPlan.ARENA_RADIUS),
                player -> valid(player) && onTheChart(player.position()) && player.getY() < floorY + 4).isEmpty()
                         // The hall is all it may go after, the balcony included
                         || !level.getEntitiesOfClass(Player.class, new AABB(centre, centre).inflate(AtelierPlan.BALCONY_RADIUS + 2, TARGET_REACH, AtelierPlan.BALCONY_RADIUS + 2),
                player -> valid(player) && engaged.contains(player.getUUID())).isEmpty();
        if (tickCount % LET_IN_EVERY == 0 && site(level) != null)
            letFightersIn(level, fightParty().participants());
        emptyTicks = anyone ? 0 : emptyTicks + 1;
        if (emptyTicks < RESET_TICKS || action == Action.CROUCH || action == Action.LEAP || action == Action.OPENING)
            return;
        emptyTicks = 0;
        setHealth(getMaxHealth());
        entityData.set(DATA_CORE_OPEN, false);
        entityData.set(DATA_VENTING, 0);
        entityData.set(DATA_RELOAD, 0);
        rest = beamCooldown = 0;
        gunsIn = GUNS_FIRST;
        sinceLeap = 0;
        broken.clear();
        pendingCracks.clear();
        if (site(level) != null)
            AtelierArena.reset(level, site);
        setTarget(null);
        act(Action.RETURNING);
    }

    /** Those fighting it who fell and came back are let in through the shut gates, so the lockdown keeps others out but not them. */
    private void letFightersIn(ServerLevel level, java.util.Set<UUID> engaged)
    {
        for (var id : engaged)
        {
            if (level.getPlayerByUUID(id) instanceof ServerPlayer player && player.isAlive() && !player.isSpectator()
                && player.distanceToSqr(centre) < LET_IN_RANGE * LET_IN_RANGE)
                AtelierArena.letIn(level, site, player);
        }
    }

    private static final int    LET_IN_EVERY = 10;
    private static final double LET_IN_RANGE = 48;

    private void returning()
    {
        if (centre == null)
            return;
        if (horizontalTo(centre) > 0.6 && actionTicks < RETURN_TICKS)
        {
            getNavigation().moveTo(centre.x, floorY + 1, centre.z, 1);
            return;
        }
        standDormant(centre, floorY, dormantYaw);
    }

    @Override
    public void die(DamageSource source)
    {
        // Struck down mid-leap it must still land on the floor rather than fall through it
        noPhysics = false;
        super.die(source);
        if (level() instanceof ServerLevel server)
            letGo(server);
        if (!(level() instanceof ServerLevel level) || centre == null || site(level) == null)
            return;
        // Its witnesses are those who fought it: a mate who fell and came back keeps their share, and one who only watched from the balcony has none
        var witnesses = new HashSet<>(fightParty().participants());
        // Felled with no fighter on record, as by a review, those standing in the hall saw it fall
        if (witnesses.isEmpty())
        {
            for (var player : level.getEntitiesOfClass(Player.class, new AABB(centre, centre).inflate(AtelierPlan.BALCONY_RADIUS + 2, TARGET_REACH, AtelierPlan.BALCONY_RADIUS + 2),
                    player -> !player.isSpectator() && player.getY() >= floorY))
                witnesses.add(player.getUUID());
        }
        AtelierArena.fallen(level, site, witnesses);
    }

    /** Falling it stands frozen, drops each weapon in turn, kneels, and a few seconds later collapses into a wreck that stays on the floor. */
    @Override
    protected void tickDeath()
    {
        deathTime++;
        if (!(level() instanceof ServerLevel level) || isRemoved())
            return;
        // Its power fails: sparks from its joints, then each weapon clatters down, it kneels, and it leaks steam and creaks until it gives way
        if (deathTime <= DEATH_DROPS[0] && deathTime % 2 == 0 || deathTime > DEATH_KNEELS && getRandom().nextInt(15) == 0)
        {
            var joint = JOINTS[getRandom().nextInt(JOINTS.length)];
            var at = at(joint[0], joint[1] * (deathTime > DEATH_KNEELS ? 0.75 : 1), joint[2]);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 4, 0.1, 0.1, 0.1, 0.15);
        }
        for (int drop : DEATH_DROPS)
            if (deathTime == drop + DROP_FALL_TICKS)
                level.playSound(null, blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 0.7F, 1.3F);
        if (deathTime == DEATH_KNEELS)
        {
            level.playSound(null, blockPosition(), SoundEvents.PISTON_CONTRACT, SoundSource.HOSTILE, 2, 0.4F);
            steam(level, STEAM_PUFFS);
        }
        if (deathTime > DEATH_KNEELS && deathTime % 10 == 0)
            steam(level, 2);
        if (deathTime > DEATH_KNEELS && deathTime % 25 == 0)
            level.playSound(null, blockPosition(), SoundEvents.IRON_DOOR_CLOSE, SoundSource.HOSTILE, 0.6F, 0.5F);
        if (deathTime == DEATH_COLLAPSE)
        {
            level.playSound(null, blockPosition(), SoundEvents.ANVIL_DESTROY, SoundSource.HOSTILE, 2, 0.5F);
            level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 1.2, getZ(), 30, 0.9, 0.6, 0.9, 0.04);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(BlockPos.containing(getX(), floorY, getZ()))), getX(), getY() + 0.3, getZ(),
                    50, 1.4, 0.2, 1.4, 0.2);
            AtelierArena.wreck(level, blockPosition(), Math.floorMod(Math.round(getYRot() / 90F) + 2, 4));
        }
        if (deathTime < DEATH_COLLAPSE + WRECK_OVERLAP)
            return;
        level.broadcastEntityEvent(this, (byte) 60);
        remove(RemovalReason.KILLED);
    }

    /** @return whether it may break off what it does to open its chest: not in the air, nor already opening */
    private static boolean opensNow(Action action)
    {
        return action != Action.DORMANT && action != Action.WAKING && action != Action.CROUCH && action != Action.LEAP && action != Action.OPENING
               && action != Action.RETURNING && action != Action.STIRRING;
    }

    /**
     * At half its health it staggers back onto its knees and its chest opens on its core, while nothing can harm it. The orrery overhead speeds
     * up.
     */
    private void open(ServerLevel level)
    {
        getNavigation().stop();
        act(Action.OPENING);
        entityData.set(DATA_CORE_OPEN, true);
        level.playSound(null, blockPosition(), SoundEvents.IRON_DOOR_OPEN, SoundSource.HOSTILE, 2, 0.5F);
        if (centre != null && level.getBlockEntity(BlockPos.containing(centre.x, UnderwayLevels.MIN_Y + AtelierPlan.ORRERY_Y, centre.z)) instanceof AtelierOrreryTile orrery)
            orrery.hasten(level.getGameTime());
    }

    private void opening(ServerLevel level)
    {
        if (actionTicks == CHEST_OPENS_FROM)
        {
            level.playSound(null, blockPosition(), SoundEvents.PISTON_CONTRACT, SoundSource.HOSTILE, 2, 0.5F);
            chestSteam(level, 14);
        }
        if (actionTicks == LEFT_DOOR || actionTicks == RIGHT_DOOR)
            level.playSound(null, blockPosition(), SoundEvents.IRON_DOOR_OPEN, SoundSource.HOSTILE, 1.5F, 0.6F);
        for (int leaf = 0; leaf < 4; leaf++)
            if (actionTicks == FIRST_LEAF + leaf * LEAF_STAGGER)
                level.playSound(null, blockPosition(), SoundEvents.LODESTONE_COMPASS_LOCK, SoundSource.HOSTILE, 1.5F, 1.2F + leaf * 0.1F);
        if (actionTicks == CORE_FULL)
        {
            level.playSound(null, blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 2, 0.6F);
            var core = core(1);
            level.sendParticles(VoidHeart.VOID_EMBER_PARTICLE, core.x, core.y, core.z, 24, 0.3, 0.3, 0.3, 0.15);
        }
        if (actionTicks >= OPENING_TICKS)
            act(Action.STALKING);
    }

    /** The Dragoon's beam from its core: charged, then turned slowly after its target as it fires, then the core vents. */
    private void beam(ServerLevel level, @Nullable LivingEntity target)
    {
        getNavigation().stop();
        var from = core(1);
        if (target != null)
        {
            var wanted = target.getBoundingBox().getCenter().subtract(from).normalize();
            beamDirection = VoidFireBeam.aim(beamDirection, wanted, actionTicks);
            float yaw = (float) (Mth.atan2(beamDirection.z, beamDirection.x) * Mth.RAD_TO_DEG) - 90;
            setYRot(yaw);
            setYBodyRot(yaw);
            setYHeadRot(yaw);
        }
        if (!VoidFireBeam.isFiring(actionTicks) || beamDirection.lengthSqr() < 1e-6)
            spot(from);
        else
        {
            if (actionTicks == VoidFireBeam.CHARGE_TICKS + 1)
                playSound(VoidHeartSounds.DRAGOON_BEAM, 2.5F, 0.8F);
            var end = VoidFireBeam.end(level, this, from, beamDirection);
            spot(end);
            if (VoidFireBeam.burnsAt(actionTicks))
            {
                VoidFireBeam.burn(level, this, from, end, this::canStrike);
                // What is built in its way burns through a block at a time
                var hit = clip(level, from, from.add(beamDirection.scale(VoidFireBeam.RANGE)));
                if (hit.getType() == HitResult.Type.BLOCK)
                    smash(level, hit.getBlockPos());
            }
        }
        if (VoidFireBeam.isOver(actionTicks))
        {
            beamCooldown = BEAM_COOLDOWN;
            entityData.set(DATA_VENTING, VENTING_TICKS);
            chestSteam(level, 10);
            act(Action.STALKING);
        }
    }

    /** Steam out of its open chest, round the core. */
    private void chestSteam(ServerLevel level, int puffs)
    {
        var core = core(1);
        level.sendParticles(ParticleTypes.CLOUD, core.x, core.y, core.z, puffs, 0.35, 0.3, 0.35, 0.05);
    }

    /** @return whether a blow found the core: a melee blow along the attacker's line of sight, a projectile where it struck */
    private boolean findsCore(DamageSource source)
    {
        var core = core(1);
        double[] centre = { core.x, core.y, core.z };
        var direct = source.getDirectEntity();
        if (direct instanceof Projectile)
            return MessCore.contains(new double[] { direct.getX(), direct.getY(), direct.getZ() }, centre, direct.getBbWidth() + 0.2);
        if (!(source.getEntity() instanceof LivingEntity attacker) || direct != attacker)
            return false;
        var eye = attacker.getEyePosition();
        var look = attacker.getViewVector(1);
        return MessCore.onLine(new double[] { eye.x, eye.y, eye.z }, new double[] { look.x, look.y, look.z }, CORE_REACH, centre);
    }

    /** It comes down hammer first: those near it are struck, those farther thrown back, what is built there falls, and the tiles round it crack. */
    private void land(ServerLevel level)
    {
        smashRound(level, position(), LEAP_CRACK_RADIUS, FELL_LEAST);
        if (coreOpen())
            burstAt = level.getGameTime();
        level.playSound(null, blockPosition(), SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.HOSTILE, 2, 0.6F);
        level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 2, 0.5, 0, 0.5, 0);
        for (var body : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(LEAP_KNOCKBACK_RADIUS, 2, LEAP_KNOCKBACK_RADIUS), this::canStrike))
        {
            double distance = horizontal(body);
            if (distance > LEAP_KNOCKBACK_RADIUS)
                continue;
            if (distance <= LEAP_HIT_RADIUS && strike(level, body, LEAP_DAMAGE))
                body.igniteForSeconds(HAMMER_BURN_SECONDS);
            body.knockback(LEAP_KNOCKBACK, getX() - body.getX(), getZ() - body.getZ(), damageSources().source(BLOW, this), LEAP_DAMAGE);
            if (body instanceof ServerPlayer player)
                player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(player));
        }
        // Hammer first: dust rolls out along the floor in a ring and shards of tile are thrown up, then the cracks run out from where it struck
        var floor = new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(BlockPos.containing(getX(), floorY, getZ())));
        for (int ray = 0; ray < LANDING_DUST_RAYS; ray++)
        {
            double angle = Math.PI * 2 * ray / LANDING_DUST_RAYS;
            level.sendParticles(ParticleTypes.POOF, getX() + Math.cos(angle) * 0.6, floorY + 1.1, getZ() + Math.sin(angle) * 0.6, 0, Math.cos(angle), 0.02, Math.sin(angle), 0.35);
        }
        level.sendParticles(floor, getX(), floorY + 1.2, getZ(), 40, 1.2, 0.2, 1.2, 0.35);
        long now = level.getGameTime();
        for (var crack : MessFloor.landing(getX(), getZ()).entrySet())
        {
            int x = MessFloor.unpackX(crack.getKey()), z = MessFloor.unpackZ(crack.getKey());
            pendingCracks.add(new long[] { crack.getKey(), crack.getValue(), now + MessFloor.crackDelay(x, z, x + 0.5 - getX(), z + 0.5 - getZ()) });
        }
        crackOnward(level);
        if (coreOpen())
            level.broadcastEntityEvent(this, BURST);
    }

    /** Worsens the tiles a landing's cracks have run out to by now. */
    private void crackOnward(ServerLevel level)
    {
        long now = level.getGameTime();
        pendingCracks.removeIf(crack ->
        {
            if (crack[2] > now)
                return false;
            crack(level, MessFloor.unpackX(crack[0]), MessFloor.unpackZ(crack[0]), (int) crack[1]);
            return true;
        });
    }

    /** @return a point given as right, up and forward from its feet, turned with its body */
    private Vec3 at(double right, double up, double forward)
    {
        double yaw = Math.toRadians(yBodyRot);
        double aheadX = -Math.sin(yaw), aheadZ = Math.cos(yaw);
        return new Vec3(getX() - aheadZ * right + aheadX * forward, getY() + up, getZ() + aheadX * right + aheadZ * forward);
    }

    /** @return the gantry it stands dormant in, whose clamps hold its shoulders */
    private @Nullable BlockEntity gantry(ServerLevel level)
    {
        if (centre == null)
            return null;
        var middle = BlockPos.containing(centre.x, floorY + 1, centre.z);
        for (var pos : BlockPos.betweenClosed(middle.offset(-3, 0, -3), middle.offset(3, 0, 3)))
            if (level.getBlockEntity(pos) instanceof AtelierDrawnPropTile tile && tile.getBlockState().getBlock() instanceof AtelierPropBlock prop
                && prop.prop() == AtelierProp.MESS_GANTRY)
                return tile;
        return null;
    }

    /** Worsens a tile of the star chart, if one lies there. A tile that breaks starts to vent. */
    private void crack(ServerLevel level, int x, int z, int by)
    {
        var pos = new BlockPos(x, floorY, z);
        var state = level.getBlockState(pos);
        // A tile under something standing on it, such as the gantry, holds
        if (!(state.getBlock() instanceof AtelierStarFloorBlock) || !level.getBlockState(pos.above()).isAir())
            return;
        int was = state.getValue(AtelierStarFloorBlock.CRACK);
        int now = MessFloor.worsen(was, by);
        if (now == was)
            return;
        level.setBlock(pos, state.setValue(AtelierStarFloorBlock.CRACK, now), Block.UPDATE_CLIENTS);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), x + 0.5, floorY + 1, z + 0.5, 12, 0.3, 0.1, 0.3, 0.1);
        if (now == MessFloor.BROKEN)
        {
            broken.add(MessFloor.pack(x, z));
            level.sendParticles(ParticleTypes.CLOUD, x + 0.5, floorY + 0.9, z + 0.5, 8, 0.2, 0.1, 0.2, 0.12);
            level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1, 0.5F);
        }
    }

    /**
     * Each broken tile hisses a warning, then jets scalding steam three blocks high, on a beat of its own; after a landing with its core bare they
     * all do at once. Its own steam doesn't harm it.
     */
    private void vent(ServerLevel level)
    {
        long time = level.getGameTime();
        long sinceBurst = time - burstAt;
        var burst = MessFloor.burst(sinceBurst);
        for (long tile : broken)
        {
            int x = MessFloor.unpackX(tile), z = MessFloor.unpackZ(tile);
            var phase = burst != null ? burst : MessFloor.vent(x, z, time);
            if (phase == MessFloor.Vent.IDLE)
                continue;
            // How the steam looks clients draw themselves, from the same beat
            if (burst != null ? sinceBurst == 1 : MessFloor.startsHiss(x, z, time))
                level.playSound(null, new BlockPos(x, floorY, z), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 0.7F);
            if (phase != MessFloor.Vent.JET)
                continue;
            if (burst != null ? !MessFloor.burstScalds(sinceBurst) : !MessFloor.scalds(x, z, time))
                continue;
            var column = new AABB(x, floorY, z, x + 1, floorY + 1 + VENT_HEIGHT, z + 1);
            for (var body : level.getEntitiesOfClass(LivingEntity.class, column, body -> body != this && body.isAlive()))
                body.hurtServer(level, damageSources().source(STEAM, this), VENT_DAMAGE);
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
        // An attack winding up stays on whom it was aimed at; between attacks it turns to whoever hurts it most
        if (action() != Action.STALKING && current instanceof Player player && valid(player))
            return current;
        var players = new java.util.ArrayList<>(level.getEntitiesOfClass(Player.class,
                new AABB(centre, centre).inflate(AtelierPlan.BALCONY_RADIUS + 2, TARGET_REACH, AtelierPlan.BALCONY_RADIUS + 2), this::valid));
        players.sort(java.util.Comparator.comparingDouble(this::distanceToSqr));
        return FightParties.target(this, players);
    }

    /** @return whether a player is in its hall to be fought */
    boolean valid(Player player)
    {
        return player.isAlive() && !player.isRemoved() && player.level() == level() && !player.isCreative() && !player.isSpectator() && centre != null
               && Math.hypot(player.getX() - centre.x, player.getZ() - centre.z) <= AtelierPlan.BALCONY_RADIUS + 2 && player.getY() >= floorY;
    }

    private void faceTowards(LivingEntity target)
    {
        float yaw = yawTo(target);
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    private float yawTo(LivingEntity target)
    {
        return (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90;
    }

    private Vec3 muzzle()
    {
        return position().add(muzzleOffset(getYRot()));
    }

    /** @return where the arbalest's muzzle lies from the feet of a Mess facing {@code yawDegrees}: ahead of its left shoulder, whose arm holds it */
    public static Vec3 muzzleOffset(double yawDegrees)
    {
        double yaw = Math.toRadians(yawDegrees);
        double forwardX = -Math.sin(yaw), forwardZ = Math.cos(yaw);
        return new Vec3(forwardX * MUZZLE_AHEAD + forwardZ * MUZZLE_SIDE, MUZZLE_HEIGHT, forwardZ * MUZZLE_AHEAD - forwardX * MUZZLE_SIDE);
    }

    /**
     * @return where the arbalest's muzzle lies from the feet of a Mess facing {@code yawDegrees} with that arm turned aside at {@code spot}, from its
     * feet too: an arm's length from its left shoulder
     */
    public static Vec3 asideMuzzleOffset(double yawDegrees, Vec3 spot)
    {
        double yaw = Math.toRadians(yawDegrees);
        var shoulder = new Vec3(Math.cos(yaw) * MUZZLE_SIDE, 0, Math.sin(yaw) * MUZZLE_SIDE);
        var way = spot.subtract(shoulder).multiply(1, 0, 1);
        return shoulder.add(way.normalize().scale(Math.min(MUZZLE_AHEAD, way.length() * 0.8))).add(0, MUZZLE_HEIGHT, 0);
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
        // Being built over doesn't smother it
        if (source.is(DamageTypes.IN_WALL))
            return false;
        // Held in its gantry or opening its chest it can't be harmed, nor by the steam it breaks loose
        if ((action() == Action.DORMANT || action() == Action.STIRRING || action() == Action.OPENING) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.is(STEAM))
            return false;
        boolean toCore = coreOpen() && findsCore(source), onCore = toCore && coreBare();
        boolean hurt = super.hurtServer(level, source, onCore ? damage * CORE_DAMAGE_MULTIPLIER : damage);
        // Aimed at the core with its iris shut, the blow rings off the ribs, no harder than any other
        if (hurt && toCore && !onCore)
        {
            var core = core(1);
            level.playSound(null, BlockPos.containing(core), SoundEvents.NETHERITE_BLOCK_HIT, SoundSource.HOSTILE, 1.5F, 1.4F);
            level.sendParticles(ParticleTypes.CRIT, core.x, core.y, core.z, 4, 0.2, 0.2, 0.2, 0.1);
        }
        if (hurt && onCore)
        {
            var core = core(1);
            level.playSound(null, BlockPos.containing(core), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.HOSTILE, 2, 0.6F);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, core.x, core.y, core.z, 12, 0.25, 0.25, 0.25, 0.2);
        }
        return hurt;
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
        output.store("fight_party", FightParty.CODEC, fightParty);
        output.putInt("mess_action", action().ordinal());
        output.putInt("action_ticks", actionTicks);
        output.putInt("alarm", alarm);
        if (centre != null)
        {
            output.putDouble("centre_x", centre.x);
            output.putDouble("centre_y", centre.y);
            output.putDouble("centre_z", centre.z);
            output.putInt("floor_y", floorY);
        }
        output.putInt("since_leap", sinceLeap);
        output.storeNullable("held_anvil", BlockState.CODEC, heldAnvil());
        output.putInt("guns_in", gunsIn);
        output.putFloat("dormant_yaw", dormantYaw);
        output.putBoolean("core_open", coreOpen());
        output.putInt("beam_cooldown", beamCooldown);
        output.putInt("leap_interval", leapInterval);
        output.store("broken", com.mojang.serialization.Codec.LONG.listOf(), java.util.List.copyOf(broken));
        // Cracks still running out from a landing, each its tile, how much worse and when, so a reload doesn't lose them
        var spreading = new ArrayList<Long>();
        for (long[] crack : pendingCracks)
            for (long part : crack)
                spreading.add(part);
        output.store("pending_cracks", com.mojang.serialization.Codec.LONG.listOf(), spreading);
    }

    /**
     * Brings one saved when it was weaker up to what it is now, as hurt as it was.
     *
     * @param beforeGuns whether its health is still from before the hall had guns
     */
    private void rebuild(boolean beforeGuns)
    {
        var health = getAttribute(Attributes.MAX_HEALTH);
        var speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (health == null || speed == null)
            return;
        // One nobody had fought yet was saved without its max health, only the health it had
        if (beforeGuns && health.getBaseValue() == HEALTH)
            health.setBaseValue(HEALTH_BEFORE_GUNS);
        if (health.getBaseValue() == HEALTH && speed.getBaseValue() == SPEED)
            return;
        float share = getHealth() / getMaxHealth();
        health.setBaseValue(HEALTH);
        speed.setBaseValue(SPEED);
        setHealth(getMaxHealth() * share);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        input.read("fight_party", FightParty.CODEC).ifPresent(fightParty::copyFrom);
        var action = Action.values()[Mth.clamp(input.getIntOr("mess_action", 0), 0, Action.values().length - 1)];
        // Caught in the air or mid-swing, it picks up from standing; waking or opening its chest, it goes on unharmable
        entityData.set(DATA_ACTION, (action == Action.DORMANT || action == Action.WAKING || action == Action.OPENING || action == Action.RETURNING
                                     || action == Action.STIRRING ? action : Action.STALKING).ordinal());
        actionTicks = input.getIntOr("action_ticks", 0);
        alarm = input.getIntOr("alarm", 0);
        floorY = input.getIntOr("floor_y", Integer.MIN_VALUE);
        if (floorY != Integer.MIN_VALUE)
            centre = new Vec3(input.getDoubleOr("centre_x", getX()), input.getDoubleOr("centre_y", getY()), input.getDoubleOr("centre_z", getZ()));
        sinceLeap = input.getIntOr("since_leap", 0);
        entityData.set(DATA_HELD_ANVIL, input.read("held_anvil", BlockState.CODEC));
        if (heldAnvil() != null)
            catching(Phase.HOLDING, Arm.UPPER_LEFT);
        dormantYaw = input.getFloatOr("dormant_yaw", getYRot());
        gunsIn = input.getIntOr("guns_in", GUNS_FIRST);
        // One nobody had fought was once loaded and saved again at the health it stood at before the guns
        rebuild(input.getInt("guns_in").isEmpty() || action == Action.DORMANT && getHealth() == HEALTH_BEFORE_GUNS);
        entityData.set(DATA_CORE_OPEN, input.getBooleanOr("core_open", false));
        beamCooldown = input.getIntOr("beam_cooldown", 0);
        leapInterval = input.getIntOr("leap_interval", LEAP_INTERVAL_MIN);
        broken.clear();
        input.read("broken", com.mojang.serialization.Codec.LONG.listOf()).ifPresent(broken::addAll);
        pendingCracks.clear();
        input.read("pending_cracks", com.mojang.serialization.Codec.LONG.listOf()).ifPresent(spreading ->
        {
            for (int at = 0; at + 2 < spreading.size(); at += 3)
                pendingCracks.add(new long[] { spreading.get(at), spreading.get(at + 1), spreading.get(at + 2) });
        });
    }
}
