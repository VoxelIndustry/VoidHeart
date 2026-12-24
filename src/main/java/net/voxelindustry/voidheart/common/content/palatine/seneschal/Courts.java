package net.voxelindustry.voidheart.common.content.palatine.seneschal;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.daedalus.KnittingWalls;
import net.voxelindustry.voidheart.common.content.palatine.PalatineContent;
import net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBoss;
import net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBossState;
import net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBosses;
import net.voxelindustry.voidheart.common.content.palatine.keeper.PalatineKeeper;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.palatine.PalatineBlocks;
import net.voxelindustry.voidheart.common.world.palatine.PalatineMaterial;
import net.voxelindustry.voidheart.common.world.palatine.PalatinePlans;
import net.voxelindustry.voidheart.common.world.palatine.PalatineSeat;
import net.voxelindustry.voidheart.common.world.palatine.Statue;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.content.palatine.seneschal.SeneschalBalance.*;

/**
 * The court the High Seneschal holds, one at a time in all the halls: called by a warp shard laid on any of a processional's statues, it takes up that statue's
 * arms, lays one down as a stair for whoever keeps its rules, and goes from statue to statue. Every block it moves is put back, whatever became of it.
 */
public final class Courts
{
    private static final int   FLAGS         = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private static final int   RESTORE_TICKS = 10;
    /** How far past the court the halls' foot soldiers still leave everyone to it. */
    private static final int   LEFT_TO_IT    = 24;
    /** How long whoever stood on its arm comes down slowly, as it is taken from under them. */
    private static final int   SET_DOWN      = 200;
    private static final double OVER = 0.01;

    private static final Map<ServerLevel, HighSeneschal> HELD = new WeakHashMap<>();

    private Courts()
    {
    }

    static void register()
    {
        UseBlockCallback.EVENT.register(Courts::use);
        ServerTickEvents.END_LEVEL_TICK.register(Courts::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> HELD.clear());
    }

    /** The High Seneschal, if it holds court anywhere in these halls. */
    public static @Nullable HighSeneschal held(ServerLevel level)
    {
        var seneschal = HELD.get(level);
        return seneschal == null || seneschal.isRemoved() ? null : seneschal;
    }

    /** Whether a place is in its court, where the halls' other servants leave everyone to it. */
    public static boolean holds(Level level, Vec3 at)
    {
        return level instanceof ServerLevel server && held(server) instanceof HighSeneschal seneschal && seneschal.isAlive()
                && Math.abs(at.y - seneschal.floor()) < Statue.LAP * 2 && Math.hypot(at.x - seneschal.getX(), at.z - seneschal.getZ()) < COURT + LEFT_TO_IT;
    }

    /** The statue a block of the halls belongs to, or null. */
    public static @Nullable Statue at(ServerLevel halls, BlockPos pos)
    {
        return near(halls, pos, 32).stream().filter(statue -> statue.holds(pos.getX(), pos.getY(), pos.getZ())).findFirst().orElse(null);
    }

    public static List<Statue> near(ServerLevel halls, BlockPos pos, int reach)
    {
        return PalatinePlans.around(Palatine.key(halls.getSeed()), pos.getX(), pos.getZ(), reach).stream().flatMap(plan -> plan.statues.stream()).toList();
    }

    /** The nearest statue to a place that it may be called at, or null. */
    public static @Nullable Statue nearest(ServerLevel halls, Vec3 at)
    {
        long key = Palatine.key(halls.getSeed());
        return near(halls, BlockPos.containing(at), (int) COURT).stream().filter(statue -> Math.abs(statue.floor() - at.y) < Statue.LAP && side(key, statue) != 0)
                .min(Comparator.comparingDouble(statue -> statue.distance(at.x, at.z))).orElse(null);
    }

    private static InteractionResult use(Player player, Level level, InteractionHand hand, BlockHitResult hit)
    {
        if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer caller) || player.isSpectator() || !(level instanceof ServerLevel halls)
                || halls.dimension() != VoidPalatine.WORLD_KEY || !player.getMainHandItem().is(VoidHeartItems.WARP_SHARD))
            return InteractionResult.PASS;
        var statue = at(halls, hit.getBlockPos());
        if (statue == null)
            return InteractionResult.PASS;
        var refusal = refusal(halls, statue);
        if (refusal != null)
        {
            caller.sendOverlayMessage(Component.translatable(MODID + ".court." + refusal));
            return InteractionResult.SUCCESS_SERVER;
        }
        var state = CourtState.get(halls);
        if (!state.isPaid())
        {
            player.getMainHandItem().consume(1, player);
            state.setPaid(true);
        }
        open(halls, statue);
        return InteractionResult.SUCCESS_SERVER;
    }

    /** Why it won't answer at a statue, or null. */
    private static @Nullable String refusal(ServerLevel halls, Statue statue)
    {
        if (held(halls) != null)
            return "held";
        if (PalatineBossState.get(halls.getServer()).awayFor(PalatineBoss.SENESCHAL, halls.getServer().overworld().getGameTime(), RETURN_TICKS) > 0)
            return "away";
        return side(Palatine.key(halls.getSeed()), statue) == 0 ? "hemmed" : null;
    }

    /** Opens its court at a statue. */
    public static @Nullable HighSeneschal open(ServerLevel halls, Statue statue)
    {
        if (held(halls) != null || side(Palatine.key(halls.getSeed()), statue) == 0)
            return null;
        var seneschal = new HighSeneschal(SeneschalContent.SENESCHAL, halls);
        seneschal.wear(statue);
        halls.addFreshEntity(seneschal);
        HELD.put(halls, seneschal);
        return seneschal;
    }

    /** It fell, so what was paid for its call is spent. */
    static void fell(ServerLevel halls)
    {
        CourtState.get(halls).setPaid(false);
    }

    /** Which side of a statue its arm has room to lie down at, 1 or -1, 0 for neither, as the halls are planned. */
    static int side(long key, Statue statue)
    {
        ArmRamp.Open open = (u, c, y) ->
        {
            int[] at = statue.block(u, c, y);
            return PalatinePlans.materialAt(key, at[0], at[1], at[2]).isAir();
        };
        int first = (statue.site() >> 6 & 1) == 0 ? 1 : -1;
        return ArmRamp.isClear(first, open) ? first : ArmRamp.isClear(-first, open) ? -first : 0;
    }

    /** The statue it goes on to from another: the nearest along the processional that it hasn't worn, toward the Seat if it may. */
    static Statue next(long key, Statue from, Collection<Statue> worn)
    {
        var at = from.seat();
        int axis = PalatineSeat.axis(key), sense = PalatineSeat.sense(key);
        return PalatinePlans.around(key, at.getX(), at.getZ(), (int) NEXT_FAR).stream().flatMap(plan -> plan.statues.stream())
                .filter(statue -> !statue.equals(from) && statue.axis() == from.axis() && statue.floor() == from.floor() && Math.abs(statue.inner() - from.inner()) < 64
                        && Math.abs(statue.site() - from.site()) <= NEXT_FAR && side(key, statue) != 0)
                .min(Comparator.comparingDouble(statue ->
                {
                    int along = statue.site() - from.site();
                    boolean toward = axis != statue.axis() || along * sense > 0;
                    return Math.abs(along) + (toward ? 0 : 96) + (Math.abs(along) < 32 ? 200 : 0) + (worn.contains(statue) ? 1000 : 0);
                })).orElse(from);
    }

    // Its blocks

    private static BlockPos pos(Statue statue, int u, int c, int y)
    {
        int[] at = statue.block(u, c, y);
        return new BlockPos(at[0], at[1], at[2]);
    }

    private static boolean isArm(BlockState state)
    {
        return state.is(SeneschalContent.ARM) || state.is(SeneschalContent.ARM_STAIRS);
    }

    /** Whether all it may ever change round a statue is loaded. */
    static boolean isLoaded(ServerLevel level, Statue statue)
    {
        for (int u = -ArmRamp.FAR - 1; u <= ArmRamp.FAR + 1; u += 8)
        {
            if (!level.isLoaded(pos(statue, u, 0, 0)) || !level.isLoaded(pos(statue, u, ArmRamp.LANE + ArmRamp.WIDE, 0)))
                return false;
        }
        return level.isLoaded(pos(statue, ArmRamp.FAR + 1, ArmRamp.LANE + ArmRamp.WIDE, 0));
    }

    /** Takes up a statue's arms, lending it its own. */
    static void lift(ServerLevel level, Statue statue)
    {
        CourtState.get(level).take(statue);
        KnittingWalls.hush(() -> statue.arms((x, y, z, material) ->
        {
            var pos = new BlockPos(x, y, z);
            var state = level.getBlockState(pos);
            if (state.is(PalatineContent.STONE) || state.is(PalatineContent.METAL))
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
        }));
    }

    /** Lays its arm down to a side, as a stair up to the shelf the other makes, whoever stands in its way pushed out of it. */
    static void lay(ServerLevel level, Statue statue, int side)
    {
        for (var creature : level.getEntitiesOfClass(LivingEntity.class, ground(statue, 0), entity -> !(entity instanceof PalatineKeeper) && !entity.isSpectator()))
        {
            double[] local = statue.local(creature.getX(), creature.getY(), creature.getZ());
            double top = ArmRamp.top(local[0], Math.clamp(local[1], ArmRamp.LANE, ArmRamp.LANE + ArmRamp.WIDE), side);
            boolean across = local[1] > ArmRamp.LANE - 0.5 && local[1] < ArmRamp.LANE + ArmRamp.WIDE + 0.5;
            if (!across || Double.isNaN(top) || local[2] >= top || local[2] + creature.getBbHeight() < top - 4)
                continue;
            if (top - local[2] <= 2)
                creature.teleportTo(creature.getX(), statue.floor() + top + OVER, creature.getZ());
            else
            {
                double[] out = statue.at(local[0], ArmRamp.LANE + ArmRamp.WIDE + 1, local[2]);
                creature.teleportTo(out[0], out[1], out[2]);
            }
        }
        var along = statue.along();
        var tread = SeneschalContent.ARM_STAIRS.defaultBlockState().setValue(StairBlock.FACING, side > 0 ? along.getOpposite() : along);
        KnittingWalls.hush(() -> ArmRamp.cells(side, (u, c, y, piece) ->
        {
            var pos = pos(statue, u, c, y);
            if (level.getBlockState(pos).isAir())
                level.setBlock(pos, piece == ArmRamp.Piece.TREAD ? tread
                        : SeneschalContent.ARM.withPropertiesOf(PalatineBlocks.state(PalatineMaterial.STONE, pos.getX(), pos.getY(), pos.getZ())), FLAGS);
        }));
    }

    /** All the room a statue's court takes near it, from so far up. */
    private static AABB ground(Statue statue, double from)
    {
        double[] low = statue.at(-ArmRamp.FAR - 1, 0, from), high = statue.at(ArmRamp.FAR + 1, ArmRamp.LANE + ArmRamp.WIDE + 1, ArmRamp.SHELF + 5);
        return new AABB(low[0], low[1], low[2], high[0], high[1], high[2]);
    }

    /** Takes up whatever arm lies there, setting down whoever stands on it. */
    static void withdraw(ServerLevel level, Statue statue)
    {
        for (var creature : level.getEntitiesOfClass(LivingEntity.class, ground(statue, 2), entity -> !(entity instanceof PalatineKeeper)))
        {
            if (borne(level, creature))
                setDown(creature);
        }
        for (int side : new int[] { 1, -1 })
        {
            KnittingWalls.hush(() -> ArmRamp.cells(side, (u, c, y, piece) ->
            {
                var pos = pos(statue, u, c, y);
                if (isArm(level.getBlockState(pos)))
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
            }));
        }
    }

    static void setDown(LivingEntity creature)
    {
        creature.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, SET_DOWN, 0, false, false, true));
    }

    /** Whether somebody stands on its arm, or has just left its treads in a jump. */
    static boolean borne(Level level, LivingEntity creature)
    {
        for (int down = 0; down <= 3; down++)
        {
            var under = level.getBlockState(BlockPos.containing(creature.getX(), creature.getY() + 0.3 - down, creature.getZ()));
            if (isArm(under))
                return true;
            if (!under.isAir())
                return false;
        }
        return false;
    }

    /** Gives a statue back all that was taken from it and takes away all that was laid by it, if it is loaded. */
    static boolean restore(ServerLevel level, Statue statue)
    {
        if (!isLoaded(level, statue))
            return false;
        withdraw(level, statue);
        KnittingWalls.hush(() -> statue.arms((x, y, z, material) ->
        {
            var pos = new BlockPos(x, y, z);
            if (level.getBlockState(pos).canBeReplaced())
                level.setBlock(pos, PalatineBlocks.state(material, x, y, z), FLAGS);
        }));
        CourtState.get(level).giveBack(statue);
        return true;
    }

    private static void tick(ServerLevel level)
    {
        if (level.dimension() != VoidPalatine.WORLD_KEY || level.getGameTime() % RESTORE_TICKS != 0)
            return;
        if (PalatineBosses.isLeftBehind(level, held(level)))
            held(level).leftBehind(RESTORE_TICKS);
        var seneschal = held(level);
        for (var statue : CourtState.get(level).worn())
        {
            if (seneschal == null || !seneschal.keeps(statue))
                restore(level, statue);
        }
    }
}
