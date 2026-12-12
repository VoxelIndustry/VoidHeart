package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

/**
 * Pendulum's Swing's chain, bound where it hangs from and held by its caster. Their own client swings them on it ({@code SwingChainClient}), shortening it
 * a little at first to lift them off the floor; the server watches them pass under it, strikes the foes they pass at the bottom of the arc, and lets go once
 * they are well up the far side, land, use the staff again or hang too long. It is never saved and nothing can strike it.
 */
public class SwingChain extends Entity
{
    private static final EntityDataAccessor<Integer> DATA_HOLDER = SynchedEntityData.defineId(SwingChain.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float>   DATA_LENGTH = SynchedEntityData.defineId(SwingChain.class, EntityDataSerializers.FLOAT);

    /** How far it shortens to lift its holder, as a share of its length, and in how many ticks; and how long it holds at most. */
    public static final float  REELS      = 0.2F;
    public static final int    REEL_TICKS = 6;
    public static final int    LASTS      = 100;
    /** How long it holds before using the staff again lets it go, so the button still held from the cast doesn't let go at once. */
    public static final int    HOLDS_FIRM = 10;
    /** How high over the holder's feet it is held. */
    public static final double HAND       = 1.2;
    /** How far from under the chain counts as the bottom of the arc, and the share of its length out on the far side where it lets go. */
    private static final double BOTTOM     = 1.5;
    private static final double LETS_GO    = 0.6;
    private static final double STRIKE_REACH = 1.4;
    public static final float  DAMAGE     = 7;
    private static final double THROW     = 0.9;

    private @Nullable RuneAct act;
    private Vec3              start = Vec3.ZERO;
    private Vec3              last  = Vec3.ZERO;
    private boolean           passed;
    private final Set<LivingEntity> struck = new HashSet<>();
    /** On the client, set when its holder let go, before the server takes it away. */
    public boolean            letGo;

    public SwingChain(EntityType<? extends SwingChain> type, Level level)
    {
        super(type, level);
        noPhysics = true;
    }

    public static SwingChain bind(ServerLevel level, RuneAct act, Player holder, Vec3 anchor)
    {
        var chain = new SwingChain(VoidHeartEntities.SWING_CHAIN, level);
        chain.act = act;
        chain.setPos(anchor);
        chain.entityData.set(DATA_HOLDER, holder.getId());
        chain.entityData.set(DATA_LENGTH, (float) hand(holder).distanceTo(anchor));
        chain.start = holder.position().subtract(anchor).multiply(1, 0, 1);
        chain.last = holder.position();
        level.addFreshEntity(chain);
        return chain;
    }

    public static Vec3 hand(Entity holder)
    {
        return holder.position().add(0, HAND, 0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_HOLDER, -1);
        builder.define(DATA_LENGTH, 4F);
    }

    public int holderId()
    {
        return entityData.get(DATA_HOLDER);
    }

    /** How long it is now, shortened over its first ticks. */
    public double length(float partialTicks)
    {
        float reeled = Math.min(1, (tickCount + partialTicks) / REEL_TICKS);
        return entityData.get(DATA_LENGTH) * (1 - REELS * reeled);
    }

    /**
     * Lets go of every chain the player has held a moment, on the side asking. @return whether they held one
     */
    public static boolean letGo(Player player)
    {
        boolean held = false;
        for (var chain : player.level().getEntitiesOfClass(SwingChain.class, player.getBoundingBox().inflate(PendulumSwingLitany.REACH + 4),
                chain -> chain.holderId() == player.getId() && !chain.letGo && chain.tickCount >= HOLDS_FIRM))
        {
            held = true;
            chain.release();
        }
        return held;
    }

    private void release()
    {
        letGo = true;
        if (level() instanceof ServerLevel level)
        {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 0.8F, 1.2F);
            discard();
        }
    }

    @Override
    public void tick()
    {
        super.tick();
        if (!(level() instanceof ServerLevel level))
            return;
        var holder = level.getEntity(holderId()) instanceof Player player ? player : null;
        if (act == null || holder == null || !holder.isAlive() || holder.isRemoved() || tickCount > LASTS)
        {
            release();
            return;
        }
        holder.fallDistance = 0;
        var here = holder.position();
        var out = here.subtract(position()).multiply(1, 0, 1);
        double length = length(0);
        // Under it once the holder has crossed to the other side of it, or soon if it hung straight over them
        if (!passed && (start.lengthSqr() < 1 ? tickCount > REEL_TICKS * 2 : out.dot(start) < 0))
            passed = true;
        if (out.length() < BOTTOM && here.y < getY())
            strike(level, holder, here.subtract(last));
        if (tickCount > REEL_TICKS && passed && (out.length() > length * LETS_GO || holder.onGround()))
            release();
        last = here;
    }

    private void strike(ServerLevel level, Player holder, Vec3 moving)
    {
        var reach = new AABB(holder.position(), holder.position()).inflate(STRIKE_REACH, 1, STRIKE_REACH).expandTowards(0, holder.getBbHeight(), 0);
        for (var foe : level.getEntitiesOfClass(LivingEntity.class, reach, entity -> entity != holder && act.foe(entity) && !struck.contains(entity)))
        {
            struck.add(foe);
            if (!act.lands(foe, holder, DAMAGE))
                continue;
            if (!RuneAct.boss(foe))
                act.push(foe, moving, THROW);
            level.playSound(null, foe.getX(), foe.getY(), foe.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.5F, 1.3F);
        }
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
