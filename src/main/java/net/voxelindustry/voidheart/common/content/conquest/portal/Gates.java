package net.voxelindustry.voidheart.common.content.conquest.portal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.conquest.lens.AdriftWorlds;
import net.voxelindustry.voidheart.common.content.conquest.lens.Waged;
import net.voxelindustry.voidheart.common.content.conquest.lens.Wars;
import net.voxelindustry.voidheart.common.content.conquest.muster.Roads;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** The Conquest Cores that are loaded, by where they stand. */
public final class Gates
{
    private static final Map<ResourceKey<Level>, Map<BlockPos, ConquestCoreTile>> LOADED = new HashMap<>();

    private Gates()
    {
    }

    static void here(ServerLevel level, ConquestCoreTile core)
    {
        LOADED.computeIfAbsent(level.dimension(), dimension -> new HashMap<>()).put(core.getBlockPos(), core);
    }

    static void gone(Level level, ConquestCoreTile core)
    {
        LOADED.getOrDefault(level.dimension(), new HashMap<>()).remove(core.getBlockPos(), core);
    }

    static void clear()
    {
        LOADED.clear();
    }

    private static Collection<ConquestCoreTile> in(Level level)
    {
        var loaded = LOADED.get(level.dimension());
        if (loaded == null)
            return List.of();
        loaded.values().removeIf(BlockEntity::isRemoved);
        return List.copyOf(loaded.values());
    }

    private static @Nullable ConquestCoreTile nearest(Level level, BlockPos to, Predicate<ConquestCoreTile> which)
    {
        return in(level).stream().filter(core -> core.shape() != null && which.test(core)).min(Comparator.comparingDouble(core -> core.foot().distSqr(to))).orElse(null);
    }

    public static @Nullable ConquestCoreTile nearest(Level level, BlockPos to)
    {
        return nearest(level, to, core -> true);
    }

    public static @Nullable ConquestCoreTile at(Level level, BlockPos core)
    {
        return level.isLoaded(core) && level.getBlockEntity(core) instanceof ConquestCoreTile tile ? tile : null;
    }

    /** A core a war is fought through, its chunk brought in if it isn't loaded, or null where it is no more. */
    public static @Nullable ConquestCoreTile reach(MinecraftServer server, GlobalPos core)
    {
        var level = server.getLevel(core.dimension());
        return level != null && level.getBlockEntity(core.pos()) instanceof ConquestCoreTile tile ? tile : null;
    }

    /** The portal a road ends at that ends at a mark. */
    public static @Nullable ConquestCoreTile near(Level level, BlockPos mark)
    {
        return nearest(level, mark, core -> Roads.near(core.foot(), mark));
    }

    /** The open portal a block of its opening is of. */
    static @Nullable ConquestCoreTile around(Level level, BlockPos pos)
    {
        return nearest(level, pos, core -> core.look().open() && core.shape().opening().contains(pos));
    }

    /** The portal a block is any part of. */
    static @Nullable ConquestCoreTile of(Level level, BlockPos pos)
    {
        var core = at(level, pos);
        return core != null ? core : nearest(level, pos, gate -> gate.shape().inward(pos) != null || gate.shape().opening().contains(pos));
    }

    /** @param room whether the table it was struck on has room for another war */
    public static Component give(ServerPlayer player, UUID owner, int number, boolean room)
    {
        var level = player.level();
        var server = level.getServer();
        var world = AdriftWorlds.of(server, owner).find(number).orElse(null);
        if (world == null || !room)
            return told("one_war");
        var core = nearest(level, player.blockPosition(), gate -> gate.waits() && gate.setter() != null && Covenants.allied(server, player.getUUID(), gate.setter()));
        if (core == null)
            return told("none_waits");
        core.open(level, owner, world);
        return told("given");
    }

    /** The wars a portal that waits could be opened onto by whoever asks: theirs and their mates'. */
    static List<Waged> joinable(ServerPlayer asks, ConquestCoreTile core)
    {
        var server = asks.level().getServer();
        boolean may = core.waits() && core.setter() != null && Covenants.allied(server, asks.getUUID(), core.setter());
        return may ? Wars.joinable(server, asks.getUUID()) : List.of();
    }

    static boolean join(ServerPlayer player, ConquestCoreTile core, long war)
    {
        var waged = joinable(player, core).stream().filter(other -> other.id() == war).findFirst();
        waged.ifPresent(onto -> core.join(player.level(), onto));
        return waged.isPresent();
    }

    /**
     * Whether a player may break a block now. One of a portal still fought through takes a second blow, and so does the core of one onto a world won.
     */
    static boolean mayBreak(Level level, Player player, BlockPos pos, BlockState state, @Nullable BlockEntity entity)
    {
        if (!(level instanceof ServerLevel server) || !(state.getBlock() instanceof ConquestFrameBlock))
            return true;
        var core = nearest(level, pos, gate -> gate.fought() && gate.shape().inward(pos) != null || gate.wager() != null && gate.getBlockPos().equals(pos));
        if (core == null || core.sure(server, player))
            return true;
        var waged = core.waged();
        player.sendOverlayMessage(told(waged != null && waged.gates().size() > 1 ? "sure.other" : core.won() ? "sure.won" : "sure"));
        return false;
    }

    static Component told(String key)
    {
        return Component.translatable(MODID + ".gate." + key);
    }
}
