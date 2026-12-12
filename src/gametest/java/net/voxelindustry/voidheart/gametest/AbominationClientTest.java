package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.voxelindustry.voidheart.client.render.abomination.KnittingRender;
import net.voxelindustry.voidheart.client.screen.AmalgamationOrganScreen;
import net.voxelindustry.voidheart.client.screen.TendingBellScreen;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.AbominationRoster;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.CombatStance;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.MakingRules;
import net.voxelindustry.voidheart.common.content.abomination.MovementStance;
import net.voxelindustry.voidheart.common.content.abomination.bell.TendingBellItem;
import net.voxelindustry.voidheart.common.content.abomination.chime.WindChimeBlock;
import net.voxelindustry.voidheart.common.content.abomination.chime.WindChimeTile;
import net.voxelindustry.voidheart.common.content.abomination.jar.GlassJarItem;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganTile;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganHymn;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganLayout;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganPipeBlock;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * An Amalgamation Organ stood by command counts its rank and font; its screen opens to a real click and plays a Small making into the glass jar laid in
 * it, bleeding its maker, and a click on the floor lets the creature out of its jar; then the Shoulder Eye's lesson. The Tending Bell makes the creature
 * stay, wander and follow and turns its combat stance, and the three forms are seen side by side. A guardian let out near a wind chime set down by a
 * click waits unbound until the bell binds it there; looking at either shows the thread between them, and it keeps under the chime's ring, leaves a monster outside the ring alone and kills one inside it while the chime rings out; jarred again and its jar broken, it dies and frees its
 * maker's place. The organ's blocks drop themselves and what it held when broken, and the chime drops itself once.
 */
public class AbominationClientTest implements FabricClientGameTest
{
    // The player faces north, so the console stands three blocks north facing south, its pipes behind it and its font two blocks out
    private static final BlockPos CONSOLE = new BlockPos(0, FLAT_FEET, -3);
    private static final BlockPos FONT    = CONSOLE.south(2);
    private static final double   STAND_Z = CONSOLE.getZ() + 1.5;
    // Set down by a click from the south, so its crook reaches south
    private static final BlockPos CHIME   = new BlockPos(-8, FLAT_FEET, 6);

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

    private static final int PANEL_W = 248;
    // The middle of the Play plate on the organ's panel
    private static final int PLAY_X  = 188 + 26;
    private static final int PLAY_Y  = 119 + 8;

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

        var reagentTooltip = context.computeOnClient(minecraft -> String.join("|", new ItemStack(AbominationContent.GHOUL_JAW)
                .getTooltipLines(Item.TooltipContext.of(minecraft.level), minecraft.player, net.minecraft.world.item.TooltipFlag.NORMAL).stream()
                .map(line -> line.getString()).toList()));
        expect(reagentTooltip.startsWith("Ghoul Jaw|Abomination reagent|"), "Expected a reagent to say it is one, got " + reagentTooltip);

        server.runOnServer(minecraft ->
        {
            var knowledge = knowledge(minecraft);
            for (var research : List.of("maker_of_life", "sinew_and_joint", "tooth_and_talon", "shoulder_eye"))
                knowledge.grant(id(research));
        });

        // The command stands a console, a rank of pipes and the font around the player's facing
        server.runCommand("execute as @a at @a run voidheart abomination organ");
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var organ = organ(minecraft);
            organ.survey();
            expect(organ.ranks() == 1, "Expected the command's organ to count one rank of pipes, got " + organ.ranks());
            expect(organ.hasFont(), "Expected the command's organ to find its font");
            expect(organ.fontPos().equals(FONT), "Expected the font at " + FONT + ", the organ looks at " + organ.fontPos());
            // Each column shows its mouth on the block standing clear of the console, where the breath leaves it
            var column = OrganLayout.rank(CONSOLE, Direction.SOUTH, 1).stream().filter(pos -> pos.getX() == 0).sorted((a, b) -> a.getY() - b.getY()).toList();
            expect(!level.getBlockState(column.get(0)).getValue(OrganPipeBlock.MOUTH), "Expected the pipe hidden behind the console to hide its mouth");
            expect(level.getBlockState(column.get(1)).getValue(OrganPipeBlock.MOUTH), "Expected the pipe over the console to show its mouth");
            expect(level.getBlockState(column.get(0)).getValue(OrganPipeBlock.FOOT), "Expected the column's lowest pipe on the windchest");
            expect(level.getBlockState(column.get(0)).getValue(OrganPipeBlock.CASE) == OrganPipeBlock.CasePart.MIDDLE, "Expected the middle column cased to the console");
        });

        aimFrom(context, server, 3.2, FLAT_FEET + 1.2, 1.8, 0.5, FLAT_FEET + 1, CONSOLE.getZ() - 0.2, 5);
        context.takeScreenshot("abomination-organ-built");
        aimFrom(context, server, -2.4, FLAT_FEET + 0.6, -0.2, 0.5, FLAT_FEET + 0.6, FONT.getZ() + 0.5, 5);
        context.takeScreenshot("abomination-organ-font");
        hideGui(context, false);
        aimFrom(context, server, 0.5, FLAT_FEET, STAND_Z, 0.5, FLAT_FEET + 0.5, CONSOLE.getZ() + 0.5, 5);
        context.waitTicks(20);
        context.takeScreenshot("abomination-organ-jade");
        hideGui(context, true);

        screenStates(context, server);
        smallMaking(context, server);
        roster(context, server);
        lesson(context, server);
        stances(context, server);
        forms(context, server);
        guarding(context, server);
        lostJar(context, server);
        releasing(context, server);
        breaking(context, server);
    }

    /**
     * The screen before anything is laid, with a making it refuses and with one it would play; Enter plays it, and Break off, pressed twice, spoils it
     * and leaves what was laid in the organ.
     */
    private static void screenStates(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, 0.5, FLAT_FEET, STAND_Z, 0.5, FLAT_FEET + 0.5, CONSOLE.getZ() + 0.5, 3);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        });
        context.waitTicks(5);
        rightClick(context);
        waitForClient(context, 40, "Expected the organ's screen to open", minecraft -> minecraft.gui.screen() instanceof AmalgamationOrganScreen);
        hover(context, null);
        context.takeScreenshot("abomination-screen-empty");

        lay(server, FrameSize.MEDIUM, FrameForm.EARTH, new ItemStack(AbominationContent.SEVERED_CHELA));
        int ownBlood = 1 << MakingRules.Refusal.MAKER_BLOOD_SMALL_ONLY.ordinal();
        int ranks = 1 << MakingRules.Refusal.TOO_FEW_RANKS.ordinal();
        waitForClient(context, 20, "Expected a Medium frame on the maker's own blood and one rank to be refused for both", minecraft ->
                minecraft.gui.screen() instanceof AmalgamationOrganScreen screen && (screen.getMenu().refusals() & (ownBlood | ranks)) == (ownBlood | ranks));
        hover(context, new int[] {PANEL_W / 2, 144});
        context.takeScreenshot("abomination-screen-refused");

        lay(server, FrameSize.SMALL, FrameForm.FLESH, new ItemStack(AbominationContent.SEVERED_CHELA), new ItemStack(Items.DIRT));
        waitForClient(context, 20, "Expected a stray item among the reagents to be refused", minecraft ->
                minecraft.gui.screen() instanceof AmalgamationOrganScreen screen
                && (screen.getMenu().refusals() & AmalgamationOrganTile.REFUSE_STRAY_REAGENT) != 0);
        hover(context, null);
        context.takeScreenshot("abomination-screen-stray");

        lay(server, FrameSize.SMALL, FrameForm.FLESH, new ItemStack(AbominationContent.SEVERED_CHELA));
        waitForClient(context, 20, "Expected nothing to refuse a Small flesh making with claws", minecraft ->
                minecraft.gui.screen() instanceof AmalgamationOrganScreen screen && screen.getMenu().refusals() == 0);
        hover(context, new int[] {8 + 20, 128});
        context.takeScreenshot("abomination-screen-ready");
        hover(context, new int[] {68 + 33, 128});
        context.takeScreenshot("abomination-screen-essence");

        context.getInput().pressKey(InputConstants.KEY_RETURN);
        waitFor(context, server, 20, "Expected Enter to play the hymn", minecraft -> organ(minecraft).isPlaying());
        var play = panelPoint(context, PLAY_X, PLAY_Y);
        click(context, play[0], play[1], 4);
        expect(server.computeOnServer(minecraft -> organ(minecraft).isPlaying()), "Expected a single press of Break off to leave the hymn playing");
        context.takeScreenshot("abomination-screen-break-armed");
        click(context, play[0], play[1], 4);
        waitFor(context, server, 20, "Expected a second press of Break off to spoil the making", minecraft -> !organ(minecraft).isPlaying());
        server.runOnServer(minecraft -> expect(!organ(minecraft).getItem(AmalgamationOrganTile.FRAME).isEmpty(),
                "Expected the frame to stay in the organ when the hymn is broken off"));

        lay(server, null, FrameForm.FLESH);
        context.setScreen(() -> null);
        context.waitTicks(2);
    }

    /** Empties the organ, then lays a frame, reagents and an empty jar in it, or only the reagents without a frame. */
    private static void lay(TestServerContext server, FrameSize size, FrameForm form, ItemStack... reagents)
    {
        server.runOnServer(minecraft ->
        {
            var organ = organ(minecraft);
            for (int slot = 0; slot < AmalgamationOrganTile.SLOTS; slot++)
                organ.setItem(slot, ItemStack.EMPTY);
            if (size == null)
                return;
            organ.setItem(AmalgamationOrganTile.FRAME, new ItemStack(AbominationContent.frameItem(size, form)));
            for (int index = 0; index < reagents.length; index++)
                organ.setItem(AmalgamationOrganTile.REAGENT + index, reagents[index].copy());
            organ.setItem(AmalgamationOrganTile.JAR, new ItemStack(AbominationContent.GLASS_JAR));
        });
    }

    /** Rests the cursor on a point of the panel, or in the screen's corner, clear of every tooltip. */
    private static void hover(ClientGameTestContext context, int[] panel)
    {
        double scale = context.computeOnClient(minecraft -> minecraft.getWindow().getGuiScale());
        var point = panel == null ? new int[] {2, 2} : panelPoint(context, panel[0], panel[1]);
        context.getInput().setCursorPos(point[0] * scale, point[1] * scale);
        context.waitTicks(4);
    }

    /** The Kept plate lays the roster over the organ's slots, showing the Small creature let out loose by the font. */
    private static void roster(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> bodies(minecraft, FrameSize.SMALL).getFirst().setCustomName(net.minecraft.network.chat.Component.literal("Grist")));
        waitFor(context, server, 120, "Expected the roster to see the let out creature loose, under its name", minecraft ->
        {
            var roster = AbominationRoster.get(minecraft);
            return roster.keptBy(player(minecraft).getUUID(), FrameSize.SMALL).flatMap(roster::lastSeen)
                    .filter(seen -> !seen.jarred() && seen.name().filter("Grist"::equals).isPresent()).isPresent();
        });
        // Kept to one side, so the click on the console doesn't land on it
        server.runOnServer(minecraft -> bodies(minecraft, FrameSize.SMALL).getFirst().snapTo(2.5, FLAT_FEET, 0.5, 0, 0));
        aimFrom(context, server, 0.5, FLAT_FEET, STAND_Z, 0.5, FLAT_FEET + 0.5, CONSOLE.getZ() + 0.5, 3);
        rightClick(context);
        waitForClient(context, 40, "Expected the organ's screen to open", minecraft -> minecraft.gui.screen() instanceof AmalgamationOrganScreen);
        var kept = panelPoint(context, 206 + 17, 5 + 6);
        click(context, kept[0], kept[1], 4);
        waitForClient(context, 20, "Expected the Kept plate to show the Small creature loose", minecraft ->
                minecraft.gui.screen() instanceof AmalgamationOrganScreen screen && screen.getMenu().rosterShown()
                        && screen.getMenu().getKept().stream().anyMatch(line -> line.size() == FrameSize.SMALL && line.seen().filter(seen -> !seen.jarred()).isPresent())
                        && !screen.getMenu().slots.get(AmalgamationOrganTile.JAR).isActive());
        // Off the plate, whose tooltip would cover the title
        double scale = context.computeOnClient(minecraft -> minecraft.getWindow().getGuiScale());
        context.getInput().setCursorPos(2 * scale, 2 * scale);
        context.waitTicks(2);
        context.takeScreenshot("abomination-roster");

        // Its Name plate turns its name into a field, and Enter names it, loose as it is, at once
        var rename = panelPoint(context, 170, 20 + 13);
        click(context, rename[0], rename[1], 3);
        context.getInput().pressKey(InputConstants.KEY_BACKSPACE);
        context.getInput().pressKey(InputConstants.KEY_BACKSPACE);
        context.getInput().pressKey(InputConstants.KEY_BACKSPACE);
        context.getInput().typeChars("ub");
        context.getInput().setCursorPos(2 * scale, 2 * scale);
        context.waitTicks(2);
        context.takeScreenshot("abomination-roster-naming");
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        waitFor(context, server, 20, "Expected the roster's Name plate to name the loose creature Grub", minecraft ->
        {
            var name = bodies(minecraft, FrameSize.SMALL).getFirst().getCustomName();
            return name != null && name.getString().equals("Grub");
        });
        waitForClient(context, 5, "Expected the roster to show the new name", minecraft ->
                minecraft.gui.screen() instanceof AmalgamationOrganScreen screen && screen.getMenu().getKept().stream()
                        .anyMatch(line -> line.size() == FrameSize.SMALL && line.seen().flatMap(AbominationRoster.Sighting::name).filter("Grub"::equals).isPresent()));
        context.takeScreenshot("abomination-roster-named");
        context.setScreen(() -> null);
        context.waitTicks(2);
    }

    /** A frame and a reagent laid, the screen opened by a click and Play pressed in it, a Small making bleeds its maker and stands a creature. */
    private static void smallMaking(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var organ = organ(minecraft);
            organ.setItem(AmalgamationOrganTile.FRAME, new ItemStack(AbominationContent.frameItem(FrameSize.SMALL, FrameForm.FLESH)));
            organ.setItem(AmalgamationOrganTile.REAGENT, new ItemStack(AbominationContent.SEVERED_CHELA));
            var player = player(minecraft);
            player.setHealth(20);
            expect((organ.refusalsFor(player) & AmalgamationOrganTile.REFUSE_NO_JAR) != 0, "Expected a making with no jar laid to be refused");
            organ.setItem(AmalgamationOrganTile.JAR, new ItemStack(AbominationContent.GLASS_JAR));
            expect((organ.refusalsFor(player) & AmalgamationOrganTile.REFUSE_NO_JAR) == 0, "Expected an empty jar to satisfy the organ");
        });

        // The maker stands between the console and the font, and opens the screen with an empty hand
        aimFrom(context, server, 0.5, FLAT_FEET, STAND_Z, 0.5, FLAT_FEET + 0.5, CONSOLE.getZ() + 0.5, 3);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        });
        context.waitTicks(5);
        rightClick(context);
        waitForClient(context, 40, "Expected the organ's screen to open", minecraft -> minecraft.gui.screen() instanceof AmalgamationOrganScreen);
        waitForClient(context, 40, "Expected nothing to refuse a Small flesh making with claws",
                minecraft -> minecraft.gui.screen() instanceof AmalgamationOrganScreen screen && screen.getMenu().refusals() == 0 && screen.getMenu().ranks() == 1);
        context.takeScreenshot("abomination-screen-laid");

        var play = panelPoint(context, PLAY_X, PLAY_Y);
        click(context, play[0], play[1], 4);
        waitFor(context, server, 20, "Expected the Play button to start the hymn", minecraft -> organ(minecraft).isPlaying());
        server.runOnServer(minecraft ->
        {
            var organ = organ(minecraft);
            expect(organ.drawing() == EssenceRegistry.SUFFERING, "Expected a Flesh making to draw Suffering, got " + organ.drawing());
            // Relays would pour it in a little at a time; the test pours it all at once
            int took = organ.receive(EssenceRegistry.SUFFERING, 10_000);
            expect(took > 0, "Expected the organ to take Suffering while it plays");
            expect(organ.receive(EssenceRegistry.STILLNESS, 100) == 0, "Expected the organ to refuse an essence its making does not draw");
        });
        context.waitTicks(200);
        hover(context, null);
        context.takeScreenshot("abomination-screen-playing");
        float midHealth = server.computeOnServer(minecraft -> player(minecraft).getHealth());
        expect(midHealth < 20, "Expected the hymn to have bled its maker by a third of the way, health " + midHealth);
        context.setScreen(() -> null);
        context.waitTicks(2);

        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        context.waitTicks(100);
        context.takeScreenshot("abomination-making-bleeds");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

        // The jar laid in the organ stands on the console: its cork lifts over the hymn's last beat, the body is drawn into it and grows inside,
        // and the cork drops back on
        aimFrom(context, server, 0.5, FLAT_FEET, STAND_Z, 0.5, FLAT_FEET + 1.4, CONSOLE.getZ() + 0.5, 5);
        context.takeScreenshot("abomination-jar-on-console");
        waitFor(context, server, 600, "Expected the hymn to reach its last beats", minecraft ->
                organ(minecraft).tick() >= organ(minecraft).total() - OrganHymn.BEAT / 3);
        context.takeScreenshot("abomination-jar-cork-lifting");
        waitForClient(context, 60, "Expected the client to see the making drawn into the jar", minecraft ->
                minecraft.level.getBlockEntity(CONSOLE) instanceof AmalgamationOrganTile organ && organ.closing() != null
                        && minecraft.level.getGameTime() - organ.closedAt() >= 12);
        context.takeScreenshot("abomination-jar-filling");
        waitForClient(context, 60, "Expected the jar's cork to settle", minecraft ->
                minecraft.level.getBlockEntity(CONSOLE) instanceof AmalgamationOrganTile organ
                        && minecraft.level.getGameTime() - organ.closedAt() >= KnittingRender.JAR_SETTLED + 10);
        context.takeScreenshot("abomination-jar-filled-on-console");
        waitFor(context, server, 600, "Expected the Small making to fill the jar laid in the organ",
                minecraft -> GlassJarItem.jarred(organ(minecraft).getItem(AmalgamationOrganTile.JAR)) != null);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var organ = organ(minecraft);
            var jar = organ.getItem(AmalgamationOrganTile.JAR);
            var jarred = GlassJarItem.jarred(jar);
            expect(bodies(minecraft, FrameSize.SMALL).isEmpty(), "Expected the making to wait in its jar, not stand in the world");
            expect(jar.getCount() == 1 && jar.getMaxStackSize() == 1, "Expected one filled jar that doesn't stack, got " + jar);
            expect(jarred.design().form() == FrameForm.FLESH && jarred.design().parts().equals(List.of(AbominationPart.CLAWS)),
                    "Expected a flesh body with claws in the jar, got " + jarred.design());
            expect(player.getUUID().equals(jarred.maker()), "Expected the player to be the jarred creature's maker");
            expect(AbominationRoster.get(minecraft).keptBy(player.getUUID(), FrameSize.SMALL).filter(jarred.body()::equals).isPresent(),
                    "Expected the roster to keep the jarred creature in its maker's Small place");
            expect(AbominationRoster.get(minecraft).lastSeen(jarred.body()).filter(AbominationRoster.Sighting::jarred).isPresent(),
                    "Expected the roster to have seen the making go into its jar");
            expect(!organ.isPlaying(), "Expected the hymn to close with the making");
            expect(organ.getItem(AmalgamationOrganTile.FRAME).isEmpty() && organ.getItem(AmalgamationOrganTile.REAGENT).isEmpty(),
                    "Expected the making to take the frame and the reagent");
            float health = player.getHealth();
            expect(health <= 20 - 5 + 0.01F, "Expected five draughts of blood for a Small frame with claws, health " + health);
            // The maker takes the jar out of the organ
            player.setItemInHand(InteractionHand.MAIN_HAND, jar.copy());
            organ.setItem(AmalgamationOrganTile.JAR, ItemStack.EMPTY);
        });

        // The filled jar in hand and in the inventory, its creature stirring inside
        hideGui(context, false);
        aimFrom(context, server, 0.5, FLAT_FEET, 1.5, 4.5, FLAT_FEET + 1.2, 1.5, 20);
        context.takeScreenshot("abomination-jar-in-hand");
        context.setScreen(() -> new InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
        context.waitTicks(10);
        context.takeScreenshot("abomination-jar-inventory");
        context.setScreen(() -> null);
        context.waitTicks(2);
        hideGui(context, true);

        // A click on the floor lets it out, and the empty jar stays in hand
        aimFrom(context, server, 0.5, FLAT_FEET, 1.5, 2.5, FLAT_FEET, 0.5, 3);
        rightClick(context);
        waitFor(context, server, 20, "Expected a click on the floor to let the jarred creature out", minecraft -> !bodies(minecraft, FrameSize.SMALL).isEmpty());
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var body = bodies(minecraft, FrameSize.SMALL).getFirst();
            var design = body.design();
            expect(design.form() == FrameForm.FLESH && design.parts().equals(List.of(AbominationPart.CLAWS)),
                    "Expected a flesh body with claws, got " + design);
            expect(player.getUUID().equals(body.makerId()), "Expected the player to be the creature's maker");
            expect(body.blockPosition().equals(new BlockPos(2, FLAT_FEET, 0)), "Expected it let out over the clicked floor, stands at " + body.blockPosition());
            expect(AbominationRoster.get(minecraft).keptBy(player.getUUID(), FrameSize.SMALL).filter(body.getUUID()::equals).isPresent(),
                    "Expected the roster to keep the let out creature in its maker's Small place");
            var hand = player.getMainHandItem();
            expect(hand.is(AbominationContent.GLASS_JAR) && GlassJarItem.jarred(hand) == null && hand.getCount() == 1,
                    "Expected the empty jar left in hand, holds " + hand);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
        aimFrom(context, server, 2.6, FLAT_FEET + 1.4, STAND_Z + 1.6, 0.5, FLAT_FEET + 0.8, FONT.getZ() + 0.5, 10);
        context.takeScreenshot("abomination-made-small-flesh");
    }

    /** The three items of the Shoulder Eye laid without a frame play its lesson, which drops an eye and takes them. */
    private static void lesson(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("kill @e[type=item]");
        server.runOnServer(minecraft ->
        {
            var organ = organ(minecraft);
            organ.setItem(AmalgamationOrganTile.REAGENT, new ItemStack(Items.SPIDER_EYE));
            organ.setItem(AmalgamationOrganTile.REAGENT + 1, new ItemStack(Items.ENDER_EYE));
            organ.setItem(AmalgamationOrganTile.REAGENT + 2, new ItemStack(VoidHeartItems.VOID_PEARL));
            var player = player(minecraft);
            player.setHealth(20);
            player.teleportTo(0.5, FLAT_FEET, STAND_Z);
            expect(organ.laysLesson(), "Expected the three items laid without a frame to be the lesson");
            expect(organ.refusalsFor(player) == 0, "Expected nothing to refuse the lesson, refusals " + Integer.toBinaryString(organ.refusalsFor(player)));
            organ.press(player, AmalgamationOrganTile.BUTTON_PLAY);
            expect(organ.isPlaying(), "Expected the lesson to start");
            organ.receive(EssenceRegistry.SUFFERING, 10_000);
        });
        // The maker stands beside the font and may pick the eye up as soon as it drops
        waitFor(context, server, 400, () -> "Expected the lesson to drop a Shoulder Eye, still playing: " + server.computeOnServer(minecraft ->
                        organ(minecraft).isPlaying() + ", holding: " + organ(minecraft).isHolding()),
                minecraft -> !drops(minecraft, FONT, VoidHeartItems.SHOULDER_EYE).isEmpty() || player(minecraft).getInventory().contains(
                        new ItemStack(VoidHeartItems.SHOULDER_EYE)));
        server.runOnServer(minecraft ->
        {
            var organ = organ(minecraft);
            for (int slot = AmalgamationOrganTile.REAGENT; slot < AmalgamationOrganTile.SLOTS; slot++)
                expect(organ.getItem(slot).isEmpty(), "Expected the lesson to take its three items, slot " + slot + " holds " + organ.getItem(slot));
        });
    }

    /**
     * A sneaking touch with an empty hand only tells where the creature keeps. The Tending Bell, rung at it, opens its ring: a click on the outer ring makes
     * it stay, then wander about where it stands, then follow its maker again, each on the inner ring sets its combat stance, the number keys pick on
     * either ring, and a name written in the plate under them, kept with Enter, names it.
     */
    private static void stances(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("kill @e[type=item]");
        server.runOnServer(minecraft -> touch(minecraft));
        expect(server.computeOnServer(minecraft -> small(minecraft).movement() == MovementStance.FOLLOW),
                "Expected a sneaking touch with an empty hand only to tell where it keeps");

        var ring = ring(context, server);
        hover(context, ring, ring.sectorCenter(true, MovementStance.STAY.ordinal()));
        context.takeScreenshot("abomination-bell-ring");
        clickRing(context, ring.sectorCenter(true, MovementStance.STAY.ordinal()));
        waitFor(context, server, 20, "Expected Stay picked on the ring to make it stay", minecraft -> small(minecraft).isStaying());
        hover(context, ring, new int[] {2, 2});
        context.takeScreenshot("abomination-bell-ring-stay");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        waitForClient(context, 10, "Expected Escape to close the ring", minecraft -> minecraft.gui.screen() == null);
        hideGui(context, false);
        context.waitTicks(5);
        context.takeScreenshot("abomination-bell-in-hand");
        hideGui(context, true);
        var before = server.computeOnServer(minecraft -> small(minecraft).position());
        server.runOnServer(minecraft -> player(minecraft).teleportTo(10.5, FLAT_FEET, 6.5));
        context.waitTicks(80);
        var after = server.computeOnServer(minecraft -> small(minecraft).position());
        expect(after.distanceTo(before) < 1, "Expected a staying creature to keep its place, moved from " + before + " to " + after);

        ring = ring(context, server);
        clickRing(context, ring.sectorCenter(true, MovementStance.WANDER.ordinal()));
        waitFor(context, server, 20, "Expected Wander picked on the ring to make it wander", minecraft -> small(minecraft).movement() == MovementStance.WANDER);
        context.setScreen(() -> null);
        context.waitTicks(200);
        var wandered = server.computeOnServer(minecraft -> small(minecraft).position());
        expect(Math.hypot(wandered.x - before.x, wandered.z - before.z) <= AbominationBalance.GUARD_HOME + 1.5,
                "Expected a wandering creature to keep about where it was told, strayed to " + wandered + " from " + before);

        ring = ring(context, server);
        for (var stance : CombatStance.values())
        {
            clickRing(context, ring.sectorCenter(false, stance.ordinal()));
            waitFor(context, server, 20, "Expected " + stance + " picked on the ring to set its combat stance", minecraft -> small(minecraft).combat() == stance);
        }
        // The number keys pick on the inner ring, and with Shift on the outer
        context.getInput().pressKey(InputConstants.KEY_1);
        waitFor(context, server, 20, "Expected 1 to pick the inner ring's first stance", minecraft -> small(minecraft).combat() == CombatStance.AGGRESSIVE);
        context.getInput().holdShift();
        context.getInput().pressKey(InputConstants.KEY_2);
        context.getInput().releaseShift();
        waitFor(context, server, 20, "Expected Shift+2 to pick the outer ring's second stance", minecraft -> small(minecraft).movement() == MovementStance.STAY);
        expect(context.computeOnClient(minecraft -> minecraft.gui.screen() instanceof TendingBellScreen), "Expected the ring to stay open after a key pick");
        clickRing(context, ring.sectorCenter(false, CombatStance.DEFENSIVE.ordinal()));

        clickRing(context, ring.nameCenter());
        // It bears the name the roster gave it, the cursor after it
        for (int key = 0; key < 8; key++)
            context.getInput().pressKey(InputConstants.KEY_BACKSPACE);
        context.getInput().typeChars("Quillback");
        context.waitTicks(2);
        context.takeScreenshot("abomination-bell-naming");
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        waitFor(context, server, 20, "Expected Enter to name it from the ring", minecraft ->
                small(minecraft).getCustomName() != null && small(minecraft).getCustomName().getString().equals("Quillback"));

        clickRing(context, ring.sectorCenter(true, MovementStance.FOLLOW.ordinal()));
        waitFor(context, server, 20, "Expected Follow picked on the ring to make it follow", minecraft -> small(minecraft).movement() == MovementStance.FOLLOW);
        context.setScreen(() -> null);
        waitFor(context, server, 300, "Expected the creature to follow its maker", minecraft -> small(minecraft).distanceTo(player(minecraft)) < 4);
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
    }

    /** Rings the Tending Bell plainly at the Small creature, and waits for its ring to open. */
    private static TendingBellScreen ring(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> bell(minecraft, small(minecraft), false));
        waitForClient(context, 20, "Expected the bell rung at a creature to open its ring", minecraft -> minecraft.gui.screen() instanceof TendingBellScreen);
        return context.computeOnClient(minecraft -> (TendingBellScreen) minecraft.gui.screen());
    }

    private static void clickRing(ClientGameTestContext context, int[] at)
    {
        click(context, at[0], at[1], 3);
    }

    private static void hover(ClientGameTestContext context, TendingBellScreen ring, int[] at)
    {
        double scale = context.computeOnClient(minecraft -> minecraft.getWindow().getGuiScale());
        context.getInput().setCursorPos(at[0] * scale, at[1] * scale);
        context.waitTicks(3);
    }

    /** One body of each size and form stands in a row, still, for the eye. */
    private static void forms(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute as @a at @a run voidheart abomination spawn medium earth claws+maw");
        server.runCommand("execute as @a at @a run voidheart abomination spawn large metal legs+claws bulk");
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            expect(bodies(minecraft, FrameSize.MEDIUM).size() == 1 && bodies(minecraft, FrameSize.LARGE).size() == 1,
                    "Expected the command to form a Medium and a Large creature");
            double x = 6;
            for (var size : FrameSize.values())
            {
                var body = bodies(minecraft, size).getFirst();
                body.setStaying(true);
                body.snapTo(x, FLAT_FEET, 10.5, 90, 0);
                body.setYHeadRot(90);
                body.setYBodyRot(90);
                x += 2.5 + size.ordinal() * 1.5;
            }
        });
        context.waitTicks(20);
        server.runCommand("tick freeze");
        aimFrom(context, server, 2.5, FLAT_FEET + 2.2, 15.5, 9.5, FLAT_FEET + 0.8, 10.5, 5);
        context.takeScreenshot("abomination-forms-front");
        aimFrom(context, server, 13.5, FLAT_FEET + 1.8, 5.5, 9.5, FLAT_FEET + 0.8, 10.5, 5);
        context.takeScreenshot("abomination-forms-behind");
        aimFrom(context, server, 6.5, FLAT_FEET + 0.9, 12.3, 6, FLAT_FEET + 0.4, 10.5, 5);
        context.takeScreenshot("abomination-forms-small-close");
        server.runCommand("tick unfreeze");
    }

    /**
     * A chime set down by a real click stands two high with its crook toward its setter. A guardian let out of a jar near it links to it and keeps under
     * its ring; a monster outside the ring is left alone, one inside it is fought while the chime rings out. Jarred and let out again, it links again.
     */
    private static void guarding(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("kill @e[type=item]");
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AbominationContent.WIND_CHIME)));
        aimFrom(context, server, -7.5, FLAT_FEET, 8.8, -7.5, FLAT_FEET, 6.5, 5);
        rightClick(context);
        waitFor(context, server, 20, "Expected a click on the floor to set the chime down", minecraft ->
                minecraft.overworld().getBlockState(CHIME).is(AbominationContent.WIND_CHIME)
                        && minecraft.overworld().getBlockState(CHIME.above()).is(AbominationContent.WIND_CHIME));
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var state = level.getBlockState(CHIME);
            expect(state.getValue(WindChimeBlock.HALF) == DoubleBlockHalf.LOWER, "Expected the clicked block to hold the chime's lower half");
            expect(level.getBlockState(CHIME.above()).getValue(WindChimeBlock.HALF) == DoubleBlockHalf.UPPER, "Expected the upper half over it");
            expect(state.getValue(WindChimeBlock.FACING) == Direction.SOUTH,
                    "Expected the chime's crook to reach toward whoever set it down, faces " + state.getValue(WindChimeBlock.FACING));
            expect(level.getBlockEntity(CHIME) instanceof WindChimeTile, "Expected the lower half to hold the chime's block entity");
            expect(!(level.getBlockEntity(CHIME.above()) instanceof WindChimeTile), "Expected the upper half to hold nothing");
            expect(player(minecraft).getMainHandItem().isEmpty(), "Expected setting the chime down to use it up");
        });

        // A guardian made into a jar by command, let out near the chime
        server.runCommand("execute as @a at @a run voidheart abomination spawn medium flesh claws guardian+jar");
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(bodies(minecraft, FrameSize.MEDIUM).isEmpty(), "Expected the command to put the guardian in a jar, not the world");
            var inventory = player.getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++)
                if (GlassJarItem.jarred(inventory.getItem(slot)) != null)
                {
                    player.setItemInHand(InteractionHand.MAIN_HAND, inventory.removeItemNoUpdate(slot));
                    break;
                }
            expect(GlassJarItem.jarred(player.getMainHandItem()) != null, "Expected the command's filled jar in the inventory");
            useOn(player, new BlockPos(-5, FLAT_FEET - 1, 9));
        });
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var guardians = bodies(minecraft, FrameSize.MEDIUM);
            expect(guardians.size() == 1, "Expected the jar to let the guardian out, found " + guardians.size());
            var guardian = guardians.getFirst();
            expect(guardian.isGuardian(), "Expected a guardian");
            expect(guardian.chime() == null, "Expected a guardian let out near a chime to wait unbound, keeps to " + guardian.chime());

            // The bell takes its note, and rung at the chime binds it there; rung there again with its note, unbinds it
            var player = player(minecraft);
            player.getInventory().add(player.getMainHandItem().copyAndClear());
            bell(minecraft, guardian, true);
            expect(player.getMainHandItem().has(VoidHeartDataComponents.BELL_NOTE), "Expected the bell rung sneaking at a guardian to take its note");
            useOn(player, CHIME.above());
            expect(CHIME.equals(guardian.chime()), "Expected the bell rung at the chime to bind the guardian to it, keeps to " + guardian.chime());
            expect(!player.getMainHandItem().has(VoidHeartDataComponents.BELL_NOTE), "Expected binding to spend the note");
            bell(minecraft, guardian, true);
            useOn(player, CHIME);
            expect(guardian.chime() == null, "Expected the bell rung at its own chime to unbind the guardian, keeps to " + guardian.chime());
            bell(minecraft, guardian, false);
        });
        // Rung plainly, a guardian's ring takes its note in place of a movement stance
        waitForClient(context, 20, "Expected the bell rung at the guardian to open its ring", minecraft -> minecraft.gui.screen() instanceof TendingBellScreen);
        var ring = context.computeOnClient(minecraft -> (TendingBellScreen) minecraft.gui.screen());
        hover(context, ring, ring.sectorCenter(true, 0));
        context.takeScreenshot("abomination-bell-ring-guardian");
        clickRing(context, ring.sectorCenter(true, 0));
        waitFor(context, server, 20, "Expected the guardian's ring to take its note", minecraft -> player(minecraft).getMainHandItem().has(VoidHeartDataComponents.BELL_NOTE));
        context.setScreen(() -> null);
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var guardian = bodies(minecraft, FrameSize.MEDIUM).getFirst();
            useOn(player(minecraft), CHIME);
            expect(CHIME.equals(guardian.chime()), "Expected the guardian bound again, keeps to " + guardian.chime());
        });
        waitForClient(context, 20, "Expected the client to see the guardian's chime", minecraft ->
                minecraft.level.getEntitiesOfClass(Abomination.class, new AABB(CHIME).inflate(32)).stream().anyMatch(body -> CHIME.equals(body.chime())));
        waitFor(context, server, 300, "Expected the guardian to walk under the chime's ring", minecraft ->
        {
            var guardian = bodies(minecraft, FrameSize.MEDIUM).getFirst();
            var home = guardian.home();
            return home != null && Math.hypot(guardian.getX() - home.x, guardian.getZ() - home.z) <= AbominationBalance.GUARD_HOME + 0.5;
        });
        context.waitTicks(40);
        aimFrom(context, server, -4.6, FLAT_FEET + 1.4, 10.2, -7.5, FLAT_FEET + 1.4, 6.6, 10);
        context.takeScreenshot("abomination-chime-rest");
        aimFrom(context, server, -7.5, FLAT_FEET, 8.4, -7.5, FLAT_FEET + 1.6, 6.8, 10);
        context.takeScreenshot("abomination-chime-below");

        // Looking at the chime or its guardian shows the thread between them and the ring
        server.runCommand("tick freeze");
        // From behind the post, which stands opposite its crook, so the guardian under the ring can't come between
        var back = server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(CHIME).getValue(WindChimeBlock.FACING).getOpposite());
        double postX = CHIME.getX() + 0.5 + back.getStepX() * 0.3, postZ = CHIME.getZ() + 0.5 + back.getStepZ() * 0.3;
        aimFrom(context, server, postX + back.getStepX() * 2.5 + back.getClockWise().getStepX() * 1.5, FLAT_FEET,
                postZ + back.getStepZ() * 2.5 + back.getClockWise().getStepZ() * 1.5, postX, FLAT_FEET + 1.2, postZ, 10);
        waitForClient(context, 20, "Expected the crosshair on the chime", minecraft ->
                minecraft.hitResult instanceof BlockHitResult hit && minecraft.level.getBlockState(hit.getBlockPos()).is(AbominationContent.WIND_CHIME));
        context.takeScreenshot("abomination-chime-link-chime");
        var guardianAt = server.computeOnServer(minecraft -> bodies(minecraft, FrameSize.MEDIUM).getFirst().position());
        aimFrom(context, server, guardianAt.x + 2, FLAT_FEET, guardianAt.z + 2, guardianAt.x, FLAT_FEET + 0.8, guardianAt.z, 10);
        waitForClient(context, 20, "Expected the crosshair on the guardian", minecraft ->
                minecraft.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof Abomination);
        context.takeScreenshot("abomination-chime-link-creature");
        aimFrom(context, server, guardianAt.x + 2, FLAT_FEET, guardianAt.z + 2, guardianAt.x + 2, FLAT_FEET + 1.6, guardianAt.z + 10, 10);
        context.takeScreenshot("abomination-chime-link-away");
        server.runCommand("tick unfreeze");

        // A monster standing outside the ring is left alone
        server.runOnServer(minecraft -> calm(spawn(minecraft, EntityTypes.HUSK, -7.5 + AbominationBalance.RING + 6, FLAT_FEET, 6.5)));
        context.waitTicks(40);
        server.runOnServer(minecraft ->
        {
            var target = bodies(minecraft, FrameSize.MEDIUM).getFirst().getTarget();
            expect(target == null, "Expected the guardian to leave a monster outside its ring alone, targets " + target);
        });

        // One inside the ring is fought, and the chime rings out
        server.runOnServer(minecraft -> calm(spawn(minecraft, EntityTypes.HUSK, -7.5 + 5, FLAT_FEET, 4.5)).addTag("near"));
        waitFor(context, server, 60, "Expected the guardian to take the monster inside its ring", minecraft ->
                bodies(minecraft, FrameSize.MEDIUM).getFirst().getTarget() instanceof Husk husk && husk.entityTags().contains("near"));
        waitFor(context, server, 60, "Expected the chime to ring out while its guardian fights",
                minecraft -> minecraft.overworld().getBlockEntity(CHIME) instanceof WindChimeTile chime && chime.isAlarmed());
        waitForClient(context, 20, "Expected the client's chime to ring out too",
                minecraft -> minecraft.level.getBlockEntity(CHIME) instanceof WindChimeTile chime && chime.isAlarmed());
        aimFrom(context, server, -4.6, FLAT_FEET + 1.4, 10.2, -7.5, FLAT_FEET + 1.4, 6.6, 10);
        context.takeScreenshot("abomination-chime-ringing");
        waitFor(context, server, 600, "Expected the guardian to kill the monster inside its ring", minecraft ->
                minecraft.overworld().getEntities(EntityTypes.HUSK, husk -> husk.isAlive() && husk.entityTags().contains("near")).isEmpty());
        server.runCommand("kill @e[type=husk]");
        server.runCommand("kill @e[type=item]");
        waitFor(context, server, 300, "Expected the guardian to go back under the chime", minecraft ->
        {
            var guardian = bodies(minecraft, FrameSize.MEDIUM).getFirst();
            var home = guardian.home();
            return guardian.getTarget() == null && Math.hypot(guardian.getX() - home.x, guardian.getZ() - home.z) <= AbominationBalance.GUARD_HOME + 0.5;
        });

        hideGui(context, false);
        aimFrom(context, server, -7.5, FLAT_FEET, 9.5, -7.5, FLAT_FEET + 0.5, CHIME.getZ() + 0.8, 10);
        context.waitTicks(20);
        context.takeScreenshot("abomination-chime-jade");
        hideGui(context, true);

        // Jarred again by its maker and let out a little way off, it keeps to the chime still
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var guardian = bodies(minecraft, FrameSize.MEDIUM).getFirst();
            var id = guardian.getUUID();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AbominationContent.GLASS_JAR));
            player.interactOn(guardian, InteractionHand.MAIN_HAND, guardian.position());
            expect(bodies(minecraft, FrameSize.MEDIUM).isEmpty(), "Expected an empty jar used on its creature to take it in");
            var jarred = GlassJarItem.jarred(player.getMainHandItem());
            expect(jarred != null && jarred.body().equals(id), "Expected the jar in hand to hold the same creature, holds " + player.getMainHandItem());
            expect(AbominationRoster.get(minecraft).keptBy(player.getUUID(), FrameSize.MEDIUM).filter(id::equals).isPresent(),
                    "Expected a jarred creature to keep its maker's place");
            useOn(player, new BlockPos(-10, FLAT_FEET - 1, 3));
            var guardians = bodies(minecraft, FrameSize.MEDIUM);
            expect(guardians.size() == 1 && guardians.getFirst().getUUID().equals(id), "Expected the same guardian let out again");
            expect(CHIME.equals(guardians.getFirst().chime()), "Expected it to keep to the chime again, keeps to " + guardians.getFirst().chime());
        });
    }

    /** A filled jar dropped won't burn or age away, and broken all the same it kills its creature for good and frees its maker's place. */
    private static void lostJar(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("kill @e[type=item]");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var level = minecraft.overworld();
            var guardian = bodies(minecraft, FrameSize.MEDIUM).getFirst();
            guardian.rename("Sentry");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AbominationContent.GLASS_JAR));
            player.interactOn(guardian, InteractionHand.MAIN_HAND, guardian.position());
            var jarred = GlassJarItem.jarred(player.getMainHandItem());
            expect(jarred != null && jarred.name().filter("Sentry"::equals).isPresent(), "Expected the jar to keep the guardian's name, has " + jarred);
            expect(player.getMainHandItem().getHoverName().getString().contains("Sentry"),
                    "Expected the jar to be called by its creature's name, is " + player.getMainHandItem().getHoverName().getString());
            var drop = new ItemEntity(level, -4.5, FLAT_FEET + 0.1, 3.5, player.getMainHandItem().copy());
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            drop.setNeverPickUp();
            drop.setDeltaMovement(0, 0, 0);
            level.addFreshEntity(drop);
        });
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var drop = jarDrop(minecraft);
            expect(drop.getAge() < 0, "Expected a dropped filled jar never to age away, age " + drop.getAge());
            expect(!drop.hurtServer(level, level.damageSources().inFire(), 10) && drop.isAlive(), "Expected a filled jar not to burn");
        });
        aimFrom(context, server, -4.5, FLAT_FEET + 0.3, 5.3, -4.5, FLAT_FEET + 0.2, 3.5, 10);
        context.takeScreenshot("abomination-jar-on-ground");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var drop = jarDrop(minecraft);
            drop.hurtServer(level, level.damageSources().cactus(), 10);
            expect(!drop.isAlive(), "Expected a cactus to break the dropped jar");
            expect(AbominationRoster.get(minecraft).keptBy(player(minecraft).getUUID(), FrameSize.MEDIUM).isEmpty(),
                    "Expected a broken jar to kill its creature and free its maker's place");
        });
    }

    /**
     * Released from the Kept roster, after a press and its confirmation, a loose creature dies at once and a jarred one's jar empties in its maker's
     * inventory, both places freed.
     */
    private static void releasing(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("kill @e[type=item]");
        aimFrom(context, server, 0.5, FLAT_FEET, STAND_Z, 0.5, FLAT_FEET + 0.5, CONSOLE.getZ() + 0.5, 3);
        server.runCommand("execute as @a at @a run voidheart abomination spawn small flesh");
        server.runCommand("execute as @a at @a run voidheart abomination spawn medium earth none jar");
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            // Kept to one side, so the click on the console doesn't land on it
            bodies(minecraft, FrameSize.SMALL).getFirst().snapTo(2.5, FLAT_FEET, 0.5, 0, 0);
            expect(jarsHeld(minecraft) == 1, "Expected the Medium creature in a jar in its maker's inventory");
        });
        rightClick(context);
        waitForClient(context, 40, "Expected the organ's screen to open", minecraft -> minecraft.gui.screen() instanceof AmalgamationOrganScreen);
        var kept = panelPoint(context, 206 + 17, 5 + 6);
        click(context, kept[0], kept[1], 4);
        waitForClient(context, 20, "Expected the roster to list the Small and Medium creatures", minecraft ->
                minecraft.gui.screen() instanceof AmalgamationOrganScreen screen && screen.getMenu().rosterShown()
                        && screen.getMenu().getKept().stream().anyMatch(line -> line.size() == FrameSize.SMALL)
                        && screen.getMenu().getKept().stream().anyMatch(line -> line.size() == FrameSize.MEDIUM));
        // Named from the roster while it rests in its jar, the jar takes up the name
        var mediumName = panelPoint(context, 170, 20 + 26 + 8);
        click(context, mediumName[0], mediumName[1], 3);
        context.getInput().typeChars("Mire");
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        waitFor(context, server, 60, "Expected the jar in its maker's inventory to take up the name given from the roster", minecraft ->
        {
            var inventory = player(minecraft).getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++)
            {
                var jarred = GlassJarItem.jarred(inventory.getItem(slot));
                if (jarred != null && jarred.name().filter("Mire"::equals).isPresent() && inventory.getItem(slot).getHoverName().getString().contains("Mire"))
                    return true;
            }
            return false;
        });
        // Hovered, a row shows its creature's body, the jarred one beside its jar
        hover(context, new int[] {60, 20 + 13});
        context.takeScreenshot("abomination-kept-loose");
        hover(context, new int[] {60, 20 + 26 + 13});
        context.takeScreenshot("abomination-kept-jarred");
        var small = panelPoint(context, 211, 20 + 13);
        hover(context, new int[] {211, 20 + 13});
        context.takeScreenshot("abomination-release-plate");

        click(context, small[0], small[1], 4);
        hover(context, null);
        context.takeScreenshot("abomination-release-armed");
        hover(context, new int[] {211, 20 + 13});
        context.takeScreenshot("abomination-release-confirm");
        expect(server.computeOnServer(minecraft -> bodies(minecraft, FrameSize.SMALL).size()) == 1, "Expected a first press of Release to leave the creature");
        click(context, small[0], small[1], 4);
        waitFor(context, server, 20, "Expected the confirmed release to kill the loose Small creature and free its place", minecraft ->
                bodies(minecraft, FrameSize.SMALL).isEmpty() && AbominationRoster.get(minecraft).keptBy(player(minecraft).getUUID(), FrameSize.SMALL).isEmpty());

        var medium = panelPoint(context, 211, 20 + 26 + 13);
        click(context, medium[0], medium[1], 4);
        click(context, medium[0], medium[1], 4);
        waitFor(context, server, 60, "Expected the confirmed release to empty the Medium creature's jar in its maker's inventory and free its place", minecraft ->
                jarsHeld(minecraft) == 0 && AbominationRoster.get(minecraft).keptBy(player(minecraft).getUUID(), FrameSize.MEDIUM).isEmpty());
        hover(context, null);
        context.takeScreenshot("abomination-release-done");
        context.setScreen(() -> null);
        context.waitTicks(2);
    }

    private static int jarsHeld(MinecraftServer minecraft)
    {
        var inventory = player(minecraft).getInventory();
        int held = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++)
            if (GlassJarItem.jarred(inventory.getItem(slot)) != null)
                held++;
        return held;
    }

    private static ItemEntity jarDrop(MinecraftServer minecraft)
    {
        var drops = minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(new BlockPos(-5, FLAT_FEET, 3)).inflate(3),
                entity -> GlassJarItem.jarred(entity.getItem()) != null);
        expect(drops.size() == 1, "Expected one dropped filled jar, found " + drops.size());
        return drops.getFirst();
    }

    /** A monster that stands still and never fights back, so a guardian's fight with it goes the same way each run. */
    private static Husk calm(Husk husk)
    {
        husk.setNoAi(true);
        husk.setPersistenceRequired();
        return husk;
    }

    /** Broken with a pickaxe, the console drops itself and what it held, and the pipe and font drop themselves. */
    private static void breaking(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("kill @e[type=item]");
        var pipe = OrganLayout.rank(CONSOLE, Direction.SOUTH, 1).getFirst();
        server.runOnServer(minecraft ->
        {
            organ(minecraft).setItem(AmalgamationOrganTile.FRAME, new ItemStack(AbominationContent.frameItem(FrameSize.SMALL, FrameForm.METAL)));
            var player = player(minecraft);
            // Far enough not to pick up what drops
            player.teleportTo(12.5, FLAT_FEET, -12.5);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE_PICKAXE));
            player.gameMode.destroyBlock(CONSOLE);
            player.gameMode.destroyBlock(pipe);
            player.gameMode.destroyBlock(FONT);
            // Broken from its top half, the chime goes whole and drops itself once
            player.gameMode.destroyBlock(CHIME.above());
        });
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            expect(!drops(minecraft, CONSOLE, AbominationContent.AMALGAMATION_ORGAN.asItem()).isEmpty(), "Expected the broken console to drop itself");
            expect(!drops(minecraft, CONSOLE, AbominationContent.frameItem(FrameSize.SMALL, FrameForm.METAL)).isEmpty(),
                    "Expected the broken console to drop the frame it held");
            expect(!drops(minecraft, pipe, AbominationContent.ORGAN_PIPE.asItem()).isEmpty(), "Expected a broken pipe to drop itself");
            expect(!drops(minecraft, FONT, AbominationContent.ORGAN_FONT.asItem()).isEmpty(), "Expected the broken font to drop itself");
            int chimes = drops(minecraft, CHIME, AbominationContent.WIND_CHIME.asItem()).stream().mapToInt(drop -> drop.getItem().getCount()).sum();
            expect(chimes == 1, "Expected the broken chime to drop itself once, dropped " + chimes);
            var level = minecraft.overworld();
            expect(level.getBlockState(CHIME).isAir() && level.getBlockState(CHIME.above()).isAir(), "Expected both halves of the chime gone");
        });
    }

    private static void touch(MinecraftServer minecraft)
    {
        var player = player(minecraft);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setShiftKeyDown(true);
        player.interactOn(bodies(minecraft, FrameSize.SMALL).getFirst(), InteractionHand.MAIN_HAND, player.position());
        player.setShiftKeyDown(false);
    }

    private static Abomination small(MinecraftServer minecraft)
    {
        return bodies(minecraft, FrameSize.SMALL).getFirst();
    }

    /** Rings the Tending Bell in the main hand at a creature, putting one there first if the hand holds none. */
    private static void bell(MinecraftServer minecraft, Abomination body, boolean sneaking)
    {
        var player = player(minecraft);
        if (!TendingBellItem.isBell(player.getMainHandItem()))
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AbominationContent.TENDING_BELL));
        player.setShiftKeyDown(sneaking);
        player.interactOn(body, InteractionHand.MAIN_HAND, body.position());
        player.setShiftKeyDown(false);
    }

    private static AmalgamationOrganTile organ(MinecraftServer minecraft)
    {
        if (minecraft.overworld().getBlockEntity(CONSOLE) instanceof AmalgamationOrganTile organ)
            return organ;
        throw new AssertionError("Expected an organ at " + CONSOLE);
    }

    private static List<Abomination> bodies(MinecraftServer minecraft, FrameSize size)
    {
        return List.copyOf(minecraft.overworld().getEntities(Abomination.typeOf(size), Abomination::isAlive));
    }

    private static List<ItemEntity> drops(MinecraftServer minecraft, BlockPos near, Item item)
    {
        return minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(near).inflate(3), entity -> entity.getItem().is(item));
    }

    /** A point on the organ's panel, in GUI units, from its place on the 248 by 232 panel centred on the screen. */
    private static int[] panelPoint(ClientGameTestContext context, int x, int y)
    {
        return context.computeOnClient(minecraft -> new int[] {
                (minecraft.getWindow().getGuiScaledWidth() - 248) / 2 + x,
                (minecraft.getWindow().getGuiScaledHeight() - 232) / 2 + y });
    }
}
