package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.content.blight.BlessedContraptionItem;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.research.Discoveries;
import net.voxelindustry.voidheart.common.content.research.Knowledge;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What an overgrowth leaves whoever meets it knowing: how it could be closed, once they have stood near its flower, and that it was. */
public final class OvergrowthRewards
{
    public static final Identifier CLOSED = Identifier.fromNamespaceAndPath(MODID, "closed_overgrowth");

    /** How long after one closes that is credited, in ticks: what it says last is heard out first. */
    static final int CREDITED_AFTER = 100;

    private static final int    CHECK_TICKS = 40;
    /** How near an opened Monstrance somebody has to stand to learn from it, in blocks, and how near whoever is credited with what falls. */
    private static final double SEEN = 32, NEAR = 24;

    private OvergrowthRewards()
    {
    }

    static void register()
    {
        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            if (level.getGameTime() % CHECK_TICKS == 0)
                tick(level);
        });
    }

    private static void tick(ServerLevel level)
    {
        for (var overgrowth : OvergrowthState.get(level).overgrowths)
        {
            if (overgrowth.daughter != null || overgrowth.standing == null || overgrowth.age < MonstranceOpening.ENDS)
                continue;
            for (var player : level.players())
            {
                if (player.isSpectator() || !player.isAlive() || player.position().distanceTo(overgrowth.standing.position()) > SEEN)
                    continue;
                Milestone.MONSTRANCE_SEEN.reach(player);
                if (!Knowledge.of(level.getServer(), player.getUUID()).knowsBlueprint(Blueprints.FALLOW_GROUND) && BlessedContraptionItem.learn(player, Blueprints.FALLOW_GROUND))
                    player.sendOverlayMessage(Component.translatable(MODID + ".overgrowth.learned"));
            }
        }
    }

    static void budCut(ServerLevel level, BlockPos spot)
    {
        Milestone.GARDEN_BUD_CUT.reachNear(level, Vec3.atBottomCenterOf(spot), NEAR);
    }

    static void espalierFell(ServerLevel level, Vec3 at)
    {
        Milestone.ESPALIER_FELLED.reachNear(level, at, NEAR);
    }

    /** Closed for good: everyone near enough to have heard it say so. */
    static void closed(ServerLevel level, BlockPos spot)
    {
        for (var player : level.players())
            if (!player.isSpectator() && player.distanceToSqr(Vec3.atCenterOf(spot)) <= Monstrances.TOLD * Monstrances.TOLD)
                Discoveries.visit(player, CLOSED);
    }
}
