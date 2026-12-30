package net.voxelindustry.voidheart.compat.jade;

import net.minecraft.ChatFormatting;
import net.voxelindustry.voidheart.common.content.essence.EssenceReceivers;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.IEssenceReceiver;
import net.voxelindustry.voidheart.common.content.essence.RavenousCollectorTile;
import net.voxelindustry.voidheart.common.content.essence.RavenousRelayTile;
import org.jspecify.annotations.Nullable;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class RavenousRelayProvider implements IServerDataProvider<BlockAccessor>
{
    private static final Identifier RAVENOUS_RELAY = Identifier.fromNamespaceAndPath(MODID, "ravenous_relay");

    @Override
    public Identifier getUid()
    {
        return RAVENOUS_RELAY;
    }

    @Override
    public void appendServerData(CompoundTag tag, BlockAccessor accessor)
    {
        if (accessor.getBlockEntity() instanceof RavenousRelayTile relay)
        {
            if (relay.transmitted() != EssenceRegistry.EMPTY)
                tag.putString("transmittedName", relay.transmitted().translatableName());
            else
            {
                var reason = idleReason(relay);
                if (reason != null)
                    tag.putString("idleReason", reason);
            }
            tag.putInt("linkedCollectors", relay.linkedCollectors().size());
            tag.putInt("linkedStorages", relay.linkedReceivers().size());
            tag.putInt("linkedRelays", relay.linkedRelays().size());
        }
    }

    /**
     * Why an idle relay carries nothing, as far as it can tell from what it links itself, or null when it can't say.
     */
    private static @Nullable String idleReason(RavenousRelayTile relay)
    {
        if (relay.isBoundToBreach(core -> core.isHeldBySky() && core.isPaid()) && !feedsContravoidElsewhere(relay))
            return "sky_tear";
        boolean blocked = relay.blockedLinks() > 0;
        var level = relay.getLevel();
        if (relay.linkedCollectors().isEmpty() && relay.linkedRelays().isEmpty())
        {
            if (blocked)
                return "blocked";
            return feedsFromStore(relay) ? null : "no_collector";
        }

        if (!relay.linkedCollectors().isEmpty() && relay.linkedRelays().isEmpty())
        {
            boolean allEmpty = relay.linkedCollectors().stream().allMatch(pos -> !level.isLoaded(pos)
                    || !(level.getBlockEntity(pos) instanceof RavenousCollectorTile collector)
                    || collector.storage().isUnattuned() || collector.storage().amount() <= 0);
            if (allEmpty && !feedsFromStore(relay))
                return "collectors_empty";
        }
        return blocked ? "blocked" : null;
    }

    /**
     * Whether anything else it links, such as the cannon that shuts the sky tear, still wants Contravoid, so a paid breach isn't what it waits on.
     */
    private static boolean feedsContravoidElsewhere(RavenousRelayTile relay)
    {
        var level = relay.getLevel();
        return relay.linkedReceivers().stream().anyMatch(pos -> level.isLoaded(pos) && EssenceReceivers.at(level, pos) instanceof IEssenceReceiver receiver
                && !receiver.isStore() && receiver.spaceFor(EssenceRegistry.CONTRAVOID) > 0);
    }

    /**
     * A store and a machine linked together is a relay feeding the machine from the store, idle while the machine wants nothing, as is a store set
     * emptying linked beside others, idle while they have no room.
     */
    private static boolean feedsFromStore(RavenousRelayTile relay)
    {
        var level = relay.getLevel();
        boolean store = false;
        boolean machine = false;
        boolean emptying = false;
        for (var pos : relay.linkedReceivers())
        {
            if (!level.isLoaded(pos) || !(EssenceReceivers.at(level, pos) instanceof IEssenceReceiver receiver))
                continue;
            if (receiver.isStore())
            {
                store = true;
                emptying |= receiver.empties();
            }
            else
                machine = true;
        }
        // A store set emptying is a source of its own, feeding the other stores as well as machines
        return store && (machine || emptying);
    }

    public static class Client implements IBlockComponentProvider
    {
        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
        {
            var data = accessor.getServerData();
            if (!data.contains("linkedRelays"))
                return;

            if (data.contains("transmittedName"))
                tooltip.add(Component.translatable(MODID + ".jade.relay.transmitting", EssenceType.named(data.getStringOr("transmittedName", ""))));
            else if (data.contains("idleReason"))
                tooltip.add(Component.translatable(MODID + ".jade.relay.idle." + data.getStringOr("idleReason", "")).withStyle(ChatFormatting.YELLOW));
            else
                tooltip.add(Component.translatable(MODID + ".jade.relay.idle"));

            tooltip.add(Component.translatable(MODID + ".jade.relay.links",
                    data.getIntOr("linkedCollectors", 0), data.getIntOr("linkedStorages", 0), data.getIntOr("linkedRelays", 0)));
        }

        @Override
        public Identifier getUid()
        {
            return RAVENOUS_RELAY;
        }
    }
}
