package net.voxelindustry.voidheart.common.advancement;

import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationRoster;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.carving.CarvingKind;
import net.voxelindustry.voidheart.common.content.carving.CarvingReading;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Herbal;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Herbals;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Origin;
import net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBoss;
import net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBossState;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.body.Body;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.rune.FoughtLitanies;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimHalls;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimRelics;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimState;
import net.voxelindustry.voidheart.common.content.star.StarTrait;
import net.voxelindustry.voidheart.common.content.star.Stars;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.world.shores.ShoresFolio;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;

import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Grants the milestones whose moment may pass while the player is offline, once they are back: research settled for an absent owner, a weapon an
 * Officiant infused for the hoard, a cradle that finished growing with no one near. Those that are a standing state rather than a moment, such as belonging
 * to a covenant or having seen a boss fall, are reached here alone. Each is read from what the player now has, and only until the
 * advancement is earned.
 */
public final class MilestoneCatchUp
{
    private static final int INTERVAL = 40;

    private record CatchUp(Milestone milestone, Identifier advancement, Predicate<ServerPlayer> reached)
    {
    }

    private static final List<CatchUp> CATCH_UPS = List.of(
            new CatchUp(Milestone.RESEARCH, id("research"),
                    player -> Knowledge.of(player.level().getServer(), player.getUUID()).hasCompletedResearch()),
            new CatchUp(Milestone.RUBICON, id("rubicon"),
                    player -> Knowledge.of(player.level().getServer(), player.getUUID()).getCompleted().contains(Knowledge.RUBICON)),
            new CatchUp(Milestone.SIN_INFUSION, id("sin_infusion"),
                    player -> holds(player, stack -> stack.has(VoidHeartDataComponents.SIN))),
            new CatchUp(Milestone.CRYSTAL_HABIT, id("crystal_habit"),
                    player -> holds(player, stack ->
                    {
                        var habit = CrystalBundles.habitOf(stack);
                        return habit != CrystalHabit.NONE && habit != CrystalHabit.PLAIN;
                    })),
            // A making may close with its maker away
            new CatchUp(Milestone.CREATURE_MADE, id("abomination"),
                    player -> !AbominationRoster.get(player.level().getServer()).placesOf(player.getUUID()).isEmpty()),
            new CatchUp(Milestone.CREATURE_LARGE, id("abomination_large"), player -> keeps(player, design -> design.size() == FrameSize.LARGE)),
            new CatchUp(Milestone.CREATURE_ICHOR, id("abomination_ichor"), player -> keeps(player, design -> design.blood() == BloodTier.ICHOR)),
            new CatchUp(Milestone.CREATURE_FLESH, id("abomination_forms"), player -> keeps(player, design -> design.form() == FrameForm.FLESH)),
            new CatchUp(Milestone.CREATURE_EARTH, id("abomination_forms"), player -> keeps(player, design -> design.form() == FrameForm.EARTH)),
            new CatchUp(Milestone.CREATURE_METAL, id("abomination_forms"), player -> keeps(player, design -> design.form() == FrameForm.METAL)),
            new CatchUp(Milestone.CREATURE_WRAITH, id("abomination_forms"), player -> keeps(player, design -> design.form() == FrameForm.WRAITH)),
            // A glebe ripens whether its planter is there or not, and each gene it shows is saved as a discovery
            new CatchUp(Milestone.STRAIN_RIPENED, id("glebe_ripe"),
                    player -> Knowledge.of(player.level().getServer(), player.getUUID()).getDiscovered().stream()
                            .anyMatch(discovery -> discovery.getPath().startsWith("gene/"))),
            // Their Herbal keeps what was grafted, ripened and raised while they were away
            new CatchUp(Milestone.STRAIN_GRAFTED, id("glebe_graft"),
                    player -> herbal(player).grown().values().stream().anyMatch(origin -> origin.where() == Origin.Where.GRAFT)),
            new CatchUp(Milestone.HARMONY, id("glebe_harmony"), player -> !herbal(player).found().isEmpty()
                    && Knowledge.of(player.level().getServer(), player.getUUID()).getCompleted().contains(GlebeContent.HIDDEN_SEED)),
            new CatchUp(Milestone.BOWER, id("glebe_bower"), player -> !herbal(player).bowers().isEmpty()),
            new CatchUp(Milestone.MONSTRANCE_SEEN, id("monstrance"),
                    player -> Knowledge.of(player.level().getServer(), player.getUUID()).knowsBlueprint(Blueprints.FALLOW_GROUND)),
            // From here on nothing else reaches them: each is only a state the player is found in
            new CatchUp(Milestone.COVENANT, id("covenant"),
                    player -> !Covenants.matesOf(player.level().getServer(), player.getUUID()).isEmpty()),
            new CatchUp(Milestone.FOUGHT_LITANIES, id("fought_litanies"),
                    player -> FoughtLitanies.ALL.stream().allMatch(Knowledge.of(player.level().getServer(), player.getUUID())::knowsBlueprint)),
            new CatchUp(Milestone.DAEDALUS_CARVING, id("daedalus_carving"), player -> CarvingReading.hasRead(player, CarvingKind.DAEDALUS)),
            new CatchUp(Milestone.SHORES_MOSAIC, id("shores_mosaic"), player -> CarvingReading.hasRead(player, CarvingKind.SHORES)),
            new CatchUp(Milestone.SHORES_FOLIOS, id("shores_folios"),
                    player -> Arrays.stream(ShoresFolio.values()).allMatch(folio -> PilgrimState.get(player.level().getServer()).has(player.getUUID(), folio))),
            new CatchUp(Milestone.PILGRIM_RELIC, id("pilgrim_relic"),
                    player -> Arrays.stream(ShoresPilgrim.values()).map(PilgrimHalls::relic)
                            .anyMatch(relic -> !relic.isEmpty() && PilgrimRelics.carries(player, relic.getItem()))),
            // A star is fed whether its owner is there or not
            new CatchUp(Milestone.STAR_FAR, id("star_far"), player ->
            {
                var star = Stars.get(player.level().getServer()).of(player.getUUID());
                return star != null && star.words().size() == StarTrait.values().length;
            }),
            new CatchUp(Milestone.BODY_EXTENDED, id("body_extended"), player -> !Body.of(player).borne().isEmpty()),
            new CatchUp(Milestone.BODY_WHOLE, id("body_whole"), player -> Body.of(player).whole()),
            new CatchUp(Milestone.PALATINE_SENESCHAL, id("palatine_seneschal"), player -> saw(player, PalatineBoss.SENESCHAL)),
            new CatchUp(Milestone.PALATINE_FORGE, id("palatine_forge"), player -> saw(player, PalatineBoss.FORGE_MASTER)),
            new CatchUp(Milestone.PALATINE_QUICKENING, id("palatine_quickening"), player -> saw(player, PalatineBoss.QUICKENING)));

    private MilestoneCatchUp()
    {
    }

    public static void tick(MinecraftServer server)
    {
        if (server.getTickCount() % INTERVAL != 0)
            return;
        for (var player : server.getPlayerList().getPlayers())
        {
            for (var catchUp : CATCH_UPS)
            {
                var advancement = server.getAdvancements().get(catchUp.advancement());
                if (advancement == null || player.getAdvancements().getOrStartProgress(advancement).isDone())
                    continue;
                if (catchUp.reached().test(player))
                    catchUp.milestone().reach(player);
            }
        }
    }

    /** Whether a creature the player keeps, as it was last seen, was made so. */
    private static boolean keeps(ServerPlayer player, Predicate<AbominationDesign> made)
    {
        var roster = AbominationRoster.get(player.level().getServer());
        return roster.placesOf(player.getUUID()).values().stream()
                .anyMatch(body -> roster.lastSeen(body).filter(seen -> made.test(seen.design())).isPresent());
    }

    private static Herbal herbal(ServerPlayer player)
    {
        return Herbals.get(player.level().getServer()).of(player.getUUID());
    }

    private static boolean saw(ServerPlayer player, PalatineBoss boss)
    {
        return PalatineBossState.get(player.level().getServer()).saw(player.getUUID(), boss);
    }

    private static boolean holds(ServerPlayer player, Predicate<ItemStack> wanted)
    {
        for (var stack : player.getInventory())
            if (!stack.isEmpty() && wanted.test(stack))
                return true;
        return false;
    }

    private static Identifier id(String path)
    {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }
}
