package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.locale.Language;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.content.altar.AltarIngredients;
import net.voxelindustry.voidheart.common.content.athanor.AthanorTile;
import net.voxelindustry.voidheart.common.content.athanor.CrucibleTile;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageTile;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeSapItem;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.SapTemper;
import net.voxelindustry.voidheart.common.content.oil.BarbedEffect;
import net.voxelindustry.voidheart.common.content.oil.OilCoating;
import net.voxelindustry.voidheart.common.content.oil.OilType;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.RecipeSheet;
import net.voxelindustry.voidheart.common.content.works.StationKind;
import net.voxelindustry.voidheart.common.content.works.WorksCatalogue;
import net.voxelindustry.voidheart.common.content.works.WorksPlan;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import org.jspecify.annotations.Nullable;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Sap keeps its strain's temper: drawn from a cell of each it stacks with sap alike and no other, the athanor brews each oil from its own sap alone and
 * graving ink from any, and the works plan the same. Barbed Oil hurts what moves and spares what stands still, never faster for quicker blows; Lulling Oil
 * weakens and dulls, only weakens a warden, and does nothing to a Dragoon.
 */
public class GlebeSapOilsClientTest implements FabricClientGameTest
{
    private static final int      FEET      = FLAT_FEET;
    private static final BlockPos INTAKE    = new BlockPos(0, FEET, 20);
    private static final BlockPos CORE      = INTAKE.above();
    private static final BlockPos RELAY     = INTAKE.offset(-3, 0, -3);
    /** Each brew's essences, held in a vat each beside the relay. */
    private static final Map<BlockPos, EssenceType> VATS = Map.of(RELAY.west(2), EssenceRegistry.STILLNESS, RELAY.north(2), EssenceRegistry.SUFFERING,
            RELAY.offset(-2, 0, 2), EssenceRegistry.OFFERING);
    private static final List<BlockPos> CRUCIBLES = List.of(CORE.east(), CORE.west(), CORE.south());

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                freezeTime(server, "noon");
                server.runCommand("gamemode creative @a");
                server.runCommand("gamerule random_tick_speed 0");
                server.runCommand("gamerule show_advancement_messages false");
                server.runOnServer(minecraft ->
                {
                    for (var research : new String[] { "first_furrow", "lammas", "rooting_oil", "sulfur_rite", "tria_prima", "walking_garden" })
                        knowledge(minecraft).grant(id(research));
                    Knowledge.sendSnapshot(player(minecraft));
                });
                drawn(context, server);
                planned(server);
                brewed(context, server);
                barbed(context, server);
                lulling(context, server);
                looks(context, server);
            }
            finally
            {
                server.runCommand("gamemode creative @a");
                restoreClient(context, server, saved);
            }
        }
    }

    private static Genome strain(Allele temper)
    {
        return Genome.pure(Allele.CARPET, Allele.SESSILE, Allele.LIGHT, Allele.SAP, temper, Allele.YIELDS, Allele.FIXED);
    }

    private static @Nullable SapTemper kept(Allele temper)
    {
        return SapTemper.of(strain(temper));
    }

    /** A bottle filled at a ripe cell of each temper, by use as a player's. */
    private static void drawn(ClientGameTestContext context, TestServerContext server)
    {
        // An Inert strain last, so the works, looking to what is grown first, come to plain sap last
        var tempers = Allele.of(Locus.TEMPER).reversed();
        server.runCommand("fill -4 " + FLAT_GROUND + " -4 48 " + FLAT_GROUND + " 4 grass_block");
        tpFlying(server, 20.5, FEET + 3, -5.5);
        server.runOnServer(minecraft ->
        {
            for (int i = 0; i < tempers.size(); i++)
                expect(GlebeState.get(minecraft.overworld()).plant(minecraft.overworld(), strain(tempers.get(i)), new BlockPos(i * 8, FEET, 0), player(minecraft).getUUID()) != null,
                        "a " + tempers.get(i) + " strain didn't take");
        });
        server.runCommand("voidheart glebe grow 30");
        context.waitTicks(5);
        server.runCommand("gamemode survival @a");
        for (int i = 0; i < tempers.size(); i++)
        {
            var temper = tempers.get(i);
            var cell = new BlockPos(i * 8, FEET, 0);
            tp(server, cell.getX() + 0.5, FEET, -1.5);
            context.waitTicks(3);
            server.runOnServer(minecraft ->
            {
                var player = player(minecraft);
                player.getInventory().clearContent();
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
                useOn(player, cell);
                var sap = GlebeSapItem.keeping(kept(temper));
                expect(player.getInventory().contains(stack -> ItemStack.isSameItemSameComponents(stack, sap)), "a " + temper + " cell gave " + player.getInventory().getNonEquipmentItems());
                var ops = minecraft.registryAccess().createSerializationContext(NbtOps.INSTANCE);
                var read = ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, sap).getOrThrow()).getOrThrow();
                expect(ItemStack.isSameItemSameComponents(sap, read), temper + " sap no longer stacks once saved");
                player.getInventory().clearContent();
            });
        }
        server.runCommand("gamemode creative @a");
        expect(context.computeOnClient(minecraft -> List.of(SapTemper.values()).stream().allMatch(temper ->
                Language.getInstance().has("item.voidheart.glebe_sap." + temper.getSerializedName())
                && Language.getInstance().has("voidheart.glebe_sap." + temper.getSerializedName() + ".lore"))), "a sap has no name or lore line");
    }

    /** The kinds of sap the works would gather to make something with all but sap held, and some sap of one temper or none. */
    private static List<ItemVariant> gathered(MinecraftServer minecraft, ItemLike wanted, @Nullable SapTemper held)
    {
        var stock = new HashMap<ItemVariant, Long>();
        for (var item : new ItemLike[] { Items.GLASS_BOTTLE, Items.SULFUR, VoidHeartItems.QUICKSILVER, VoidHeartItems.OBSIDIAN_SHARD, Items.DECORATED_POT, VoidHeartBlocks.VOIDSTONE_POLISHED,
                VoidHeartItems.COVETOUS_COPPER_INGOT, VoidHeartItems.VOID_AMALGAM })
            stock.put(ItemVariant.of(item), 16L);
        if (held != null)
            stock.put(ItemVariant.of(GlebeSapItem.keeping(held)), 2L);
        var catalogue = WorksCatalogue.of(minecraft, player(minecraft).getUUID(), EnumSet.allOf(StationKind.class), Set.of(), stock);
        var plan = WorksPlan.plan(catalogue.lookup(), stock, ItemVariant.of(wanted), 1);
        expect(plan.isComplete(), wanted + " is planned lacking " + plan.lacking());
        return plan.tasks().stream().filter(task -> task.recipe().station() == StationKind.GLEBE).map(task -> task.recipe().outputs().getFirst().item()).toList();
    }

    private static void planned(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            for (var wanted : new ItemLike[] { GlebeContent.GLEBE_POT, VoidHeartItems.ROOTING_OIL })
                expect(gathered(minecraft, wanted, SapTemper.SNARING).isEmpty(), wanted + " doesn't use the Snaring sap held but gathers " + gathered(minecraft, wanted, SapTemper.SNARING));
            var thorned = List.of(ItemVariant.of(GlebeSapItem.keeping(SapTemper.THORNED)));
            expect(gathered(minecraft, VoidHeartItems.BARBED_OIL, SapTemper.SNARING).equals(thorned), "with Snaring sap held, Barbed Oil gathers "
                    + gathered(minecraft, VoidHeartItems.BARBED_OIL, SapTemper.SNARING));
            var grown = ItemVariant.of(GlebeSapItem.keeping(kept(Allele.of(Locus.TEMPER).getLast())));
            expect(gathered(minecraft, GlebeContent.GLEBE_POT, null).equals(List.of(grown, grown)), "with no sap held, a pot gathers " + gathered(minecraft, GlebeContent.GLEBE_POT, null));

            for (var temper : SapTemper.values())
            {
                expect(AltarIngredients.accepts(GlebeSapItem.keeping(temper), GlebeSapItem.keeping(null)), "the altar refuses " + temper + " sap for any");
                expect(!AltarIngredients.accepts(GlebeSapItem.keeping(null), GlebeSapItem.keeping(temper)), "the altar takes plain sap for " + temper);
            }
        });
    }

    private static AthanorTile athanor(MinecraftServer minecraft)
    {
        return (AthanorTile) minecraft.overworld().getBlockEntity(CORE);
    }

    private static void lay(MinecraftServer minecraft, ItemStack... reagents)
    {
        for (int i = 0; i < CRUCIBLES.size(); i++)
            ((CrucibleTile) minecraft.overworld().getBlockEntity(CRUCIBLES.get(i))).setStack(i < reagents.length ? reagents[i] : ItemStack.EMPTY);
    }

    private static void brewed(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(INTAKE, VoidHeartBlocks.ASPECT_INTAKE.defaultBlockState());
            level.setBlockAndUpdate(CORE, VoidHeartBlocks.ATHANOR.defaultBlockState());
            level.setBlockAndUpdate(CORE.above(), VoidHeartBlocks.ALEMBIC.defaultBlockState());
            level.setBlockAndUpdate(INTAKE.below(2), CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
            for (var crucible : CRUCIBLES)
            {
                level.setBlockAndUpdate(crucible.below(), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(crucible, VoidHeartBlocks.CRUCIBLE.defaultBlockState());
            }
            level.setBlockAndUpdate(RELAY, VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState());
            VATS.forEach((vat, essence) ->
            {
                level.setBlockAndUpdate(vat, VoidHeartBlocks.RAVENOUS_STORAGE.defaultBlockState());
                ((RavenousStorageTile) level.getBlockEntity(vat)).receive(essence, 1000);
            });
        });
        aimFrom(context, server, 0.5, FEET + 1, 17.5, 0.5, FEET + 1.5, 20.5, 10);
        // Plain sap, then another oil's, start no brew; its own does
        for (var oil : Map.of(VoidHeartItems.ROOTING_OIL, SapTemper.SNARING, VoidHeartItems.BARBED_OIL, SapTemper.THORNED, VoidHeartItems.LULLING_OIL, SapTemper.SOPORIFIC).entrySet())
        {
            for (var wrong : new SapTemper[] { null, SapTemper.HUNGRY })
            {
                server.runOnServer(minecraft ->
                {
                    lay(minecraft, new ItemStack(Items.SULFUR), GlebeSapItem.keeping(wrong), new ItemStack(VoidHeartItems.QUICKSILVER));
                    athanor(minecraft).setStack(player(minecraft), new ItemStack(Items.GLASS_BOTTLE));
                });
                context.waitTicks(2 * AthanorTile.CHECK_INTERVAL + 2);
                expect(!server.computeOnServer(minecraft -> athanor(minecraft).isBrewing()), "a brew started on " + (wrong == null ? "plain" : wrong) + " sap");
            }
            server.runOnServer(minecraft -> lay(minecraft, GlebeSapItem.keeping(oil.getValue()), new ItemStack(Items.SULFUR), new ItemStack(VoidHeartItems.QUICKSILVER)));
            waitFor(context, server, 200, oil.getValue() + " sap to start its brew", minecraft -> athanor(minecraft).isBrewing());
            if (oil.getKey() == VoidHeartItems.BARBED_OIL)
            {
                context.waitFor(minecraft -> JadeSeen.brew != null && JadeSeen.brew.is(oil.getKey()));
                context.waitTicks(3);
                context.takeScreenshot("glebe-sap-oil-brewing-jade");
            }
            waitFor(context, server, 400, oil.getKey() + " to be brewed", minecraft -> athanor(minecraft).getStack().is(oil.getKey()));
        }
    }

    private static LivingEntity husk(MinecraftServer minecraft, double x, double z)
    {
        var husk = spawn(minecraft, EntityTypes.HUSK, x, FEET, z);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
        husk.setHealth(400);
        husk.setNoAi(true);
        husk.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
        return husk;
    }

    private static void strike(MinecraftServer minecraft, LivingEntity target, OilType oil)
    {
        var player = player(minecraft);
        var sword = new ItemStack(Items.WOODEN_SWORD);
        OilCoating.coat(sword, oil);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        player.attack(target);
        expect(OilCoating.coatingOf(sword).charges() == oil.charges() - 1, "a hit of " + oil + " left " + OilCoating.coatingOf(sword));
    }

    private static void barbed(ClientGameTestContext context, TestServerContext server)
    {
        clearScene(server);
        tp(server, 30.5, FEET, 14.5);
        context.waitTicks(5);
        var walker = server.computeOnServer(minecraft -> husk(minecraft, 30.5, 16.5));
        var still = server.computeOnServer(minecraft -> husk(minecraft, 32.5, 15.5));
        var worked = server.computeOnServer(minecraft -> husk(minecraft, 28.5, 16.5));
        context.waitTicks(5);
        // In a tick of its own, as all the blows of one tick are one swing
        server.runOnServer(minecraft -> strike(minecraft, still, OilType.BARBED));
        context.waitTicks(1);
        float[] whole = server.computeOnServer(minecraft ->
        {
            strike(minecraft, walker, OilType.BARBED);
            expect(walker.getEffect(VoidHeartEffects.BARBED).getDuration() == OilCoating.SAP_TICKS, "barbs hold for " + walker.getEffect(VoidHeartEffects.BARBED));
            return new float[] { walker.getHealth(), still.getHealth(), worked.getHealth() };
        });
        int renewed = 40;
        for (int tick = 0; tick < OilCoating.SAP_TICKS + 15; tick++)
        {
            boolean renews = tick < renewed;
            server.runOnServer(minecraft ->
            {
                walker.setPos(walker.getX(), walker.getY(), walker.getZ() + 0.1);
                // Struck anew every tick, as by many quick blades
                if (renews)
                {
                    worked.setPos(worked.getX(), worked.getY(), worked.getZ() + 0.1);
                    worked.addEffect(new MobEffectInstance(VoidHeartEffects.BARBED, OilCoating.SAP_TICKS));
                }
            });
            context.waitTicks(1);
        }
        server.runOnServer(minecraft ->
        {
            float walked = whole[0] - walker.getHealth();
            int most = OilCoating.SAP_TICKS / BarbedEffect.PRICK_EVERY;
            expect(walked >= BarbedEffect.PRICK * (most - 2) && walked <= BarbedEffect.PRICK * most, "barbs took " + walked + " from one that kept moving");
            expect(still.getHealth() == whole[1], "barbs took " + (whole[1] - still.getHealth()) + " from one that stood still");
            float quick = whole[2] - worked.getHealth();
            expect(quick >= BarbedEffect.PRICK * 2 && quick <= BarbedEffect.PRICK * (renewed / BarbedEffect.PRICK_EVERY + 1), "barbs renewed every tick took " + quick);
            expect(!walker.hasEffect(VoidHeartEffects.BARBED), "the barbs are still in");
        });
    }

    private static void lulling(ClientGameTestContext context, TestServerContext server)
    {
        clearScene(server);
        tp(server, 30.5, FEET, 14.5);
        context.waitTicks(15);
        server.runOnServer(minecraft ->
        {
            var husk = husk(minecraft, 30.5, 16.5);
            strike(minecraft, husk, OilType.LULLING);
            expect(husk.hasEffect(MobEffects.WEAKNESS) && husk.hasEffect(VoidHeartEffects.DROWSY), "a lulled husk has " + husk.getActiveEffects());
            husk.discard();
        });
        context.waitTicks(15);
        server.runOnServer(minecraft ->
        {
            var warden = spawn(minecraft, VoidHeartEntities.INGROWN, 30.5, FEET, 17);
            warden.setNoAi(true);
            strike(minecraft, warden, OilType.LULLING);
            expect(warden.hasEffect(MobEffects.WEAKNESS) && !warden.hasEffect(VoidHeartEffects.DROWSY), "a lulled warden has " + warden.getActiveEffects());
            warden.discard();
        });
        context.waitTicks(15);
        server.runOnServer(minecraft ->
        {
            var dragoon = spawn(minecraft, VoidHeartEntities.KERNACIAN_DRAGOON, 30.5, FEET, 17);
            dragoon.setNoAi(true);
            strike(minecraft, dragoon, OilType.LULLING);
            expect(dragoon.getActiveEffects().isEmpty(), "a lulled Dragoon has " + dragoon.getActiveEffects());
            dragoon.discard();
        });
    }

    private static void looks(ClientGameTestContext context, TestServerContext server)
    {
        clearScene(server);
        server.runCommand("clear @a");
        server.runOnServer(minecraft ->
        {
            var inventory = player(minecraft).getInventory();
            int slot = 0;
            inventory.setItem(slot++, GlebeSapItem.keeping(null));
            for (var temper : SapTemper.values())
                inventory.setItem(slot++, GlebeSapItem.keeping(temper));
            for (Item oil : new Item[] { VoidHeartItems.ROOTING_OIL, VoidHeartItems.BARBED_OIL, VoidHeartItems.LULLING_OIL })
                inventory.setItem(slot++, new ItemStack(oil));
            var sword = new ItemStack(Items.IRON_SWORD);
            OilCoating.coat(sword, OilType.BARBED);
            inventory.setItem(9, sword);
            var lulled = new ItemStack(Items.IRON_SWORD);
            OilCoating.coat(lulled, OilType.LULLING);
            inventory.setItem(10, lulled);
            player(minecraft).addEffect(new MobEffectInstance(VoidHeartEffects.BARBED, 6000));
        });
        server.runCommand("gamemode survival @a");
        aimFrom(context, server, 30.5, FEET, 14.5, 30.5, FEET, 18, 20);
        resize(context, 1280, 720, 2);
        context.runOnClient(minecraft -> minecraft.gui.toastManager().clear());
        context.takeScreenshot("glebe-saps-hotbar");
        context.getInput().pressKey(options -> options.keyInventory);
        context.waitTicks(10);
        context.takeScreenshot("glebe-saps-inventory");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(5);
        for (int slot : new int[] { 2, 7, 8 })
        {
            context.runOnClient(minecraft -> minecraft.player.getInventory().setSelectedSlot(slot));
            context.waitTicks(15);
            context.takeScreenshot("glebe-saps-hand-" + slot);
        }
        server.runCommand("gamemode creative @a");

        waitForClient(context, 60, "the oils' research should reach the client", client -> ResearchScreen.snapshot.completed().contains(id("rooting_oil")) && !ResearchScreen.recipeSheets.isEmpty());
        for (var page : new String[] { "rooting_oil", "barbed_oil", "lulling_oil", "glebe_sap" })
        {
            context.runOnClient(client -> ResearchScreen.read(id(page)));
            waitForClient(context, 40, "The page of " + page + " should open", client -> client.gui.screen() instanceof ResearchScreen screen && id(page).equals(screen.pageItem()));
            if (!page.equals("glebe_sap"))
                expectClient(context, "the page of " + page + " should show its brew", client -> RecipeSheet.making(ResearchScreen.recipeSheets, id(page), ResearchScreen.snapshot.completed()).stream()
                        .anyMatch(sheet -> sheet.kind() == RecipeSheet.Kind.ATHANOR && sheet.inputs().stream().anyMatch(input -> input.stack().has(GlebeContent.SAP_TEMPER))));
            context.waitTicks(3);
            context.takeScreenshot("glebe-saps-page-" + page);
            for (int press = 0; press < 4 && context.computeOnClient(client -> client.gui.screen() instanceof ResearchScreen); press++)
            {
                context.getInput().pressKey(InputConstants.KEY_ESCAPE);
                context.waitTicks(2);
            }
        }
    }
}
