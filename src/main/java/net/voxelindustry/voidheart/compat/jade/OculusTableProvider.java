package net.voxelindustry.voidheart.compat.jade;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.render.conquest.WarTables;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableStructure;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableTile;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Why a table shows no land: asleep under redstone, which its synced view says, or too large to project, which is walked on the client once a second. One
 * with a Dominion Lens in it tells what it shows instead.
 */
public class OculusTableProvider implements IBlockComponentProvider
{
    private static final Identifier OCULUS_TABLE = Identifier.fromNamespaceAndPath(MODID, "oculus_table");
    private static final int SIZE_CHECK_TICKS = 20;

    private BlockPos checkedAt;
    private long     checkedTime = Long.MIN_VALUE;
    private boolean  tooLarge;

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
    {
        if (!(accessor.getBlockEntity() instanceof OculusTableTile table))
            return;
        // A lens set in it makes it a Reckoning, which shows no land on purpose
        if (table.getView().reckoning())
            return;
        if (table.getView().asleep())
        {
            tooltip.add(Component.translatable(MODID + ".jade.oculus_table.asleep").withStyle(ChatFormatting.YELLOW));
            return;
        }
        if (table.getView().dominion())
        {
            for (var line : WarTables.told(accessor.getPosition()))
                tooltip.add(line.text().copy().withColor(line.tone().color));
            return;
        }
        if (tooLarge(accessor))
            tooltip.add(Component.translatable(MODID + ".jade.oculus_table.too_large").withStyle(ChatFormatting.RED));
    }

    private boolean tooLarge(BlockAccessor accessor)
    {
        long now = accessor.getLevel().getGameTime();
        if (!accessor.getPosition().equals(checkedAt) || now - checkedTime >= SIZE_CHECK_TICKS || now < checkedTime)
        {
            checkedAt = accessor.getPosition().immutable();
            checkedTime = now;
            tooLarge = OculusTableStructure.footprint(accessor.getLevel(), checkedAt).isEmpty();
        }
        return tooLarge;
    }

    @Override
    public Identifier getUid()
    {
        return OCULUS_TABLE;
    }
}
