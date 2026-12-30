package net.voxelindustry.voidheart.common.content.abomination;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.voxelindustry.voidheart.common.content.abomination.organ.KeptPayloads;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;

import java.util.HashSet;
import java.util.Optional;
import java.util.UUID;

/** Tells a creature's maker and their covenant mates in the game that it is gone for good, and what of, and keeps it in its maker's {@link AbominationLegacy}. */
public final class AbominationDeaths
{
    private static final String KEY = "voidheart.abomination.lost.";

    private AbominationDeaths()
    {
    }

    /** @param cause a whole sentence naming the creature and what became of it, as a death message is */
    public static void lost(ServerLevel level, UUID maker, Abomination body, Component cause)
    {
        lost(level.getServer(), maker, body.getUUID(), body.design(), Optional.ofNullable(body.getCustomName()).map(Component::getString), body.born(), cause);
    }

    /**
     * Tells the loss of a creature that isn't loaded.
     *
     * @param born the game time it was made at, empty if that was never noted
     */
    public static void lost(MinecraftServer server, UUID maker, UUID body, AbominationDesign design, Optional<String> name, Optional<Long> born, Component cause)
    {
        long now = server.overworld().getGameTime();
        // Its place, and all it remembers with it, is only freed once its loss is told
        var life = AbominationRoster.get(server).lifeOf(body).stream().map(event -> event.since(born.orElse(0L))).toList();
        AbominationLegacy.get(server).record(maker, new AbominationLegacy.Entry(body, design, name.filter(given -> !given.isBlank()), cause,
                born.map(at -> Math.max(0, now - at)), life));
        KeptPayloads.refreshLegacy(server, maker);
        announce(server, maker, cause);
    }

    /** Tells of a loss in chat alone, for a creature nothing is known of. */
    public static void announce(MinecraftServer server, UUID maker, Component cause)
    {
        var told = new HashSet<>(Covenants.matesOf(server, maker));
        told.add(maker);
        var makerName = AbominationRoster.nameOf(server, maker);
        for (var id : told)
        {
            var player = server.getPlayerList().getPlayer(id);
            if (player == null)
                continue;
            if (id.equals(maker))
                player.sendSystemMessage(Component.translatable(KEY + "yours", cause));
            else if (makerName.isEmpty())
                player.sendSystemMessage(Component.translatable(KEY + "unnamed", cause));
            else
                player.sendSystemMessage(Component.translatable(KEY + "mates", makerName, cause));
        }
    }

    /** How a life ended by the cause told of it. */
    static AbominationMemoir.Moment endOf(Component cause)
    {
        if (!(cause.getContents() instanceof TranslatableContents contents))
            return AbominationMemoir.Moment.SLAIN;
        return switch (contents.getKey())
        {
            case KEY + "reincarnation" -> AbominationMemoir.Moment.SPENT;
            case KEY + "dismissed" -> AbominationMemoir.Moment.DISMISSED;
            case KEY + "jar" -> AbominationMemoir.Moment.JAR_LOST;
            case KEY + "vanished" -> AbominationMemoir.Moment.VANISHED;
            default -> AbominationMemoir.Moment.SLAIN;
        };
    }

    /** It was spent to stand this player up again. */
    public static Component gaveItsBody(Component creature, Component player)
    {
        return Component.translatable(KEY + "reincarnation", creature, player);
    }

    /** Its maker dismissed it at the organ. */
    public static Component dismissed(Component creature)
    {
        return Component.translatable(KEY + "dismissed", creature);
    }

    /** The jar holding it was destroyed. */
    public static Component jarLost(Component creature)
    {
        return Component.translatable(KEY + "jar", creature);
    }

    /** Something took it out of the world without killing it. */
    public static Component vanished(Component creature)
    {
        return Component.translatable(KEY + "vanished", creature);
    }

    /** What to call a creature that isn't loaded: the name it was given, or else its kind. */
    public static Component called(FrameSize size, String name)
    {
        return name.isBlank() ? Abomination.typeOf(size).getDescription() : Component.literal(name);
    }
}
