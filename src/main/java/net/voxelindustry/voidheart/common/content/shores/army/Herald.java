package net.voxelindustry.voidheart.common.content.shores.army;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.shores.hold.BorderHolds;
import net.voxelindustry.voidheart.common.content.shores.mark.BellTolls;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.world.shores.BellFrame;
import net.voxelindustry.voidheart.common.world.shores.BellToll;
import net.voxelindustry.voidheart.common.world.shores.ShoresLanding;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * A muster's lookout, posted on its camp's seaward wall with a long horn slung on its back. Once it sees someone, it raises the horn and, if nobody kills it
 * first, sounds it, and its muster sends its next wave to where they stood ({@link MusterWaves#call}), sooner than for its throne's sight and inside the camp
 * too. A Precentor's bell tolled near it turns it to the bell a while, watching only round the bell's way ({@link BellTolls}). It never fights, and goes
 * down to a few blows. One keeping a border hold holds its horn up longer, the toll's demand: whoever pays at the hold's box meanwhile stays it, and the
 * dominion it calls is the one they stood in ({@link BorderHolds}).
 */
public class Herald extends ArmyMob
{
    private static final EntityDataAccessor<Boolean> DATA_CALLING = SynchedEntityData.defineId(Herald.class, EntityDataSerializers.BOOLEAN);

    private static final int    EXPERIENCE = 10;
    private static final double HEALTH     = 16;
    private static final double DAMAGE     = 1;
    private static final double SPEED      = 0.24;

    /** How far it sees, how often it looks, how long it takes to raise its horn and sound it, and how long it holds it up after. */
    private static final double SIGHT      = 40;
    private static final int    LOOK_EVERY = 5;
    public static final int     WIND       = 40;
    /** How long one keeping a border hold holds its horn up before it sounds it, long enough to reach the toll box. */
    public static final int     TOLL_WIND  = 10 * 20;
    private static final int    HOLD       = 30;
    /** How long it waits after sounding its horn before it watches again. */
    public static final int     CALL_EVERY = 30 * 20;
    private static final float  CALL_VOLUME = 8;
    private static final float  WIND_VOLUME = 1.5F;

    private int            dominion = -1;
    private @Nullable UUID heard;
    private @Nullable Vec3 seenAt;
    /** Ticks left before it sounds its horn, 0 when it isn't raising it. */
    private int            winding;
    private long           lastCall = Long.MIN_VALUE / 2;

    public Herald(EntityType<? extends Herald> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, DAMAGE, SPEED);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_CALLING, false);
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(0, new FloatGoal(this));
        addArmyGoals(1, 4);
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, (float) SIGHT));
    }

    /** It never fights, so it takes nobody for its target, not even whoever strikes it, and keeps to its post. */
    @Override
    public void setTarget(@Nullable LivingEntity target)
    {
        super.setTarget(null);
    }

    /** Posts it as the herald of a dominion's muster. */
    public void serve(int dominion)
    {
        this.dominion = dominion;
    }

    /** Whether its horn is raised, sounding or about to. */
    public boolean isCalling()
    {
        return entityData.get(DATA_CALLING);
    }

    public int winding()
    {
        return winding;
    }

    private int dominion()
    {
        return dominion >= 0 ? dominion : ShoresTerrain.dominionNear(getBlockX());
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        long now = level.getGameTime();
        // A bell tolled near it holds its eyes a while, turned to it
        var bell = BellTolls.lure(this, now);
        if (bell != null && winding == 0)
            getLookControl().setLookAt(bell.getX() + 0.5, bell.getY() - BellFrame.BELL + 1, bell.getZ() + 0.5);
        if (winding > 0)
        {
            var player = heard == null ? null : level.getPlayerByUUID(heard);
            // A toll paid stays a hold's horn
            if (player != null && hold() >= 0 && BorderHolds.passes(level, player, hold()))
            {
                winding = 0;
                heard = null;
                seenAt = null;
                entityData.set(DATA_CALLING, false);
                return;
            }
            if (player != null)
            {
                getLookControl().setLookAt(player);
                // While a bell holds its eyes it keeps track of them only round the bell's way, as it saw them there
                if (distanceToSqr(player) < SIGHT * SIGHT && hasLineOfSight(player) && seenThroughHaze(this, player)
                    && (bell == null || BellToll.watches(getX(), getZ(), bell.getX() + 0.5, bell.getZ() + 0.5, player.getX(), player.getZ())))
                    seenAt = player.position();
            }
            if (--winding == 0)
                sound(level, player, now);
            return;
        }
        if (isCalling() && now - lastCall > HOLD)
            entityData.set(DATA_CALLING, false);
        if (level.dimension() != VoidShores.WORLD_KEY || now - lastCall < CALL_EVERY || tickCount % LOOK_EVERY != 0)
            return;
        var seen = nearestSeen(level, bell);
        if (seen != null)
            raise(level, seen);
    }

    /** The nearest player in survival or adventure it can see, if any, only round a bell's way while one holds its eyes. */
    private @Nullable Player nearestSeen(ServerLevel level, @Nullable BlockPos bell)
    {
        Player nearest = null;
        double best = SIGHT * SIGHT;
        for (var player : level.players())
        {
            if (player.isSpectator() || player.isCreative())
                continue;
            if (hold() >= 0 && BorderHolds.passes(level, player, hold()))
                continue;
            if (bell != null && !BellToll.watches(getX(), getZ(), bell.getX() + 0.5, bell.getZ() + 0.5, player.getX(), player.getZ()))
                continue;
            double distance = distanceToSqr(player);
            if (distance < best && hasLineOfSight(player) && seenThroughHaze(this, player))
            {
                best = distance;
                nearest = player;
            }
        }
        return nearest;
    }

    /** Raises its horn toward someone it saw, to sound it once {@link #WIND} has passed. */
    public void raise(ServerLevel level, Player player)
    {
        heard = player.getUUID();
        seenAt = player.position();
        winding = hold() >= 0 ? TOLL_WIND : WIND;
        entityData.set(DATA_CALLING, true);
        level.playSound(null, getX(), getEyeY(), getZ(), VoidHeartSounds.HERALD_WIND, SoundSource.HOSTILE, WIND_VOLUME, 1);
    }

    /** Sounds its horn and calls its muster's wave to where it last saw them. */
    private void sound(ServerLevel level, @Nullable Player player, long now)
    {
        lastCall = now;
        level.playSound(null, getX(), getEyeY(), getZ(), VoidHeartSounds.HERALD_CALL, SoundSource.HOSTILE, CALL_VOLUME, 1);
        if (player != null && player.isAlive() && !player.isSpectator() && seenAt != null)
        {
            if (hold() >= 0)
                BorderHolds.refuse(level, player, hold());
            MusterWaves.call(level, calling(seenAt), seenAt, now);
        }
        heard = null;
        seenAt = null;
    }

    /** The dominion whose wave it calls to where someone stood: its own, or for a hold's, the side of the border they stood on that has an army. */
    private int calling(Vec3 at)
    {
        int border = hold();
        if (border < 0)
            return dominion();
        int there = VoidShores.dominionAt((int) Math.floor(at.x));
        return (there == border - 1 || there == border) && there != ShoresLanding.SEALED ? there : dominion();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putInt("dominion", dominion);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        dominion = input.getIntOr("dominion", -1);
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.HERALD;
    }
}
