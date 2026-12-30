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

import java.util.ArrayList;
import java.util.List;

/**
 * Blows on a breach's ribs. They can't be mined: each blow harms the rib it lands on by the striker's weapon, and the breach answers it, its gorgers
 * turning on the striker, its cocoons hearing it and its pus clusters swelling. A rib harmed past its health breaks and falls, shedding bone. One that
 * only partly stands, still rising or regrowing when the breach was struck, takes blows too, fewer the less of it stands.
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
     * The breach rib this block is part of, among the ribs it grew, broken ones and the one rising included, or null.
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
            int grown = mayStand(breach);
            // A block two ribs share goes to the one that stands whole, then to the one rising, so a blow on it isn't spent on a fallen rib
            int partial = -1;
            for (int rib = 0; rib < grown; rib++)
            {
                if (!BreachShapes.inRib(breach, rib, dx, dy, dz))
                    continue;
                if (isWhole(breach, rib))
                    return new Hit(breach, rib);
                if (partial < 0 || rib == breach.ribs() && breach.ribBlocks() > 0)
                    partial = rib;
            }
            if (partial >= 0)
                return new Hit(breach, partial);
        }
        return null;
    }

    /**
     * How many ribs may stand, whole or in part: those grown, and the next one rising while it may grow another. Once it has grown all it may, what
     * stands where the next would rise is its spire's.
     */
    static int mayStand(Breach breach)
    {
        return breach.ribs() < breach.siege().maxRibs() ? breach.ribs() + 1 : breach.ribs();
    }

    /**
     * Whether a rib has grown and isn't broken. What stands of any other is one rising or regrowing.
     */
    private static boolean isWhole(Breach breach, int rib)
    {
        return rib < breach.ribs() && !breach.siege().isBroken(rib);
    }

    /**
     * Whether a rib stands, whole or in part, so blows can bring it down.
     */
    static boolean stands(ServerLevel level, Breach breach, int rib)
    {
        return isWhole(breach, rib) || !standing(level, breach, rib).isEmpty();
    }

    /**
     * The blocks of a rib standing over its mound, without those another rib holds: neighbouring ribs can cross near their tips.
     */
    private static List<BlockPos> standing(ServerLevel level, Breach breach, int rib)
    {
        var standing = new ArrayList<BlockPos>();
        for (var block : BreachShapes.rib(breach, rib))
        {
            if (block.part() == RibPlan.Part.MOUND)
                continue;
            var at = breach.core().offset(block.dx(), block.dy(), block.dz());
            if (!level.isLoaded(at))
                continue;
            var state = level.getBlockState(at);
            if ((state.is(InvasionContent.RIB_BONE) || state.is(InvasionContent.RIB_SINEW)) && !heldByOther(breach, rib, block))
                standing.add(at);
        }
        return standing;
    }

    /**
     * How much harm brings a rib down: all its health if it stands whole, else as much of it as stands.
     */
    private static float health(ServerLevel level, Breach breach, int rib)
    {
        if (isWhole(breach, rib))
            return InvasionBalance.RIB_HEALTH;
        int planned = (int) BreachShapes.rib(breach, rib).stream().filter(block -> block.part() != RibPlan.Part.MOUND).count();
        return BreachClosing.partialHealth(standing(level, breach, rib).size(), planned);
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
        harm(level, breach, hit.rib(), damage, health(level, breach, hit.rib()));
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
        harm(level, breach, rib, damage, InvasionBalance.RIB_HEALTH);
    }

    /**
     * Harms a rib and shows what it has left, bringing it down at its last.
     */
    private static void harm(ServerLevel level, Breach breach, int rib, float damage, float health)
    {
        boolean falls = breach.siege().harm(rib, damage, health);
        RibBars.show(level, breach, rib, falls ? 0 : 1 - breach.siege().harm(rib) / health);
        if (falls)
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
     * but its tether, over water, gives way. One that only partly stands falls the same way, and rises or regrows from its root.
     */
    public static void collapse(ServerLevel level, Breach breach, int rib)
    {
        if (rib < 0 || rib >= mayStand(breach))
            return;
        var siege = breach.siege();
        boolean whole = isWhole(breach, rib);
        if (rib < breach.ribs())
            siege.breakRib(rib);
        else
        {
            siege.clearHarm(rib);
            breach.setRibBlocks(0);
        }
        siege.stir(level.getGameTime());
        // The regrowing count belongs to the lowest broken rib, which may now be this one: start it over, as relaying a block that stands does nothing
        siege.setRegrowBlocks(0);
        BreachState.get(level).changed();

        var core = breach.core();
        var random = level.getRandom();
        int shown = 0;
        for (var at : standing(level, breach, rib))
        {
            var state = level.getBlockState(at);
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
        if (whole && BreachClosing.allDown(breach.ribs(), siege.brokenMask()))
            BreachWarnings.tellNear(level, core, breach.holdsSkyTearOpen() ? BreachWarnings.BARED_SKY_KEY : BreachWarnings.BARED_KEY);
    }

    private static boolean heldByOther(Breach breach, int fallen, RibPlan.Block block)
    {
        for (int other = 0; other < breach.ribs(); other++)
        {
            if (other != fallen && !breach.siege().isBroken(other) && BreachShapes.inRib(breach, other, block.dx(), block.dy(), block.dz()))
                return true;
        }
        return fallen != breach.ribs() && laidByRising(breach, block.dx(), block.dy(), block.dz());
    }

    /**
     * Whether the rib now rising has already laid this block. It never lays one twice, so another rib's fall must leave it.
     */
    static boolean laidByRising(Breach breach, int dx, int dy, int dz)
    {
        int rising = breach.ribs();
        if (breach.ribBlocks() <= 0 || rising >= mayStand(breach) || !BreachShapes.inRib(breach, rising, dx, dy, dz))
            return false;
        return BreachShapes.rib(breach, rising).stream().limit(breach.ribBlocks())
                .anyMatch(block -> block.dx() == dx && block.dy() == dy && block.dz() == dz);
    }
}
