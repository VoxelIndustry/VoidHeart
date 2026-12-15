package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.oil.OilCoating;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * A ring of false light the Thurifer's Censer sends out from where its carrier lands ({@link ThurifersCenser}): it runs out along the ground as far as
 * the fall gave it, quicker than the Thurifer's, striking each foe ({@link AlmonersPurse#foe}) its band passes over once, as its carrier's blow, and
 * throwing it back; a foe in the air passes over it, and it never touches a player. Its timings are {@link CenserRings}'. It is drawn as the Thurifer's
 * rings are, clipped to a box round where it rose that its renderer reads the ground in.
 */
public class CenserRing extends HymnRing
{
    private static final EntityDataAccessor<Float> DATA_REACH = SynchedEntityData.defineId(CenserRing.class, EntityDataSerializers.FLOAT);

    /** How far over and under where it rose its box reaches, so its renderer finds the ground round it. */
    private static final int   ABOVE  = 3;
    private static final int   SPARKS = 4;

    private @Nullable Player carrier;
    private float            damage;
    private final Set<UUID>  struck = new HashSet<>();

    public CenserRing(EntityType<? extends CenserRing> type, Level level)
    {
        super(type, level);
    }

    /** Sends a ring out from the ground where a carrier landed, after a fall. */
    public static CenserRing send(ServerLevel level, Player carrier, Vec3 from, double fell)
    {
        var ring = new CenserRing(VoidHeartEntities.CENSER_RING, level);
        ring.carrier = carrier;
        ring.damage = CenserRings.damage(fell);
        double reach = CenserRings.reach(fell);
        ring.entityData.set(DATA_REACH, (float) reach);
        ring.setPos(from);
        int span = Mth.ceil(reach) + 1, floor = Mth.floor(from.y + 1.0E-3);
        ring.bound(new BlockPos(Mth.floor(from.x) - span, floor, Mth.floor(from.z) - span),
                new BlockPos(Mth.floor(from.x) + span, floor + ABOVE, Mth.floor(from.z) + span));
        level.addFreshEntity(ring);
        return ring;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_REACH, (float) CenserRings.FIRST_REACH);
    }

    @Override
    public double radius(float partialTicks)
    {
        return CenserRings.radius(tickCount + partialTicks);
    }

    @Override
    public double reach()
    {
        return entityData.get(DATA_REACH) + ThuriferPattern.BAND / 2;
    }

    @Override
    protected boolean spent()
    {
        return carrier == null || carrier.isRemoved() || CenserRings.radius(tickCount - 1) > reach();
    }

    @Override
    protected void sweep(ServerLevel level)
    {
        double reach = reach();
        var box = new AABB(getX() - reach, getY() - 1, getZ() - reach, getX() + reach, getY() + ABOVE, getZ() + reach);
        for (var foe : level.getEntitiesOfClass(LivingEntity.class, box, living -> living.isAlive() && AlmonersPurse.foe(living)))
        {
            if (struck.contains(foe.getUUID()) || !CenserRings.sweeps(tickCount, Math.hypot(foe.getX() - getX(), foe.getZ() - getZ())) || aloft(level, foe))
                continue;
            struck.add(foe.getUUID());
            var source = level.damageSources().playerAttack(carrier);
            OilCoating.bladeless(() -> foe.hurtServer(level, source, damage));
            foe.knockback(CenserRings.PUSH, getX() - foe.getX(), getZ() - foe.getZ(), source, damage);
            level.sendParticles(ParticleTypes.END_ROD, foe.getX(), foe.getY() + 0.3, foe.getZ(), SPARKS, 0.25, 0.15, 0.25, 0.04);
            level.playSound(null, foe.getX(), foe.getY(), foe.getZ(), VoidHeartSounds.HYMN_RING_BURN, SoundSource.PLAYERS, 0.8F,
                    0.9F + random.nextFloat() * 0.2F);
        }
    }
}
