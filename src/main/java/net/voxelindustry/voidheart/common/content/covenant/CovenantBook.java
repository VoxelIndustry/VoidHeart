package net.voxelindustry.voidheart.common.content.covenant;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Every covenant and every invitation still waiting, by the rules players join and leave them by. Pure, so it can be tested without a world.
 * <p>
 * Whoever sends the first invitation founds a covenant once it is accepted, and owns it: they name it, eject members and say who else may invite.
 * A player belongs to one covenant at most, and accepting another's invitation leaves the one they were in. The owner leaving dissolves it.
 */
public final class CovenantBook
{
    public static final int MAX_NAME_LENGTH = 32;

    public enum Outcome
    {
        DONE,
        SELF,
        ALREADY_MEMBER,
        ALREADY_INVITED,
        NOT_ALLOWED,
        NO_INVITATION,
        NOT_MEMBER,
        NO_COVENANT,
        BAD_NAME;

        public boolean done()
        {
            return this == DONE;
        }
    }

    /**
     * A covenant as it stands. The owner is always among the members.
     *
     * @param drawers the members the owner let draw from the covenant's hoard through the works, beside the owner
     */
    public record Covenant(UUID id, UUID owner, Optional<String> name, Set<UUID> members, Set<UUID> inviters, Set<UUID> drawers)
    {
        public static final Codec<Covenant> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.STRING_CODEC.fieldOf("id").forGetter(Covenant::id),
                UUIDUtil.STRING_CODEC.fieldOf("owner").forGetter(Covenant::owner),
                Codec.STRING.optionalFieldOf("name").forGetter(Covenant::name),
                UUIDUtil.STRING_CODEC.listOf().fieldOf("members").forGetter(covenant -> List.copyOf(covenant.members())),
                UUIDUtil.STRING_CODEC.listOf().optionalFieldOf("inviters", List.of()).forGetter(covenant -> List.copyOf(covenant.inviters())),
                UUIDUtil.STRING_CODEC.listOf().optionalFieldOf("drawers", List.of()).forGetter(covenant -> List.copyOf(covenant.drawers()))
        ).apply(instance, (id, owner, name, members, inviters, drawers) -> new Covenant(id, owner, name, new LinkedHashSet<>(members), new HashSet<>(inviters),
                new HashSet<>(drawers))));

        public Covenant(UUID id, UUID owner, Optional<String> name, Set<UUID> members, Set<UUID> inviters)
        {
            this(id, owner, name, members, inviters, new HashSet<>());
        }

        public boolean mayInvite(UUID player)
        {
            return owner.equals(player) || inviters.contains(player);
        }

        /**
         * @return whether the member's works may take from and craft into the covenant's hoard: its owner always, anyone else once the owner allowed it
         */
        public boolean mayDraw(UUID player)
        {
            return owner.equals(player) || members.contains(player) && drawers.contains(player);
        }
    }

    /** An invitation from one player to another, waiting until it is accepted, declined or withdrawn, through logouts. */
    public record Invitation(UUID from, UUID to)
    {
        public static final Codec<Invitation> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.STRING_CODEC.fieldOf("from").forGetter(Invitation::from),
                UUIDUtil.STRING_CODEC.fieldOf("to").forGetter(Invitation::to)
        ).apply(instance, Invitation::new));
    }

    public static final Codec<CovenantBook> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Covenant.CODEC.listOf().fieldOf("covenants").forGetter(book -> List.copyOf(book.covenants.values())),
            Invitation.CODEC.listOf().optionalFieldOf("invitations", List.of()).forGetter(book -> List.copyOf(book.invitations))
    ).apply(instance, CovenantBook::new));

    private final Map<UUID, Covenant> covenants   = new HashMap<>();
    private final Map<UUID, UUID>     memberships = new HashMap<>();
    private final Set<Invitation>     invitations = new LinkedHashSet<>();

    public CovenantBook()
    {
    }

    private CovenantBook(List<Covenant> covenants, List<Invitation> invitations)
    {
        for (var covenant : covenants)
        {
            // A save that holds a player in two covenants, or lost its owner from the members, is mended rather than trusted
            if (memberships.containsKey(covenant.owner()))
                continue;
            var members = new LinkedHashSet<UUID>();
            members.add(covenant.owner());
            for (var member : covenant.members())
            {
                if (!memberships.containsKey(member))
                    members.add(member);
            }
            var inviters = new HashSet<>(covenant.inviters());
            inviters.retainAll(members);
            inviters.remove(covenant.owner());
            var drawers = new HashSet<>(covenant.drawers());
            drawers.retainAll(members);
            drawers.remove(covenant.owner());
            var mended = new Covenant(covenant.id(), covenant.owner(), covenant.name(), members, inviters, drawers);
            this.covenants.put(mended.id(), mended);
            members.forEach(member -> memberships.put(member, mended.id()));
        }
        for (var invitation : invitations)
        {
            if (!invitation.from().equals(invitation.to()))
                this.invitations.add(invitation);
        }
    }

    public Optional<Covenant> of(UUID player)
    {
        var id = memberships.get(player);
        return id == null ? Optional.empty() : Optional.ofNullable(covenants.get(id));
    }

    public Optional<Covenant> byId(UUID id)
    {
        return Optional.ofNullable(covenants.get(id));
    }

    /** A player is allied with themselves, and with every member of their covenant. */
    public boolean allied(UUID player, UUID other)
    {
        if (player.equals(other))
            return true;
        var id = memberships.get(player);
        return id != null && id.equals(memberships.get(other));
    }

    /** Everyone a player counts as a mate, themselves left out. */
    public Set<UUID> matesOf(UUID player)
    {
        var mates = new LinkedHashSet<UUID>();
        of(player).ifPresent(covenant -> mates.addAll(covenant.members()));
        mates.remove(player);
        return mates;
    }

    public List<Invitation> invitationsTo(UUID player)
    {
        return invitations.stream().filter(invitation -> invitation.to().equals(player)).toList();
    }

    public List<Invitation> invitationsFrom(UUID player)
    {
        return invitations.stream().filter(invitation -> invitation.from().equals(player)).toList();
    }

    public Collection<Covenant> covenants()
    {
        return List.copyOf(covenants.values());
    }

    /**
     * Who belonged to a covenant at one reading of the book.
     */
    public record Roll(UUID owner, Set<UUID> members)
    {
    }

    /**
     * What changed for a covenant between two readings of the book.
     *
     * @param left      who is no longer in it, everyone it had if it dissolved
     * @param dissolved whether it is gone
     */
    public record Parting(UUID covenant, UUID owner, Set<UUID> left, boolean dissolved)
    {
    }

    /**
     * @return every covenant's owner and members as they stand, copied, to compare a later reading with
     */
    public Map<UUID, Roll> rolls()
    {
        var rolls = new HashMap<UUID, Roll>();
        covenants.forEach((id, covenant) -> rolls.put(id, new Roll(covenant.owner(), Set.copyOf(covenant.members()))));
        return rolls;
    }

    /**
     * @return each covenant that lost members or dissolved since the book read as the rolls given
     */
    public List<Parting> partingsSince(Map<UUID, Roll> before)
    {
        var partings = new ArrayList<Parting>();
        before.forEach((id, roll) ->
        {
            var now = covenants.get(id);
            if (now == null)
            {
                partings.add(new Parting(id, roll.owner(), roll.members(), true));
                return;
            }
            var left = new LinkedHashSet<>(roll.members());
            left.removeAll(now.members());
            if (!left.isEmpty())
                partings.add(new Parting(id, roll.owner(), left, false));
        });
        return partings;
    }

    /**
     * Invites a player. Someone in no covenant may invite and founds one once it is accepted; in a covenant, only its owner and those they allowed.
     */
    public Outcome invite(UUID from, UUID to)
    {
        if (from.equals(to))
            return Outcome.SELF;
        if (allied(from, to))
            return Outcome.ALREADY_MEMBER;
        if (!mayInvite(from))
            return Outcome.NOT_ALLOWED;
        if (!invitations.add(new Invitation(from, to)))
            return Outcome.ALREADY_INVITED;
        return Outcome.DONE;
    }

    /**
     * Accepts an invitation, leaving the covenant the player was in. An inviter in no covenant founds one with the player; one who lost the right to
     * invite since leaves the invitation void.
     */
    public Outcome accept(UUID to, UUID from)
    {
        var invitation = new Invitation(from, to);
        if (!invitations.contains(invitation))
            return Outcome.NO_INVITATION;
        invitations.remove(invitation);
        if (!mayInvite(from))
            return Outcome.NOT_ALLOWED;
        if (allied(from, to))
            return Outcome.ALREADY_MEMBER;

        leave(to);
        var covenant = of(from).orElseGet(() -> found(from));
        covenant.members().add(to);
        memberships.put(to, covenant.id());
        return Outcome.DONE;
    }

    public Outcome decline(UUID to, UUID from)
    {
        return invitations.remove(new Invitation(from, to)) ? Outcome.DONE : Outcome.NO_INVITATION;
    }

    public Outcome withdraw(UUID from, UUID to)
    {
        return invitations.remove(new Invitation(from, to)) ? Outcome.DONE : Outcome.NO_INVITATION;
    }

    /** Leaves the player's covenant. The owner leaving dissolves it, and every member goes free. */
    public Outcome leave(UUID player)
    {
        var covenant = of(player).orElse(null);
        if (covenant == null)
            return Outcome.NO_COVENANT;
        if (covenant.owner().equals(player))
        {
            dissolve(covenant);
            return Outcome.DONE;
        }
        drop(covenant, player);
        return Outcome.DONE;
    }

    /** The owner sends a member away. */
    public Outcome eject(UUID owner, UUID member)
    {
        var covenant = owned(owner);
        if (covenant == null)
            return Outcome.NOT_ALLOWED;
        if (owner.equals(member))
            return Outcome.SELF;
        if (!covenant.members().contains(member))
            return Outcome.NOT_MEMBER;
        drop(covenant, member);
        return Outcome.DONE;
    }

    /** The owner names the covenant, or clears its name with a blank one. */
    public Outcome rename(UUID owner, @Nullable String name)
    {
        var covenant = owned(owner);
        if (covenant == null)
            return Outcome.NOT_ALLOWED;
        var trimmed = name == null ? "" : name.strip();
        if (trimmed.length() > MAX_NAME_LENGTH || trimmed.chars().anyMatch(Character::isISOControl))
            return Outcome.BAD_NAME;
        replace(new Covenant(covenant.id(), covenant.owner(), trimmed.isEmpty() ? Optional.empty() : Optional.of(trimmed), covenant.members(),
                covenant.inviters(), covenant.drawers()));
        return Outcome.DONE;
    }

    /** The owner lets a member invite others, or takes that back. Taking it back withdraws the invitations the member sent. */
    public Outcome allowInvites(UUID owner, UUID member, boolean allowed)
    {
        var covenant = owned(owner);
        if (covenant == null)
            return Outcome.NOT_ALLOWED;
        if (owner.equals(member))
            return Outcome.SELF;
        if (!covenant.members().contains(member))
            return Outcome.NOT_MEMBER;
        if (allowed)
            covenant.inviters().add(member);
        else
        {
            covenant.inviters().remove(member);
            invitations.removeIf(invitation -> invitation.from().equals(member));
        }
        return Outcome.DONE;
    }

    /** The owner lets a member draw from the covenant's hoard through the works, or takes that back. A new member starts without it. */
    public Outcome allowDrawing(UUID owner, UUID member, boolean allowed)
    {
        var covenant = owned(owner);
        if (covenant == null)
            return Outcome.NOT_ALLOWED;
        if (owner.equals(member))
            return Outcome.SELF;
        if (!covenant.members().contains(member))
            return Outcome.NOT_MEMBER;
        if (allowed)
            covenant.drawers().add(member);
        else
            covenant.drawers().remove(member);
        return Outcome.DONE;
    }

    private boolean mayInvite(UUID player)
    {
        return of(player).map(covenant -> covenant.mayInvite(player)).orElse(true);
    }

    private @Nullable Covenant owned(UUID owner)
    {
        return of(owner).filter(covenant -> covenant.owner().equals(owner)).orElse(null);
    }

    private Covenant found(UUID owner)
    {
        var members = new LinkedHashSet<UUID>();
        members.add(owner);
        var covenant = new Covenant(UUID.randomUUID(), owner, Optional.empty(), members, new HashSet<>());
        covenants.put(covenant.id(), covenant);
        memberships.put(owner, covenant.id());
        return covenant;
    }

    private void dissolve(Covenant covenant)
    {
        covenants.remove(covenant.id());
        for (var member : new ArrayList<>(covenant.members()))
        {
            memberships.remove(member);
            // Invitations sent in its name would found new covenants nobody asked for
            invitations.removeIf(invitation -> invitation.from().equals(member));
        }
    }

    private void drop(Covenant covenant, UUID member)
    {
        covenant.members().remove(member);
        covenant.inviters().remove(member);
        covenant.drawers().remove(member);
        memberships.remove(member);
        invitations.removeIf(invitation -> invitation.from().equals(member));
    }

    private void replace(Covenant covenant)
    {
        covenants.put(covenant.id(), covenant);
    }
}
