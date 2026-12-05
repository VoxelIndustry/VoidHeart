package net.voxelindustry.voidheart.common.content.fight;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Who may take a share of a fight's reward, and who has. Everyone who took part in the fight gets their own share, once; a later team finds it spent.
 * A reward no one is recorded as earning, as one from before participants were kept or one a review laid out, goes once to whoever comes first.
 * Pure, so it can be tested without a world.
 */
public record RewardClaims(Set<UUID> participants, Set<UUID> claimed)
{
    public static final RewardClaims NONE = new RewardClaims(Set.of(), Set.of());

    public static final Codec<RewardClaims> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.STRING_CODEC.listOf().optionalFieldOf("participants", List.of()).forGetter(claims -> List.copyOf(claims.participants())),
            UUIDUtil.STRING_CODEC.listOf().optionalFieldOf("claimed", List.of()).forGetter(claims -> List.copyOf(claims.claimed()))
    ).apply(instance, (participants, claimed) -> new RewardClaims(Set.copyOf(participants), Set.copyOf(claimed))));

    public enum Outcome
    {
        /** Their share is theirs to take. */
        GIVEN,
        /** They took their share already. */
        CLAIMED,
        /** They took no part in the fight. */
        STRANGER,
        /** A reward no one earned by name, already taken. */
        SPENT
    }

    public RewardClaims
    {
        participants = Set.copyOf(participants);
        claimed = Set.copyOf(claimed);
    }

    /** @return what a player asking for a share gets */
    public Outcome check(UUID player)
    {
        if (participants.isEmpty())
            return claimed.isEmpty() ? Outcome.GIVEN : Outcome.SPENT;
        if (!participants.contains(player))
            return Outcome.STRANGER;
        return claimed.contains(player) ? Outcome.CLAIMED : Outcome.GIVEN;
    }

    /** @return these claims with the player's share taken */
    public RewardClaims claim(UUID player)
    {
        var now = new HashSet<>(claimed);
        now.add(player);
        return new RewardClaims(participants, now);
    }

    /** @return these claims with more players who took part */
    public RewardClaims with(Set<UUID> more)
    {
        var now = new HashSet<>(participants);
        now.addAll(more);
        return new RewardClaims(now, claimed);
    }

    /** @return whether anyone still has a share to take */
    public boolean left()
    {
        return participants.isEmpty() ? claimed.isEmpty() : !claimed.containsAll(participants);
    }
}
