package net.voxelindustry.voidheart.common.content.hoard;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.common.content.covenant.CovenantBook.Covenant;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Widening a hoard block from its placer to their covenant: a Coffer, Fold, Aspect Fold, Officiant or Ravenous Storage keeps the id of the covenant it
 * was widened to. It opens onto that covenant's hoard only while its placer is still a member, and onto nothing once they have left, so a member who
 * leaves stops lending room at once. Its placer flips it by sneaking with an empty hand; nobody else can.
 */
public final class Widening
{
    public enum Refusal
    {
        /** Only the placer may flip it. */
        NOT_YOURS,
        /** The placer is in no covenant of two or more. */
        NO_COVENANT
    }

    /**
     * What a sneak-click did.
     *
     * @param refusal   why nothing changed, or null if it flipped
     * @param widenedTo the covenant it is widened to after the click, or null if it is kept for its placer
     */
    public record Outcome(@Nullable Refusal refusal, @Nullable UUID widenedTo)
    {
        public boolean changed()
        {
            return refusal == null;
        }
    }

    private Widening()
    {
    }

    /**
     * Flips a block between its placer and their covenant.
     *
     * @param clicker          who sneak-clicked it
     * @param placer           who set it down, or for a coffer or storage whose pocket it stands in
     * @param widenedTo        the covenant it is widened to now, or null
     * @param clickerCovenant  the clicker's covenant, if any
     */
    public static Outcome decide(UUID clicker, @Nullable UUID placer, @Nullable UUID widenedTo, Optional<Covenant> clickerCovenant)
    {
        if (placer == null || !placer.equals(clicker))
            return new Outcome(Refusal.NOT_YOURS, widenedTo);
        // Kept for its placer again, even from a covenant they have since left
        if (widenedTo != null)
            return new Outcome(null, null);
        var covenant = clickerCovenant.filter(found -> found.members().size() >= 2);
        return covenant.map(found -> new Outcome(null, found.id())).orElseGet(() -> new Outcome(Refusal.NO_COVENANT, null));
    }

    /**
     * @param placer          who set it down
     * @param widenedTo       the covenant it was widened to, or null
     * @param placerCovenant  the placer's covenant now, if any
     * @return the hoard it opens onto, or empty if it has no placer or was widened to a covenant its placer has left
     */
    public static Optional<HoardKey> keyOf(@Nullable UUID placer, @Nullable UUID widenedTo, Optional<Covenant> placerCovenant)
    {
        if (placer == null)
            return Optional.empty();
        if (widenedTo == null)
            return Optional.of(HoardKey.personal(placer));
        return placerCovenant.filter(covenant -> covenant.id().equals(widenedTo)).map(covenant -> HoardKey.covenant(widenedTo));
    }

    /**
     * {@link #keyOf(UUID, UUID, Optional)} with the placer's covenant looked up.
     */
    public static Optional<HoardKey> keyOf(MinecraftServer server, @Nullable UUID placer, @Nullable UUID widenedTo)
    {
        if (placer == null)
            return Optional.empty();
        return keyOf(placer, widenedTo, widenedTo == null ? Optional.empty() : Covenants.of(server, placer));
    }

    /**
     * @return whether the player may open what a block opens onto: its placer, or for a widened block a member of the covenant it serves
     */
    public static boolean reaches(MinecraftServer server, UUID player, @Nullable UUID placer, @Nullable UUID widenedTo)
    {
        if (player.equals(placer))
            return true;
        var key = keyOf(server, placer, widenedTo);
        return key.isPresent() && key.get().isCovenant()
                && Covenants.of(server, player).map(covenant -> covenant.id().equals(key.get().id())).orElse(false);
    }

    /**
     * Flips a block for a player who sneak-clicked it, telling them what happened.
     *
     * @return what the click did; the caller saves {@link Outcome#widenedTo()} when it {@link Outcome#changed()}
     */
    public static Outcome toggle(ServerPlayer player, @Nullable UUID placer, @Nullable UUID widenedTo)
    {
        var server = player.level().getServer();
        var covenant = Covenants.of(server, player.getUUID());
        var outcome = decide(player.getUUID(), placer, widenedTo, covenant);
        if (outcome.refusal() != null)
            player.sendOverlayMessage(Component.translatable(MODID + ".widening." + (outcome.refusal() == Refusal.NOT_YOURS ? "not_yours" : "no_covenant")));
        else if (outcome.widenedTo() == null)
            player.sendOverlayMessage(Component.translatable(MODID + ".widening.narrowed"));
        else
        {
            var name = covenant.flatMap(Covenant::name).<Component>map(Component::literal)
                    .orElseGet(() -> Component.translatable(MODID + ".widening.your_covenant"));
            player.sendOverlayMessage(Component.translatable(MODID + ".widening.widened", name));
        }
        return outcome;
    }
}
