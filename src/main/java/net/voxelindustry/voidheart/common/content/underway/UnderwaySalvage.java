package net.voxelindustry.voidheart.common.content.underway;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.underway.UnderwayBalance;
import net.voxelindustry.voidheart.common.world.underway.UnderwayFort;
import net.voxelindustry.voidheart.common.world.underway.UnderwayPlans;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Stripping a wrecked unit's housing for the rubrum left in it, by hand. Only once its section is secured, since a fitter may still need the
 * wreck before then, and only once. Walking machines leave nothing to strip: they fall apart where they stand.
 */
public final class UnderwaySalvage
{
    private UnderwaySalvage()
    {
    }

    /** @return whether the prop is a housing a mounted unit stands in */
    public static boolean isHousing(UnderwayProp prop)
    {
        return switch (prop)
        {
            case TURRET_CUPOLA, TURRET_WELL, SENTINEL_EYE, TRIPWIRE_EMITTER, SEARCHLIGHT -> true;
            default -> false;
        };
    }

    public static InteractionResult strip(ServerLevel level, BlockPos pos, Player player)
    {
        var security = UnderwaySecurity.of(level);
        var key = UnderwaySecurity.Key.at(pos);
        if (security == null || key == null)
            return InteractionResult.PASS;
        int unit = unitAt(UnderwayPlans.fort(level.getSeed(), key.district()), pos);
        // A housing whose unit still stands, or that was never part of the fort's plan, has nothing to give
        if (unit < 0 || !security.isDestroyed(key, unit))
            return InteractionResult.PASS;
        if (security.isStripped(key, unit))
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".underway_salvage.stripped"));
            return InteractionResult.SUCCESS;
        }
        if (!security.strip(level, key, unit))
        {
            level.playSound(null, pos, SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 0.8F, 0.7F);
            player.sendOverlayMessage(Component.translatable(MODID + ".underway_salvage.guarded"));
            return InteractionResult.SUCCESS;
        }
        int shards = UnderwayBalance.SALVAGE_SHARDS_MIN + level.getRandom().nextInt(UnderwayBalance.SALVAGE_SHARDS_MAX - UnderwayBalance.SALVAGE_SHARDS_MIN + 1);
        Block.popResource(level, pos, new ItemStack(VoidHeartItems.RUBRUM_SHARD, shards));
        level.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.8F, 0.8F);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.BLOCKS, 0.8F, 0.6F);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12, 0.25, 0.25, 0.25, 0.2);
        return InteractionResult.SUCCESS;
    }

    /** @return the place in the fort's list of the mounted unit standing in that block, or -1 */
    static int unitAt(UnderwayFort fort, BlockPos pos)
    {
        var frame = fort.frame();
        var units = fort.units();
        for (int index = 0; index < units.size(); index++)
        {
            var unit = units.get(index);
            if (unit.kind().isMounted() && unit.y() == pos.getY() && frame.x(unit.along(), unit.across()) == pos.getX()
                && frame.z(unit.along(), unit.across()) == pos.getZ())
                return index;
        }
        return -1;
    }
}
