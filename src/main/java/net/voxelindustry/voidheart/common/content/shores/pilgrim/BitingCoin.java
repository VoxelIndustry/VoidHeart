package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.shores.army.ArmyMob;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * A coin the Almoner flung: it flies from its purse in an arc to where it lands, lies glinting on the floor, then opens a mouth of teeth and snaps shut on
 * whoever stands on it, hurting them and holding them near still a moment while it chews; whoever steps off it in time is spared. Landed in a drift of
 * gold, it sinks out of sight and shows only as it opens. Its timings and bite are
 * {@link AlmonerPattern}'s. It stands where it lands from the first, its throw drawn on the client from where it left the purse. Nothing strikes it and it is
 * never saved.
 */
public class BitingCoin extends Entity
{
    /** Where it left the purse, from where it lands. */
    private static final EntityDataAccessor<Vector3fc> DATA_FROM   = SynchedEntityData.defineId(BitingCoin.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Integer>   DATA_FLIGHT = SynchedEntityData.defineId(BitingCoin.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean>   DATA_BIT    = SynchedEntityData.defineId(BitingCoin.class, EntityDataSerializers.BOOLEAN);
    /** Whether it landed in a drift of gold and lies hidden there until it opens. */
    private static final EntityDataAccessor<Boolean>   DATA_HIDDEN = SynchedEntityData.defineId(BitingCoin.class, EntityDataSerializers.BOOLEAN);

    /** Gold dust as it lands and goes. */
    public static final int  GOLD      = 0xE8B84A;
    private static final int LANDED    = 4;
    /** Gold kicked up as it sinks into a drift. */
    private static final int SINKS     = 10;
    private static final int GONE      = 8;
    /** How far off it is still drawn, in blocks, though it is small. */
    private static final double SEEN   = 64;

    private @Nullable Almoner keeper;

    public BitingCoin(EntityType<? extends BitingCoin> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /** Flings a coin from the purse at a place to land on, flying so many ticks, to lie hidden there if it lands in a drift. */
    public static BitingCoin fling(ServerLevel level, Almoner keeper, Vec3 lands, Vec3 purse, int flight, boolean hidden)
    {
        var coin = new BitingCoin(VoidHeartEntities.BITING_COIN, level);
        coin.keeper = keeper;
        coin.setPos(lands);
        coin.setYRot(level.getRandom().nextFloat() * 360);
        coin.entityData.set(DATA_FROM, new Vector3f((float) (purse.x - lands.x), (float) (purse.y - lands.y), (float) (purse.z - lands.z)));
        coin.entityData.set(DATA_FLIGHT, flight);
        coin.entityData.set(DATA_HIDDEN, hidden);
        level.addFreshEntity(coin);
        return coin;
    }

    /** Where it left the purse, from where it lands. */
    public Vector3fc from()
    {
        return entityData.get(DATA_FROM);
    }

    public int flight()
    {
        return entityData.get(DATA_FLIGHT);
    }

    /** Whether its jaw took someone. */
    public boolean bit()
    {
        return entityData.get(DATA_BIT);
    }

    /** Whether it lies hidden in a drift until it opens. */
    public boolean hidden()
    {
        return entityData.get(DATA_HIDDEN);
    }

    /** It sinks out of sight into a drift heaped where it lies, its top at that height. */
    public void bury(double top)
    {
        setPos(getX(), top, getZ());
        entityData.set(DATA_HIDDEN, true);
    }

    /** Ticks since it was flung, with the part of the next one passed, for drawing it. */
    public float age(float partialTicks)
    {
        return tickCount + partialTicks;
    }

    /** Whether it has landed and lies on the floor, open or shut, with its jaw yet to snap. */
    public boolean lying()
    {
        return tickCount >= flight() && tickCount < AlmonerPattern.snapsAt(flight());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_FROM, new Vector3f());
        builder.define(DATA_FLIGHT, AlmonerPattern.FLIGHT);
        builder.define(DATA_BIT, false);
        builder.define(DATA_HIDDEN, false);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (!(level() instanceof ServerLevel level))
            return;
        if (keeper == null || !keeper.isAlive() || !keeper.isAwake())
        {
            discard();
            return;
        }
        int flight = flight();
        int snaps = AlmonerPattern.snapsAt(flight);
        if (tickCount == flight)
        {
            boolean hidden = hidden();
            level.sendParticles(new DustParticleOptions(GOLD, 0.6F), getX(), getY() + 0.05, getZ(), hidden ? SINKS : LANDED, 0.15, 0.02, 0.15, hidden ? 0.04 : 0.01);
            level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.BITING_COIN_LAND, SoundSource.HOSTILE, hidden ? 0.4F : 0.6F,
                    (hidden ? 0.9F : 1.3F) + random.nextFloat() * 0.4F);
        }
        if (tickCount == snaps - AlmonerPattern.OPENS)
            level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.BITING_COIN_OPEN, SoundSource.HOSTILE, 0.5F, 1.4F + random.nextFloat() * 0.3F);
        if (tickCount == snaps)
            snap(level);
        if (tickCount >= AlmonerPattern.life(flight, bit()))
        {
            level.sendParticles(new DustParticleOptions(GOLD, 0.8F), getX(), getY() + 0.1, getZ(), GONE, 0.2, 0.05, 0.2, 0.02);
            discard();
        }
    }

    /** It snaps shut on whoever stands on it, sparing its army and the pilgrims. */
    private void snap(ServerLevel level)
    {
        double reach = AlmonerPattern.BITE_REACH + 0.5;
        var box = new AABB(getX() - reach, getY() - AlmonerPattern.BITE_BELOW, getZ() - reach, getX() + reach, getY() + AlmonerPattern.BITE_ABOVE + 0.1,
                getZ() + reach);
        DamageSource source = keeper != null && keeper.isAlive() ? level.damageSources().mobAttack(keeper) : level.damageSources().magic();
        boolean bit = false;
        for (var living : level.getEntitiesOfClass(LivingEntity.class, box, BitingCoin::biteable))
        {
            if (!AlmonerPattern.bites(getX(), getY(), getZ(), living.getX(), living.getY(), living.getZ()))
                continue;
            living.hurtServer(level, source, AlmonerPattern.BITE_DAMAGE);
            living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, AlmonerPattern.HELD, AlmonerPattern.HELD_LEVEL), keeper);
            bit = true;
        }
        entityData.set(DATA_BIT, bit);
        if (bit)
            level.sendParticles(ParticleTypes.CRIT, getX(), getY() + 0.3, getZ(), 8, 0.2, 0.15, 0.2, 0.15);
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.BITING_COIN_SNAP, SoundSource.HOSTILE, 1, bit ? 1.0F : 1.3F);
    }

    private static boolean biteable(LivingEntity living)
    {
        return living.isAlive() && !living.isSpectator() && !(living instanceof ArmyMob) && !(living instanceof Pilgrim)
               && !(living instanceof Player player && player.isCreative());
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance)
    {
        return distance < SEEN * SEEN;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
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
