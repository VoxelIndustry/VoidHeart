package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The Almoner, who promised riches. A purse hangs from its right hand, and its one move is the fling: it raises its left hand at its target and flings a
 * handful of gold coins out of its purse over the floor round them, one where they stand. Each lies glinting a few seconds, then opens a mouth of teeth and
 * snaps shut on whoever stands on it. The handful grows and scatters wider as its pattern does.
 */
public class Almoner extends Pilgrim
{
    public static final byte FLING = 1;

    /** How long its hand stays raised once the coins are flung. */
    private static final int AFTER = 10;

    private final List<BitingCoin> coins = new ArrayList<>();

    public Almoner(EntityType<? extends Almoner> type, Level level)
    {
        super(type, level);
    }

    @Override
    public ShoresPilgrim kind()
    {
        return ShoresPilgrim.ALMONER;
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.PILGRIM;
    }

    /** The coins it has flung that are still flying or lying. */
    public List<BitingCoin> coins()
    {
        coins.removeIf(BitingCoin::isRemoved);
        return coins;
    }

    @Override
    protected byte chooseMove(ServerLevel level, int step, LivingEntity target)
    {
        return FLING;
    }

    @Override
    protected boolean tickMove(ServerLevel level, byte move, int ticks, @Nullable LivingEntity target)
    {
        if (ticks == TELEGRAPH && target != null && target.isAlive())
            fling(level, target.getX(), target.getZ(), PilgrimRunes.step(broken()));
        return ticks >= TELEGRAPH + AFTER;
    }

    /** Flings a handful of coins over its hall's floor round a place, the first onto it. */
    public void fling(ServerLevel level, double x, double z, int step)
    {
        var citadel = citadel();
        if (citadel == null)
            return;
        var purse = purse();
        int order = 0;
        for (double[] offset : AlmonerPattern.scatter(random.nextLong(), step))
        {
            var floor = floorUnder(level, citadel, x + offset[0], z + offset[1]);
            if (floor == null)
                continue;
            var lands = new Vec3(x + offset[0], floor.getY() + lift(level, floor), z + offset[1]);
            coins.add(BitingCoin.fling(level, this, lands, purse, AlmonerPattern.flight(order++)));
        }
        if (order > 0)
            level.playSound(null, purse.x, purse.y, purse.z, VoidHeartSounds.ALMONER_FLING, SoundSource.HOSTILE, 1.5F, 0.9F + random.nextFloat() * 0.2F);
    }

    /** How far over its floor's top a coin lies: on blood pooled there, not in it. */
    private static double lift(ServerLevel level, BlockPos floor)
    {
        var shape = level.getBlockState(floor).getShape(level, floor);
        return shape.isEmpty() ? 0 : shape.max(Direction.Axis.Y);
    }

    /** Where its purse hangs from its right hand. */
    public Vec3 purse()
    {
        float radians = getYRot() * Mth.DEG_TO_RAD;
        double aheadX = -Mth.sin(radians), aheadZ = Mth.cos(radians);
        // Its right, a quarter turn from ahead
        double rightX = -aheadZ, rightZ = aheadX;
        return new Vec3(getX() + aheadX * AlmonerPattern.PURSE_AHEAD + rightX * AlmonerPattern.PURSE_RIGHT, getY() + AlmonerPattern.PURSE_UP,
                getZ() + aheadZ * AlmonerPattern.PURSE_AHEAD + rightZ * AlmonerPattern.PURSE_RIGHT);
    }

    /** As the fight lays itself out or it falls, its coins are gone. */
    @Override
    protected void clearMoves(ServerLevel level)
    {
        for (var coin : coins)
            coin.discard();
        coins.clear();
    }
}
