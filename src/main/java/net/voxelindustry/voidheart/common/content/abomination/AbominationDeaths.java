package net.voxelindustry.voidheart.common.content.abomination;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganMenu;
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
        var legacy = AbominationLegacy.get(server);
        legacy.record(maker, new AbominationLegacy.Entry(body, design, name.filter(given -> !given.isBlank()), cause, born.map(at -> Math.max(0, now - at))));
        // An organ its maker has open lists it at once
        if (server.getPlayerList().getPlayer(maker) instanceof ServerPlayer player && player.containerMenu instanceof AmalgamationOrganMenu)
            ServerPlayNetworking.send(player, new KeptPayloads.Legacy(legacy.of(maker)));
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
