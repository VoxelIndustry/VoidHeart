package net.voxelindustry.voidheart.common.content.conquest.daylight;

import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.ResearchUnlocks;
import net.voxelindustry.voidheart.common.content.conquest.ConquestRewards;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationBlock;
import net.voxelindustry.voidheart.common.content.conquest.muster.PerchBlock;
import net.voxelindustry.voidheart.common.content.conquest.portal.ConquestCoreBlock;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableBlock;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.config.IPluginConfig;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Jade hand-off for whatever Firstlight is set in, called through EnergyJade: what it holds and does, or would do for whoever has some in hand. */
public final class DaylightJade implements IBlockComponentProvider
{
    private static final Identifier UID    = Identifier.fromNamespaceAndPath(MODID, "daylight");
    private static final int        COLOUR = 0xFFDD98;

    private DaylightJade()
    {
    }

    public static void registerClient(IWailaClientRegistration registration)
    {
        var told = new DaylightJade();
        registration.registerBlockComponent(told, StationBlock.class);
        registration.registerBlockComponent(told, PerchBlock.class);
        registration.registerBlockComponent(told, ConquestCoreBlock.class);
        registration.registerBlockComponent(told, OculusTableBlock.class);
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
    {
        var lit = Daylight.at(accessor.getLevel(), accessor.getPosition());
        if (lit != null)
            Daylight.told(lit.betterment(), lit.daylight(), Daylight.offered(accessor.getPlayer()) && ResearchUnlocks.knows(ConquestRewards.DAYLIGHT)).ifPresent(told -> tooltip.add(told.copy().withColor(COLOUR)));
    }

    @Override
    public Identifier getUid()
    {
        return UID;
    }
}
