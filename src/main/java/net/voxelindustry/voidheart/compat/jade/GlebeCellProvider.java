package net.voxelindustry.voidheart.compat.jade;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Glebe;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeRootBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.GlebeStoreys;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.Pressure;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Herbals;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a glebe cell shows of its strain, read from its block state: how ripe it is, what feeds it and, once grown, what it gives. The server says what the
 * viewer and their covenant call its strain, its temper unless it leaves creatures be, whether it is a sport and what of the place shaped it, which genes the place asks
 * its sports for, and whether it holds all the ground it can. Its other genes only show in what it does, or on a scion cut from it. The server also says
 * whether the cell is fed, so a cell waiting on its feed, such as a Void-fed one whose pylons give too little, says so, which strain of its side lends it
 * its feed or binds it, whether an Armed one is raising a head or a clump's its bloom, and where a strain whose roots bring its sap up in one place does so.
 */
public class GlebeCellProvider implements IBlockComponentProvider
{
    private static final String FED = "fed";
    private static final String LENT = "lent";
    private static final String BOUND = "bound";
    private static final String LEAVES_HEAD = "leaves_head";
    private static final String TAP = "tap";
    private static final String BROUGHT = "brought";
    private static final String NAME = "name";
    private static final String TEMPER = "temper";
    private static final String SPORT = "sport";
    private static final String SHAPED = "shaped";
    private static final String LEANS = "leans";
    private static final String RESTING = "resting";

    private static final Identifier UID = Identifier.fromNamespaceAndPath(MODID, "glebe_cell");

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
    {
        var state = accessor.getBlockState();
        if (!(state.getBlock() instanceof GlebeCellBlock))
            return;
        int stage = state.getValue(GlebeCellBlock.STAGE);
        var data = accessor.getServerData();
        boolean sport = data.getBooleanOr(SPORT, false);
        var name = data.getStringOr(NAME, "");
        if (!name.isEmpty())
            tooltip.add(Component.translatable(sport ? "voidheart.jade.glebe.named_sport" : "voidheart.jade.glebe.named", name).withStyle(ChatFormatting.WHITE));
        else if (sport)
            tooltip.add(Component.translatable("voidheart.jade.glebe.sport").withStyle(ChatFormatting.WHITE));
        var shaped = data.getStringOr(SHAPED, "");
        if (!shaped.isEmpty())
            tooltip.add(Component.translatable("voidheart.jade.glebe.shaped", listed(shaped, id -> Component.translatable(Pressure.byId(id).nameKey())))
                    .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("voidheart.jade.glebe.stage." + stage).withStyle(stage == 2 ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        var feed = Allele.of(Locus.FEED).get(state.getValue(GlebeCellBlock.FEED));
        tooltip.add(Component.translatable("voidheart.jade.glebe.feed", allele(feed)).withStyle(ChatFormatting.GRAY));
        var lent = data.getStringOr(LENT, "");
        if (!lent.isEmpty())
            tooltip.add(Component.translatable("voidheart.jade.glebe.lent." + lent).withStyle(ChatFormatting.DARK_AQUA));
        if (data.getBooleanOr(BOUND, false))
            tooltip.add(Component.translatable("voidheart.jade.glebe.bound").withStyle(ChatFormatting.DARK_AQUA));
        var yield = GlebeCellBlock.yieldOf(state);
        if (stage > 0 && yield == Allele.ARMED)
            tooltip.add(armed(state, accessor.getServerData()));
        else if (stage > 0 && yield != Allele.NOTHING)
            tooltip.add(Component.translatable("voidheart.jade.glebe.yield", allele(yield)).withStyle(ChatFormatting.GRAY));
        if (yield == Allele.ESSENCE && data.contains(LEAVES_HEAD))
            tooltip.add(bloom(stage, data.getBooleanOr(LEAVES_HEAD, false)));
        if (data.contains(TAP))
            tooltip.add(Component.translatable("voidheart.jade.glebe.tap" + (data.getBooleanOr(TAP, false) ? "" : ".dry"))
                    .withStyle(data.getBooleanOr(TAP, false) ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        var temper = Allele.byName(data.getStringOr(TEMPER, ""));
        if (temper != null)
            tooltip.add(allele(temper).copy().withStyle(ChatFormatting.GRAY));
        // The state can't name an addon's yield, so the server does
        var brought = Allele.byName(data.getStringOr(BROUGHT, ""));
        if (stage > 0 && brought != null)
            tooltip.add(Component.translatable("voidheart.jade.glebe.yield", allele(brought)).withStyle(ChatFormatting.GRAY));
        if (data.contains(FED) && !data.getBooleanOr(FED, true))
            tooltip.add(Component.translatable(feed == Allele.VOID ? "voidheart.jade.glebe.unfed.void" : "voidheart.jade.glebe.unfed").withStyle(ChatFormatting.RED));
        if (data.getBooleanOr(RESTING, false))
            tooltip.add(Component.translatable("voidheart.jade.glebe.resting").withStyle(ChatFormatting.GRAY));
        var leans = data.getStringOr(LEANS, "");
        if (!leans.isEmpty())
            tooltip.add(Component.translatable("voidheart.jade.glebe.leans", listed(leans, id -> allele(Allele.byName(id)))).withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    private static Component listed(String ids, java.util.function.Function<String, Component> name)
    {
        return net.minecraft.network.chat.ComponentUtils.formatList(java.util.List.of(ids.split(" ")), Component.literal(", "), name);
    }

    /** Whether an Armed cell's head is ready to strike, on its way or left to another; without the server's word, only that it is Armed. */
    private static Component armed(BlockState state, CompoundTag data)
    {
        if (state.getValue(GlebeCellBlock.STAGE) == 2)
            return Component.translatable("voidheart.jade.glebe.head." + (state.getValue(GlebeCellBlock.YIELD) == GlebeCellBlock.GREAT ? "great" : "ready"))
                    .withStyle(ChatFormatting.GOLD);
        if (!data.contains(LEAVES_HEAD))
            return allele(Allele.ARMED).copy().withStyle(ChatFormatting.GRAY);
        return Component.translatable("voidheart.jade.glebe.head." + (data.getBooleanOr(LEAVES_HEAD, false) ? "beside" : "rising")).withStyle(ChatFormatting.GRAY);
    }

    /** Whether a cell of a clump that raises one bloom bears it, will or leaves it to another. */
    private static Component bloom(int stage, boolean left)
    {
        return Component.translatable("voidheart.jade.glebe.bloom." + (left ? "beside" : stage == 2 ? "open" : "rising"))
                .withStyle(stage == 2 && !left ? ChatFormatting.GOLD : ChatFormatting.GRAY);
    }

    /** The server's half: whether the cell is fed and, of a strain that raises heads or blooms, whether it leaves its own to another. */
    public static class Data implements IServerDataProvider<BlockAccessor>
    {
        @Override
        public void appendServerData(CompoundTag tag, BlockAccessor accessor)
        {
            if (accessor.getLevel() instanceof ServerLevel level && GlebeState.growsIn(level))
            {
                var fed = GlebeState.get(level).fedAt(level, accessor.getPosition());
                if (fed != null)
                    tag.putBoolean(FED, fed);
                var lender = GlebeState.get(level).lenderAt(level, accessor.getPosition());
                if (lender != null)
                    tag.putString(LENT, lender == GlebeStoreys.Lender.CANOPY ? "canopy" : accessor.getBlock() instanceof GlebeRootBlock ? "along" : "root");
                if (GlebeState.get(level).boundAt(level, accessor.getPosition()))
                    tag.putBoolean(BOUND, true);
                var glebe = GlebeState.get(level).glebe();
                var cell = glebe.cell(accessor.getPosition().asLong());
                var planting = cell == null ? null : glebe.planting(cell.planting());
                if (planting != null)
                {
                    var name = Herbals.nameOf(level.getServer(), accessor.getPlayer().getUUID(), planting.genome());
                    if (name != null)
                        tag.putString(NAME, name);
                    var temper = planting.genome().expressed(Locus.TEMPER);
                    if (temper != Allele.INERT)
                        tag.putString(TEMPER, temper.name());
                    tag.putBoolean(SPORT, glebe.isSport(planting));
                    if (!planting.shaped().isEmpty())
                        tag.putString(SHAPED, planting.shaped().stream().distinct().map(Pressure::id).collect(java.util.stream.Collectors.joining(" ")));
                    var steadiness = planting.genome().expressed(Locus.STEADINESS);
                    var leans = steadiness == Allele.FIXED || steadiness == Allele.BARREN ? java.util.List.<Pressure>of()
                                : GlebeState.get(level).pressures(level, accessor.getPosition());
                    if (!leans.isEmpty())
                        tag.putString(LEANS, leans.stream().map(pressure -> pressure.asks(planting.genome()).name()).collect(java.util.stream.Collectors.joining(" ")));
                    var lineage = glebe.lineage(planting.lineage());
                    tag.putBoolean(RESTING, lineage != null && lineage.count() >= lineage.reach());
                }
                if (planting != null && planting.genome().expressed(Locus.YIELD).brought() != null)
                    tag.putString(BROUGHT, planting.genome().expressed(Locus.YIELD).name());
                var leavesHead = GlebeState.get(level).leavesHeadAt(level, accessor.getPosition());
                if (leavesHead != null)
                    tag.putBoolean(LEAVES_HEAD, leavesHead);
                if (planting != null && glebe.tapOf(planting.id()) == accessor.getPosition().asLong())
                    tag.putBoolean(TAP, glebe.tapped(planting.id()) != Glebe.NOWHERE);
            }
        }

        @Override
        public Identifier getUid()
        {
            return UID;
        }
    }

    private static Component allele(Allele allele)
    {
        return Component.translatable(allele.nameKey());
    }

    @Override
    public Identifier getUid()
    {
        return UID;
    }
}
