package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * A coin the Almoner's Purse drops from a foe its carrier slew ({@link AlmonersPurse}): it hops from where the foe fell to the floor under it and lies
 * there glinting until a foe steps on it, then opens quickly and snaps shut on it, the bite its carrier's; left lying long enough it springs on its own, on
 * nothing. It bites only foes ({@link AlmonersPurse#foe}), never players. Its timings are {@link PurseCoins}'; it is drawn as the Almoner's coins are.
 */
public class PurseCoin extends BitingCoin
{
    private @Nullable UUID carrier;
    private boolean        springsOnLanding;

    public PurseCoin(EntityType<? extends PurseCoin> type, Level level)
    {
        super(type, level);
    }

    /** Drops a coin from a slain foe to the floor under it, or none if no floor lies near enough under it or it fell in water. */
    public static @Nullable PurseCoin drop(ServerLevel level, ServerPlayer carrier, LivingEntity foe)
    {
        var lands = landing(level, foe);
        if (lands == null)
            return null;
        var coin = new PurseCoin(VoidHeartEntities.PURSE_COIN, level);
        coin.carrier = carrier.getUUID();
        coin.launch(level, lands, new Vec3(foe.getX(), foe.getY() + foe.getBbHeight() * 0.5, foe.getZ()), PurseCoins.HOP,
                PurseCoins.snapsAt(PurseCoins.HOP), PurseCoins.SPRING);
        return coin;
    }

    /** The top of the first floor under where a foe fell, a little to one side. */
    private static @Nullable Vec3 landing(ServerLevel level, LivingEntity foe)
    {
        var random = level.getRandom();
        double x = foe.getX() + (random.nextDouble() * 2 - 1) * PurseCoins.SCATTER;
        double z = foe.getZ() + (random.nextDouble() * 2 - 1) * PurseCoins.SCATTER;
        var cursor = BlockPos.containing(x, foe.getY() + 0.5, z).mutable();
        for (int down = 0; down <= PurseCoins.FALLS; down++, cursor.move(Direction.DOWN))
        {
            var state = level.getBlockState(cursor);
            if (!state.getFluidState().isEmpty())
                return null;
            var shape = state.getCollisionShape(level, cursor);
            if (!shape.isEmpty())
                return new Vec3(x, cursor.getY() + shape.max(Direction.Axis.Y), z);
        }
        return null;
    }

    /** Whether it still waits for a foe, flying or lying shut. */
    public boolean waiting()
    {
        return tickCount < snaps() - opens();
    }

    /** It springs now, on whatever stands on it, or as it lands if it hasn't yet. */
    public void springNow()
    {
        if (tickCount < flight())
            springsOnLanding = true;
        else
            spring(PurseCoins.SPRING);
    }

    /** It always stays until it has snapped and gone. */
    @Override
    protected boolean stays()
    {
        return true;
    }

    @Override
    protected void serverTick(ServerLevel level)
    {
        if (tickCount >= flight() && waiting() && (springsOnLanding || foeOn(level)))
            spring(PurseCoins.SPRING);
        super.serverTick(level);
    }

    private boolean foeOn(ServerLevel level)
    {
        double reach = reach();
        var box = new AABB(getX() - reach, getY() - AlmonerPattern.BITE_BELOW, getZ() - reach, getX() + reach, getY() + AlmonerPattern.BITE_ABOVE, getZ() + reach);
        return !level.getEntitiesOfClass(LivingEntity.class, box,
                living -> biteable(living) && AlmonerPattern.bites(getX(), getY(), getZ(), living.getX(), living.getY(), living.getZ(), reach)).isEmpty();
    }

    private @Nullable ServerPlayer carrier(ServerLevel level)
    {
        return carrier != null && level.getPlayerByUUID(carrier) instanceof ServerPlayer player && player.isAlive() ? player : null;
    }

    @Override
    protected SoundSource soundSource()
    {
        return SoundSource.PLAYERS;
    }

    @Override
    protected double reach()
    {
        return PurseCoins.REACH;
    }

    @Override
    protected float biteDamage()
    {
        return PurseCoins.BITE;
    }

    /** Its bite is its carrier's, as their blow would be. */
    @Override
    protected DamageSource biteSource(ServerLevel level)
    {
        var player = carrier(level);
        return player != null ? level.damageSources().playerAttack(player) : level.damageSources().magic();
    }

    @Override
    protected @Nullable Entity biter()
    {
        return level() instanceof ServerLevel level ? carrier(level) : null;
    }

    @Override
    protected boolean biteable(LivingEntity living)
    {
        return living.isAlive() && AlmonersPurse.foe(living);
    }
}
