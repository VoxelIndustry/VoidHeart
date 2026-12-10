package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import org.jspecify.annotations.Nullable;

/**
 * The Weeper, whose gift was black blood. It weeps onto places it marks round whoever it fights, where the blood falls and pools.
 */
public class Weeper extends Pilgrim
{
    public static final byte WEEP = 1;

    /** How many places it weeps onto, and how many more for each step its pattern has grown. */
    public static final int    TEARS          = 3;
    public static final int    TEARS_PER_STEP = 2;
    /** How far from whoever it fights the other places fall, at most. */
    public static final double  SPREAD        = 4.5;
    /** How long its hand stays raised once the tears are marked. */
    private static final int    AFTER         = 12;

    public Weeper(EntityType<? extends Weeper> type, Level level)
    {
        super(type, level);
    }

    @Override
    public ShoresPilgrim kind()
    {
        return ShoresPilgrim.WEEPER;
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.PILGRIM;
    }

    @Override
    protected byte chooseMove(ServerLevel level, int step, LivingEntity target)
    {
        return WEEP;
    }

    @Override
    protected boolean tickMove(ServerLevel level, byte move, int ticks, @Nullable LivingEntity target)
    {
        if (ticks == TELEGRAPH)
            weep(level, target);
        return ticks >= TELEGRAPH + AFTER;
    }

    /** Marks a place under whoever it fights and others round them and the rest in its hall, where its tears will fall. */
    private void weep(ServerLevel level, @Nullable LivingEntity target)
    {
        var citadel = citadel();
        if (citadel == null)
            return;
        var fighters = fightersIn(level, citadel, false);
        if (target == null && fighters.isEmpty())
            return;
        int count = TEARS + TEARS_PER_STEP * PilgrimRunes.step(broken());
        int laid = 0;
        if (target != null)
        {
            var under = floorUnder(level, citadel, target.getX(), target.getZ());
            if (under != null)
            {
                WeeperTear.mark(level, this, under);
                laid++;
            }
        }
        for (int tries = 0; laid < count && tries < count * 6; tries++)
        {
            LivingEntity near = fighters.isEmpty() ? target : fighters.get(random.nextInt(fighters.size()));
            if (near == null)
                break;
            double angle = random.nextDouble() * Math.PI * 2;
            double reach = 1.5 + random.nextDouble() * (SPREAD - 1.5);
            var spot = floorUnder(level, citadel, near.getX() + Math.cos(angle) * reach, near.getZ() + Math.sin(angle) * reach);
            if (spot == null || !level.getEntitiesOfClass(WeeperTear.class, new AABB(spot).inflate(WeeperTear.RADIUS)).isEmpty())
                continue;
            WeeperTear.mark(level, this, spot);
            laid++;
        }
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.WEEPER_WEEP, net.minecraft.sounds.SoundSource.HOSTILE, 3, 1);
    }

    @Override
    protected void clearMoves(ServerLevel level)
    {
        var citadel = citadel();
        if (citadel == null)
            return;
        int[] hall = citadel.hall();
        var box = new AABB(hall[0], hall[1] - 1, hall[2], hall[3] + 1, hall[4] + 1, hall[5] + 1);
        level.getEntitiesOfClass(WeeperTear.class, box).forEach(WeeperTear::discard);
    }
}
