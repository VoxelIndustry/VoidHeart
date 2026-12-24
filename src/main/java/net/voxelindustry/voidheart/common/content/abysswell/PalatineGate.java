package net.voxelindustry.voidheart.common.content.abysswell;

import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

/**
 * The way back through the shut gate behind a threshold's dais. Its two leaves part along their dark seam, floor to head, for whoever came into the
 * halls through an Abyss Well and stands near, and whoever of them walks into the dark between comes out before their well. For anyone else it stays shut.
 * The gate itself is the halls' own stone: this only stands before its seam, set there by the first to arrive and kept.
 */
public class PalatineGate extends Entity
{
    private static final EntityDataAccessor<Direction> DATA_FACE = SynchedEntityData.defineId(PalatineGate.class, EntityDataSerializers.DIRECTION);
    private static final EntityDataAccessor<Boolean>   DATA_OPEN = SynchedEntityData.defineId(PalatineGate.class, EntityDataSerializers.BOOLEAN);

    /** The leaves' height and how far they part, in blocks. */
    public static final int HEIGHT = 32;
    public static final int WIDTH  = 4;
    /** How long they take to part, in ticks. */
    public static final int PARTING_TICKS = 30;
    /** How near someone must stand for them to part, and how high over the dais. */
    private static final double REACH = 9;
    private static final double REACH_UP = 6;
    private static final int LOOK_TICKS = 5;
    private static final double MOUTH_DEPTH = 0.45;
    private static final double DRAWN_REACH = 96;

    /** Ticks it has been open for, up to {@link #PARTING_TICKS}, counted on each side alone. */
    private int parted;
    private int partedBefore;

    public PalatineGate(EntityType<? extends PalatineGate> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /** Has the gate behind a threshold's dais ready, standing one there unless one does. */
    public static void ready(ServerLevel level, VoidPalatine.Arrival arrival)
    {
        var at = arrival.gate();
        if (!level.getEntitiesOfClass(PalatineGate.class, new AABB(at, at).inflate(2)).isEmpty())
            return;
        var gate = new PalatineGate(WellContent.PALATINE_GATE, level);
        gate.entityData.set(DATA_FACE, arrival.facing());
        gate.setPos(at);
        level.addFreshEntity(gate);
    }

    /** The way it faces, out over the dais. */
    public Direction face()
    {
        return entityData.get(DATA_FACE);
    }

    public boolean isOpen()
    {
        return entityData.get(DATA_OPEN);
    }

    /** How far its leaves have parted, from 0 to 1. */
    public float parted(float partialTicks)
    {
        return (partedBefore + (parted - partedBefore) * partialTicks) / PARTING_TICKS;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_FACE, Direction.NORTH);
        builder.define(DATA_OPEN, false);
    }

    @Override
    public void tick()
    {
        super.tick();
        partedBefore = parted;
        parted = Math.clamp(parted + (isOpen() ? 1 : -1), 0, PARTING_TICKS);
        if (!(level() instanceof ServerLevel level))
            return;
        var ways = WellWays.get(level.getServer());
        if (tickCount % LOOK_TICKS == 0)
        {
            // One may have been stood here before the one kept with the world was loaded
            if (!level.getEntitiesOfClass(PalatineGate.class, new AABB(position(), position()).inflate(2), other -> other.getId() < getId()).isEmpty())
            {
                discard();
                return;
            }
            var near = new AABB(position(), position()).inflate(REACH, 0, REACH).expandTowards(0, REACH_UP, 0);
            boolean open = level.getEntitiesOfClass(ServerPlayer.class, near, EntitySelector.NO_SPECTATORS).stream().anyMatch(player -> ways.of(player.getUUID()) != null);
            if (open != isOpen())
            {
                entityData.set(DATA_OPEN, open);
                level.playSound(null, getX(), getY() + 2, getZ(), open ? VoidHeartSounds.PALATINE_GATE_PART : VoidHeartSounds.PALATINE_GATE_SHUT, SoundSource.BLOCKS, 1, 1);
            }
        }
        if (parted < PARTING_TICKS)
            return;
        for (var player : level.getEntitiesOfClass(ServerPlayer.class, mouth(), EntitySelector.NO_SPECTATORS))
        {
            if (WellWays.leave(player))
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(), VoidHeartSounds.ABYSS_WELL_PASS, SoundSource.PLAYERS, 1, 1);
        }
    }

    /** The space before the seam a body walking into it reaches. */
    public AABB mouth()
    {
        var face = face();
        double half = WIDTH / 2.0;
        boolean alongX = face.getAxis() == Direction.Axis.X;
        return new AABB(getX() - (alongX ? 0 : half), getY(), getZ() - (alongX ? half : 0), getX() + (alongX ? 0 : half), getY() + HEIGHT, getZ() + (alongX ? half : 0))
                .expandTowards(face.getStepX() * MOUTH_DEPTH, 0, face.getStepZ() * MOUTH_DEPTH);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        return false;
    }

    /** Its own box is a speck, which the game would stop drawing a few blocks off. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance)
    {
        return distance < DRAWN_REACH * DRAWN_REACH;
    }

    @Override
    public boolean isPickable()
    {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        entityData.set(DATA_FACE, Direction.from3DDataValue(input.getIntOr("Face", Direction.NORTH.get3DDataValue())));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        output.putInt("Face", face().get3DDataValue());
    }
}
