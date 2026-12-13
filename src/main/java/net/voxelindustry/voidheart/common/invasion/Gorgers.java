package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

/**
 * Sends feeders out of a breach while it has room for more, one every {@link InvasionBalance#GORGER_SPAWN_TICKS}: gorgers dropping out of its tear's
 * foot onto the ground in front of it, and over water lampreys welling up out of its throat, the two sharing its places by {@link FeederSplit}.
 */
public final class Gorgers
{
    // How far in front of the tear's face one lands
    private static final double LANDING = 1.5;

    private Gorgers()
    {
    }

    static void tick(ServerLevel level, BreachCoreTile core, Breach breach)
    {
        if (Math.floorMod(level.getGameTime() + breach.node(), InvasionBalance.GORGER_SPAWN_TICKS) != 0)
            return;
        if (level.getDifficulty() == Difficulty.PEACEFUL || !level.isSpawningMonsters())
            return;
        // Its places are shared between gorgers for the land and lampreys for the sea, by how much of its land lies under water; with no water under its
        // throat for lampreys to come out into, as on dry ground by the coast, every place is the gorgers'
        int cap = BreachGrowth.gorgerCap(breach.ribs());
        var split = hasThroat(level, breach) ? FeederSplit.of(cap, breach.wetShare()) : FeederSplit.of(cap, 0);
        int gorgers = Gorger.countFrom(level, core.getBlockPos()), lampreys = Lamprey.countFrom(level, core.getBlockPos());
        // Never more out than its places, as after a refit shares them anew between the kinds already out
        if (gorgers + lampreys >= cap)
            return;
        if (gorgers < split.gorgers())
            sendOut(level, breach);
        else if (lampreys < split.lampreys())
            sendOutLamprey(level, breach);
    }

    /**
     * Whether water lies under a breach's throat for its lampreys to come and go by.
     */
    public static boolean hasThroat(ServerLevel level, Breach breach)
    {
        var middle = BreachThroat.middle(breach.yaw());
        var under = breach.core().offset(middle[0], -3, middle[1]);
        return level.isLoaded(under) && BreachTethers.isWater(level.getBlockState(under));
    }

    /**
     * One lamprey out of the breach's throat now, whatever the cap, for review: into the water under it, opening it again if raft closed over it.
     *
     * @return it, or null where no water lies under the throat
     */
    public static @Nullable Lamprey sendOutLamprey(ServerLevel level, Breach breach)
    {
        var core = breach.core();
        var middle = BreachThroat.middle(breach.yaw());
        var throat = core.offset(middle[0], -1, middle[1]);
        var under = throat.below(2);
        if (!level.isLoaded(under) || !BreachTethers.isWater(level.getBlockState(under)))
            return null;
        // A raft laid over the throat before breaches kept it open gives way to the water
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++)
                if (BreachThroat.holds(breach.yaw(), middle[0] + dx, middle[1] + dz))
                {
                    var top = throat.offset(dx, 0, dz);
                    if (level.getBlockState(top).is(InvasionContent.BREACH_BLOAT) && BreachTethers.isWater(level.getBlockState(top.below())))
                        level.setBlock(top, net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL);
                }
        var lamprey = InvasionContent.LAMPREY.create(level, EntitySpawnReason.EVENT);
        if (lamprey == null)
            return null;
        double x = under.getX() + 0.5, y = under.getY() + 0.1, z = under.getZ() + 0.5;
        lamprey.snapTo(x, y, z, level.getRandom().nextFloat() * 360, 0);
        lamprey.bindTo(breach);
        lamprey.finalizeSpawn(level, level.getCurrentDifficultyAt(under), EntitySpawnReason.EVENT, null);
        level.addFreshEntity(lamprey);

        level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, x, throat.getY() + 0.5, z, 30, 0.6, 0.3, 0.6, 0.1);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, InvasionContent.BREACH_FLESH.defaultBlockState()), x, y + 0.5, z, 16, 0.3, 0.3, 0.3, 0.1);
        level.playSound(null, throat, SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_INSIDE, SoundSource.HOSTILE, 1.4F, 0.6F);
        return lamprey;
    }

    /**
     * One gorger out of the tear now, whatever the cap, for review.
     */
    public static @Nullable Gorger sendOut(ServerLevel level, Breach breach)
    {
        var gorger = InvasionContent.GORGER.create(level, EntitySpawnReason.EVENT);
        if (gorger == null)
            return null;
        var core = breach.core();
        double angle = Math.toRadians(breach.yaw());
        int side = level.getRandom().nextBoolean() ? 1 : -1;
        double x = core.getX() + 0.5 - Math.sin(angle) * LANDING * side;
        double z = core.getZ() + 0.5 + Math.cos(angle) * LANDING * side;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
        gorger.snapTo(x, y, z, level.getRandom().nextFloat() * 360, 0);
        gorger.bindTo(breach);
        gorger.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(x, y, z)), EntitySpawnReason.EVENT, null);
        level.addFreshEntity(gorger);

        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, InvasionContent.BREACH_FLESH.defaultBlockState()), x, y + 0.3, z, 16, 0.3, 0.2, 0.3, 0.1);
        level.playSound(null, core, SoundEvents.SLIME_SQUISH, SoundSource.HOSTILE, 1.2F, 0.5F);
        return gorger;
    }
}
