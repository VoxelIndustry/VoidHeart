package net.voxelindustry.voidheart.common.energy.pearl;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.energy.machine.MachinePower;
import net.voxelindustry.voidheart.common.energy.superfluid.SuperfluidBalance;
import net.voxelindustry.voidheart.common.energy.superfluid.SuperfluidRings;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.config.IPluginConfig;

import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Jade hand-off for the hanging pearl, called through EnergyJade. It says how far the pearl has grown in words, never a percentage, how many pearls
 * reinforce it, and what it lacks if it waits.
 */
public final class PearlJade
{
    private static final Identifier UID = Identifier.fromNamespaceAndPath(MODID, "hanging_rubrum_pearl");

    private PearlJade()
    {
    }

    public static void register(IWailaCommonRegistration registration)
    {
        registration.registerBlockDataProvider(new Server(), HangingPearlTile.class);
    }

    public static void registerClient(IWailaClientRegistration registration)
    {
        registration.registerBlockComponent(new Client(), HangingPearlBlock.class);
    }

    private static Component line(String key, Object... args)
    {
        return Component.translatable(MODID + ".jade.hanging_rubrum_pearl." + key, args);
    }

    public static class Server implements IServerDataProvider<BlockAccessor>
    {
        @Override
        public void appendServerData(CompoundTag tag, BlockAccessor accessor)
        {
            if (!(accessor.getBlockEntity() instanceof HangingPearlTile pearl))
                return;

            tag.putInt("stage", pearl.growth().stage().ordinal());
            tag.putInt("choir", pearl.choir().size());
            tag.putBoolean("fed", pearl.isFed());
            tag.putBoolean("thirsty", pearl.isFieryShort());
            tag.putInt("power", pearl.power().ordinal());
            tag.putInt("superfluid", pearl.superfluid());
            tag.putInt("vesselBelow", pearl.vesselBelow());
            if (pearl.pressEssence() != null)
            {
                tag.putString("pressEssence", pearl.pressEssence().toString());
                tag.putFloat("pressShare", pearl.pressShare());
            }
        }

        @Override
        public Identifier getUid()
        {
            return UID;
        }
    }

    public static class Client implements IBlockComponentProvider
    {
        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
        {
            var data = accessor.getServerData();
            if (!data.contains("stage"))
                return;

            var stage = PearlGrowth.Stage.byOrdinal(data.getIntOr("stage", 0));
            if (stage == PearlGrowth.Stage.MATURE)
            {
                var fill = SuperfluidRings.fill(data.getIntOr("superfluid", 0), SuperfluidBalance.PEARL_CAPACITY);
                if (fill == SuperfluidRings.Fill.EMPTY)
                    tooltip.add(line("stage.mature"));
                else
                {
                    tooltip.add(line("rings." + fill.getSerializedName()).copy().withStyle(ChatFormatting.AQUA));
                    tooltip.add(line("ringed"));
                }
                var pressed = data.getStringOr("pressEssence", "");
                if (!pressed.isEmpty())
                {
                    var essence = net.minecraft.resources.Identifier.parse(pressed);
                    float share = data.getFloatOr("pressShare", 0);
                    String amount = share < 0.25F ? "trace" : share < 0.6F ? "part" : share < 0.9F ? "most" : "full";
                    tooltip.add(Component.translatable("voidheart.jade.pearl.pressing",
                            Component.translatable("voidheart.aspect." + essence.getPath()),
                            Component.translatable("voidheart.jade.pearl.press." + amount)).withStyle(ChatFormatting.LIGHT_PURPLE));
                }
                // Only a pearl set up to press, with essence in its press or a vessel under it, says what it lacks to go on
                boolean vessel = data.getIntOr("vesselBelow", 0) > 0;
                if (!pressed.isEmpty() && !vessel)
                    tooltip.add(Component.translatable("voidheart.jade.pearl.no_vessel").withStyle(ChatFormatting.RED));
                if ((!pressed.isEmpty() || vessel) && data.getIntOr("superfluid", 0) < SuperfluidBalance.RING_UNITS)
                    tooltip.add(Component.translatable("voidheart.jade.pearl.no_ring").withStyle(ChatFormatting.RED));
                return;
            }
            tooltip.add(line("stage." + stage.name().toLowerCase(Locale.ROOT)));

            var choir = data.getIntOr("choir", 0);
            if (choir <= 0)
                tooltip.add(line("alone"));
            else if (choir + 1 >= PearlBalance.MAX_CHOIR)
                tooltip.add(line("full_choir", choir));
            else
                tooltip.add(line("choir", choir));

            if (data.getBooleanOr("thirsty", false))
                tooltip.add(line("thirsty"));
            var power = MachinePower.byOrdinal(data.getIntOr("power", 0));
            if (power == MachinePower.UNPOWERED)
                tooltip.add(line("unpowered"));
            else if (power == MachinePower.WEAK)
                tooltip.add(line("weak"));
        }

        @Override
        public Identifier getUid()
        {
            return UID;
        }
    }
}
