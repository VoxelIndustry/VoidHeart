package net.voxelindustry.voidheart.common.content.star;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.voxelindustry.voidheart.common.content.hoard.Widening;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Every player's star, one each. No level holds them: a star is only what is kept here, and goes on by the overworld's clock whether or not anything that
 * reaches it is loaded. Its owner may open it to their covenant, whose members then feed it and draw on it as they do.
 */
public final class Stars extends SavedData
{
    private static final class Kept
    {
        static final Codec<Kept> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.STRING_CODEC.fieldOf("owner").forGetter(kept -> kept.owner),
                Star.CODEC.fieldOf("star").forGetter(kept -> kept.star),
                UUIDUtil.STRING_CODEC.optionalFieldOf("opened_to").forGetter(kept -> Optional.ofNullable(kept.openedTo))
        ).apply(instance, (owner, star, openedTo) -> new Kept(owner, star, openedTo.orElse(null))));

        final UUID owner;
        final Star star;
        /** The covenant it is opened to, or null. */
        @Nullable UUID openedTo;

        Kept(UUID owner, Star star, @Nullable UUID openedTo)
        {
            this.owner = owner;
            this.star = star;
            this.openedTo = openedTo;
        }
    }

    private record Claim(Object lance, long at)
    {
    }

    /** How long a lance keeps a seed to itself after it last tended it. */
    private static final int CLAIM_TICKS = 20;

    static final Codec<Stars> CODEC = Kept.CODEC.listOf().fieldOf("stars").codec().xmap(Stars::new, stars -> new ArrayList<>(stars.kept.values()));

    public static final SavedDataType<Stars> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "stars"), Stars::new, CODEC, null);

    private final Map<UUID, Kept>  kept   = new HashMap<>();
    private final Map<UUID, Claim> claims = new HashMap<>();

    public Stars()
    {
    }

    private Stars(List<Kept> stars)
    {
        stars.forEach(star -> kept.put(star.owner, star));
    }

    public static Stars get(MinecraftServer server)
    {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    /** The time every star goes by. */
    public static long now(MinecraftServer server)
    {
        return server.overworld().getGameTime();
    }

    /** A player's star, a cold seed included, or null while they have none. Whoever changes it calls {@link #setDirty()}. */
    public @Nullable Star of(@Nullable UUID owner)
    {
        var found = owner == null ? null : kept.get(owner);
        return found == null ? null : found.star;
    }

    /** Every star alight, with whose it is. */
    void forEachLit(BiConsumer<UUID, Star> told)
    {
        for (var star : kept.values())
        {
            if (star.star.lit())
                told.accept(star.owner, star.star);
        }
    }

    /** Sets a seed in a player's own void. @return whether there was room, one star being all it holds */
    public boolean seed(UUID owner)
    {
        if (kept.containsKey(owner))
            return false;
        kept.put(owner, new Kept(owner, new Star(), null));
        setDirty();
        return true;
    }

    /** Takes a player's star out of the world, for review. */
    public boolean forget(UUID owner)
    {
        claims.remove(owner);
        if (kept.remove(owner) == null)
            return false;
        setDirty();
        return true;
    }

    /** The covenant a star is opened to, or null. */
    public @Nullable UUID openedTo(UUID owner)
    {
        var found = kept.get(owner);
        return found == null ? null : found.openedTo;
    }

    /** Whether a player may feed a star and draw on it: its owner, or for one opened to their covenant any member while its owner still is one. */
    public boolean mayUse(MinecraftServer server, UUID player, UUID owner)
    {
        return Widening.reaches(server, player, owner, openedTo(owner));
    }

    /** Its owner opens it to their covenant or keeps it to themselves again, and is told which. */
    public void toggleSharing(ServerPlayer player, UUID owner)
    {
        var found = kept.get(owner);
        if (found == null)
            return;
        var outcome = Widening.toggle(player, owner, found.openedTo);
        if (!outcome.changed())
            return;
        found.openedTo = outcome.widenedTo();
        setDirty();
    }

    /**
     * One lance at a time tends a seed, so two never kindle it twice as fast nor let it falter twice as hard. One whose nursery came apart goes on letting its
     * seed falter only until another takes it up, and one that never had a nursery has no say in it.
     *
     * @param lance  what tells this lance from every other: where it hangs, its level included
     * @param formed whether its nursery stands
     * @return whether this one tends it
     */
    public boolean claim(UUID owner, Object lance, boolean formed, long now)
    {
        var claim = claims.get(owner);
        if (!formed)
            return claim != null && claim.lance().equals(lance);
        if (claim != null && !claim.lance().equals(lance) && now - claim.at() < CLAIM_TICKS)
            return false;
        claims.put(owner, new Claim(lance, now));
        return true;
    }
}
