package net.voxelindustry.voidheart.common.advancement;

import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;

import java.util.List;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Grants the milestones whose moment may pass while the player is offline, once they are back: research settled for an absent owner, a weapon an
 * Officiant infused for the hoard, a cradle that finished growing with no one near. Each is read from what the player now has, and only until the
 * advancement is earned.
 */
public final class MilestoneCatchUp
{
    private static final int INTERVAL = 40;

    private record CatchUp(Milestone milestone, Identifier advancement, Predicate<ServerPlayer> reached)
    {
    }

    private static final List<CatchUp> CATCH_UPS = List.of(
            new CatchUp(Milestone.RESEARCH, id("research"),
                    player -> Knowledge.of(player.level().getServer(), player.getUUID()).hasCompletedResearch()),
            new CatchUp(Milestone.RUBICON, id("rubicon"),
                    player -> Knowledge.of(player.level().getServer(), player.getUUID()).getCompleted().contains(Knowledge.RUBICON)),
            new CatchUp(Milestone.SIN_INFUSION, id("sin_infusion"),
                    player -> holds(player, stack -> stack.has(VoidHeartDataComponents.SIN))),
            new CatchUp(Milestone.CRYSTAL_HABIT, id("crystal_habit"),
                    player -> holds(player, stack ->
                    {
                        var habit = CrystalBundles.habitOf(stack);
                        return habit != CrystalHabit.NONE && habit != CrystalHabit.PLAIN;
                    })));

    private MilestoneCatchUp()
    {
    }

    public static void tick(MinecraftServer server)
    {
        if (server.getTickCount() % INTERVAL != 0)
            return;
        for (var player : server.getPlayerList().getPlayers())
        {
            for (var catchUp : CATCH_UPS)
            {
                var advancement = server.getAdvancements().get(catchUp.advancement());
                if (advancement == null || player.getAdvancements().getOrStartProgress(advancement).isDone())
                    continue;
                if (catchUp.reached().test(player))
                    catchUp.milestone().reach(player);
            }
        }
    }

    private static boolean holds(ServerPlayer player, Predicate<ItemStack> wanted)
    {
        for (var stack : player.getInventory())
            if (!stack.isEmpty() && wanted.test(stack))
                return true;
        return false;
    }

    private static Identifier id(String path)
    {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }
}
