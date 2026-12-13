package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * Blows on a breach's ribs. They can't be mined: each blow harms the rib it lands on by the striker's weapon, and the breach answers it, its gorgers
 * turning on the striker, its cocoons hearing it and its pus clusters swelling. A rib harmed past its health breaks and falls, shedding bone.
 */
public final class BreachRibs
{
    // How far from a rib block a breach's core may stand, past the farthest a rib reaches
    private static final int SEARCH = 16;

    private BreachRibs()
    {
    }

    /**
     * The breach and rib a block belongs to.
     */
    public record Hit(Breach breach, int rib)
    {
    }

    /**
     * The breach rib this block is part of, among the ribs it grew, broken ones regrowing included, or null.
     */
    public static @Nullable Hit ribAt(ServerLevel level, BlockPos pos)
    {
        for (var breach : BreachState.get(level).all())
        {
            if (!breach.isFormed())
                continue;
            var core = breach.core();
            int dx = pos.getX() - core.getX(), dy = pos.getY() - core.getY(), dz = pos.getZ() - core.getZ();
            if (Math.abs(dx) > SEARCH || Math.abs(dz) > SEARCH || dy < -2 || dy > SEARCH + 4)
                continue;
            int grown = Math.min(InvasionBalance.RIBS, breach.ribs() + 1);
            // A block two ribs share goes to the one still standing, so a blow on it isn't spent on a fallen rib
            int fallen = -1;
            for (int rib = 0; rib < grown; rib++)
            {
                if (!BreachShapes.inRib(breach, rib, dx, dy, dz))
                    continue;
                if (!breach.siege().isBroken(rib))
                    return new Hit(breach, rib);
                if (fallen < 0)
                    fallen = rib;
            }
            if (fallen >= 0)
                return new Hit(breach, fallen);
        }
        return null;
    }

    /**
     * A player's blow on a rib block.
     */
    public static void strike(ServerLevel level, BlockPos pos, Player player)
    {
        if (player.isSpectator())
            return;
        var hit = ribAt(level, pos);
        if (hit == null)
            return;
        var breach = hit.breach();
        var siege = breach.siege();
        if (siege.isClosing())
            return;

        float damage = BreachClosing.blow(player.getAttributeValue(Attributes.ATTACK_DAMAGE), player.getAttackStrengthScale(0.5F));
        player.resetAttackStrengthTicker();
        siege.stir(level.getGameTime());
        BreachState.get(level).changed();

        var state = level.getBlockState(pos);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.3, 0.3, 0.3,
                0.1);
        level.playSound(null, pos, SoundType.BONE_BLOCK.getHitSound(), SoundSource.PLAYERS, 1.2F, 0.6F + level.getRandom().nextFloat() * 0.2F);
        level.playSound(null, pos, SoundEvents.WARDEN_HURT, SoundSource.HOSTILE, 0.5F, 0.4F + level.getRandom().nextFloat() * 0.2F);

        answer(level, breach, pos, player);
        if (hit.rib() < breach.ribs() && siege.harm(hit.rib(), damage))
            collapse(level, breach, hit.rib());
    }

    /**
     * A blast on a rib from afar, a Contravoid Cannon's beam: it harms the rib as a blow would, stirring the breach, but no creature turns on anyone.
     */
    public static void blast(ServerLevel level, Breach breach, int rib, float damage, BlockPos at)
    {
        var siege = breach.siege();
        if (siege.isClosing() || rib < 0 || rib >= breach.ribs() || siege.isBroken(rib))
            return;
        siege.stir(level.getGameTime());
        BreachState.get(level).changed();
        if (level.getGameTime() % 4 == 0)
        {
            var state = level.getBlockState(at);
            if (!state.isAir())
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 6, 0.3, 0.3, 0.3,
                        0.1);
            level.playSound(null, at, SoundType.BONE_BLOCK.getHitSound(), SoundSource.BLOCKS, 1.2F, 0.5F);
        }
        if (siege.harm(rib, damage))
            collapse(level, breach, rib);
    }

    /**
     * The breach answers a blow: its gorgers and lampreys turn on whoever struck, its cocoons hear it the louder the nearer, and its pus clusters near the blow swell.
     */
    private static void answer(ServerLevel level, Breach breach, BlockPos pos, Player player)
    {
        if (!player.isCreative())
        {
            for (var gorger : level.getEntitiesOfClass(Gorger.class, new AABB(pos).inflate(InvasionBalance.BLOW_GORGER_RANGE),
                    gorger -> gorger.home() != null && gorger.node() == breach.node() && gorger.getTarget() == null))
                gorger.setTarget(player);
            for (var lamprey : level.getEntitiesOfClass(Lamprey.class, new AABB(pos).inflate(InvasionBalance.BLOW_GORGER_RANGE),
                    lamprey -> lamprey.home() != null && lamprey.node() == breach.node() && lamprey.getTarget() == null && lamprey.canAttack(player)))
                lamprey.setTarget(player);
        }

        double range = InvasionBalance.BLOW_COCOON_RANGE;
        for (var cocoon : level.getEntitiesOfClass(BreachCocoon.class, new AABB(pos).inflate(range), cocoon -> cocoon.node() == breach.node()))
        {
            double near = 1 - Math.sqrt(cocoon.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(pos))) / range;
            if (near > 0)
                cocoon.hear((float) (InvasionBalance.COCOON_BLOW_NOISE * near), player);
        }

        var random = level.getRandom();
        int reach = InvasionBalance.BLOW_PUSTULE_RANGE;
        var cursor = new BlockPos.MutableBlockPos();
        for (int dx = -reach; dx <= reach; dx++)
        {
            for (int dy = -reach; dy <= reach; dy++)
            {
                for (int dz = -reach; dz <= reach; dz++)
                {
                    cursor.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
                    var state = level.getBlockState(cursor);
                    if (state.is(InvasionContent.BREACH_PUSTULE) && !BreachPustuleBlock.isRipe(state) && random.nextFloat() < InvasionBalance.BLOW_PUSTULE_SWELL)
                        level.setBlock(cursor, state.setValue(BreachPustuleBlock.STAGE, state.getValue(BreachPustuleBlock.STAGE) + 1), Block.UPDATE_ALL);
                }
            }
        }
    }

    /**
     * Breaks a rib: it falls, its bone shedding bones, and it stays down until the breach is left alone long enough to regrow it. Its mound of flesh stays,
     * but its tether, over water, gives way.
     */
    public static void collapse(ServerLevel level, Breach breach, int rib)
    {
        var siege = breach.siege();
        if (!siege.isBroken(rib))
        {
            siege.harm(rib, InvasionBalance.RIB_HEALTH);
            if (!siege.isBroken(rib))
                return;
        }
        siege.stir(level.getGameTime());
        // The regrowing count belongs to the lowest broken rib, which may now be this one: start it over, as relaying a block that stands does nothing
        siege.setRegrowBlocks(0);
        BreachState.get(level).changed();

        var core = breach.core();
        var random = level.getRandom();
        int shown = 0;
        for (var block : BreachShapes.rib(breach, rib))
        {
            if (block.part() == RibPlan.Part.MOUND)
                continue;
            var at = core.offset(block.dx(), block.dy(), block.dz());
            if (!level.isLoaded(at))
                continue;
            var state = level.getBlockState(at);
            if (!state.is(InvasionContent.RIB_BONE) && !state.is(InvasionContent.RIB_SINEW))
                continue;
            // Neighbouring ribs can cross near their tips: a block another standing rib holds stays with it
            if (heldByOther(breach, rib, block))
                continue;
            level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            if (state.is(InvasionContent.RIB_BONE) && random.nextFloat() < InvasionBalance.RIB_BONE_DROP)
                Block.popResource(level, at, new ItemStack(Items.BONE));
            if (shown++ % 3 == 0)
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 6, 0.3, 0.3,
                        0.3, 0.05);
        }
        // Its tether gives way under it, back to the water it stood in
        BreachTethers.dropRib(level, breach, rib);
        level.playSound(null, core, SoundType.BONE_BLOCK.getBreakSound(), SoundSource.HOSTILE, 3F, 0.5F);
        level.playSound(null, core, SoundEvents.WARDEN_DEATH, SoundSource.HOSTILE, 2F, 0.6F);
        if (BreachClosing.allDown(breach.ribs(), siege.brokenMask()))
            BreachWarnings.tellNear(level, core, BreachWarnings.BARED_KEY);
    }

    private static boolean heldByOther(Breach breach, int fallen, RibPlan.Block block)
    {
        for (int other = 0; other < breach.ribs(); other++)
        {
            if (other != fallen && !breach.siege().isBroken(other) && BreachShapes.inRib(breach, other, block.dx(), block.dy(), block.dz()))
                return true;
        }
        return false;
    }
}
