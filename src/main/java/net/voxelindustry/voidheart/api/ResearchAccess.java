package net.voxelindustry.voidheart.api;

import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.ApiStatus;

/**
 * A player's research, on the server. Research is per player: a covenant mate's finished research only makes another's cheaper, and never counts here.
 */
@ApiStatus.Experimental
@ApiStatus.NonExtendable
public interface ResearchAccess
{
    /**
     * Whether a research of this id is in the tree, VoidHeart's own or an addon's.
     */
    boolean exists(MinecraftServer server, Identifier research);

    /**
     * Whether the player has finished this research.
     */
    boolean isComplete(ServerPlayer player, Identifier research);

    /**
     * Whether the player has learned this blueprint, which brings the research naming it as its {@code blueprint} into sight.
     */
    boolean knowsBlueprint(ServerPlayer player, Identifier blueprint);

    /**
     * Teaches the player a blueprint and tells their client.
     *
     * @return whether they did not know it yet
     */
    boolean teachBlueprint(ServerPlayer player, Identifier blueprint);
}
