package net.voxelindustry.voidheart.common.content.palatine.quickening;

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
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes;
import net.voxelindustry.voidheart.common.world.palatine.SealedDoor;

/**
 * A sealed door's leaves parted along their seam from floor to lintel, for a minute: whoever walks into the dark between comes out at the Seat's foot. The
 * leaves are the halls' own steel and never move: this only stands before their seam, and is never saved.
 */
public class SeatGate extends Entity
{
    private static final EntityDataAccessor<Direction> DATA_FACE = SynchedEntityData.defineId(SeatGate.class, EntityDataSerializers.DIRECTION);
    private static final EntityDataAccessor<Boolean>   DATA_OPEN = SynchedEntityData.defineId(SeatGate.class, EntityDataSerializers.BOOLEAN);

    /** How far the leaves part and how high the slit is, in blocks, and how long they take, in ticks. */
    public static final int     WIDTH = 5, HEIGHT = SealedDoor.HEIGHT - 1;
    public static final int     PARTING_TICKS = 50;
    private static final double MOUTH_DEPTH = 0.5, DRAWN_REACH = 200, BEFORE = 4;

    private int parted, partedBefore, open;

    public SeatGate(EntityType<? extends SeatGate> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /** Which way a door faces, out into its gallery. */
    private static Direction facing(SealedDoor door)
    {
        boolean alongX = door.axis() == PalatineVolumes.X;
        return Direction.fromAxisAndDirection(alongX ? Direction.Axis.Z : Direction.Axis.X, door.into() > 0 ? Direction.AxisDirection.NEGATIVE : Direction.AxisDirection.POSITIVE);
    }

    /** The foot of a door's seam, before its leaves. */
    static Vec3 seam(SealedDoor door)
    {
        double across = door.into() > 0 ? door.leaves() : door.leaves() + 1;
        return door.axis() == PalatineVolumes.X ? new Vec3(door.middle(), door.floor(), across) : new Vec3(across, door.floor(), door.middle());
    }

    /** Parts a door's leaves, unless they stand parted. */
    static boolean part(ServerLevel level, SealedDoor door)
    {
        var at = seam(door);
        if (level.getEntitiesOfClass(SeatGate.class, new AABB(at, at).inflate(2)).stream().anyMatch(SeatGate::isOpen))
            return false;
        var gate = new SeatGate(QuickeningContent.GATE, level);
        gate.entityData.set(DATA_FACE, facing(door));
        gate.setPos(at);
        level.addFreshEntity(gate);
        level.playSound(null, at.x, at.y + 3, at.z, VoidHeartSounds.SEAT_GATE_PART, SoundSource.BLOCKS, 5, 1);
        return true;
    }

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

    /** Shuts it, for good. */
    void shut()
    {
        if (!isOpen())
            return;
        entityData.set(DATA_OPEN, false);
        level().playSound(null, getX(), getY() + 3, getZ(), VoidHeartSounds.SEAT_GATE_SHUT, SoundSource.BLOCKS, 5, 1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_FACE, Direction.NORTH);
        builder.define(DATA_OPEN, true);
    }

    @Override
    public void tick()
    {
        super.tick();
        partedBefore = parted;
        parted = Math.clamp(parted + (isOpen() ? 1 : -2), 0, PARTING_TICKS);
        if (!(level() instanceof ServerLevel level))
            return;
        // Nothing grows there any more: it fell, or was whole and had everyone gone, while this door was too far from anyone to be told
        if (++open > QuickeningBalance.GATE_TICKS || !SeatWays.get(level.getServer()).isGrowing())
            shut();
        if (!isOpen())
        {
            if (parted == 0)
                discard();
            return;
        }
        if (parted < PARTING_TICKS)
            return;
        var face = face();
        for (var player : level.getEntitiesOfClass(ServerPlayer.class, mouth(), EntitySelector.NO_SPECTATORS))
            SeatWays.through(level, player, position().add(face.getStepX() * BEFORE, 0, face.getStepZ() * BEFORE), face.toYRot());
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
