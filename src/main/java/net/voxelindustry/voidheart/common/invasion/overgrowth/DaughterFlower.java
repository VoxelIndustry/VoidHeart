package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * The flower of a daughter garden, low on the ground: whorls of petals round an eye that looks up. It lies shut until somebody comes near, then opens and
 * looks at them. {@link OvergrowthState} keeps the garden itself and tells this how it fares; once cut down it dries by itself. Never saved.
 */
public class DaughterFlower extends Entity implements Headed
{
    private static final EntityDataAccessor<Integer> DATA_AGE     = SynchedEntityData.defineId(DaughterFlower.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_HELD    = SynchedEntityData.defineId(DaughterFlower.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_SEED    = SynchedEntityData.defineId(DaughterFlower.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FEEDS   = SynchedEntityData.defineId(DaughterFlower.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String>  DATA_PETALS  = SynchedEntityData.defineId(DaughterFlower.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_WHORLS  = SynchedEntityData.defineId(DaughterFlower.class, EntityDataSerializers.INT);
    /** Whom it looks at, by their id, or -1. */
    private static final EntityDataAccessor<Integer> DATA_LOOKS   = SynchedEntityData.defineId(DaughterFlower.class, EntityDataSerializers.INT);
    /** For how long it has dried, in ticks, or below 0. */
    private static final EntityDataAccessor<Integer> DATA_WITHERS = SynchedEntityData.defineId(DaughterFlower.class, EntityDataSerializers.INT);

    /** Told to clients as it is struck and as its petals go flat. */
    private static final byte  STRUCK = 60, SNAPS = 61;
    private static final int   TOLD_EVERY = 20;
    /** From how near it opens for somebody, in blocks, and how long it takes to open and shut, in ticks. */
    private static final double OPENS_FOR = 14;
    private static final float OPENS = 24;
    /** How long a whorl takes to grow back, in ticks. */
    private static final int   REGROWS = 60;
    /** How long a blow has it flinch, how long it dries and how long until nothing of it is left, in ticks. */
    public static final int    FLINCHES = 14, DRIES = 70, GONE = 160;
    /** How far its eye leans off the sky, in degrees, and how fast it goes after somebody, a tick. */
    private static final float LEANS = 58, FOLLOWS = 0.22F;

    private int     age, withers = -1;
    private String  told = "";
    private List<KindTally.Petal> petals = List.of();

    // Of its look, on clients alone
    private float   open, openBefore;
    private Vec3    look = new Vec3(0, 1, 0), lookBefore = look;
    private int     flinch = FLINCHES, snap = DaughterRules.OPENS_AGAIN;
    /** For how long each whorl has been off, the outermost first, up to {@link DaughterRules#SHEDS}, or below 0 while it is there, and how far each has grown. */
    private final int[]   shed  = { DaughterRules.SHEDS, DaughterRules.SHEDS, DaughterRules.SHEDS };
    private final float[] grown = new float[DaughterRules.WHORLS];

    public DaughterFlower(EntityType<? extends DaughterFlower> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    static DaughterFlower stand(ServerLevel level, OvergrowthState.Overgrowth overgrowth)
    {
        var standing = new DaughterFlower(InvasionContent.DAUGHTER_FLOWER, level);
        standing.snapTo(Vec3.atBottomCenterOf(overgrowth.spot), Math.floorMod(overgrowth.seed, 360) - 180, 0);
        int feeds = 0;
        for (int i = 0; i < 3; i++)
            feeds |= (Allele.of(Locus.FEED).indexOf(overgrowth.strains.get(Math.min(i, overgrowth.strains.size() - 1)).expressed(Locus.FEED)) & 0xFF) << i * 8;
        standing.entityData.set(DATA_FEEDS, feeds);
        standing.entityData.set(DATA_SEED, overgrowth.seed);
        standing.follow(overgrowth);
        level.addFreshEntity(standing);
        return standing;
    }

    /** Takes after the garden it stands for. */
    void follow(OvergrowthState.Overgrowth overgrowth)
    {
        boolean jumped = Math.abs(overgrowth.age - entityData.get(DATA_AGE)) >= TOLD_EVERY;
        age = Math.min(overgrowth.age, DaughterRules.SWELLS);
        if (jumped || overgrowth.held != entityData.get(DATA_HELD) || age == DaughterRules.SWELLS)
            entityData.set(DATA_AGE, age);
        entityData.set(DATA_HELD, overgrowth.held);
        entityData.set(DATA_PETALS, KindTally.write(overgrowth.tally.petals()));
        entityData.set(DATA_WHORLS, overgrowth.daughter.body.whorls());
    }

    /** Dries from here on by itself. */
    void wither()
    {
        withers = 0;
        entityData.set(DATA_HELD, false);
        entityData.set(DATA_WITHERS, 0);
    }

    void flinches(ServerLevel level)
    {
        level.broadcastEntityEvent(this, STRUCK);
    }

    void snaps(ServerLevel level)
    {
        level.broadcastEntityEvent(this, SNAPS);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_AGE, 0);
        builder.define(DATA_HELD, false);
        builder.define(DATA_SEED, 0);
        builder.define(DATA_FEEDS, 0);
        builder.define(DATA_PETALS, "");
        builder.define(DATA_WHORLS, DaughterRules.WHORLS);
        builder.define(DATA_LOOKS, -1);
        builder.define(DATA_WITHERS, -1);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key)
    {
        super.onSyncedDataUpdated(key);
        if (!level().isClientSide())
            return;
        if (DATA_AGE.equals(key) && (held() || Math.abs(age - entityData.get(DATA_AGE)) > 5))
            age = entityData.get(DATA_AGE);
        if (DATA_WITHERS.equals(key) && (withers < 0 || Math.abs(withers - entityData.get(DATA_WITHERS)) > 3))
            withers = entityData.get(DATA_WITHERS);
    }

    @Override
    public void handleEntityEvent(byte event)
    {
        if (event == STRUCK)
            flinch = 0;
        else if (event == SNAPS)
            snap = 0;
        else
            super.handleEntityEvent(event);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (withers >= 0)
            withers++;
        if (level() instanceof ServerLevel level)
        {
            if (withers < 0)
            {
                var near = level.getNearestPlayer(getX(), getY(), getZ(), OPENS_FOR, EntitySelector.NO_SPECTATORS);
                entityData.set(DATA_LOOKS, near == null ? -1 : near.getId());
            }
            else
                dries(level);
        }
        else
        {
            if (!held() && age < DaughterRules.SWELLS)
                age++;
            look();
            whorls(tickCount == 1);
        }
        if (tickCount % 5 == 0)
            refreshDimensions();
    }

    private void dries(ServerLevel level)
    {
        if (withers % TOLD_EVERY == 0)
            entityData.set(DATA_WITHERS, withers);
        entityData.set(DATA_LOOKS, -1);
        if (withers == DRIES)
            Monstrances.sound(level, headAt(), VoidHeartSounds.MONSTRANCE_CRUMBLES, 1.3F);
        if (withers < GONE)
            return;
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEAD_BUSH.defaultBlockState()), getX(), getY() + 0.2, getZ(), 40, 0.8, 0.1, 0.8, 0.02);
        discard();
    }

    /** It opens for whoever is near, and its eye goes after theirs; with nobody it looks up at the sky and shuts. */
    private void look()
    {
        var looks = level().getEntity(entityData.get(DATA_LOOKS));
        openBefore = open;
        open = Mth.approach(open, looks != null && age >= DaughterRules.SWELLS ? 1 : 0, 1 / OPENS);
        lookBefore = look;
        var to = new Vec3(0, 1, 0);
        if (looks != null)
        {
            var way = looks.getEyePosition().subtract(headAt());
            double leans = Math.min(Math.toRadians(LEANS), Math.atan2(way.horizontalDistance(), Math.max(0.01, way.y)));
            var beside = way.horizontal().normalize();
            to = beside.scale(Math.sin(leans)).add(0, Math.cos(leans), 0);
        }
        look = look.lerp(to, FOLLOWS).normalize();
        if (flinch < FLINCHES)
            flinch++;
        if (snap < DaughterRules.OPENS_AGAIN)
            snap++;
    }

    /** The whorls it has lost fall, and those it has again grow out. One seen for the first time has had them, or not, for long. */
    private void whorls(boolean first)
    {
        for (int whorl = 0; whorl < DaughterRules.WHORLS; whorl++)
        {
            boolean there = whorl >= DaughterRules.WHORLS - entityData.get(DATA_WHORLS);
            if (there)
            {
                shed[whorl] = -1;
                grown[whorl] = first ? 1 : Math.min(1, grown[whorl] + 1F / REGROWS);
            }
            else
            {
                shed[whorl] = first ? DaughterRules.SHEDS : Math.min(DaughterRules.SHEDS, shed[whorl] + 1);
                if (shed[whorl] >= DaughterRules.SHEDS)
                    grown[whorl] = 0;
            }
        }
        var line = entityData.get(DATA_PETALS);
        if (!line.equals(told))
        {
            petals = KindTally.read(line);
            told = line;
        }
    }

    // What is drawn of it

    private boolean held()
    {
        return entityData.get(DATA_HELD);
    }

    /** How large it is of what it comes to, from 0 to 1. */
    public float swollen(float partialTicks)
    {
        return DaughterRules.swollen(held() || age >= DaughterRules.SWELLS ? age : age + partialTicks);
    }

    /** How far it has opened for somebody, from 0 to 1. */
    public float open(float partialTicks)
    {
        return Mth.lerp(partialTicks, openBefore, open);
    }

    /** Which way its eye looks, a block long. */
    public Vec3 look(float partialTicks)
    {
        return lookBefore.lerp(look, partialTicks).normalize();
    }

    /** For how long since a blow, up to {@link #FLINCHES}. */
    public float flinch(float partialTicks)
    {
        return Math.min(FLINCHES, flinch + partialTicks);
    }

    /** For how long since it began to snap shut, up to {@link DaughterRules#OPENS_AGAIN}. */
    public float snap(float partialTicks)
    {
        return Math.min(DaughterRules.OPENS_AGAIN, snap + partialTicks);
    }

    /** For how long a whorl has been off, the outermost first, up to {@link DaughterRules#SHEDS}, or below 0 while it is there. */
    public float shed(int whorl, float partialTicks)
    {
        return shed[whorl] < 0 ? -1 : Math.min(DaughterRules.SHEDS, shed[whorl] + partialTicks);
    }

    /** How far a whorl has grown out, from 0 to 1. */
    public float grown(int whorl)
    {
        return grown[whorl];
    }

    /** For how long it has dried, in ticks, or below 0. */
    public float withers(float partialTicks)
    {
        return withers < 0 ? -1 : withers + partialTicks;
    }

    public List<KindTally.Petal> petals()
    {
        return petals;
    }

    public int seed()
    {
        return entityData.get(DATA_SEED);
    }

    /** The feed of one of the strains of the garden it came of, its own first. */
    public Allele feed(int strain)
    {
        var feeds = Allele.of(Locus.FEED);
        return feeds.get(Math.min(entityData.get(DATA_FEEDS) >> strain * 8 & 0xFF, feeds.size() - 1));
    }

    // Its body

    /** Its eye, which its Suitor comes out by and goes home to. */
    @Override
    public Vec3 headAt()
    {
        return position().add(0, getBbHeight() * 0.75, 0);
    }

    @Override
    public EntityDimensions headSize()
    {
        return getDimensions(getPose());
    }

    @Override
    public boolean headed()
    {
        return false;
    }

    @Override
    public boolean headSolid()
    {
        return false;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose)
    {
        if (entityData == null)
            return super.getDimensions(pose);
        int whorls = entityData.get(DATA_WHORLS);
        float swollen = DaughterRules.swollen(age);
        return EntityDimensions.scalable(DaughterRules.across(whorls) * swollen, DaughterRules.tall(whorls) * swollen);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        return withers < 0 && Daughters.struck(level, this, source, amount);
    }

    @Override
    public boolean isPickable()
    {
        return entityData.get(DATA_WITHERS) < 0;
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity other)
    {
        return entityData.get(DATA_WITHERS) < 0;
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
