package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * The flower an overgrowth looks out of: one eye in turning rings of filaments, a petal round it for each kind taken. {@link OvergrowthState} keeps the
 * overgrowth itself and tells this how it fares. Its eye goes after whoever is near at once, on each client alone, and its flower after its eye, late.
 * Nothing harms it. Never saved.
 */
public class Monstrance extends Entity implements Headed
{
    private static final EntityDataAccessor<Integer> DATA_AGE    = SynchedEntityData.defineId(Monstrance.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_HELD   = SynchedEntityData.defineId(Monstrance.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_SEED   = SynchedEntityData.defineId(Monstrance.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FEEDS  = SynchedEntityData.defineId(Monstrance.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SIZE   = SynchedEntityData.defineId(Monstrance.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String>  DATA_PETALS = SynchedEntityData.defineId(Monstrance.class, EntityDataSerializers.STRING);
    /** Whom it looks at, by their id, or -1. */
    private static final EntityDataAccessor<Integer> DATA_LOOKS  = SynchedEntityData.defineId(Monstrance.class, EntityDataSerializers.INT);

    /** How far a Barren graft on its stem has taken, from 0 to 1. */
    private static final EntityDataAccessor<Float>   DATA_DULL   = SynchedEntityData.defineId(Monstrance.class, EntityDataSerializers.FLOAT);

    /** How far the wound under a graft that has taken is knit, from 0 to 1, up to 2 as it shuts, or below 0 with none, and whether any goes into it now. */
    private static final EntityDataAccessor<Float>   DATA_KNIT   = SynchedEntityData.defineId(Monstrance.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_FED    = SynchedEntityData.defineId(Monstrance.class, EntityDataSerializers.BOOLEAN);
    /** For how long it has withered with its wound shut, in ticks, or below 0. */
    private static final EntityDataAccessor<Integer> DATA_WITHERS = SynchedEntityData.defineId(Monstrance.class, EntityDataSerializers.INT);

    /** Told to clients as it is struck. */
    private static final byte  STRUCK = 60;
    /** How often clients are told how far it has opened, and how much of the way they ease its turning, a tick. */
    private static final int   TOLD_EVERY = 20;
    private static final float EASES = 0.25F;
    /** How long it takes over a size and over a petal, in ticks. */
    public static final int    GROWS = 100, UNROLLS = 100;
    /** In how many steps clients are told how far a graft has taken, and how soon all of its colour can go at most and is back once that is off, in ticks. */
    private static final float DULLS_IN = GraftRules.TAKES / 20F, DULLS = 180, BRIGHTENS = 60;
    /** How long its eye takes to sink away and leave the wound, how fast that is drawn knitting and how soon it is drawn fed, in ticks. */
    private static final float OPENS = 70, KNITS = 50, FEEDS_IN = 15;
    /** For how long after it was last paid any it is told to be fed, in ticks. */
    private static final int   FED = 25;
    /** How long a blow has it flinch, and how long it stares at who struck it. */
    public static final int    FLINCHES = 50, STARES = 160;
    /** How far off somebody is before its flower turns after its eye, for how long it lets them be, and how near it then comes, in degrees and ticks. */
    private static final float LETS = 16, NEARS = 2;
    private static final int   LATE = 36;
    private static final float TURNS = 1.3F, SWINGS = 8;
    /** How far its eye rolls either way, in degrees, and how long it rests between two jumps, in ticks. */
    private static final float ROLLS = 34, WANDERS = 18;
    private static final int   RESTS = 5, RESTS_MORE = 20;

    private int   age, late, stares;
    private float size = -1, sizeBefore;
    private float yaw, yawBefore, gaze, gazeBefore;
    private @Nullable GardenBudHead head;
    private int   withers = -1;
    private boolean staged;

    // Of its look, on clients alone
    private float dull, dullBefore, open, openBefore, knit, knitBefore, fed, fedBefore, spun, spunBefore;
    private float eyeYaw, eyeYawBefore, eyeUp, eyeUpBefore, eyeToYaw, eyeToUp;
    private int   rests, flinch = FLINCHES;
    private String told = "";
    private List<KindTally.Petal> petals = List.of();
    private final int[] unrolled = new int[KindTally.PETALS];

    public Monstrance(EntityType<? extends Monstrance> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    static Monstrance stand(ServerLevel level, OvergrowthState.Overgrowth overgrowth, float yaw, float gaze)
    {
        var standing = new Monstrance(InvasionContent.MONSTRANCE, level);
        standing.snapTo(Vec3.atBottomCenterOf(overgrowth.spot), yaw, -gaze);
        standing.entityData.set(DATA_FEEDS, feeds(overgrowth.strains));
        standing.entityData.set(DATA_SEED, overgrowth.seed);
        standing.follow(overgrowth);
        level.addFreshEntity(standing);
        return standing;
    }

    private static int feeds(List<Genome> strains)
    {
        int feeds = 0;
        for (int i = 0; i < 3; i++)
            feeds |= (Allele.of(Locus.FEED).indexOf(strains.get(Math.min(i, strains.size() - 1)).expressed(Locus.FEED)) & 0xFF) << i * 8;
        return feeds;
    }

    /**
     * How one stands in a picture, which is worked out from its time alone: see what each is drawn as.
     *
     * @param ticks   for how long it has stood there
     * @param withers for how long it has withered, in ticks, or below 0
     */
    public record Staged(int size, float yaw, List<Genome> strains, List<KindTally.Petal> petals, int ticks, float dull, float open, float knit, float fed, float spun, int withers)
    {
    }

    /** Stands one that is in no world as a picture has it. */
    public void stage(Staged as)
    {
        staged = true;
        tickCount = as.ticks;
        age = MonstranceOpening.ENDS;
        size = sizeBefore = as.size;
        yaw = yawBefore = as.yaw;
        gaze = gazeBefore = 0;
        petals = as.petals;
        java.util.Arrays.fill(unrolled, UNROLLS);
        dull = dullBefore = as.dull;
        open = openBefore = as.open;
        knit = knitBefore = as.knit;
        fed = fedBefore = as.fed;
        spun = spunBefore = as.spun;
        withers = as.withers;
        entityData.set(DATA_FEEDS, feeds(as.strains));
    }

    /** Whether it stands in a picture alone, on ground level with its foot. */
    public boolean staged()
    {
        return staged;
    }

    /** Takes after the overgrowth it stands for. */
    void follow(OvergrowthState.Overgrowth overgrowth)
    {
        boolean jumped = Math.abs(overgrowth.age - entityData.get(DATA_AGE)) >= TOLD_EVERY;
        age = overgrowth.age;
        if (jumped || overgrowth.held != entityData.get(DATA_HELD) || age == MonstranceOpening.ENDS)
            entityData.set(DATA_AGE, age);
        entityData.set(DATA_HELD, overgrowth.held);
        entityData.set(DATA_SIZE, overgrowth.size);
        entityData.set(DATA_PETALS, KindTally.write(overgrowth.tally.petals()));
        var graft = overgrowth.graft;
        entityData.set(DATA_KNIT, graft == null || !graft.taken() ? -1
                : SutureRules.share(graft.paid, overgrowth.tally.stage()) + Math.min(1, (float) graft.shuts / SutureRules.SHUTS));
        entityData.set(DATA_FED, graft != null && graft.fed > 0 && level().getGameTime() - graft.fed < FED);
        entityData.set(DATA_DULL, overgrowth.graft == null ? 0 : Math.round(GraftRules.share(overgrowth.graft.held) * DULLS_IN) / DULLS_IN);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_AGE, 0);
        builder.define(DATA_HELD, false);
        builder.define(DATA_SEED, 0);
        builder.define(DATA_FEEDS, 0);
        builder.define(DATA_SIZE, 0);
        builder.define(DATA_PETALS, "");
        builder.define(DATA_LOOKS, -1);
        builder.define(DATA_DULL, 0F);
        builder.define(DATA_KNIT, -1F);
        builder.define(DATA_FED, false);
        builder.define(DATA_WITHERS, -1);
    }

    /** Brings what is left of it as far along as it is, its wound shut so long ago. */
    void wither(ServerLevel level, int elapsed, boolean kept)
    {
        int before = withers, many = KindTally.read(entityData.get(DATA_PETALS)).size();
        withers = elapsed;
        if (before < 0)
            entityData.set(DATA_KNIT, 2F);
        entityData.set(DATA_FED, false);
        entityData.set(DATA_HELD, kept);
        if (before < 0 || kept || Math.abs(elapsed - entityData.get(DATA_WITHERS)) >= TOLD_EVERY)
            entityData.set(DATA_WITHERS, elapsed);
        if (elapsed >= MonstranceWithering.ends(many))
        {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEAD_BUSH.defaultBlockState()), getX(), getY() + 0.3, getZ(), 40, 0.5, 0.2, 0.5, 0.03);
            discard();
            return;
        }
        if (kept || elapsed == before)
            return;
        for (int petal = 0; petal < many; petal++)
            if (elapsed == MonstranceWithering.letsGo(petal, many))
                Monstrances.sound(level, headAt(), VoidHeartSounds.MONSTRANCE_SHEDS, 0.8F + 0.04F * (petal % 6));
        if (elapsed == MonstranceWithering.bare(many))
            Monstrances.sound(level, headAt(), VoidHeartSounds.MONSTRANCE_DRIES, 1);
        float crumbled = MonstranceWithering.crumbled(many, elapsed);
        if (elapsed == MonstranceWithering.bare(many) + MonstranceWithering.DRIES)
            Monstrances.sound(level, headAt(), VoidHeartSounds.MONSTRANCE_CRUMBLES, 1);
        if (elapsed == MonstranceWithering.bare(many) + MonstranceWithering.DRIES + MonstranceWithering.DROPS)
        {
            var under = headAt();
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEAD_BUSH.defaultBlockState()), under.x, getY() + 0.4, under.z, 60, 0.6, 0.3, 0.6, 0.05);
        }
        if (crumbled > 0)
        {
            var stem = stands().stem();
            float along = 1 - crumbled;
            var at = position().add(new Vec3(0, 0, stem.out(along)).yRot(-getYRot() * Mth.DEG_TO_RAD)).add(0, stem.up(along), 0);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEAD_BUSH.defaultBlockState()), at.x, at.y, at.z, 7, 0.25, 0.15, 0.25, 0.02);
        }
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key)
    {
        super.onSyncedDataUpdated(key);
        if (level().isClientSide() && DATA_AGE.equals(key) && (held() || Math.abs(age - entityData.get(DATA_AGE)) > 5))
            age = entityData.get(DATA_AGE);
        if (level().isClientSide() && DATA_WITHERS.equals(key) && (held() || withers < 0 || Math.abs(withers - entityData.get(DATA_WITHERS)) > 3))
            withers = entityData.get(DATA_WITHERS);
    }

    @Override
    public void tick()
    {
        super.tick();
        boolean first = size < 0;
        if (first)
        {
            size = entityData.get(DATA_SIZE);
            yaw = getYRot();
            gaze = -getXRot();
        }
        sizeBefore = size;
        size = Mth.approach(size, entityData.get(DATA_SIZE), 1F / GROWS);
        yawBefore = yaw;
        gazeBefore = gaze;
        if (level() instanceof ServerLevel level)
        {
            face(level);
            yaw = yawBefore = getYRot();
            gaze = gazeBefore = -getXRot();
            if (head == null || head.isRemoved())
                head = GardenBudHead.on(level, this);
        }
        else
        {
            yaw = Mth.rotLerp(EASES, yaw, getYRot());
            gaze = Mth.lerp(EASES, gaze, -getXRot());
            if (!held() && age < MonstranceOpening.ENDS)
                age++;
            if (flinch < FLINCHES)
                flinch++;
            look();
            unroll(first);
            float dulls = grafted();
            dullBefore = first ? dulls : dull;
            dull = first ? dulls : Mth.approach(dull, dulls, 1 / (dulls < dull ? BRIGHTENS : DULLS));
            wound(first);
            if (withers >= 0 && !held())
                withers++;
        }
        if (tickCount % 10 == 0)
            refreshDimensions();
    }

    /** The wound opens once all its colour is gone, and knits after what has gone into it. */
    private void wound(boolean first)
    {
        float knits = entityData.get(DATA_KNIT), opens = knits >= 0 && dull >= 1 ? 1 : 0;
        openBefore = first ? opens : open;
        open = first ? opens : Mth.approach(open, opens, 1 / (opens < open ? BRIGHTENS : OPENS));
        float to = Math.max(0, knits);
        knitBefore = first ? to : knit;
        knit = first || open == 0 ? to : Mth.approach(knit, to, 1 / KNITS);
        spunBefore = spun;
        spun += open == 0 ? 1 : Math.max(0, 1 - knit);
        fedBefore = fed;
        fed = Mth.approach(fed, entityData.get(DATA_FED) ? 1 : 0, 1 / FEEDS_IN);
    }

    // Looking

    /** Its flower turns after whoever it looks at once they have been well off to one side for a while, or at once after a blow. */
    private void face(ServerLevel level)
    {
        if (age < MonstranceOpening.LOOKS || withers >= 0)
            return;
        if (stares > 0)
            stares--;
        var from = headAt();
        var struckBy = stares > 0 && level.getEntity(entityData.get(DATA_LOOKS)) instanceof Player player && player.isAlive() && !player.isSpectator() ? player : null;
        var player = struckBy != null ? struckBy : GardenBuds.faced(level, from);
        entityData.set(DATA_LOOKS, player == null ? -1 : player.getId());
        if (player == null)
            return;
        var to = player.getEyePosition().subtract(from);
        float yawTo = (float) Math.toDegrees(Math.atan2(-to.x, to.z)), upTo = (float) Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
        upTo = Math.clamp(upTo, -MonstrancePosture.TIPS_DOWN, MonstrancePosture.TIPS_UP);
        float off = Math.max(Math.abs(Mth.wrapDegrees(yawTo - getYRot())), Math.abs(upTo + getXRot()));
        late = off > (late > LATE ? NEARS : LETS) ? late + 1 : 0;
        if (late <= LATE && struckBy == null)
            return;
        float turns = struckBy != null ? SWINGS : TURNS;
        setYRot(Mth.approachDegrees(getYRot(), yawTo, turns));
        setXRot(Mth.approach(getXRot(), -upTo, turns));
    }

    /** Its eye goes in jumps, resting between them, and strays a little when it has nobody to look at. */
    private void look()
    {
        eyeYawBefore = eyeYaw;
        eyeUpBefore = eyeUp;
        eyeYaw = Mth.lerp(0.6F, eyeYaw, eyeToYaw);
        eyeUp = Mth.lerp(0.6F, eyeUp, eyeToUp);
        if (--rests > 0)
            return;
        rests = RESTS + random.nextInt(RESTS_MORE);
        var looks = level().getEntity(entityData.get(DATA_LOOKS));
        if (looks == null)
        {
            eyeToYaw = (random.nextFloat() - 0.5F) * 2 * WANDERS;
            eyeToUp = (random.nextFloat() - 0.5F) * WANDERS;
            return;
        }
        var to = looks.getEyePosition().subtract(headAt());
        eyeToYaw = Math.clamp(Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-to.x, to.z)) - yaw), -ROLLS, ROLLS);
        eyeToUp = Math.clamp((float) Math.toDegrees(Math.atan2(to.y, to.horizontalDistance())) - (90 - stands().stem().bend()), -ROLLS, ROLLS);
    }

    /** Follows its petals as they come, each new one unrolling. One seen for the first time has long done so. */
    private void unroll(boolean first)
    {
        var line = entityData.get(DATA_PETALS);
        if (!line.equals(told))
        {
            var now = KindTally.read(line);
            for (int i = 0; i < now.size(); i++)
                if (i >= petals.size() || !petals.get(i).equals(now.get(i)))
                    unrolled[i] = first ? UNROLLS : 0;
            petals = now;
            told = line;
        }
        for (int i = 0; i < petals.size(); i++)
            unrolled[i] = Math.min(UNROLLS, unrolled[i] + 1);
    }

    @Override
    public void handleEntityEvent(byte event)
    {
        if (event == STRUCK)
        {
            // Struck again while it is still drawn in, it stays so
            flinch = flinch < FLINCHES / 2 ? Math.min(flinch, 6) : 0;
            rests = 0;
        }
        else
            super.handleEntityEvent(event);
    }

    /** Turns on a player who struck it. */
    void struckBy(ServerLevel level, Player player)
    {
        stares = STARES;
        entityData.set(DATA_LOOKS, player.getId());
        level.broadcastEntityEvent(this, STRUCK);
    }

    // What is drawn of it

    private boolean held()
    {
        return entityData.get(DATA_HELD);
    }

    /** For how long it has been opening, in ticks. */
    public float age(float partialTicks)
    {
        return held() || age >= MonstranceOpening.ENDS ? age : age + partialTicks;
    }

    public float size(float partialTicks)
    {
        return Math.max(0, Mth.lerp(partialTicks, sizeBefore, size));
    }

    public MonstrancePosture posture(float partialTicks)
    {
        return withered(MonstrancePosture.at(age(partialTicks), size(partialTicks), Mth.lerp(partialTicks, gazeBefore, gaze)), withers(partialTicks));
    }

    public float yaw(float partialTicks)
    {
        return Mth.rotLerp(partialTicks, yawBefore, yaw);
    }

    /** How far to one side of where its flower faces its eye looks, and how far up, in degrees. */
    public float eyeYaw(float partialTicks)
    {
        return Mth.lerp(partialTicks, eyeYawBefore, eyeYaw);
    }

    public float eyeUp(float partialTicks)
    {
        return Mth.lerp(partialTicks, eyeUpBefore, eyeUp);
    }

    /** For how many ticks since it was last struck, up to {@link #FLINCHES}. */
    public float flinch(float partialTicks)
    {
        return flinch >= FLINCHES ? FLINCHES : flinch + partialTicks;
    }

    /** How far a graft on it has taken, from 0 to 1, as it is told to clients. */
    public float grafted()
    {
        return entityData.get(DATA_DULL);
    }

    /** How far its colour has gone, from 0 to 1. */
    public float dull(float partialTicks)
    {
        return Mth.lerp(partialTicks, dullBefore, dull);
    }

    /** How far its eye has sunk away from the wound, from 0 to 1. */
    public float open(float partialTicks)
    {
        return Mth.lerp(partialTicks, openBefore, open);
    }

    /** How far that is knit, from 0 to 1, up to 2 as it shuts. */
    public float knit(float partialTicks)
    {
        return Mth.lerp(partialTicks, knitBefore, knit);
    }

    /** How strongly light climbs its stem as it is paid. */
    public float fed(float partialTicks)
    {
        return Mth.lerp(partialTicks, fedBefore, fed);
    }

    /** For how long its rings have turned: ever slower as they knit, and no more once that is shut. */
    public float spun(float partialTicks)
    {
        return Mth.lerp(partialTicks, spunBefore, spun);
    }

    /** For how long anything will be left of it, in ticks. */
    public float withersFor(float partialTicks)
    {
        return MonstranceWithering.ends(borne()) - withers(partialTicks);
    }

    /** For how long it has withered, in ticks, or below 0. */
    public float withers(float partialTicks)
    {
        return withers < 0 ? -1 : held() ? withers : withers + partialTicks;
    }

    private int borne()
    {
        return level().isClientSide() ? petals.size() : KindTally.read(entityData.get(DATA_PETALS)).size();
    }

    public List<KindTally.Petal> petals()
    {
        return petals;
    }

    /** How far a petal has unrolled, from 0 to 1. */
    public float unrolled(int petal, float partialTicks)
    {
        return unrolled[petal] >= UNROLLS ? 1 : (unrolled[petal] + partialTicks) / UNROLLS;
    }

    public int seed()
    {
        return entityData.get(DATA_SEED);
    }

    /** The feed of one of the three strains it came of. */
    public Allele feed(int strain)
    {
        var feeds = Allele.of(Locus.FEED);
        return feeds.get(Math.min(entityData.get(DATA_FEEDS) >> strain * 8 & 0xFF, feeds.size() - 1));
    }

    // Its body

    private MonstrancePosture stands()
    {
        return withered(MonstrancePosture.at(age, Math.max(0, size), gaze), withers);
    }

    private MonstrancePosture withered(MonstrancePosture posture, float withers)
    {
        return withers < 0 ? posture : MonstranceWithering.bowed(posture, MonstranceWithering.dried(borne(), withers));
    }

    /** How much of its stem still stands, from its foot. */
    float standing()
    {
        return withers < 0 ? 1 : 1 - MonstranceWithering.crumbled(borne(), withers);
    }

    @Override
    public Vec3 headAt()
    {
        var posture = stands();
        return position().add(new Vec3(0, 0, posture.heartOut()).yRot(-yaw * Mth.DEG_TO_RAD)).add(0, posture.heartUp(), 0);
    }

    @Override
    public EntityDimensions headSize()
    {
        float across = MonstrancePosture.throat(Math.max(0, size)) / 8;
        return EntityDimensions.scalable(across, across);
    }

    @Override
    public boolean headed()
    {
        return standing() >= 1;
    }

    /** It never shoves anyone about: only its stem is in the way. */
    @Override
    public boolean headSolid()
    {
        return false;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose)
    {
        var posture = stands();
        return EntityDimensions.scalable(0.6F * posture.thick(), Math.max(0.1F, Math.min(posture.stem().straight(), posture.stem().length() * standing())));
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 at)
    {
        var held = player.getItemInHand(hand);
        if (!held.is(GlebeContent.SCION))
            return super.interact(player, hand, at);
        if (!(level() instanceof ServerLevel level) || !(player instanceof ServerPlayer grafter))
            return InteractionResult.SUCCESS;
        var overgrowth = Monstrances.of(level, this);
        return overgrowth == null ? InteractionResult.PASS : Grafts.uses(level, grafter, held, overgrowth);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        return Monstrances.struck(level, this, source);
    }

    @Override
    public boolean isPickable()
    {
        return true;
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity other)
    {
        return true;
    }

    @Override
    public boolean isPushable()
    {
        return false;
    }

    @Override
    public boolean shouldBeSaved()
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
