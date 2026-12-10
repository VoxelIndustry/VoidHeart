package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.screen.AmalgamationOrganScreen;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.AbominationRoster;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganTile;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganLayout;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganPipeBlock;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * An Amalgamation Organ stood by command counts its rank and font; its screen opens to a real click and plays a Small making through to a creature that
 * bleeds its maker, then the Shoulder Eye's lesson. The creature stays and follows at a sneaking touch, the three forms are seen side by side, and the
 * organ's blocks drop themselves and what it held when broken.
 */
public class AbominationClientTest implements FabricClientGameTest
{
    // The player faces north, so the console stands three blocks north facing south, its pipes behind it and its font two blocks out
    private static final BlockPos CONSOLE = new BlockPos(0, FLAT_FEET, -3);
    private static final BlockPos FONT    = CONSOLE.south(2);
    private static final double   STAND_Z = CONSOLE.getZ() + 1.5;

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
            // Only the lowest pipe of each column has its mouth
            var column = OrganLayout.rank(CONSOLE, Direction.SOUTH, 1).stream().filter(pos -> pos.getX() == 0).sorted((a, b) -> a.getY() - b.getY()).toList();
            expect(level.getBlockState(column.get(0)).getValue(OrganPipeBlock.MOUTH), "Expected the lowest pipe to show its mouth");
            expect(!level.getBlockState(column.get(1)).getValue(OrganPipeBlock.MOUTH), "Expected a pipe over another to hide its mouth");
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

        smallMaking(context, server);
        lesson(context, server);
        stayAndFollow(context, server);
        forms(context, server);
        breaking(context, server);
    }

    /** A frame and a reagent laid, the screen opened by a click and Play pressed in it, a Small making bleeds its maker and stands a creature. */
    private static void smallMaking(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var organ = organ(minecraft);
            organ.setItem(AmalgamationOrganTile.FRAME, new ItemStack(AbominationContent.frameItem(FrameSize.SMALL, FrameForm.FLESH)));
            organ.setItem(AmalgamationOrganTile.REAGENT, new ItemStack(AbominationContent.SEVERED_CHELA));
            player(minecraft).setHealth(20);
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

        var play = panelPoint(context, 176 + 24, 119 + 8);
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
        context.takeScreenshot("abomination-screen-playing");
        float midHealth = server.computeOnServer(minecraft -> player(minecraft).getHealth());
        expect(midHealth < 20, "Expected the hymn to have bled its maker by a third of the way, health " + midHealth);
        context.setScreen(() -> null);
        context.waitTicks(2);

        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        context.waitTicks(100);
        context.takeScreenshot("abomination-making-bleeds");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

        waitFor(context, server, 600, "Expected the Small making to stand a creature", minecraft -> !bodies(minecraft, FrameSize.SMALL).isEmpty());
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var body = bodies(minecraft, FrameSize.SMALL).getFirst();
            var design = body.design();
            expect(design.form() == FrameForm.FLESH && design.parts().equals(List.of(AbominationPart.CLAWS)),
                    "Expected a flesh body with claws, got " + design);
            expect(player.getUUID().equals(body.makerId()), "Expected the player to be the creature's maker");
            expect(AbominationRoster.get(minecraft).keptBy(player.getUUID(), FrameSize.SMALL).filter(body.getUUID()::equals).isPresent(),
                    "Expected the roster to keep the new creature in its maker's Small place");
            var organ = organ(minecraft);
            expect(!organ.isPlaying(), "Expected the hymn to close with the making");
            expect(organ.getItem(AmalgamationOrganTile.FRAME).isEmpty() && organ.getItem(AmalgamationOrganTile.REAGENT).isEmpty(),
                    "Expected the making to take the frame and the reagent");
            float health = player.getHealth();
            expect(health <= 20 - 5 + 0.01F, "Expected five draughts of blood for a Small frame with claws, health " + health);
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

    /** A sneaking touch with an empty hand makes the creature stay; another makes it follow its maker again. */
    private static void stayAndFollow(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("kill @e[type=item]");
        server.runOnServer(minecraft -> touch(minecraft));
        expect(server.computeOnServer(minecraft -> bodies(minecraft, FrameSize.SMALL).getFirst().isStaying()), "Expected a sneaking touch to make it stay");
        var before = server.computeOnServer(minecraft -> bodies(minecraft, FrameSize.SMALL).getFirst().position());
        server.runOnServer(minecraft -> player(minecraft).teleportTo(10.5, FLAT_FEET, 6.5));
        context.waitTicks(80);
        var after = server.computeOnServer(minecraft -> bodies(minecraft, FrameSize.SMALL).getFirst().position());
        expect(after.distanceTo(before) < 1, "Expected a staying creature to keep its place, moved from " + before + " to " + after);

        server.runOnServer(minecraft -> touch(minecraft));
        expect(server.computeOnServer(minecraft -> !bodies(minecraft, FrameSize.SMALL).getFirst().isStaying()), "Expected another touch to make it follow");
        waitFor(context, server, 300, "Expected the creature to follow its maker", minecraft ->
                bodies(minecraft, FrameSize.SMALL).getFirst().distanceTo(player(minecraft)) < 4);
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
        });
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            expect(!drops(minecraft, CONSOLE, AbominationContent.AMALGAMATION_ORGAN.asItem()).isEmpty(), "Expected the broken console to drop itself");
            expect(!drops(minecraft, CONSOLE, AbominationContent.frameItem(FrameSize.SMALL, FrameForm.METAL)).isEmpty(),
                    "Expected the broken console to drop the frame it held");
            expect(!drops(minecraft, pipe, AbominationContent.ORGAN_PIPE.asItem()).isEmpty(), "Expected a broken pipe to drop itself");
            expect(!drops(minecraft, FONT, AbominationContent.ORGAN_FONT.asItem()).isEmpty(), "Expected the broken font to drop itself");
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

    /** A point on the organ's panel, in GUI units, from its place on the 232 square panel centred on the screen. */
    private static int[] panelPoint(ClientGameTestContext context, int x, int y)
    {
        return context.computeOnClient(minecraft -> new int[] {
                (minecraft.getWindow().getGuiScaledWidth() - 232) / 2 + x,
                (minecraft.getWindow().getGuiScaledHeight() - 232) / 2 + y });
    }
}
