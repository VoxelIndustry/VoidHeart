package net.voxelindustry.voidheart.common.invasion.worm;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * A way through a dead worm: at its cadaver's maw, leading into its belly to fetch what was left there, and in the belly where its heart beat, leading
 * out to the maw. Both stand open for {@link JormungandrBalance#PORTAL_TICKS}, then close.
 */
public class MawGate extends Entity
{
    private static final EntityDataAccessor<Boolean> DATA_INSIDE = SynchedEntityData.defineId(MawGate.class, EntityDataSerializers.BOOLEAN);

    /** How wide and high the way is, from its middle. */
    public static final float RADIUS = 1.6F;
    private static final double MOUTH_DEPTH = 0.6;
    private static final int PASS_REST = 60;
    // Whom each gate let through lately, so nobody is passed straight back
    private static final Map<UUID, Long> PASSED = new HashMap<>();

    private int  belly = -1;
    private long until;

    public MawGate(EntityType<? extends MawGate> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    static MawGate open(ServerLevel level, int belly, boolean inside, double x, double y, double z, float yaw, long until)
    {
        var gate = new MawGate(WormContent.MAW_GATE, level);
        gate.belly = belly;
        gate.until = until;
        gate.entityData.set(DATA_INSIDE, inside);
        gate.snapTo(x, y, z, yaw, 0);
        level.addFreshEntity(gate);
        level.playSound(null, x, y, z, SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 2, 0.4F);
        return gate;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_INSIDE, false);
    }

    /** Whether it stands in the belly, leading out. */
    public boolean inside()
    {
        return entityData.get(DATA_INSIDE);
    }

    public int belly()
    {
        return belly;
    }

    @Override
    public void tick()
    {
        super.tick();
        if (!(level() instanceof ServerLevel level))
            return;
        long now = level.getServer().overworld().getGameTime();
        if (now >= until)
        {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.SLIME_SQUISH, SoundSource.HOSTILE, 2, 0.4F);
            discard();
            return;
        }
        for (var player : level.getEntitiesOfClass(ServerPlayer.class, mouth(), EntitySelector.NO_SPECTATORS))
        {
            var last = PASSED.get(player.getUUID());
            // Kept across worlds, so a time ahead of this world's is from another and doesn't hold them
            if (last != null && now >= last && now - last < PASS_REST)
                continue;
            PASSED.put(player.getUUID(), now);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.PLAYERS, 1.5F, 0.5F);
            if (inside())
                Bellies.leave(player, belly);
            else
                Bellies.enter(player, belly);
        }
    }

    /** The space before it, and a little through it, that a body walking in reaches. */
    public AABB mouth()
    {
        return new AABB(position(), position()).inflate(RADIUS * 0.8, RADIUS, RADIUS * 0.8).inflate(MOUTH_DEPTH, 0, MOUTH_DEPTH);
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
    protected void readAdditionalSaveData(ValueInput input)
    {
        belly = input.getIntOr("Belly", -1);
        until = input.getLongOr("Until", 0);
        entityData.set(DATA_INSIDE, input.getBooleanOr("Inside", false));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        output.putInt("Belly", belly);
        output.putLong("Until", until);
        output.putBoolean("Inside", inside());
    }
}
