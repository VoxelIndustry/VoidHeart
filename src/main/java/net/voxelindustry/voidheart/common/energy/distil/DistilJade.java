package net.voxelindustry.voidheart.common.energy.distil;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.energy.machine.MachinePower;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.config.IPluginConfig;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Jade hand-off for the Distilling Pit, called through EnergyJade. The Head shows its pace, its working catalyst, what it draws, and each band's
 * essence, coils and why it is cold; a tap shows the band it opens onto and what that band holds.
 */
public final class DistilJade
{
    private static final Identifier HEAD = Identifier.fromNamespaceAndPath(MODID, "pit_head");
    private static final Identifier TAP  = Identifier.fromNamespaceAndPath(MODID, "pit_tap");

    private DistilJade()
    {
    }

    public static void register(IWailaCommonRegistration registration)
    {
        registration.registerBlockDataProvider(new HeadServer(), PitHeadTile.class);
        registration.registerBlockDataProvider(new TapServer(), PitTapTile.class);
    }

    public static void registerClient(IWailaClientRegistration registration)
    {
        registration.registerBlockComponent(new HeadClient(), PitHeadBlock.class);
        registration.registerBlockComponent(new TapClient(), PitTapBlock.class);
    }

    private static Component essence(DistillRung rung)
    {
        return DistilKinds.essence(rung).named();
    }

    private static MutableComponent lang(String key, Object... args)
    {
        return Component.translatable(MODID + ".jade.pit." + key, args);
    }

    public static class HeadServer implements IServerDataProvider<BlockAccessor>
    {
        @Override
        public void appendServerData(CompoundTag tag, BlockAccessor accessor)
        {
            if (!(accessor.getBlockEntity() instanceof PitHeadTile head))
                return;
            tag.putInt("pace", head.pace().ordinal());
            var catalyst = head.catalyst();
            tag.putInt("catalyst", catalyst == null ? -1 : catalyst.ordinal());
            tag.putInt("catalystMinutes", catalyst == null ? 0 : (int) Math.ceil(head.catalystLeft() * catalyst.ticks() / 1200F));
            tag.putInt("slot", head.slot().getCount());
            tag.putBoolean("formed", head.formed());
            tag.putInt("power", head.power().ordinal());
            tag.putLong("drawn", head.drawn());
            tag.putFloat("node", head.nodeTaint());
            var bands = head.bands();
            var states = new int[bands.size()];
            var coils = new int[bands.size()];
            var asks = new long[bands.size()];
            for (int i = 0; i < bands.size(); i++)
            {
                states[i] = head.state(i).ordinal();
                coils[i] = bands.get(i).coils();
                asks[i] = head.ask(i);
            }
            tag.putIntArray("states", states);
            tag.putIntArray("coils", coils);
            tag.putLongArray("asks", asks);
        }

        @Override
        public Identifier getUid()
        {
            return HEAD;
        }
    }

    public static class HeadClient implements IBlockComponentProvider
    {
        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
        {
            var data = accessor.getServerData();
            if (!data.contains("pace"))
                return;
            if (!data.getBooleanOr("formed", false))
            {
                tooltip.add(lang("unformed").withStyle(ChatFormatting.RED));
                return;
            }

            var pace = DistillPace.values()[Math.clamp(data.getIntOr("pace", 0), 0, DistillPace.values().length - 1)];
            tooltip.add(lang("pace", Component.translatable(MODID + ".pit.pace." + pace.name().toLowerCase(java.util.Locale.ROOT))));

            var catalyst = data.getIntOr("catalyst", -1);
            if (catalyst >= 0 && catalyst < DistillCatalyst.values().length)
                tooltip.add(lang("catalyst", lang("catalyst." + DistillCatalyst.values()[catalyst].name().toLowerCase(java.util.Locale.ROOT)),
                        data.getIntOr("catalystMinutes", 0)));
            var waiting = data.getIntOr("slot", 0);
            if (waiting > 0)
                tooltip.add(lang("catalyst_waiting", waiting).withStyle(ChatFormatting.GRAY));

            var states = data.getIntArray("states").orElse(new int[0]);
            var coils = data.getIntArray("coils").orElse(new int[0]);
            var asks = data.getLongArray("asks").orElse(new long[0]);
            long asked = 0;
            for (int i = 0; i < states.length && i < DistillRung.values().length; i++)
            {
                var state = PitHeadTile.BandState.values()[Math.clamp(states[i], 0, PitHeadTile.BandState.values().length - 1)];
                var coilCount = i < coils.length ? coils[i] : 0;
                var line = lang("band", essence(DistillRung.ofBand(i)), lang("state." + state.name().toLowerCase(java.util.Locale.ROOT)), coilCount);
                tooltip.add(line.withStyle(state == PitHeadTile.BandState.RUNNING ? ChatFormatting.WHITE : ChatFormatting.GRAY));
                if (i < asks.length)
                    asked += asks[i];
            }

            var node = data.getFloatOr("node", -1);
            if (states.length > DistillRung.CONTRAVOID.band())
                tooltip.add(node < 0 ? lang("node.none").withStyle(ChatFormatting.GRAY) : lang("node." + nodeStage(node)));

            var power = MachinePower.byOrdinal(data.getIntOr("power", 0));
            if (asked > 0 || power != MachinePower.IDLE)
            {
                var drawn = lang("draw", data.getLongOr("drawn", 0), asked);
                tooltip.add(power.isStarved() ? drawn.withStyle(power == MachinePower.UNPOWERED ? ChatFormatting.RED : ChatFormatting.YELLOW) : drawn);
            }
        }

        @Override
        public Identifier getUid()
        {
            return HEAD;
        }
    }

    /**
     * @return how the deepest band reads its node, in words: clean below tainted, then stirring, then at full speed
     */
    static String nodeStage(float taint)
    {
        var factor = DistillTaint.factor(taint);
        if (factor <= 0)
            return "clean";
        return factor >= 1 ? "festering" : "tainted";
    }

    public static class TapServer implements IServerDataProvider<BlockAccessor>
    {
        @Override
        public void appendServerData(CompoundTag tag, BlockAccessor accessor)
        {
            if (!(accessor.getBlockEntity() instanceof PitTapTile tap))
                return;
            var band = tap.band();
            tag.putInt("band", band);
            if (band < 0)
                return;
            var rung = DistillRung.ofBand(band);
            var above = rung.above();
            tag.putInt("input", above == null ? 0 : tap.inputHeld());
            tag.putInt("output", tap.yields(DistilKinds.essence(rung)));
        }

        @Override
        public Identifier getUid()
        {
            return TAP;
        }
    }

    public static class TapClient implements IBlockComponentProvider
    {
        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
        {
            var data = accessor.getServerData();
            if (!data.contains("band"))
                return;
            var band = data.getIntOr("band", -1);
            if (band < 0 || band >= DistillRung.values().length)
            {
                tooltip.add(lang("tap.loose").withStyle(ChatFormatting.GRAY));
                return;
            }
            var rung = DistillRung.ofBand(band);
            tooltip.add(lang("tap.band", band + 1, essence(rung)));
            var above = rung.above();
            if (above != null)
                tooltip.add(lang("tap.input", data.getIntOr("input", 0), essence(above)));
            tooltip.add(lang("tap.output", data.getIntOr("output", 0), essence(rung)));
        }

        @Override
        public Identifier getUid()
        {
            return TAP;
        }
    }
}
