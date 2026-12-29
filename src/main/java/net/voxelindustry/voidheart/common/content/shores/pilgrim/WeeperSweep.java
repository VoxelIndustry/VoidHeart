package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.curse.Corruption;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.shores.ShoresCitadel;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * A veil of black blood the Weeper sweeps down its hall: a sheet pouring from the vault to the floor across the hall's whole width but for a gap or two,
 * moving steadily along the nave from where it stood to the hall's end. Whoever it passes over outside a gap is struck, slowed, tainted and thrown along.
 * It stands at the middle of the hall's width on its floor; the rest is synced for drawing.
 */
public class WeeperSweep extends Entity
{
    /** How fast it moves down the hall, in blocks a tick. */
    public static final double SPEED   = 0.3;
    public static final float  DAMAGE  = 20;
    public static final int    SLOWED  = 3 * 20;
    private static final int   SLOWNESS = 1;
    public static final int    TAINT   = 2;
    /** How hard it throws whoever it strikes along its way, and up. */
    private static final double THROW    = 0.8;
    private static final double THROW_UP = 0.25;
    /** How much of a player's width must be inside a gap for it to pass them by. */
    private static final double HALF_BODY = 0.3;
    private static final int    SOUND_EVERY = 14;
    /** Black blood splashing along its foot, a tick. */
    private static final int    SPLASHES    = 5;
    /** It is gone after this long whatever happens, so none is ever left behind. */
    private static final int    LONGEST     = 600;

    private static final EntityDataAccessor<Integer> DATA_GAPS   = SynchedEntityData.defineId(WeeperSweep.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_WIDTH  = SynchedEntityData.defineId(WeeperSweep.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_HEIGHT = SynchedEntityData.defineId(WeeperSweep.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte>    DATA_DIR    = SynchedEntityData.defineId(WeeperSweep.class, EntityDataSerializers.BYTE);

    private @Nullable Pilgrim weeper;
    private double            endZ;
    private final Set<UUID>   struck = new HashSet<>();

    public WeeperSweep(EntityType<? extends WeeperSweep> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /**
     * Sweeps a veil down a hall from a place along it.
     *
     * @param south whether it moves south, toward the way in, rather than north toward the throne
     * @param gaps  its open columns from the hall's west side, as {@link WeeperPattern#gaps} gives them
     */
    public static void sweep(ServerLevel level, Pilgrim weeper, ShoresCitadel citadel, double fromZ, boolean south, int gaps)
    {
        int[] hall = citadel.hall();
        var sweep = new WeeperSweep(VoidHeartEntities.WEEPER_SWEEP, level);
        sweep.weeper = weeper;
        sweep.endZ = south ? hall[5] + 1 : hall[2];
        sweep.setPos((hall[0] + hall[3] + 1) / 2.0, hall[1], Mth.clamp(fromZ, hall[2], hall[5] + 1));
        sweep.entityData.set(DATA_GAPS, gaps);
        sweep.entityData.set(DATA_WIDTH, hall[3] - hall[0] + 1);
        sweep.entityData.set(DATA_HEIGHT, hall[4] - hall[1] + 1);
        sweep.entityData.set(DATA_DIR, (byte) (south ? 1 : -1));
        level.addFreshEntity(sweep);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_GAPS, 0);
        builder.define(DATA_WIDTH, 1);
        builder.define(DATA_HEIGHT, 1);
        builder.define(DATA_DIR, (byte) 1);
    }

    public int gaps()
    {
        return entityData.get(DATA_GAPS);
    }

    public int width()
    {
        return entityData.get(DATA_WIDTH);
    }

    public int height()
    {
        return entityData.get(DATA_HEIGHT);
    }

    public int direction()
    {
        return entityData.get(DATA_DIR);
    }

    /** The x of the hall's west side, where its first column stands. */
    public double westX()
    {
        return getX() - width() / 2.0;
    }

    /** Whether a place across the hall lies in one of its gaps. */
    public boolean openAt(double x)
    {
        double west = westX();
        return WeeperPattern.open(gaps(), Mth.floor(x - HALF_BODY - west)) && WeeperPattern.open(gaps(), Mth.floor(x + HALF_BODY - west));
    }

    @Override
    public void tick()
    {
        super.tick();
        double from = getZ();
        double to = from + direction() * SPEED;
        setPos(getX(), getY(), to);
        if (level().isClientSide())
        {
            splash();
            return;
        }
        var level = (ServerLevel) level();
        strike(level, Math.min(from, to), Math.max(from, to));
        if (tickCount % SOUND_EVERY == 0)
            level.playSound(null, getX(), getY() + 2, to, VoidHeartSounds.WEEPER_SWEEP, SoundSource.HOSTILE, 2.5F, 0.9F + random.nextFloat() * 0.2F);
        boolean through = direction() > 0 ? to >= endZ : to <= endZ;
        if (through || tickCount > LONGEST || weeper == null || !weeper.isAlive())
            discard();
    }

    /** Players it passed over this tick outside its gaps, each once. */
    private void strike(ServerLevel level, double fromZ, double toZ)
    {
        DamageSource source = weeper != null ? weeper.rite(this) : level.damageSources().magic();
        for (var player : level.players())
        {
            if (player.isSpectator() || player.isCreative() || !player.isAlive() || struck.contains(player.getUUID()))
                continue;
            if (player.getZ() < fromZ - HALF_BODY || player.getZ() > toZ + HALF_BODY || player.getY() < getY() - 1 || player.getY() > getY() + height())
                continue;
            if (Math.abs(player.getX() - getX()) > width() / 2.0 + HALF_BODY || openAt(player.getX()))
                continue;
            struck.add(player.getUUID());
            player.hurtServer(level, source, DAMAGE);
            player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SLOWED, SLOWNESS), weeper);
            Corruption.raise(player, TAINT);
            player.push(new Vec3(0, THROW_UP, direction() * THROW));
            player.syncVelocity = true;
        }
    }

    /** Blood splashing up along its foot, never in its gaps. */
    private void splash()
    {
        double west = westX();
        var blood = new DustParticleOptions(Pilgrim.BLOOD, 1.6F);
        for (int i = 0; i < SPLASHES; i++)
        {
            double across = random.nextDouble() * width();
            if (WeeperPattern.open(gaps(), Mth.floor(across)))
                continue;
            level().addParticle(blood, west + across, getY() + 0.1, getZ(), (random.nextDouble() - 0.5) * 0.2, 0.15 + random.nextDouble() * 0.15,
                    -direction() * random.nextDouble() * 0.1);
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
