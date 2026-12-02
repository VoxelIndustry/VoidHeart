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
 * Sends gorgers out of a breach's tear while it has room for more, one every {@link InvasionBalance#GORGER_SPAWN_TICKS}, dropping out of its foot onto the
 * ground in front of it.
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
        if (Gorger.countFrom(level, core.getBlockPos()) >= BreachGrowth.gorgerCap(breach.ribs()))
            return;
        sendOut(level, breach);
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
        gorger.bindTo(core, breach.node());
        gorger.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(x, y, z)), EntitySpawnReason.EVENT, null);
        level.addFreshEntity(gorger);

        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, InvasionContent.BREACH_FLESH.defaultBlockState()), x, y + 0.3, z, 16, 0.3, 0.2, 0.3, 0.1);
        level.playSound(null, core, SoundEvents.SLIME_SQUISH, SoundSource.HOSTILE, 1.2F, 0.5F);
        return gorger;
    }
}
