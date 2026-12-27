package net.voxelindustry.voidheart.common.content.scorpion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Whose scorpion is which, one to a player, and the dock each goes home to. A scorpion is given a new body each time it is folded, unfolded or called, so
 * whatever is left of it elsewhere, a machine in a chunk nobody has near or an item in a chest, is told apart and comes to nothing once it is found.
 * Pure and unit tested.
 */
public final class ScorpionBook
{
    /**
     * @param body the one body that is it, standing or folded
     * @param dock the last dock it stood on, where it goes home
     * @param lost whether it stands nowhere, and waits for its dock or the next one its owner sets down
     */
    public record Kept(UUID owner, UUID body, Optional<GlobalPos> dock, boolean lost)
    {
        public static final Codec<Kept> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("owner").forGetter(Kept::owner),
                UUIDUtil.CODEC.fieldOf("body").forGetter(Kept::body),
                GlobalPos.CODEC.optionalFieldOf("dock").forGetter(Kept::dock),
                Codec.BOOL.optionalFieldOf("lost", false).forGetter(Kept::lost)).apply(instance, Kept::new));

        private boolean livesAt(GlobalPos at)
        {
            return dock.isPresent() && dock.get().equals(at);
        }
    }

    private final Map<UUID, Kept> kept = new LinkedHashMap<>();

    public ScorpionBook(Collection<Kept> kept)
    {
        kept.forEach(one -> this.kept.put(one.owner(), one));
    }

    public List<Kept> all()
    {
        return List.copyOf(kept.values());
    }

    public @Nullable Kept of(UUID owner)
    {
        return kept.get(owner);
    }

    /** It has a new body, which is all there is of it from now on. A player without one has one from now on. */
    public void embody(UUID owner, UUID body)
    {
        var before = kept.get(owner);
        kept.put(owner, new Kept(owner, body, before == null ? Optional.empty() : before.dock(), false));
    }

    public boolean isCurrent(UUID owner, UUID body)
    {
        var one = kept.get(owner);
        return one != null && !one.lost() && one.body().equals(body);
    }

    /** It is gone from where it was; only its present body can be lost. */
    public boolean lose(UUID owner, UUID body)
    {
        if (!isCurrent(owner, body))
            return false;
        kept.put(owner, new Kept(owner, body, kept.get(owner).dock(), true));
        return true;
    }

    /** @return whether this dock wasn't its home already */
    public boolean settle(UUID owner, UUID body, GlobalPos dock)
    {
        if (!isCurrent(owner, body) || kept.get(owner).livesAt(dock))
            return false;
        kept.put(owner, new Kept(owner, body, Optional.of(dock), false));
        return true;
    }

    /** A dock was set down: a scorpion waiting for one with none of its own is to stand there. */
    public boolean docked(UUID owner, GlobalPos dock)
    {
        var one = kept.get(owner);
        if (one == null || !one.lost() || one.dock().isPresent())
            return false;
        kept.put(owner, new Kept(owner, one.body(), Optional.of(dock), true));
        return true;
    }

    /** A dock is gone, and is nobody's home any longer. */
    public boolean undocked(GlobalPos dock)
    {
        boolean any = false;
        for (var one : all())
        {
            if (!one.livesAt(dock))
                continue;
            kept.put(one.owner(), new Kept(one.owner(), one.body(), Optional.empty(), one.lost()));
            any = true;
        }
        return any;
    }

    /** Those lost whose dock this is, longest kept first. */
    public List<Kept> awaited(GlobalPos dock)
    {
        return all().stream().filter(one -> one.lost() && one.livesAt(dock)).toList();
    }

    /** Whose scorpion a dock calls for somebody: their own if this is its home or it has none, else a mate's that lives here. */
    public @Nullable Kept called(GlobalPos dock, UUID caller, Predicate<UUID> mate)
    {
        var own = kept.get(caller);
        if (own != null && (own.dock().isEmpty() || own.livesAt(dock)))
            return own;
        return all().stream().filter(one -> one.livesAt(dock) && mate.test(one.owner())).findFirst().orElse(null);
    }

    public boolean forget(UUID owner)
    {
        return kept.remove(owner) != null;
    }
}
