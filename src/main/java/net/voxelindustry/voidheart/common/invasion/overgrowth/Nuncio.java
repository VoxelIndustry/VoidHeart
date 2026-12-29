package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.fight.FightParties;
import net.voxelindustry.voidheart.common.content.fight.FightParty;
import net.voxelindustry.voidheart.common.content.fight.PartyBoss;
import net.voxelindustry.voidheart.common.invasion.overgrowth.NuncioRules.Move;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The saint a Choir sends before its Monstrance: headless, a ring of eggs for a halo over the cut end of its neck, robed in the hides its overgrowth has
 * taken and seeing out of its open palms, only where they face. What dies near it gets up as two, and its halo hatches as it fills. What it does is
 * {@link NuncioMind}'s, how it holds itself the pure {@link NuncioPosture}'s. Never saved: {@link Nuncios} stands it up again.
 */
public class Nuncio extends PathfinderMob implements PartyBoss, Headed, Enemy
{
    private static final EntityDataAccessor<Integer> DATA_MOVE = SynchedEntityData.defineId(Nuncio.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_AGE  = SynchedEntityData.defineId(Nuncio.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_HELD = SynchedEntityData.defineId(Nuncio.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<String>  DATA_HALO = SynchedEntityData.defineId(Nuncio.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String>  DATA_ROBE = SynchedEntityData.defineId(Nuncio.class, EntityDataSerializers.STRING);

    private static final String BARE = "-".repeat(NuncioRules.EGGS), BETWEEN = ",";
    /** How often clients are told how far along it is, how far off one may be before it is put right, and how often it looks after what goes on round it, in ticks. */
    private static final int   TOLD_EVERY = 10, STRAYS = 3, KEEPS_EVERY = 10;
    /** How far it turns a tick as it walks and as it stands, in degrees. */
    private static final float TURNS_WALKING = 8, TURNS_STANDING = 4.5F;
    /** How long an egg's breaking keeps the rest of them whole, in ticks. */
    private static final int   WHOLE = 8;
    /** How much of its halo is there to be struck, in pixels: how far out past its eggs and how tall. */
    private static final float PAST = 4, TALL = 15;
    /** How far a blow that needs no missile is looked for along whoever dealt it looks, in blocks. */
    private static final double AIMS = 64;
    /** How far about its home it keeps with no overgrowth to keep to, in blocks. */
    private static final double KEEPS_TO = 24;
    private static final double WALKS = 0.17;
    private static final int    LARGEST_ROBE = 24;
    /** How far its halo may hang behind its turning, in radians, and how much of that is left a tick later. */
    private static final float  LAGS = 0.7F, CATCHES_UP = 0.86F;

    private final FightParty      party  = new FightParty();
    private final ServerBossEvent bar    = new ServerBossEvent(getUUID(), getDisplayName(), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.PROGRESS);
    private final List<ServerPlayer> seenBy = new ArrayList<>();
    private final NuncioMind      mind   = new NuncioMind(this);
    private final List<Mob>       brood  = new ArrayList<>();
    private final List<NuncioEgg> flying = new ArrayList<>();
    private final List<Rise>      rising = new ArrayList<>();
    private BlockPos home = BlockPos.ZERO;
    private @Nullable GardenBudHead halo;
    private @Nullable BlockPos      pressed;
    private long     broke;

    /** How long it has been at its move, in ticks, on either side. */
    private int age;

    // On clients alone
    private final int[] laid = new int[NuncioRules.EGGS];
    private boolean     seen;
    /** How far its halo hangs behind its turning, in radians. */
    private float       lags, lagged;

    /** Something that gets up out of what died, and when. */
    private record Rise(Mob mob, long at)
    {
    }

    public Nuncio(EntityType<? extends Nuncio> type, Level level)
    {
        super(type, level);
        moveControl = new Walk(this);
        xpReward = 120;
    }

    /** Turns no faster than it can, and stands turning rather than walk where it isn't facing. */
    private static final class Walk extends MoveControl<Nuncio>
    {
        private static final float ABOUT = 50;

        private Walk(Nuncio nuncio)
        {
            super(nuncio);
        }

        @Override
        public void tick()
        {
            float from = mob.getYRot();
            super.tick();
            float to = mob.getYRot();
            mob.setYRot(Mth.approachDegrees(from, to, TURNS_WALKING));
            if (Mth.degreesDifferenceAbs(from, to) > ABOUT)
                mob.setSpeed(0);
        }
    }

    static Nuncio stand(ServerLevel level, BlockPos home, Vec3 at, float yaw, List<String> kinds, int eggs, boolean comes)
    {
        var nuncio = new Nuncio(VoidHeartEntities.NUNCIO, level);
        nuncio.home = home;
        nuncio.snapTo(at, yaw, 0);
        nuncio.setYBodyRot(yaw);
        nuncio.setYHeadRot(yaw);
        nuncio.entityData.set(DATA_ROBE, String.join(BETWEEN, kinds.subList(0, Math.min(kinds.size(), LARGEST_ROBE))));
        nuncio.eggs(eggs);
        if (comes)
            nuncio.begin(Move.COMES);
        level.addFreshEntity(nuncio);
        return nuncio;
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, NuncioRules.HEALTH).add(Attributes.MOVEMENT_SPEED, WALKS).add(Attributes.FOLLOW_RANGE, 40)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.ARMOR, 4);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_MOVE, Move.STANDS.ordinal());
        builder.define(DATA_AGE, 0);
        builder.define(DATA_HELD, false);
        builder.define(DATA_HALO, BARE);
        builder.define(DATA_ROBE, "");
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor)
    {
        super.onSyncedDataUpdated(accessor);
        if (!level().isClientSide())
            return;
        if (DATA_MOVE.equals(accessor))
            age = entityData.get(DATA_AGE);
        else if (DATA_AGE.equals(accessor) && (held() || Math.abs(entityData.get(DATA_AGE) - age) > STRAYS))
            age = entityData.get(DATA_AGE);
        else if (DATA_HALO.equals(accessor))
            lays();
    }

    /** Marks when each egg came, those it was first seen with being whole already. */
    private void lays()
    {
        var eggs = entityData.get(DATA_HALO);
        for (int slot = 0; slot < laid.length; slot++)
            if (slot >= eggs.length() || eggs.charAt(slot) == '-')
                laid[slot] = Integer.MAX_VALUE;
            else if (laid[slot] == Integer.MAX_VALUE || !seen && laid[slot] == 0)
                laid[slot] = seen ? tickCount : tickCount - NuncioRules.SWELLS;
        seen = true;
    }

    BlockPos home()
    {
        return home;
    }

    public Move move()
    {
        return Move.values()[Math.clamp(entityData.get(DATA_MOVE), 0, Move.values().length - 1)];
    }

    int age()
    {
        return age;
    }

    boolean held()
    {
        return entityData.get(DATA_HELD);
    }

    /** Whether it stands and has its wits, neither still coming up nor falling. */
    boolean stands()
    {
        return isAlive() && !isRemoved() && move() != Move.COMES && move() != Move.FALLS;
    }

    public NuncioPosture posture(float partialTicks)
    {
        return NuncioPosture.at(move(), held() ? age : age + partialTicks, tickCount + partialTicks);
    }

    void begin(Move move)
    {
        entityData.set(DATA_MOVE, move.ordinal());
        be(0);
    }

    /** Has it be so far along what it is at. */
    void be(int at)
    {
        age = at;
        entityData.set(DATA_AGE, at);
    }

    /** Has it stay as it is for review, or go on. */
    void hold(boolean held)
    {
        entityData.set(DATA_HELD, held);
        entityData.set(DATA_AGE, age);
        if (held)
            getNavigation().stop();
    }

    // Its halo and its robe

    /** The kinds it wears, each once. */
    public List<String> kinds()
    {
        var robe = entityData.get(DATA_ROBE);
        return robe.isEmpty() ? Nuncios.KINDS : List.of(robe.split(BETWEEN));
    }

    /** The kind in a place of its halo, or null for an empty one. */
    public @Nullable String egg(int slot)
    {
        char kind = entityData.get(DATA_HALO).charAt(slot);
        return kind == '-' ? null : kinds().get(Math.floorMod(kind - 'a', kinds().size()));
    }

    public int eggs()
    {
        return (int) entityData.get(DATA_HALO).chars().filter(kind -> kind != '-').count();
    }

    /** For how long the egg in a place has hung there as far as a client has seen, in ticks. */
    public float eggAge(int slot, float partialTicks)
    {
        return laid[slot] == Integer.MAX_VALUE ? 0 : Math.max(0, tickCount - laid[slot] + partialTicks);
    }

    /** How far round its halo has turned, in radians. */
    public float turned(float partialTicks)
    {
        return (Math.floorMod(level().getGameTime(), NuncioPosture.TURNS) + partialTicks) * Mth.TWO_PI / NuncioPosture.TURNS + Mth.lerp(partialTicks, lagged, lags);
    }

    /** What sets one apart from another. */
    public int seed()
    {
        return getUUID().hashCode();
    }

    /** Has it bear so many eggs, for one just stood up or for review. */
    void eggs(int many)
    {
        entityData.set(DATA_HALO, BARE);
        for (int i = 0; i < many; i++)
            lay();
    }

    /** Has another egg swell where there is room for one. */
    boolean lay()
    {
        var eggs = entityData.get(DATA_HALO).toCharArray();
        var bare = new ArrayList<Integer>();
        for (int slot = 0; slot < eggs.length; slot++)
            if (eggs[slot] == '-')
                bare.add(slot);
        if (bare.isEmpty())
            return false;
        // One that hangs apart from the others first
        bare.sort(java.util.Comparator.comparingInt(slot -> crowding(eggs, slot)));
        int least = crowding(eggs, bare.getFirst());
        bare.removeIf(slot -> crowding(eggs, slot) > least);
        eggs[bare.get(random.nextInt(bare.size()))] = (char) ('a' + random.nextInt(kinds().size()));
        entityData.set(DATA_HALO, new String(eggs));
        return true;
    }

    private static int crowding(char[] eggs, int slot)
    {
        int crowding = 0;
        for (int off = 1; off <= 2; off++)
            for (int side = -1; side <= 1; side += 2)
                if (eggs[Math.floorMod(slot + off * side, eggs.length)] != '-')
                    crowding += 3 - off;
        return crowding;
    }

    private void shed(int slot)
    {
        var eggs = entityData.get(DATA_HALO).toCharArray();
        eggs[slot] = '-';
        entityData.set(DATA_HALO, new String(eggs));
    }

    /** Where the egg in a place is in the world. */
    Vec3 eggAt(int slot)
    {
        return world(posture(0).egg(seed(), slot, turned(0)));
    }

    /** The place of the egg nearest to where a blow lands, or -1 with none left. */
    int nearestEgg(@Nullable Vec3 to)
    {
        int nearest = -1;
        double least = Double.MAX_VALUE;
        for (int slot = 0; slot < NuncioRules.EGGS; slot++)
        {
            if (egg(slot) == null)
                continue;
            double away = to == null ? random.nextDouble() : eggAt(slot).distanceToSqr(to);
            if (away < least)
            {
                least = away;
                nearest = slot;
            }
        }
        return nearest;
    }

    /** Lets an egg go off its halo. False with none left. */
    boolean lets(ServerLevel level, @Nullable Vec3 near, java.util.function.Function<Vec3, Vec3> motion, boolean dry)
    {
        int slot = nearestEgg(near);
        if (slot < 0)
            return false;
        var at = eggAt(slot);
        flying.add(NuncioEgg.let(level, this, egg(slot), slot, at, motion.apply(at), dry));
        shed(slot);
        return true;
    }

    // Its brood

    /** How many more of its brood there may be, with every egg on its way counted. */
    int room()
    {
        return room(null);
    }

    int room(@Nullable NuncioEgg but)
    {
        brood.removeIf(Entity::isRemoved);
        flying.removeIf(Entity::isRemoved);
        return NuncioRules.room(brood.size() + rising.size() + (int) flying.stream().filter(egg -> egg != but && !egg.dry()).count());
    }

    int brood()
    {
        brood.removeIf(Entity::isRemoved);
        return brood.size();
    }

    /** Takes one for its own, to be in the world from some time on. */
    void raises(Mob mob, long at)
    {
        rising.add(new Rise(mob, at));
    }

    private void getUp(ServerLevel level)
    {
        for (var each : List.copyOf(rising))
            if (level.getGameTime() >= each.at)
            {
                rising.remove(each);
                level.addFreshEntity(each.mob);
                brood.add(each.mob);
                NuncioBrood.shell(level, each.mob.position().add(0, 0.2, 0), 6);
            }
    }

    // Places round it, in pixels from its foot as it stands

    Vec3 world(Vector3f at)
    {
        float cos = Mth.cos(getYRot() * Mth.DEG_TO_RAD), sin = Mth.sin(getYRot() * Mth.DEG_TO_RAD);
        return new Vec3(getX() + (at.x * cos - at.z * sin) / 16, getY() + at.y / 16, getZ() + (at.x * sin + at.z * cos) / 16);
    }

    /** A place in blocks to its left on x, over its foot on y and ahead of it on z. */
    Vec3 local(Vec3 at)
    {
        double dx = at.x - getX(), dz = at.z - getZ();
        float cos = Mth.cos(getYRot() * Mth.DEG_TO_RAD), sin = Mth.sin(getYRot() * Mth.DEG_TO_RAD);
        return new Vec3(dx * cos + dz * sin, at.y - getY(), dz * cos - dx * sin);
    }

    /** How far off the way it faces something is, in degrees. */
    float round(Vec3 at)
    {
        return Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(getX() - at.x, at.z - getZ())) - getYRot());
    }

    /** Whether its palms see somebody: before them, near enough and with nothing between. */
    boolean sees(LivingEntity living)
    {
        return living.level() == level() && distanceTo(living) <= NuncioRules.SIGHT && NuncioRules.faces(round(living.position())) && hasLineOfSight(living);
    }

    void face(Vec3 at)
    {
        float yaw = Mth.approachDegrees(getYRot(), getYRot() + round(at), TURNS_STANDING);
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    /** Whether it may stand at a place: it never leaves its overgrowth's Verdure. */
    boolean keepsTo(ServerLevel level, BlockPos at)
    {
        var overgrowth = Nuncios.of(level, this);
        return overgrowth == null ? home.closerThan(at, KEEPS_TO) : overgrowth.reaches(at);
    }

    // As it goes

    @Override
    public void tick()
    {
        super.tick();
        yHeadRot = getYRot();
        if (level() instanceof ServerLevel level)
        {
            keeps(level);
            if (!held() && !isRemoved())
                age++;
            if (tickCount % TOLD_EVERY == 0)
                entityData.set(DATA_AGE, age);
            if (move() == Move.FALLS && age >= Move.FALLS.ends)
                remove(isAlive() ? RemovalReason.DISCARDED : RemovalReason.KILLED);
        }
        else
        {
            lagged = lags;
            lags = Math.clamp(lags * CATCHES_UP + Mth.wrapDegrees(getYRot() - yRotO) * Mth.DEG_TO_RAD, -LAGS, LAGS);
            if (!held())
                age++;
        }
    }

    private void keeps(ServerLevel level)
    {
        if (move() != Move.FALLS && (halo == null || halo.isRemoved()) && headed())
            halo = GardenBudHead.on(level, this);
        getUp(level);
        if (tickCount % KEEPS_EVERY != 0 || !isAlive())
            return;
        FightParties.tick(this);
        bar.setProgress(getHealth() / getMaxHealth());
        for (var player : seenBy)
            if (Changelings.harms(level, player) && move() != Move.FALLS)
                bar.addPlayer(player);
            else
                bar.removePlayer(player);
        if (move() != Move.FALLS && Autumns.turned(level, home, blockPosition()))
            falls(level);
        if (!blockPosition().equals(pressed) && move() != Move.FALLS)
        {
            pressed = blockPosition();
            Verdures.press(level, pressed, 0, 2);
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        if (held() || move() == Move.FALLS)
            return;
        mind.tick(level);
    }

    /** Has it do something at once, for review. False with nobody to do it to. */
    boolean does(ServerLevel level, Move move)
    {
        return mind.does(level, move);
    }

    // Blows

    /** Whether a blow was dealt by hand rather than from afar. */
    private static boolean byHand(DamageSource source)
    {
        return source.is(DamageTypeTags.IS_PLAYER_ATTACK) || source.getDirectEntity() != null && source.getDirectEntity() == source.getEntity() && source.getEntity() instanceof Mob;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
            return super.hurtServer(level, source, amount);
        if (!hurts(source))
            return false;
        var at = byHand(source) ? null : throughHalo(source);
        return at != null && eggs() > 0 ? breaks(level, source, at) : struck(level, source, amount);
    }

    @Override
    public boolean struckHead(ServerLevel level, DamageSource source, float amount)
    {
        if (!hurts(source) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
            return false;
        // Upright, it holds its halo over any blade
        if (eggs() == 0 || byHand(source) && !posture(0).bowed())
            return struck(level, source, amount);
        var by = source.getDirectEntity();
        var at = by == null ? null : by == source.getEntity() ? by.getEyePosition() : by.position();
        return breaks(level, source, at == null ? headAt() : at);
    }

    private boolean hurts(DamageSource source)
    {
        return stands() && !(source.getEntity() instanceof LivingEntity by && (by == this || Changelings.asleep(by) && !Blessing.lent(by) || by instanceof Espalier));
    }

    /** Where what struck its body went through its halo, or null where it didn't. */
    private @Nullable Vec3 throughHalo(DamageSource source)
    {
        var by = source.getDirectEntity();
        if (by == null)
            return null;
        var size = headSize();
        var box = AABB.ofSize(headAt(), size.width(), size.height(), size.width()).inflate(0.2);
        if (by != source.getEntity())
            return by.getBoundingBox().inflate(0.3).intersects(box) ? by.position() : null;
        var eye = by.getEyePosition();
        return box.contains(eye) ? eye : box.clip(eye, eye.add(by.getLookAngle().scale(AIMS))).orElse(null);
    }

    /** An egg comes off its halo, broken, whatever broke it was worth. */
    private boolean breaks(ServerLevel level, DamageSource source, Vec3 near)
    {
        if (level.getGameTime() - broke < WHOLE)
            return false;
        broke = level.getGameTime();
        int slot = nearestEgg(near);
        var at = eggAt(slot);
        shed(slot);
        NuncioBrood.shell(level, at, 14);
        level.playSound(null, at.x, at.y, at.z, VoidHeartSounds.NUNCIO_EGG_BREAKS, SoundSource.HOSTILE, 1.4F, 0.95F + random.nextFloat() * 0.2F);
        roused(level, source);
        damageCooldownTime = 0;
        super.hurtServer(level, source, NuncioRules.EGG_COSTS);
        return true;
    }

    private boolean struck(ServerLevel level, DamageSource source, float amount)
    {
        roused(level, source);
        if (!super.hurtServer(level, source, amount))
            return false;
        if (stands() && source.getEntity() instanceof ServerPlayer player)
            mind.sheds(level, player);
        return true;
    }

    private void roused(ServerLevel level, DamageSource source)
    {
        if (source.getEntity() instanceof ServerPlayer player)
            OvergrowthTruce.get(level).breaks(player);
        if (source.getEntity() instanceof LivingEntity striker)
            struckBy(striker);
        mind.stopped();
    }

    void struckBy(LivingEntity by)
    {
        if (!held() && stands())
            mind.struckBy(by);
    }

    @Override
    public void die(DamageSource source)
    {
        super.die(source);
        if (level() instanceof ServerLevel level && move() != Move.FALLS)
        {
            Nuncios.felled(level, this);
            falls(level);
        }
    }

    /** Its eggs dry and drop, its robe falls in on nothing and its hands lie a moment after; everything it had hatched crumbles. */
    void falls(ServerLevel level)
    {
        if (move() == Move.FALLS)
            return;
        while (lets(level, null, at -> new Vec3(random.nextGaussian() * 0.04, 0, random.nextGaussian() * 0.04), true))
        {
        }
        entityData.set(DATA_HELD, false);
        begin(Move.FALLS);
        getNavigation().stop();
        setTarget(null);
        bar.removeAllPlayers();
        rising.clear();
        List.copyOf(brood).forEach(NuncioBrood::crumble);
        Monstrances.sound(level, position(), VoidHeartSounds.NUNCIO_FALLS, 1);
    }

    /** It keels over in no way of its own but {@link Move#FALLS}. */
    @Override
    protected void tickDeath()
    {
        deathTime++;
    }

    @Override
    public void remove(RemovalReason reason)
    {
        super.remove(reason);
        bar.removeAllPlayers();
        if (level() instanceof ServerLevel)
            List.copyOf(brood).forEach(NuncioBrood::crumble);
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player)
    {
        super.startSeenByPlayer(player);
        seenBy.add(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player)
    {
        super.stopSeenByPlayer(player);
        seenBy.remove(player);
        bar.removePlayer(player);
    }

    @Override
    public FightParty fightParty()
    {
        return party;
    }

    @Override
    public double healthPerMate()
    {
        return NuncioRules.HEALTH_PER_MATE;
    }

    // Its halo, struck on its own

    @Override
    public Vec3 headAt()
    {
        return world(posture(0).halo(0, 0, 0));
    }

    @Override
    public EntityDimensions headSize()
    {
        return EntityDimensions.fixed((NuncioPosture.RING + PAST) / 8, TALL / 16);
    }

    @Override
    public boolean headed()
    {
        return stands();
    }

    @Override
    public boolean headSolid()
    {
        return false;
    }

    // Its body

    @Override
    protected BodyRotationControl createBodyControl()
    {
        return new BodyRotationControl(this)
        {
            @Override
            public void clientTick()
            {
                yBodyRot = getYRot();
            }
        };
    }

    void sound(SoundEvent sound, float volume, float pitch)
    {
        level().playSound(null, getX(), getY() + 2, getZ(), sound, SoundSource.HOSTILE, volume, pitch * (0.95F + random.nextFloat() * 0.1F));
    }

    @Override
    protected void playStepSound(BlockPos at, BlockState state)
    {
        playSound(VoidHeartSounds.NUNCIO_DRAGS, 0.5F, 0.85F + random.nextFloat() * 0.3F);
    }

    @Override
    public @Nullable SoundEvent getAmbientSound()
    {
        return stands() ? VoidHeartSounds.NUNCIO_AMBIENT : null;
    }

    @Override
    public SoundEvent getHurtSound(DamageSource source)
    {
        return VoidHeartSounds.NUNCIO_STRUCK;
    }

    @Override
    public @Nullable SoundEvent getDeathSound()
    {
        return null;
    }

    @Override
    public boolean isPickable()
    {
        return super.isPickable() && move() != Move.FALLS;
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
    public boolean canBeLeashed()
    {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance)
    {
        return false;
    }

    @Override
    public boolean shouldBeSaved()
    {
        return false;
    }

    @Override
    protected void checkFallDamage(double ya, boolean onGround, BlockState onState, BlockPos pos)
    {
    }
}
