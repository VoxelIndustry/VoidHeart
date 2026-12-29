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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import org.jspecify.annotations.Nullable;

/**
 * A piece of a runner, a few hops of it, lying where the first of them springs from the ground. {@link OvergrowthState} keeps the runner itself and tells
 * the piece it is growing by how far that is; its tip is struck as the head of it. Once it withers it goes on by itself. Never saved.
 */
public class RunnerStretch extends Entity implements Headed
{
    private static final EntityDataAccessor<Integer> DATA_SEED    = SynchedEntityData.defineId(RunnerStretch.class, EntityDataSerializers.INT);
    /** How far its runner goes in all, and which piece of it this is. */
    private static final EntityDataAccessor<Integer> DATA_DX      = SynchedEntityData.defineId(RunnerStretch.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_DZ      = SynchedEntityData.defineId(RunnerStretch.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PIECE   = SynchedEntityData.defineId(RunnerStretch.class, EntityDataSerializers.INT);
    /** How it lies on the land, as a {@link RunnerLand} is packed. */
    private static final EntityDataAccessor<Long>    DATA_NODES   = SynchedEntityData.defineId(RunnerStretch.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> DATA_RISES   = SynchedEntityData.defineId(RunnerStretch.class, EntityDataSerializers.INT);
    /** How far of it has grown, in blocks, and whether it goes on. */
    private static final EntityDataAccessor<Float>   DATA_GROWN   = SynchedEntityData.defineId(RunnerStretch.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_GROWS   = SynchedEntityData.defineId(RunnerStretch.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_FEED    = SynchedEntityData.defineId(RunnerStretch.class, EntityDataSerializers.INT);
    /** For how long its last hop has withered, in ticks, below 0 until that starts, or {@link #SOUND} while it is whole. */
    private static final EntityDataAccessor<Integer> DATA_WITHERS = SynchedEntityData.defineId(RunnerStretch.class, EntityDataSerializers.INT);

    private static final int   SOUND = Integer.MIN_VALUE, TOLD_EVERY = 20;
    private static final float TIP = 0.75F;
    /** From how far off it is drawn, in blocks. */
    private static final double SEEN = 160;

    private float grown;
    private int   withers = SOUND;
    private @Nullable RunnerWay  way;
    private @Nullable RunnerLand land;
    private @Nullable GardenBudHead tip;

    public RunnerStretch(EntityType<? extends RunnerStretch> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    static RunnerStretch stand(ServerLevel level, OvergrowthState.Overgrowth mother, OvergrowthState.Runner runner, int piece)
    {
        var way = runner.way;
        double x = mother.spot.getX() + 0.5, z = mother.spot.getZ() + 0.5;
        var land = RunnerLand.of(way, piece, x, z, (atX, atZ) -> level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, atX, atZ));
        float from = piece * RunnerWay.STRETCH * RunnerWay.HOP;
        double atX = x + way.x(from), atZ = z + way.z(from);
        var stretch = new RunnerStretch(InvasionContent.RUNNER, level);
        stretch.snapTo(atX, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(atX), Mth.floor(atZ)), atZ, 0, 0);
        stretch.entityData.set(DATA_SEED, way.seed());
        stretch.entityData.set(DATA_DX, way.dx());
        stretch.entityData.set(DATA_DZ, way.dz());
        stretch.entityData.set(DATA_PIECE, piece);
        stretch.entityData.set(DATA_NODES, land.packedNodes());
        stretch.entityData.set(DATA_RISES, land.packedRises());
        stretch.entityData.set(DATA_FEED, Math.max(0, Allele.of(Locus.FEED).indexOf(Daughters.strain(mother, runner).expressed(Locus.FEED))));
        stretch.follow(runner);
        level.addFreshEntity(stretch);
        return stretch;
    }

    void follow(OvergrowthState.Runner runner)
    {
        grown = Math.clamp(runner.grown - piece() * RunnerWay.STRETCH * RunnerWay.HOP, 0, land().length());
        boolean grows = runner.rooted == null && grown < land().length() && !runner.held;
        if (!grows || grows != entityData.get(DATA_GROWS) || Math.abs(grown - entityData.get(DATA_GROWN)) >= RunnerRules.PACE * TOLD_EVERY)
            entityData.set(DATA_GROWN, grown);
        entityData.set(DATA_GROWS, grows);
    }

    /** Has it dry from its last hop back, once so many ticks are over. */
    void wither(int after)
    {
        withers = -after;
        entityData.set(DATA_GROWS, false);
        entityData.set(DATA_GROWN, grown);
        entityData.set(DATA_WITHERS, withers);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_SEED, 0);
        builder.define(DATA_DX, RunnerWay.HOP);
        builder.define(DATA_DZ, 0);
        builder.define(DATA_PIECE, 0);
        builder.define(DATA_NODES, 0L);
        builder.define(DATA_RISES, 1);
        builder.define(DATA_GROWN, 0F);
        builder.define(DATA_GROWS, false);
        builder.define(DATA_FEED, 0);
        builder.define(DATA_WITHERS, SOUND);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key)
    {
        super.onSyncedDataUpdated(key);
        way = null;
        land = null;
        if (!level().isClientSide())
            return;
        // A client a moment ahead or behind goes on as it was
        if (DATA_GROWN.equals(key) && (!entityData.get(DATA_GROWS) || Math.abs(grown - entityData.get(DATA_GROWN)) > RunnerRules.PACE * 5))
            grown = entityData.get(DATA_GROWN);
        // Told after its last length, which was taken for a moment's lag
        if (DATA_GROWS.equals(key) && !entityData.get(DATA_GROWS))
            grown = entityData.get(DATA_GROWN);
        if (DATA_WITHERS.equals(key) && (withers == SOUND || Math.abs(withers - entityData.get(DATA_WITHERS)) > 3))
            withers = entityData.get(DATA_WITHERS);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (withers != SOUND)
            withers++;
        if (!(level() instanceof ServerLevel level))
        {
            if (entityData.get(DATA_GROWS))
                grown = Math.min(land().length(), grown + RunnerRules.PACE);
            return;
        }
        if (headed() && (tip == null || tip.isRemoved()))
            tip = GardenBudHead.on(level, this);
        if (withers == SOUND)
            return;
        if (withers % TOLD_EVERY == 0)
            entityData.set(DATA_WITHERS, withers);
        int hops = Mth.ceil(grown / RunnerWay.HOP);
        for (int hop = 0; hop < hops; hop++)
            if (since(hop, 0) == RunnerRules.GONE - 4)
                for (int i = 1; i < 4; i++)
                {
                    var at = at((hop + i / 4F) * RunnerWay.HOP);
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEAD_BUSH.defaultBlockState()), at.x, at.y, at.z, 4, 0.15, 0.1, 0.15, 0.02);
                }
        if (hops == 0 || since(0, 0) >= RunnerRules.GONE)
            discard();
    }

    // What is drawn of it

    public RunnerWay way()
    {
        if (way == null)
            way = new RunnerWay(entityData.get(DATA_SEED), entityData.get(DATA_DX), entityData.get(DATA_DZ));
        return way;
    }

    public RunnerLand land()
    {
        if (land == null)
            land = RunnerLand.unpacked(entityData.get(DATA_NODES), entityData.get(DATA_RISES));
        return land;
    }

    public int piece()
    {
        return entityData.get(DATA_PIECE);
    }

    public Allele feed()
    {
        var feeds = Allele.of(Locus.FEED);
        return feeds.get(Math.min(entityData.get(DATA_FEED), feeds.size() - 1));
    }

    /** How far of it has grown, in blocks. */
    public float grown(float partialTicks)
    {
        return entityData.get(DATA_GROWS) ? Math.min(land().length(), grown + RunnerRules.PACE * partialTicks) : grown;
    }

    /** Whether its end is the runner's own, still on its way. */
    public boolean tipped()
    {
        return headed();
    }

    /** For how long one of its hops has withered, in ticks, 0 or less before its turn, or far below while it is whole. */
    public float since(int hop, float partialTicks)
    {
        if (withers == SOUND)
            return -1.0E6F;
        return withers + partialTicks - (Mth.ceil(grown / RunnerWay.HOP) - 1 - hop) * RunnerRules.HOP_AFTER;
    }

    /** How far off its own place it lies, so far along it, in blocks. */
    public Vec3 off(float along)
    {
        float from = piece() * RunnerWay.STRETCH * RunnerWay.HOP;
        var way = way();
        return new Vec3(way.x(from + along) - way.x(from), land().up(along), way.z(from + along) - way.z(from));
    }

    private Vec3 at(float along)
    {
        return position().add(off(along));
    }

    // Its tip

    @Override
    public Vec3 headAt()
    {
        return at(grown);
    }

    @Override
    public EntityDimensions headSize()
    {
        return EntityDimensions.scalable(TIP, TIP);
    }

    @Override
    public boolean headed()
    {
        return withers == SOUND && grown < land().length();
    }

    @Override
    public boolean headSolid()
    {
        return false;
    }

    @Override
    public boolean struckHead(ServerLevel level, DamageSource source, float amount)
    {
        return Runners.struck(level, this, source, amount);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        return false;
    }

    /** It is far longer than its box. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance)
    {
        return distance < SEEN * SEEN * getViewScale() * getViewScale();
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
