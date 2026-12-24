package net.voxelindustry.voidheart.common.content.palatine.quickening;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBoss;
import net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBossState;
import net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBosses;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.palatine.SealedDoor;
import net.voxelindustry.voidheart.common.world.palatine.SeatFoot;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What grows at the Seat's foot, and the way to it: a warp shard laid on any sealed door parts its leaves for a covenant that has seen the halls' other two
 * bosses fall. It hangs there while somebody is about, until it is slain or whole; whole, it has everyone there thrown out of the halls and every way back shut.
 */
public final class Quickenings
{
    private static final int CHECK_TICKS = 10;

    private static final Map<ServerLevel, Quickening> HELD = new WeakHashMap<>();

    private Quickenings()
    {
    }

    static void register()
    {
        UseBlockCallback.EVENT.register(Quickenings::use);
        ServerTickEvents.END_LEVEL_TICK.register(Quickenings::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server ->
        {
            HELD.clear();
            SeatWays.clear();
        });
    }

    /** What hangs at the Seat's foot in these halls, or null. */
    public static @Nullable Quickening held(ServerLevel level)
    {
        var quickening = HELD.get(level);
        return quickening == null || quickening.isRemoved() ? null : quickening;
    }

    private static InteractionResult use(Player player, Level level, InteractionHand hand, BlockHitResult hit)
    {
        if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer caller) || player.isSpectator() || !(level instanceof ServerLevel halls)
                || halls.dimension() != VoidPalatine.WORLD_KEY || !player.getMainHandItem().is(VoidHeartItems.WARP_SHARD))
            return InteractionResult.PASS;
        var door = at(halls, hit.getBlockPos());
        if (door == null)
            return InteractionResult.PASS;
        if (!mayPass(caller))
        {
            caller.sendOverlayMessage(Component.translatable(MODID + ".seat.sealed"));
            return InteractionResult.SUCCESS_SERVER;
        }
        if (!open(halls, door))
            return InteractionResult.PASS;
        player.getMainHandItem().consume(1, player);
        return InteractionResult.SUCCESS_SERVER;
    }

    /** The sealed door whose leaves a block is part of, or null. */
    private static @Nullable SealedDoor at(ServerLevel halls, BlockPos pos)
    {
        var door = SealedDoor.nearest(Palatine.key(halls.getSeed()), pos.getX(), pos.getY(), pos.getZ());
        if (door == null || pos.getY() < door.floor() || pos.getY() >= door.floor() + SealedDoor.HEIGHT)
            return null;
        int along = door.x(0, 1) == 0 ? pos.getX() : pos.getZ(), across = door.x(0, 1) == 0 ? pos.getZ() : pos.getX();
        return across == door.leaves() && along >= door.middle() - SealedDoor.HALF_LEAVES && along < door.middle() + SealedDoor.HALF_LEAVES ? door : null;
    }

    /** Whether a player's covenant has between them seen both the others fall. */
    private static boolean mayPass(ServerPlayer player)
    {
        var server = player.level().getServer();
        var state = PalatineBossState.get(server);
        var covenant = new HashSet<>(Covenants.matesOf(server, player.getUUID()));
        covenant.add(player.getUUID());
        return covenant.stream().anyMatch(mate -> state.saw(mate, PalatineBoss.SENESCHAL)) && covenant.stream().anyMatch(mate -> state.saw(mate, PalatineBoss.FORGE_MASTER));
    }

    /** Parts a door's leaves, and has it grow at the Seat's foot again. */
    public static boolean open(ServerLevel halls, SealedDoor door)
    {
        if (!SeatGate.part(halls, door))
            return false;
        start(halls);
        return true;
    }

    /** Has it grow at the Seat's foot from now on, whenever somebody is there. */
    public static void start(ServerLevel halls)
    {
        SeatWays.get(halls.getServer()).setGrowing(true);
    }

    static List<ServerPlayer> present(ServerLevel halls)
    {
        return halls.getPlayers(player -> !player.isSpectator() && SeatFoot.holds(player.getX(), player.getY(), player.getZ()));
    }

    private static void tick(ServerLevel level)
    {
        if (level.dimension() != VoidPalatine.WORLD_KEY)
            return;
        SeatWays.tick(level);
        if (level.getGameTime() % CHECK_TICKS == 0 && PalatineBosses.isLeftBehind(level, held(level)))
            held(level).leftBehind(CHECK_TICKS);
        if (level.getGameTime() % CHECK_TICKS != 0 || held(level) != null || !SeatWays.get(level.getServer()).isGrowing() || present(level).isEmpty()
                || !level.isLoaded(BlockPos.containing(Quickening.place())))
            return;
        var quickening = new Quickening(QuickeningContent.QUICKENING, level);
        quickening.setPos(Quickening.place());
        level.addFreshEntity(quickening);
        HELD.put(level, quickening);
    }

    /** It fell, and nothing grows there until a door is opened again. */
    static void fell(ServerLevel level)
    {
        SeatWays.get(level.getServer()).setGrowing(false);
    }

    /** It is whole: everyone there is out of the halls, the wells they came by shut, and every parted door shuts, see {@link SeatGate#tick}. */
    static void finish(ServerLevel level)
    {
        SeatWays.get(level.getServer()).setGrowing(false);
        for (var player : new ArrayList<>(present(level)))
        {
            SeatWays.out(player);
            player.sendOverlayMessage(Component.translatable(MODID + ".seat.whole"));
        }
    }
}
