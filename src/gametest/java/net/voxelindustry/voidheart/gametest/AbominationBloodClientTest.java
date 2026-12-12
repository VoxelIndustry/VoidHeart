package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.mob.AbominationRender;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.BloodClots;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.Calling;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.MakingRules;
import net.voxelindustry.voidheart.common.content.abomination.jar.GlassJarItem;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganTile;
import net.voxelindustry.voidheart.common.content.abomination.organ.FontBlood;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganFontBlock;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.fight.FightParties;
import net.voxelindustry.voidheart.common.content.sanctum.Sanctums;
import net.voxelindustry.voidheart.common.content.mausoleum.Mausoleums;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The bottled bloods. Monsters slain in a deep dungeon leave Void Clots now and then, only for a killer who knows Quickened Blood, and none in a shallow
 * dungeon or the overworld; the Dullahan, the Kernacian Mess and the sanctum's flesh mass each leave a Gilded Clot to the player who fought it, once they
 * know Ichor. Bottles poured into the organ's font by real clicks fill it a bottle at a time, another blood is refused, an empty bottle takes a bottle back
 * and pours away dregs. A Medium making the font holds too little for is refused; with enough, it plays with its maker far from the font, drinks the
 * font down by its blood and leaves its maker unbled. Quickened and Ichor bodies are drawn with their veins by day and night, Ichor's glowing, and the
 * font shows its blood and lights its basin with Ichor.
 */
public class AbominationBloodClientTest implements FabricClientGameTest
{
    // The player faces north, so the console stands three blocks north facing south, its pipes behind it and its font two blocks out
    private static final BlockPos CONSOLE = new BlockPos(0, FLAT_FEET, -3);
    private static final BlockPos FONT    = CONSOLE.south(2);

    private static final int CLOT_KILLS    = 100;
    private static final int NO_CLOT_KILLS = 60;
    private static final int DUNGEON_Y     = 120;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                run(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void run(ClientGameTestContext context, TestServerContext server)
    {
        freezeTime(server, "noon");
        server.runCommand("gamerule spawn_mobs false");
        server.runCommand("gamerule natural_health_regeneration false");
        server.runCommand("gamemode survival @a");
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 180 0");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        hideGui(context, true);
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var knowledge = knowledge(minecraft);
            for (var research : List.of("maker_of_life", "sinew_and_joint", "tooth_and_talon", "second_rank", "third_rank"))
                knowledge.grant(id(research));
        });

        recipes(server);
        voidClots(context, server);
        gildedClots(context, server);

        server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 180 0");
        context.waitTicks(2);
        server.runCommand("execute as @a at @a run voidheart abomination organ 2");
        context.waitTicks(2);
        pouring(context, server);
        bottledMaking(context, server);
        looks(context, server);
    }

    /** Both bloods are rendered at the athanor. */
    private static void recipes(TestServerContext server)
    {
        for (var name : List.of("athanor/quickened_blood", "athanor/ichor"))
        {
            boolean found = server.computeOnServer(minecraft -> minecraft.getRecipeManager().getRecipes().stream()
                    .anyMatch(recipe -> recipe.id().identifier().equals(id(name))));
            expect(found, "Expected the recipe " + name + " to be loaded");
        }
    }

    /**
     * Monsters slain at depth 4 leave Void Clots now and then once their killer knows Quickened Blood, never before; none at depth 1 or in the overworld.
     * The Daedalus, a sanctum and a mausoleum count as deep.
     */
    private static void voidClots(ClientGameTestContext context, TestServerContext server)
    {
        var deep = dungeonSpot(4);
        var shallow = dungeonSpot(1);
        for (var spot : List.of(deep, shallow))
            server.runCommand("execute in voidheart:dungeons run forceload add " + spot.getX() + " " + spot.getZ());
        try
        {
            waitFor(context, server, 600, "Expected the dungeon chunks to load",
                    minecraft -> VoidDungeons.level(minecraft).isPositionEntityTicking(deep) && VoidDungeons.level(minecraft).isPositionEntityTicking(shallow));
            server.runOnServer(minecraft ->
            {
                var dungeons = VoidDungeons.level(minecraft);
                var player = player(minecraft);
                // A zombie's own loot shows drops land at the spot, so no clot below means none formed
                expect(rotten(dungeons, player, deep) > 0, "Expected zombies slain at the deep spot to drop their own loot");
                int unknown = clots(dungeons, player, deep, NO_CLOT_KILLS);
                expect(unknown == 0, "Expected no Void Clots for a killer who doesn't know Quickened Blood, got " + unknown);

                knowledge(minecraft).grant(id("quickened_blood"));
                int clots = clots(dungeons, player, deep, CLOT_KILLS);
                expect(clots > 0 && clots < CLOT_KILLS / 3, "Expected Void Clots now and then at depth 4, got " + clots + " from " + CLOT_KILLS);
                int shallowClots = clots(dungeons, player, shallow, NO_CLOT_KILLS);
                expect(shallowClots == 0, "Expected no Void Clots at depth 1, got " + shallowClots);
                var field = new BlockPos(40, FLAT_FEET, 40);
                int overworld = clots(minecraft.overworld(), player, field, NO_CLOT_KILLS);
                expect(overworld == 0, "Expected no Void Clots in the overworld, got " + overworld);

                expect(BloodClots.clotsForm(VoidDaedalus.WORLD_KEY, new BlockPos(100, 64, 100)), "Expected Void Clots to form in the Daedalus");
                expect(BloodClots.clotsForm(VoidDungeons.WORLD_KEY, Sanctums.altar(0)), "Expected Void Clots to form in a sanctum");
                expect(BloodClots.clotsForm(VoidDungeons.WORLD_KEY, Mausoleums.sarcophagus(0)), "Expected Void Clots to form in a mausoleum");
            });
        }
        finally
        {
            for (var spot : List.of(deep, shallow))
                server.runCommand("execute in voidheart:dungeons run forceload remove " + spot.getX() + " " + spot.getZ());
        }
    }

    private static BlockPos dungeonSpot(int depth)
    {
        var origin = new DungeonAddress(DungeonSize.SMALL, DungeonTheme.CATHEDRAL, depth, 0).origin();
        return new BlockPos(origin.getX() + 4, DUNGEON_Y, origin.getZ() + 4);
    }

    /** Slays this many zombies at a spot as the player, and counts the Void Clots they leave. */
    private static int clots(ServerLevel level, ServerPlayer player, BlockPos at, int kills)
    {
        clearItems(level, at);
        int count = 0;
        for (int kill = 0; kill < kills; kill++)
        {
            var zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
            zombie.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
            zombie.setNoAi(true);
            level.addFreshEntity(zombie);
            slay(level, player, zombie);
            count += dropped(level, at, AbominationContent.VOID_CLOT);
            clearItems(level, at);
        }
        return count;
    }

    /** Rotten flesh twenty zombies slain at a spot leave. */
    private static int rotten(ServerLevel level, ServerPlayer player, BlockPos at)
    {
        int count = 0;
        for (int kill = 0; kill < 20; kill++)
        {
            var zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
            zombie.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
            level.addFreshEntity(zombie);
            slay(level, player, zombie);
            count += dropped(level, at, Items.ROTTEN_FLESH);
            clearItems(level, at);
        }
        return count;
    }

    /** Each boss leaves one Gilded Clot to the player who fought it, once they know Ichor, and none before. */
    private static void gildedClots(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("tp @a 60.5 " + FLAT_FEET + " 60.5");
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var player = player(minecraft);
            player.getInventory().clearContent();
            fight(minecraft, level, player, VoidHeartEntities.DULLAHAN);
            expect(gilded(player) == 0, "Expected no Gilded Clot for a player who doesn't know Ichor, got " + gilded(player));

            knowledge(minecraft).grant(id("ichor"));
            fight(minecraft, level, player, VoidHeartEntities.DULLAHAN);
            expect(gilded(player) == 1, "Expected a Gilded Clot from the Dullahan, holds " + gilded(player));
            fight(minecraft, level, player, VoidHeartEntities.KERNACIAN_MESS);
            expect(gilded(player) == 2, "Expected a Gilded Clot from the Kernacian Mess, holds " + gilded(player));
            fight(minecraft, level, player, VoidHeartEntities.VILE_FLESH_MASS);
            expect(gilded(player) == 3, "Expected a Gilded Clot from the flesh mass, holds " + gilded(player));
            int dropped = dropped(level, new BlockPos(66, FLAT_FEET, 60), AbominationContent.GILDED_CLOT);
            expect(dropped == 0, "Expected the Gilded Clots in the fighter's pack, not on the ground, found " + dropped);
            player.getInventory().clearContent();
        });
        server.runCommand("kill @e[type=!player]");
    }

    /** Spawns a boss by the player, engages them in its fight as a blow would, and fells it. */
    private static void fight(MinecraftServer minecraft, ServerLevel level, ServerPlayer player, EntityType<? extends Mob> type)
    {
        var boss = spawn(minecraft, type, 66.5, FLAT_FEET, 60.5);
        FightParties.engage(boss, player);
        boss.kill(level);
        expect(!boss.isAlive(), "Expected " + type.getDescriptionId() + " to fall");
    }

    private static int gilded(ServerPlayer player)
    {
        return player.getInventory().countItem(AbominationContent.GILDED_CLOT);
    }

    /**
     * Bottles poured by real clicks fill the font a bottle at a time and come back empty, another blood is refused, an empty bottle takes a bottle back,
     * and dregs too few for a bottle are poured away.
     */
    private static void pouring(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AbominationContent.QUICKENED_BLOOD, 3));
        });
        aimAtFont(context, server);
        for (int bottle = 1; bottle <= 3; bottle++)
        {
            int expected = bottle * AbominationBalance.BOTTLE_DRAUGHTS;
            rightClick(context);
            waitFor(context, server, 20, "Expected bottle " + expected / AbominationBalance.BOTTLE_DRAUGHTS + " poured into the font",
                    minecraft -> font(minecraft) == FontBlood.QUICKENED && draughts(minecraft) == expected);
        }
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(player.getMainHandItem().isEmpty() || player.getMainHandItem().is(Items.GLASS_BOTTLE),
                    "Expected the three bottles poured out of hand, holds " + player.getMainHandItem());
            int empties = player.getInventory().countItem(Items.GLASS_BOTTLE);
            expect(empties == 3, "Expected three empty bottles back, got " + empties);
            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AbominationContent.ICHOR));
        });

        // Ichor won't mix with what stands
        rightClick(context);
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(font(minecraft) == FontBlood.QUICKENED && draughts(minecraft) == 12, "Expected Ichor refused by a font of Quickened Blood");
            expect(player.getMainHandItem().is(AbominationContent.ICHOR), "Expected the refused Ichor still in hand");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
        });

        // An empty bottle takes a bottle back
        rightClick(context);
        waitFor(context, server, 20, "Expected a glass bottle to take a bottle back from the font", minecraft -> draughts(minecraft) == 8);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(player.getMainHandItem().is(AbominationContent.QUICKENED_BLOOD), "Expected a bottle of Quickened Blood back, holds " + player.getMainHandItem());
            // Dregs too few to fill a bottle pour away
            setFont(minecraft, FontBlood.QUICKENED, 2);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
        });
        rightClick(context);
        waitFor(context, server, 20, "Expected an empty bottle to pour the dregs away", minecraft -> font(minecraft) == FontBlood.EMPTY && draughts(minecraft) == 0);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(player.getMainHandItem().is(Items.GLASS_BOTTLE) && player.getMainHandItem().getCount() == 1,
                    "Expected the bottle kept empty after pouring dregs away, holds " + player.getMainHandItem());
            player.getInventory().clearContent();
        });
    }

    /**
     * A Medium flesh frame with legs, refused while the font holds too little of its blood; with enough, it plays with its maker standing far from the
     * font, drinks it down by exactly its blood and leaves its maker unbled.
     */
    private static void bottledMaking(ClientGameTestContext context, TestServerContext server)
    {
        var design = new AbominationDesign(FrameSize.MEDIUM, FrameForm.FLESH, BloodTier.QUICKENED, List.of(AbominationPart.LEGS), Set.of(), Calling.COMPANION,
                0);
        int needed = MakingRules.blood(design);
        int poured = (needed / AbominationBalance.BOTTLE_DRAUGHTS + 1) * AbominationBalance.BOTTLE_DRAUGHTS;
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setHealth(20);
            var organ = organ(minecraft);
            organ.setItem(AmalgamationOrganTile.FRAME, new ItemStack(AbominationContent.frameItem(FrameSize.MEDIUM, FrameForm.FLESH)));
            organ.setItem(AmalgamationOrganTile.REAGENT, new ItemStack(AbominationContent.HOLLOW_FEMUR));
            organ.setItem(AmalgamationOrganTile.JAR, new ItemStack(AbominationContent.GLASS_JAR));
            int short_ = 1 << MakingRules.Refusal.SHORT_OF_BLOOD.ordinal();

            setFont(minecraft, FontBlood.EMPTY, 0);
            expect(organ.refusalsFor(player) == (1 << MakingRules.Refusal.MAKER_BLOOD_SMALL_ONLY.ordinal()),
                    "Expected a Medium frame over an empty font refused for the maker's blood, refusals " + organ.refusalsFor(player));
            setFont(minecraft, FontBlood.QUICKENED, needed - 1);
            expect(organ.refusalsFor(player) == short_, "Expected the font one draught short refused, refusals " + organ.refusalsFor(player));
            setFont(minecraft, FontBlood.ICHOR, needed);
            expect(organ.refusalsFor(player) == 0, "Expected enough Ichor to fill the Medium making too, refusals " + organ.refusalsFor(player));
            setFont(minecraft, FontBlood.QUICKENED, poured);
            expect(organ.refusalsFor(player) == 0, "Expected nothing to refuse with " + poured + " draughts standing, refusals " + organ.refusalsFor(player));
        });

        // The font from beside, before the hymn drinks it
        aimFrom(context, server, -1.6, FLAT_FEET + 0.9, 0.1, 0.5, FLAT_FEET + 0.6, FONT.getZ() + 0.5, 5);
        context.takeScreenshot("abomination-font-quickened");

        // The maker stands well beyond the font's reach and plays
        aimFrom(context, server, 7.5, FLAT_FEET, 5.5, 0.5, FLAT_FEET + 0.6, FONT.getZ() + 0.5, 3);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            expect(player.position().distanceTo(Vec3.atCenterOf(FONT)) > AbominationBalance.FONT_REACH + 2, "Expected the maker away from the font");
            var organ = organ(minecraft);
            organ.press(player, AmalgamationOrganTile.BUTTON_PLAY);
            expect(organ.isPlaying(), "Expected the Medium making to play from a font of Quickened Blood");
            expect(organ.receive(EssenceRegistry.SUFFERING, 100_000) > 0, "Expected the organ to take Suffering while it plays");
        });
        context.waitTicks(200);
        server.runOnServer(minecraft ->
        {
            var organ = organ(minecraft);
            expect(!organ.isHolding(), "Expected the hymn to play on with its maker away from the font");
            expect(draughts(minecraft) < poured, "Expected the hymn to drink from the font, still " + draughts(minecraft));
        });
        waitFor(context, server, 1600, "Expected the Medium making to fill the jar laid in the organ",
                minecraft -> GlassJarItem.jarred(organ(minecraft).getItem(AmalgamationOrganTile.JAR)) != null);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var organ = organ(minecraft);
            var jarred = GlassJarItem.jarred(organ.getItem(AmalgamationOrganTile.JAR));
            expect(jarred.design().blood() == BloodTier.QUICKENED && jarred.design().size() == FrameSize.MEDIUM,
                    "Expected a Medium body of Quickened Blood in the jar, got " + jarred.design());
            expect(draughts(minecraft) == poured - needed, "Expected the font drunk down by " + needed + " draughts, left " + draughts(minecraft));
            expect(player.getHealth() >= 20, "Expected the maker unbled by a making from the font, health " + player.getHealth());
            organ.setItem(AmalgamationOrganTile.JAR, ItemStack.EMPTY);
            setFont(minecraft, FontBlood.EMPTY, 0);
        });
        server.runCommand("execute as @a run voidheart abomination release medium");
    }

    /** Each size side by side in each blood by noon and midnight, the Ichor jar in hand, and the font standing full of Ichor in the dark. */
    private static void looks(ClientGameTestContext context, TestServerContext server)
    {
        // Every blood's sheet and Ichor's glow are there to draw
        context.runOnClient(minecraft ->
        {
            var ids = new ArrayList<net.minecraft.resources.Identifier>();
            for (var form : FrameForm.values())
                for (var blood : BloodTier.values())
                    ids.add(AbominationRender.texture(form, blood));
            ids.add(net.minecraft.resources.Identifier.fromNamespaceAndPath("voidheart", "textures/entity/abomination/ichor_glow.png"));
            for (var id : ids)
                expect(minecraft.getResourceManager().getResource(id).isPresent(), "Expected the texture " + id);
        });

        // Ichor gives the same body more vigour than Quickened Blood
        double quickened = health(context, server, "medium flesh legs quickened");
        double ichor = health(context, server, "medium flesh legs ichor");
        double ratio = ichor / quickened;
        double expected = AbominationBalance.vigour(BloodTier.ICHOR) / AbominationBalance.vigour(BloodTier.QUICKENED);
        expect(Math.abs(ratio - expected) < 0.03, "Expected Ichor's body " + expected + " times as hale as Quickened Blood's, got " + ratio);

        place(context, server, "small flesh none", FrameSize.SMALL, 3.5, FLAT_FEET, 8.5);
        place(context, server, "medium earth none quickened", FrameSize.MEDIUM, 6.5, FLAT_FEET, 8.5);
        place(context, server, "large flesh none ichor", FrameSize.LARGE, 10.5, FLAT_FEET, 8.5);
        aimFrom(context, server, 7, FLAT_FEET + 1.2, 15.5, 7, FLAT_FEET + 1, 8.5, 20);
        context.takeScreenshot("abomination-bloods-noon");
        aimFrom(context, server, 6.5, FLAT_FEET + 0.8, 11.3, 6.5, FLAT_FEET + 0.8, 8.5, 10);
        context.takeScreenshot("abomination-quickened-close");
        aimFrom(context, server, 10.5, FLAT_FEET + 1.6, 13, 10.5, FLAT_FEET + 1, 8.5, 10);
        context.takeScreenshot("abomination-ichor-close");

        freezeTime(server, "midnight");
        aimFrom(context, server, 7, FLAT_FEET + 1.2, 15.5, 7, FLAT_FEET + 1, 8.5, 40);
        context.takeScreenshot("abomination-bloods-midnight");
        aimFrom(context, server, 10.5, FLAT_FEET + 1.6, 13, 10.5, FLAT_FEET + 1, 8.5, 30);
        context.takeScreenshot("abomination-ichor-midnight");

        // The Ichor font lights its basin
        server.runOnServer(minecraft -> setFont(minecraft, FontBlood.ICHOR, AbominationBalance.FONT_DRAUGHTS));
        waitFor(context, server, 40, "Expected a font of Ichor to light its basin",
                minecraft -> minecraft.overworld().getBrightness(LightLayer.BLOCK, FONT) == OrganFontBlock.ICHOR_LIGHT);
        aimFrom(context, server, -1.6, FLAT_FEET + 0.9, 0.1, 0.5, FLAT_FEET + 0.6, FONT.getZ() + 0.5, 20);
        context.takeScreenshot("abomination-font-ichor-midnight");

        // An Ichor creature stirring in its jar, in hand in the dark
        server.runCommand("execute as @a run voidheart abomination release large");
        server.runCommand("execute as @a at @a run voidheart abomination spawn large flesh none ichor+jar");
        waitFor(context, server, 20, "Expected a jar of Ichor in hand", minecraft ->
        {
            var hand = player(minecraft).getMainHandItem();
            var jarred = GlassJarItem.jarred(hand);
            return jarred != null && jarred.design().blood() == BloodTier.ICHOR;
        });
        hideGui(context, false);
        aimFrom(context, server, 0.5, FLAT_FEET, 12.5, 0.5, FLAT_FEET + 1.2, 6.5, 20);
        context.takeScreenshot("abomination-ichor-jar-midnight");
        hideGui(context, true);
        freezeTime(server, "noon");
    }

    /** Forms a body by command and returns its greatest health. */
    private static double health(ClientGameTestContext context, TestServerContext server, String design)
    {
        var size = FrameSize.valueOf(design.split(" ")[0].toUpperCase(java.util.Locale.ROOT));
        place(context, server, design, size, 3.5, FLAT_FEET, 8.5);
        return server.computeOnServer(minecraft -> Double.valueOf(body(minecraft, size).getMaxHealth()));
    }

    // Helpers ---------------------------------------------------------------------------------------------------------

    private static void aimAtFont(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, 0.5, FLAT_FEET, 0.9, 0.5, FLAT_FEET + 0.6, FONT.getZ() + 0.5, 3);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        });
        context.waitTicks(5);
    }

    private static FontBlood font(MinecraftServer minecraft)
    {
        return OrganFontBlock.blood(minecraft.overworld().getBlockState(FONT));
    }

    private static int draughts(MinecraftServer minecraft)
    {
        return OrganFontBlock.draughts(minecraft.overworld().getBlockState(FONT));
    }

    private static void setFont(MinecraftServer minecraft, FontBlood blood, int draughts)
    {
        var level = minecraft.overworld();
        level.setBlockAndUpdate(FONT, OrganFontBlock.holding(level.getBlockState(FONT), blood, draughts));
        organ(minecraft).survey();
    }

    /** Kills a mob with one blow from the player. */
    private static void slay(ServerLevel level, ServerPlayer player, LivingEntity mob)
    {
        mob.hurtServer(level, level.damageSources().source(DamageTypes.GENERIC_KILL, player), 100_000);
        expect(!mob.isAlive(), "Expected " + mob.getType().getDescriptionId() + " to die");
    }

    private static int dropped(ServerLevel level, BlockPos at, Item item)
    {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(6), entity -> entity.getItem().is(item)).stream()
                .mapToInt(entity -> entity.getItem().getCount()).sum();
    }

    private static void clearItems(ServerLevel level, BlockPos at)
    {
        for (var item : level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(6)))
            item.discard();
    }

    /** Forms a creature by command and sets it staying at a point, facing south. Any body of the same size the player kept is replaced. */
    private static void place(ClientGameTestContext context, TestServerContext server, String design, FrameSize size, double x, double y, double z)
    {
        server.runOnServer(minecraft ->
        {
            for (var old : minecraft.overworld().getEntities(Abomination.typeOf(size), Abomination::isAlive))
                old.discard();
        });
        server.runCommand("execute as @a at @a run voidheart abomination spawn " + design);
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var body = body(minecraft, size);
            body.setStaying(true);
            body.teleportTo(x, y, z);
            body.setYRot(0);
            body.setYHeadRot(0);
            body.setYBodyRot(0);
        });
        waitForClient(context, 40, "Expected the client to see the " + size + " body where it was set", minecraft ->
        {
            for (var entity : minecraft.level.entitiesForRendering())
                if (entity instanceof Abomination body && body.getType() == Abomination.typeOf(size))
                    return body.position().distanceTo(new Vec3(x, y, z)) < 0.6;
            return false;
        });
    }

    private static Abomination body(MinecraftServer minecraft, FrameSize size)
    {
        var bodies = minecraft.overworld().getEntities(Abomination.typeOf(size), Abomination::isAlive);
        if (bodies.size() != 1)
            throw new AssertionError("Expected one " + size + " body in the overworld, found " + bodies.size());
        return bodies.getFirst();
    }

    private static AmalgamationOrganTile organ(MinecraftServer minecraft)
    {
        if (minecraft.overworld().getBlockEntity(CONSOLE) instanceof AmalgamationOrganTile organ)
            return organ;
        throw new AssertionError("Expected an organ at " + CONSOLE);
    }
}
