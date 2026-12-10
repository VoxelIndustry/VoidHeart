package net.voxelindustry.voidheart.common.content.hoard;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.common.content.covenant.CovenantPayloads;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.works.ItemKnowing;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The covenant's log for one open hoard screen, server side. A member reads it from a Fold onto their covenant's hoard, or from a Reckoning. It sends
 * the newest events once the reader asks, older ones a page at a time as they scroll, and the events they hold again whenever the log changes.
 */
public final class HoardLogSession
{
    /** Events sent per page. */
    public static final int PAGE = 16;
    /** The most events sent again at once when the log changes; the reader asks again for older ones past it. */
    private static final int MOST_RESENT = 8 * PAGE;

    private final ServerPlayer player;
    private final int containerId;
    private final HoardKey key;
    private final boolean reckoning;

    private boolean announced;
    @Nullable
    private UUID shownCovenant;
    /** How many events the reader holds. */
    private int held;
    /** Whether the reader asked for the log, so it is sent again as it changes. */
    private boolean reading;
    private long sentVersion = -1;
    /** What the reader knew when the events they hold were sent, as what they have yet to learn is veiled. */
    private int sentKnowing;
    /** Where the events the reader holds end, which an ask for older ones must start from. */
    @Nullable
    private HoardLedger.Cursor sentEnd;

    HoardLogSession(ServerPlayer player, int containerId, HoardKey key, boolean reckoning)
    {
        this.player = player;
        this.containerId = containerId;
        this.key = key;
        this.reckoning = reckoning;
    }

    /**
     * @return the covenant whose log the reader may read here: theirs, when the screen shows its hoard or is a Reckoning
     */
    private @Nullable UUID covenant()
    {
        var mine = Covenants.of(player.level().getServer(), player.getUUID()).map(covenant -> covenant.id()).orElse(null);
        if (mine == null)
            return null;
        if (key.isCovenant())
            return key.id().equals(mine) ? mine : null;
        return reckoning ? mine : null;
    }

    /**
     * Tells the reader whether there is a log to read, and sends the events they hold again once it changed.
     */
    void broadcast()
    {
        var covenant = covenant();
        if (!announced || !Objects.equals(covenant, shownCovenant))
        {
            announced = true;
            shownCovenant = covenant;
            held = 0;
            reading = false;
            sentVersion = -1;
            sentEnd = null;
            send(true, List.of(), false);
            return;
        }
        if (covenant == null || !reading)
            return;
        if (stale())
            resend();
    }

    /**
     * @return whether the events the reader holds changed since they were sent, or would show otherwise now
     */
    private boolean stale()
    {
        var server = player.level().getServer();
        return HoardLogs.get(server).version(shownCovenant) != sentVersion || ItemKnowing.revision(server, player.getUUID()) != sentKnowing;
    }

    private void resend()
    {
        sendFrom(null, Math.min(Math.max(held, PAGE), MOST_RESENT));
    }

    /**
     * Sends the newest page, or the page after the cursor.
     */
    void ask(@Nullable HoardLedger.Cursor after)
    {
        if (shownCovenant == null)
            return;
        reading = true;
        // Asked from events since sent again, or about to be, it sends those first: the reader asks again from their new end
        if (after != null && (!after.equals(sentEnd) || stale()))
            resend();
        else
            sendFrom(after, PAGE);
    }

    private void sendFrom(@Nullable HoardLedger.Cursor after, int count)
    {
        var server = player.level().getServer();
        var logs = HoardLogs.get(server);
        var page = logs.of(shownCovenant).map(ledger -> ledger.page(after, count + 1)).orElse(List.of());
        sentVersion = logs.version(shownCovenant);
        sentKnowing = ItemKnowing.revision(server, player.getUUID());
        var more = page.size() > count;
        var events = new ArrayList<HoardLogPayloads.Event>();
        for (var event : more ? page.subList(0, count) : page)
            events.add(new HoardLogPayloads.Event(event.start(), event.day(), event.member(), CovenantPayloads.nameOf(server, event.member()),
                    event.lines().stream().map(this::line).toList()));
        held = after == null ? events.size() : held + events.size();
        if (!events.isEmpty())
            sentEnd = events.getLast().cursor();
        else if (after == null)
            sentEnd = null;
        send(after == null, events, more);
    }

    private HoardLogPayloads.Line line(HoardLedger.Line<com.mojang.datafixers.util.Either<net.fabricmc.fabric.api.transfer.v1.item.ItemVariant,
            net.voxelindustry.voidheart.common.content.essence.EssenceType>> line)
    {
        return line.subject().map(
                item -> ItemKnowing.knows(player.level().getServer(), player.getUUID(), item.getItem())
                        ? new HoardLogPayloads.Line(line.kind(), Optional.of(item), Optional.empty(), line.count())
                        : new HoardLogPayloads.Line(line.kind(), Optional.empty(), Optional.empty(), line.count()),
                aspect -> new HoardLogPayloads.Line(line.kind(), Optional.empty(), Optional.of(aspect.identifier()), line.count()));
    }

    private void send(boolean fresh, List<HoardLogPayloads.Event> events, boolean more)
    {
        ServerPlayNetworking.send(player, new HoardLogPayloads.Entries(containerId, shownCovenant != null, fresh, events, more));
    }
}
