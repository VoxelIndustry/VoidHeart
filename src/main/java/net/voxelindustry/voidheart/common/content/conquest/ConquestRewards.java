package net.voxelindustry.voidheart.common.content.conquest;

import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.research.Discoveries;
import net.voxelindustry.voidheart.common.content.research.Knowledge;

import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What a war earns whoever it belongs to and their mates beside its spoils: what they may study from it, and what they are remembered for. */
public final class ConquestRewards
{
    /** Without it nobody pours a rite, nor does a table keep essence for one. */
    public static final Identifier RITES    = id("poured_rites");
    /** Without it nobody sets Firstlight in anything. */
    public static final Identifier DAYLIGHT = id("borrowed_daylight");

    private static final Identifier LAND_HELD = id("land_held");
    private static final Identifier HAULED    = id("hauled_world");
    private static final Identifier CHAMPION  = id("felled_champion");
    private static final int        ALL_FRONTS = 3;

    private ConquestRewards()
    {
    }

    private static Identifier id(String path)
    {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }

    /** Whether a player or any mate of theirs has studied something. */
    public static boolean anyKnows(MinecraftServer server, UUID owner, Identifier research)
    {
        return Knowledge.hasCompleted(server, owner, research) || Covenants.matesOf(server, owner).stream().anyMatch(mate -> Knowledge.hasCompleted(server, mate, research));
    }

    private static void each(MinecraftServer server, UUID owner, Consumer<UUID> each)
    {
        each.accept(owner);
        Covenants.matesOf(server, owner).forEach(each);
    }

    private static void reach(MinecraftServer server, UUID owner, Milestone milestone)
    {
        each(server, owner, player -> milestone.reach(server, player));
    }

    private static void discover(MinecraftServer server, UUID owner, Identifier what)
    {
        each(server, owner, player -> Discoveries.visit(server, player, what));
    }

    /** Land beyond a landing has come to be held, which tells those who hold it what could be poured on it. */
    public static void landHeld(MinecraftServer server, UUID owner)
    {
        each(server, owner, player -> Knowledge.noticeSign(server, player, LAND_HELD, Component.translatable(MODID + ".research.sign.land_held")));
    }

    public static void landed(MinecraftServer server, UUID owner)
    {
        reach(server, owner, Milestone.CONQUEST_LANDING);
    }

    public static void stormHeld(MinecraftServer server, UUID owner)
    {
        reach(server, owner, Milestone.CONQUEST_STORM);
    }

    public static void championFell(MinecraftServer server, UUID owner)
    {
        discover(server, owner, CHAMPION);
    }

    /** @param fronts how many wars are fought now that one more has begun */
    public static void begun(MinecraftServer server, UUID owner, int fronts)
    {
        if (fronts >= ALL_FRONTS)
            reach(server, owner, Milestone.CONQUEST_FRONTS);
    }

    public static void poured(ServerPlayer player)
    {
        Milestone.CONQUEST_RITE.reach(player);
    }

    public static void taken(MinecraftServer server, UUID owner, WorldSpec world)
    {
        discover(server, owner, id("taken_land/" + world.land().name().toLowerCase(Locale.ROOT)));
        discover(server, owner, id("taken_people/" + world.people().name().toLowerCase(Locale.ROOT)));
    }

    public static void hauled(MinecraftServer server, UUID owner, WorldSpec world)
    {
        discover(server, owner, HAULED);
        if (world.size() == WorldSize.GRAND)
            reach(server, owner, Milestone.CONQUEST_GRAND);
    }
}
