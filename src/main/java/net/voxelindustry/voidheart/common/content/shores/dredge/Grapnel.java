package net.voxelindustry.voidheart.common.content.shores.dredge;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.shores.flotsam.FlotsamTides;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.shores.ShoresDredge;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Random;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A grapnel cast on its line. It flies and falls; striking land it lies there, and sinking into the void past the land, off the strand's edge or a
 * mooring's chain, it hangs in the drift on its line until something catches on it a few seconds after, unless the drift there gave up its catch this tide.
 * Reeled in caught, it brings up a little of one taken world's flotsam. It comes back whenever its line goes slack: its thrower lets go of the grapnel,
 * dies or goes too far.
 */
public class Grapnel extends ThrowableProjectile
{
    public static final byte FLYING  = 0;
    public static final byte SINKING = 1;
    public static final byte CAUGHT  = 2;
    public static final byte LYING   = 3;

    private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(Grapnel.class, EntityDataSerializers.BYTE);

    private static final double GRAVITY    = 0.06;
    /** How fast it sinks on its line in the drift, and how hard the catch jerks it down. */
    private static final double SINK       = 0.012;
    private static final double JERK       = 0.35;
    /** How far past its line it may be before the line goes slack and it comes back. */
    private static final double SLACK      = 12;

    private long spot;
    private long tide;
    private long hash;
    /** When it catches, or -1 where the drift has nothing left this tide. */
    private int  biteAt = -1;

    public Grapnel(EntityType<? extends Grapnel> type, Level level)
    {
        super(type, level);
    }

    public Grapnel(Level level, Player thrower)
    {
        super(VoidHeartEntities.GRAPNEL, thrower.getX(), thrower.getEyeY() - 0.1, thrower.getZ(), level);
        setOwner(thrower);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(STATE, FLYING);
    }

    public byte state()
    {
        return entityData.get(STATE);
    }

    private void setState(byte state)
    {
        entityData.set(STATE, state);
    }

    public @Nullable Player thrower()
    {
        return getOwner() instanceof Player player ? player : null;
    }

    @Override
    protected double getDefaultGravity()
    {
        return state() == FLYING ? GRAVITY : 0;
    }

    @Override
    protected float getAirDrag()
    {
        return state() == FLYING ? 0.99F : 0.6F;
    }

    @Override
    protected boolean canHitEntity(Entity target)
    {
        return false;
    }

    @Override
    public void tick()
    {
        var thrower = thrower();
        if (!level().isClientSide() && !held(thrower))
        {
            discard();
            return;
        }
        byte state = state();
        if (state == LYING)
            setDeltaMovement(Vec3.ZERO);
        else if (state == SINKING || state == CAUGHT)
            setDeltaMovement(getDeltaMovement().add(0, state == SINKING ? -SINK : 0, 0).add(taut(thrower)));
        super.tick();
        if (level() instanceof ServerLevel server)
            tickServer(server, thrower);
    }

    /** The line's pull back toward its thrower where it has run out past its length. */
    private Vec3 taut(@Nullable Player thrower)
    {
        if (thrower == null)
            return Vec3.ZERO;
        var toThrower = thrower.getEyePosition().subtract(position());
        double over = toThrower.length() - ShoresDredge.LINE;
        return over > 0 ? toThrower.normalize().scale(over * 0.5) : Vec3.ZERO;
    }

    private void tickServer(ServerLevel level, @Nullable Player thrower)
    {
        if (getY() < level.getMinY())
        {
            discard();
            return;
        }
        byte state = state();
        if (state == FLYING && level.dimension() == VoidShores.WORLD_KEY)
        {
            var plan = ShoresPlan.of(level.getSeed());
            if (ShoresDredge.inDrift(ShoresTerrain.top(plan, getBlockX(), getBlockZ()), getY()))
                sinkIn(level);
        }
        else if (state == SINKING && biteAt >= 0 && tickCount >= biteAt)
        {
            setState(CAUGHT);
            setDeltaMovement(0, -JERK, 0);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 1.0F, 0.6F);
            if (thrower != null)
                level.playSound(null, thrower.getX(), thrower.getY(), thrower.getZ(), SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.PLAYERS, 0.4F, 0.5F);
            level.sendParticles(ParticleTypes.ASH, getX(), getY(), getZ(), 24, 0.4, 0.4, 0.4, 0.02);
        }
    }

    private void sinkIn(ServerLevel level)
    {
        setState(SINKING);
        setDeltaMovement(getDeltaMovement().multiply(0.2, 0.1, 0.2));
        spot = ShoresDredge.spot(getBlockX(), getBlockZ());
        tide = Dredging.tide(level.getServer(), level.getGameTime());
        hash = ShoresDredge.hash(level.getSeed(), tide, spot);
        biteAt = Dredging.taken(spot, tide) ? -1 : tickCount + ShoresDredge.biteAfter(hash);
    }

    @Override
    protected void onHitBlock(BlockHitResult hit)
    {
        super.onHitBlock(hit);
        if (state() == FLYING)
        {
            setState(LYING);
            setDeltaMovement(Vec3.ZERO);
            setPos(hit.getLocation());
            level().playSound(null, getX(), getY(), getZ(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.5F, 1.4F);
        }
    }

    /**
     * Reels it in, bringing up its catch if it has one.
     *
     * @return whether it brought up a catch, which wears the grapnel
     */
    public boolean reel(ServerPlayer player)
    {
        boolean caught = false;
        if (state() == CAUGHT && level() instanceof ServerLevel level && !Dredging.taken(spot, tide))
        {
            var params = new LootParams.Builder(level)
                    .withParameter(LootContextParams.ORIGIN, position())
                    .withParameter(LootContextParams.THIS_ENTITY, player)
                    .create(LootContextParamSets.CHEST);
            var table = level.getServer().reloadableRegistries().getLootTable(FlotsamTides.table(ShoresDredge.origin(hash)));
            var rolled = new ArrayList<ItemStack>(table.getRandomItems(params, hash));
            rolled.removeIf(ItemStack::isEmpty);
            Collections.shuffle(rolled, new Random(hash));
            int keep = ShoresDredge.keep(hash, rolled.size());
            for (int index = 0; index < keep; index++)
                haul(level, player, rolled.get(index));
            Dredging.take(spot, tide);
            caught = keep > 0;
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 0.8F, 0.7F);
        }
        else if (state() == SINKING && biteAt < 0)
            player.sendOverlayMessage(Component.translatable(MODID + ".grapnel.picked_clean"));
        discard();
        return caught;
    }

    /** Flings a stack of the catch up out of the void to the thrower, as a fishing line lands its fish. */
    private void haul(ServerLevel level, Player player, ItemStack stack)
    {
        var item = new ItemEntity(level, getX(), getY(), getZ(), stack);
        double dx = player.getX() - getX();
        double dy = player.getY() - getY();
        double dz = player.getZ() - getZ();
        item.setDeltaMovement(dx * 0.1, dy * 0.1 + Math.sqrt(Math.sqrt(dx * dx + dy * dy + dz * dz)) * 0.12, dz * 0.1);
        level.addFreshEntity(item);
    }

    /** Whether its thrower still holds it on its line. */
    private boolean held(@Nullable Player thrower)
    {
        if (thrower == null || !thrower.isAlive() || thrower.isRemoved() || thrower.level() != level())
            return false;
        if (!(thrower.getMainHandItem().getItem() instanceof GrapnelItem) && !(thrower.getOffhandItem().getItem() instanceof GrapnelItem))
            return false;
        double reach = ShoresDredge.LINE + SLACK;
        return thrower.distanceToSqr(this) < reach * reach;
    }

    @Override
    public void remove(RemovalReason reason)
    {
        super.remove(reason);
        if (!level().isClientSide())
            Dredging.drop(this);
    }

    @Override
    public boolean shouldBeSaved()
    {
        return false;
    }
}
