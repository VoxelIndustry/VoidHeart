package net.voxelindustry.voidheart.common.invasion.worm;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.invasion.BreachPustuleBlock;
import net.voxelindustry.voidheart.common.invasion.FleshBlocks;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;

/**
 * A burst of the worm's blood: a fan of it out of the struck segment toward whoever struck ({@link BloodSpray}). Whatever it covers that lives and is
 * not of the void withers, and the natural ground it lands on is laid lifeless as the harvest leaves it, plants and leaves eaten away. Like the
 * harvest it never touches water, a block entity, the unbreakable, the breach's own work or a warded column.
 */
public final class WormBlood
{
    // A dark, poisoned red
    private static final DustParticleOptions BLOOD = new DustParticleOptions(0x3D0A12, 2.2F);
    private static final int SCAN_UP   = 3;
    private static final int SCAN_DOWN = 10;

    private WormBlood()
    {
    }

    public static void spray(ServerLevel level, Jormungandr worm, Vec3 from, Vec3 toward)
    {
        float yaw = (float) Math.toDegrees(Math.atan2(-(toward.x - from.x), toward.z - from.z));
        level.playSound(null, from.x, from.y, from.z, SoundEvents.HONEY_BLOCK_BREAK, SoundSource.HOSTILE, 2.5F, 0.4F);
        level.playSound(null, from.x, from.y, from.z, SoundEvents.GENERIC_SPLASH, SoundSource.HOSTILE, 1.2F, 0.5F);
        var flesh = new BlockParticleOption(ParticleTypes.BLOCK, InvasionContent.BREACH_FLESH.defaultBlockState());
        for (int i = 0; i < 40; i++)
        {
            double along = JormungandrBalance.SPRAY_REACH * level.getRandom().nextDouble();
            double angle = Math.toRadians(yaw + (level.getRandom().nextDouble() - 0.5) * JormungandrBalance.SPRAY_FAN);
            double x = from.x - Math.sin(angle) * along, z = from.z + Math.cos(angle) * along;
            double y = from.y + 1.2 - along * 0.35;
            level.sendParticles(BLOOD, x, y, z, 2, 0.2, 0.2, 0.2, 0);
            if (i % 4 == 0)
                level.sendParticles(flesh, x, y, z, 2, 0.1, 0.1, 0.1, 0.05);
        }

        var reach = new AABB(from, from).inflate(JormungandrBalance.SPRAY_REACH, JormungandrBalance.SPRAY_REACH / 2, JormungandrBalance.SPRAY_REACH);
        for (var living : level.getEntitiesOfClass(LivingEntity.class, reach, WormBlood::withers))
        {
            var at = living.position().subtract(from);
            if (BloodSpray.covers(at.x, at.y, at.z, yaw))
                living.addEffect(new MobEffectInstance(MobEffects.WITHER, JormungandrBalance.SPRAY_WITHER_TICKS, JormungandrBalance.SPRAY_WITHER_LEVEL), worm);
        }

        int bx = Mth.floor(from.x), by = Mth.floor(from.y), bz = Mth.floor(from.z);
        for (var landing : BloodSpray.landings(yaw, level.getRandom().nextLong()))
            land(level, bx + landing[0], by, bz + landing[1]);
    }

    private static boolean withers(LivingEntity living)
    {
        if (!living.isAlive() || BreachPustuleBlock.ofTheVoid(living) || living instanceof Jormungandr)
            return false;
        return !(living instanceof Player player) || !player.isCreative() && !player.isSpectator();
    }

    /** Lays one column it lands on lifeless: what grows on it eaten, the ground under it harvested. */
    private static void land(ServerLevel level, int x, int y, int z)
    {
        var cursor = new BlockPos.MutableBlockPos(x, y + SCAN_UP, z);
        if (!level.isLoaded(cursor) || FleshBlocks.warded(level, x, y, z))
            return;
        for (int dy = SCAN_UP; dy >= -SCAN_DOWN; dy--)
        {
            cursor.setY(y + dy);
            var state = level.getBlockState(cursor);
            if (state.isAir())
                continue;
            if (!state.getFluidState().isEmpty() || state.hasBlockEntity() || state.getDestroySpeed(level, cursor) < 0 || InvasionContent.isWork(state))
                return;
            if (eaten(state))
            {
                level.setBlock(cursor, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                continue;
            }
            if (natural(state))
                level.setBlock(cursor, InvasionContent.HARVESTED_GROUND.defaultBlockState(), Block.UPDATE_ALL);
            return;
        }
    }

    /** What grows on the ground and is eaten away. */
    static boolean eaten(BlockState state)
    {
        return state.is(BlockTags.LEAVES) || state.is(BlockTags.FLOWERS) || state.is(BlockTags.SAPLINGS) || state.is(BlockTags.CROPS)
               || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS) || state.is(Blocks.FERN) || state.is(Blocks.LARGE_FERN)
               || state.is(Blocks.DEAD_BUSH) || state.is(Blocks.SWEET_BERRY_BUSH) || state.is(Blocks.SNOW) || state.is(Blocks.VINE)
               || state.is(Blocks.MOSS_CARPET) || state.is(Blocks.BROWN_MUSHROOM) || state.is(Blocks.RED_MUSHROOM)
               || state.canBeReplaced() && state.getFluidState().isEmpty() && !state.is(BlockTags.FIRE);
    }

    /** The world's own ground, which it lays lifeless. */
    static boolean natural(BlockState state)
    {
        return state.is(BlockTags.SUBSTRATE_OVERWORLD) || state.is(BlockTags.SAND) || state.is(Blocks.GRAVEL) || state.is(BlockTags.BASE_STONE_OVERWORLD)
               || state.is(Blocks.CLAY) || state.is(Blocks.SNOW_BLOCK) || state.is(BlockTags.TERRACOTTA) || state.is(Blocks.MOSS_BLOCK);
    }
}
