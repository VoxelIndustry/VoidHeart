package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.shores.ShoresTideEffects;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.shores.ShoresCitadel;
import org.jspecify.annotations.Nullable;

/**
 * A current of the tide the Ferryman sends down its hall: a lane from where it hangs to the far wall, running over the floor toward it. Through its
 * telegraph the lane's floor runs with faint surf; then the tide rushes in from the far end, runs for a while, and drains back toward the Ferryman. Whoever
 * stands in it on the floor is drawn toward the Ferryman, by their own client as the coast's tide draws them, and hurt a little as the tide hurts.
 * <p>
 * It stands where the lane starts, on the hall's floor; the lane's heading, length and width are synced for drawing and drawing in.
 */
public class FerrymanCurrent extends Entity
{
    /** How hard it draws a player each tick: about four times the coast's tide, so walking against it barely gains ground and stepping aside frees them. */
    public static final double PULL        = 0.08;
    /** How high over the hall's floor a player may stand and still be drawn: not on its raised slabs. */
    public static final double DEPTH       = 0.9;
    private static final int   SOUND_EVERY = 30;
    private static final int   FOAM        = 0xD4D8F4;
    private static final int   FOAM_SPECKS = 4;

    private static final EntityDataAccessor<Float>   DATA_HEADING = SynchedEntityData.defineId(FerrymanCurrent.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float>   DATA_LENGTH  = SynchedEntityData.defineId(FerrymanCurrent.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float>   DATA_WIDTH   = SynchedEntityData.defineId(FerrymanCurrent.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_FLOW    = SynchedEntityData.defineId(FerrymanCurrent.class, EntityDataSerializers.INT);

    private @Nullable Pilgrim ferryman;
    private final double[]    lane = new double[2];

    public FerrymanCurrent(EntityType<? extends FerrymanCurrent> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /**
     * Sends a current down a hall from where the Ferryman hangs, heading that way.
     *
     * @param heading the lane's heading in radians, as {@code atan2(dz, dx)}
     */
    public static void run(ServerLevel level, Pilgrim ferryman, ShoresCitadel citadel, double heading, int step)
    {
        int[] hall = citadel.hall();
        double[] box = { hall[0], hall[2], hall[3] + 1, hall[5] + 1 };
        double x = Mth.clamp(ferryman.getX(), box[0] + 0.5, box[2] - 0.5);
        double z = Mth.clamp(ferryman.getZ(), box[1] + 0.5, box[3] - 0.5);
        double length = FerrymanPattern.laneLength(x, z, Math.cos(heading), Math.sin(heading), box);
        if (length <= FerrymanPattern.STILL_NEAR)
            return;
        var current = new FerrymanCurrent(VoidHeartEntities.FERRYMAN_CURRENT, level);
        current.ferryman = ferryman;
        current.setPos(x, hall[1], z);
        current.entityData.set(DATA_HEADING, (float) heading);
        current.entityData.set(DATA_LENGTH, (float) length);
        current.entityData.set(DATA_WIDTH, (float) FerrymanPattern.lane(step));
        current.entityData.set(DATA_FLOW, FerrymanPattern.flow(step));
        level.addFreshEntity(current);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_HEADING, 0F);
        builder.define(DATA_LENGTH, 1F);
        builder.define(DATA_WIDTH, 1F);
        builder.define(DATA_FLOW, FerrymanPattern.FLOW);
    }

    public float heading()
    {
        return entityData.get(DATA_HEADING);
    }

    public float length()
    {
        return entityData.get(DATA_LENGTH);
    }

    public float width()
    {
        return entityData.get(DATA_WIDTH);
    }

    public int flow()
    {
        return entityData.get(DATA_FLOW);
    }

    /** How long it lasts, from when it is sent until it has drained. */
    public int lifetime()
    {
        return FerrymanPattern.FUSE + flow() + FerrymanPattern.EBB;
    }

    /** Whether the tide lies under a place now, on the hall's floor in its lane, far enough from its start to draw. */
    public boolean drawsAt(double x, double y, double z, float age)
    {
        if (y < getY() - 0.5 || y > getY() + DEPTH)
            return false;
        float heading = heading();
        FerrymanPattern.inLane(x - getX(), z - getZ(), Mth.cos(heading), Mth.sin(heading), lane);
        if (!FerrymanPattern.drawn(lane[0], lane[1], length(), width()))
            return false;
        float[] covered = FerrymanPattern.covered(age, length(), flow(), new float[2]);
        return lane[0] >= covered[0] && lane[0] <= covered[1];
    }

    /** How it draws a player standing in it this tick, toward its start along the lane, or null if they stand clear. */
    public @Nullable Vec3 pull(Player player)
    {
        if (player.isSpectator() || player.getAbilities().flying || !drawsAt(player.getX(), player.getY(), player.getZ(), tickCount))
            return null;
        float heading = heading();
        return new Vec3(-Mth.cos(heading) * PULL, 0, -Mth.sin(heading) * PULL);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (level().isClientSide())
        {
            foam();
            return;
        }
        var level = (ServerLevel) level();
        int fuse = FerrymanPattern.FUSE;
        if (tickCount == fuse || tickCount > fuse && tickCount < fuse + flow() && (tickCount - fuse) % SOUND_EVERY == 0)
        {
            float heading = heading();
            double far = Math.max(0, length() - (tickCount - fuse) * FerrymanPattern.SURGE_SPEED);
            level.playSound(null, getX() + Mth.cos(heading) * far, getY() + 1, getZ() + Mth.sin(heading) * far, VoidHeartSounds.FERRYMAN_CURRENT,
                    SoundSource.HOSTILE, 2.5F, 0.8F + random.nextFloat() * 0.2F);
        }
        if (tickCount % ShoresTideEffects.HURT_EVERY == 0)
        {
            var tide = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(ShoresTideEffects.TIDE));
            for (var player : level.players())
            {
                if (!player.isSpectator() && !player.isCreative() && player.isAlive() && drawsAt(player.getX(), player.getY(), player.getZ(), tickCount))
                    player.hurtServer(level, tide, ShoresTideEffects.HURT);
            }
        }
        if (tickCount >= lifetime() || ferryman == null || !ferryman.isAlive())
            discard();
    }

    /** Pale specks of surf riding the tide toward the Ferryman while it runs. */
    private void foam()
    {
        float[] covered = FerrymanPattern.covered(tickCount, length(), flow(), new float[2]);
        if (covered[1] <= covered[0])
            return;
        float heading = heading();
        double dirX = Mth.cos(heading), dirZ = Mth.sin(heading);
        var foam = new DustParticleOptions(FOAM, 1.1F);
        for (int i = 0; i < FOAM_SPECKS; i++)
        {
            double along = Mth.lerp(random.nextDouble(), covered[0], covered[1]);
            double across = (random.nextDouble() - 0.5) * width();
            level().addParticle(foam, getX() + dirX * along - dirZ * across, getY() + 0.3, getZ() + dirZ * along + dirX * across,
                    -dirX * 0.35, 0.02, -dirZ * 0.35);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        return false;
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
