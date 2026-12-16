package net.voxelindustry.voidheart.common.content.hoard;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.world.VoidPocketState;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The essence storages standing in pockets, which pour what they hold into their pocket's reserve, or once widened into its owner's covenant's, and
 * then show its fill. Each loaded storage is looked at once a second: one newly in a pocket joins, one already joined shows the reserve again, and one
 * whose reserve has changed, widened or kept again or its covenant left, leaves the old one with its share first.
 */
public final class ReserveVessels
{
    private static final int REFRESH_TICKS = 20;

    /**
     * A storage that can serve as a vessel of its pocket's reserve.
     */
    public interface Vessel
    {
        boolean isRemoved();

        /**
         * Joins the reserve of the pocket it stands in, if it has not, and shows the reserve's fill.
         */
        void refreshVessel(ServerLevel level, PocketHoard.Hoard hoard);

        ServerLevel serverLevel();

        BlockPos vesselPos();

        boolean isVessel();

        /**
         * @return the reserve it joined, or null if it has joined none, or joined its pocket owner's before covenants were kept
         */
        @Nullable
        HoardKey joinedTo();

        /**
         * @return the covenant its pocket's owner widened it to, or null while it is kept for them
         */
        @Nullable
        UUID widenedTo();

        /**
         * Leaves the reserve it joined, taking its share back into itself.
         */
        void leaveReserve();

        /**
         * Shows what it holds again once it left a reserve while still standing: its pillars or columns and the essence drawn in it.
         */
        void showHeld();
    }

    private static final Set<Vessel> LOADED = Collections.newSetFromMap(new WeakHashMap<>());

    private ReserveVessels()
    {
    }

    static void register()
    {
        ServerTickEvents.END_SERVER_TICK.register(ReserveVessels::tick);
    }

    public static void track(Vessel vessel)
    {
        LOADED.add(vessel);
    }

    /**
     * @return the hoard of the pocket a position in the void lies in
     */
    public static Optional<PocketHoard.Hoard> pocketAt(ServerLevel level, BlockPos pos)
    {
        if (level.dimension() != VoidHeart.VOID_WORLD_KEY)
            return Optional.empty();
        return VoidPocketState.getVoidPocketState(level).ownerAt(pos).map(owner -> PocketHoard.get(level.getServer()).of(owner));
    }

    /**
     * @return the hoard whose reserve a vessel joined, reading a vessel from before covenants as having joined its pocket owner's
     */
    public static Optional<PocketHoard.Hoard> joinedHoard(ServerLevel level, BlockPos pos, @Nullable HoardKey joinedTo)
    {
        return joinedTo != null ? Optional.of(PocketHoard.get(level.getServer()).of(joinedTo)) : pocketAt(level, pos);
    }

    /**
     * @return the hoard a storage at a position should pour into: its pocket owner's, their covenant's once widened, or none outside a pocket or once
     * they have left that covenant
     */
    public static Optional<HoardKey> targetOf(ServerLevel level, BlockPos pos, @Nullable UUID widenedTo)
    {
        if (level.dimension() != VoidHeart.VOID_WORLD_KEY)
            return Optional.empty();
        return VoidPocketState.getVoidPocketState(level).ownerAt(pos).flatMap(owner -> Widening.keyOf(level.getServer(), owner, widenedTo));
    }

    /**
     * Flips a storage between its pocket's owner and their covenant, for a player who sneak-clicked it.
     *
     * @return the covenant it is widened to after the click, or null if kept for its owner
     */
    @Nullable
    public static UUID toggle(Vessel vessel, ServerPlayer player)
    {
        var level = vessel.serverLevel();
        var owner = level.dimension() != VoidHeart.VOID_WORLD_KEY ? Optional.<UUID>empty() : VoidPocketState.getVoidPocketState(level).ownerAt(vessel.vesselPos());
        if (owner.isEmpty())
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".widening.outside"));
            return vessel.widenedTo();
        }
        var outcome = Widening.toggle(player, owner.get(), vessel.widenedTo());
        if (!outcome.changed())
            return vessel.widenedTo();
        // Its share goes back into it at once, and pours into the other reserve within a second
        vessel.leaveReserve();
        vessel.showHeld();
        return outcome.widenedTo();
    }

    /**
     * @return the reserve slot of a storage's face, index 0 for a single storage
     */
    public static PocketReserve.SlotId slot(BlockPos pos, int index)
    {
        return new PocketReserve.SlotId(pos.asLong(), index);
    }

    /**
     * @return how much of an aspect a vessel's emptying slots still hold together, which it gives out through the relays
     */
    public static int giving(PocketHoard.Hoard hoard, BlockPos pos, int slots, net.voxelindustry.voidheart.common.content.essence.EssenceType aspect)
    {
        long giving = 0;
        for (var index = 0; index < slots; index++)
        {
            var id = slot(pos, index);
            var slot = hoard.reserve().slots().get(id);
            if (slot != null && slot.aspect() == aspect)
                giving += hoard.reserve().emptyingShare(id);
        }
        return (int) Math.min(Integer.MAX_VALUE, giving);
    }

    private static void tick(MinecraftServer server)
    {
        if (server.getTickCount() % REFRESH_TICKS != 0 || LOADED.isEmpty())
            return;
        for (var vessel : List.copyOf(LOADED))
        {
            if (vessel.isRemoved() || vessel.serverLevel() == null)
            {
                LOADED.remove(vessel);
                continue;
            }
            var level = vessel.serverLevel();
            if (pocketAt(level, vessel.vesselPos()).isEmpty())
            {
                LOADED.remove(vessel);
                continue;
            }
            CovenantLook.show(level, vessel.vesselPos(), vessel.widenedTo() != null, false);
            var target = targetOf(level, vessel.vesselPos(), vessel.widenedTo());
            if (vessel.isVessel())
            {
                var joined = joinedHoard(level, vessel.vesselPos(), vessel.joinedTo()).map(PocketHoard.Hoard::key);
                if (!joined.equals(target))
                {
                    vessel.leaveReserve();
                    vessel.showHeld();
                }
            }
            target.ifPresent(key -> vessel.refreshVessel(level, PocketHoard.get(server).of(key)));
        }
    }
}
