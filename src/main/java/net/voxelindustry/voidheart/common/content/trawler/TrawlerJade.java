package net.voxelindustry.voidheart.common.content.trawler;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.config.IPluginConfig;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Jade hand-off for the World Trawler's crown, called through EnergyJade: what keeps the cage from forming, the anchor in its bay or out, and how full
 * its hold is, in words.
 */
public final class TrawlerJade
{
    private static final Identifier UID = Identifier.fromNamespaceAndPath(MODID, "trawler");

    private TrawlerJade()
    {
    }

    public static void register(IWailaCommonRegistration registration)
    {
        registration.registerBlockDataProvider(new Server(), TrawlerCrownTile.class);
    }

    public static void registerClient(IWailaClientRegistration registration)
    {
        registration.registerBlockComponent(new Client(), TrawlerCrownBlock.class);
    }

    /**
     * @return 0 for an empty hold, 1 for some slots taken, 2 when every slot is
     */
    public static int holdLine(int taken)
    {
        if (taken == 0)
            return 0;
        return taken < TrawlerCrownTile.HOLD_SLOTS ? 1 : 2;
    }

    public static class Server implements IServerDataProvider<BlockAccessor>
    {
        @Override
        public void appendServerData(CompoundTag tag, BlockAccessor accessor)
        {
            if (!(accessor.getBlockEntity() instanceof TrawlerCrownTile crown))
                return;
            tag.putInt("problem", crown.getProblem().ordinal());
            tag.putBoolean("making", crown.makingProgress() > 0);
            tag.putBoolean("out", crown.isAnchorOut());
            var anchor = crown.getItem(TrawlerCrownTile.ANCHOR);
            tag.putBoolean("anchor", crown.isCurrent(anchor));
            tag.putInt("depth", TrawlAnchorItem.depth(anchor));
            int taken = 0;
            for (int slot = 0; slot < TrawlerCrownTile.HOLD_SLOTS; slot++)
            {
                if (!crown.getItem(slot).isEmpty())
                    taken++;
            }
            tag.putInt("taken", taken);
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
            if (!data.contains("problem"))
                return;

            var problem = TrawlerCrownTile.Problem.byOrdinal(data.getIntOr("problem", 0));
            if (problem != TrawlerCrownTile.Problem.NONE)
            {
                tooltip.add(Component.translatable(problem.key()).withStyle(ChatFormatting.RED));
                return;
            }
            if (data.getBooleanOr("anchor", false))
                tooltip.add(Component.translatable(MODID + ".jade.trawler.anchor_held",
                        Component.translatable(MODID + ".trawl_anchor.rings." + data.getIntOr("depth", 0))));
            else if (data.getBooleanOr("making", false))
                tooltip.add(Component.translatable(MODID + ".jade.trawler.making"));
            else if (data.getBooleanOr("out", false))
                tooltip.add(Component.translatable(MODID + ".jade.trawler.anchor_out"));
            tooltip.add(Component.translatable(MODID + ".jade.trawler.hold." + holdLine(data.getIntOr("taken", 0))));
        }

        @Override
        public Identifier getUid()
        {
            return UID;
        }
    }
}
