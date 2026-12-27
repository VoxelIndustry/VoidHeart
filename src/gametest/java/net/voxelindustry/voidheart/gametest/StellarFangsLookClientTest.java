package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.render.star.FangStrikeRender;
import net.voxelindustry.voidheart.client.render.star.StaffGlintRender;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.RuneHolders;
import net.voxelindustry.voidheart.common.content.star.Star;
import net.voxelindustry.voidheart.common.content.star.StarGlimmer;
import net.voxelindustry.voidheart.common.content.star.StarLink;
import net.voxelindustry.voidheart.common.content.star.StarTrait;
import net.voxelindustry.voidheart.common.content.star.Stars;
import net.voxelindustry.voidheart.common.content.star.litany.StellarFang;
import net.voxelindustry.voidheart.common.content.star.litany.StellarFangsLitany;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * How Stellar Fangs and the glint of a linked staff look, by day and at midnight: fangs hanging through their caster's eyes and from behind, in flight and
 * striking, from an even, a hot and a cold star, the game held still where a moment is short; and the staff in hand, from outside and in the hotbar with its
 * star whole, half drawn, spent and gone, which every client is told in steps.
 */
public class StellarFangsLookClientTest implements FabricClientGameTest
{
    private static final int Y = FLAT_FEET;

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
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamerule show_advancement_messages false");
                server.runCommand("gamemode survival @a");
                server.runOnServer(minecraft -> knowledge(minecraft).attune(4));
                server.runCommand("execute as @p run voidheart rune litany learn " + StellarFangsLitany.ID);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

                for (var time : List.of("noon", "midnight"))
                {
                    freezeTime(server, time);
                    hideGui(context, false);
                    glint(context, server, time);
                    hideGui(context, true);
                    fangs(context, server, time, "even", 0, 0);
                    fangs(context, server, time, "hot-dense", 1, 1);
                    fangs(context, server, time, "cold-swollen", -1, -1);
                    hideGui(context, false);
                }
            }
            finally
            {
                server.runCommand("tick unfreeze");
                restoreClient(context, server, saved);
            }
        }
    }

    private static Star star(MinecraftServer minecraft)
    {
        return Stars.get(minecraft).of(player(minecraft).getUUID());
    }

    private static void ready(ClientGameTestContext context, TestServerContext server, double heat, double weight)
    {
        server.runCommand("tick unfreeze");
        clearScene(server);
        server.runOnServer(minecraft ->
        {
            var stars = Stars.get(minecraft);
            var player = player(minecraft);
            stars.forget(player.getUUID());
            stars.seed(player.getUUID());
            star(minecraft).kindleTo(1, Stars.now(minecraft));
            star(minecraft).setTrait(StarTrait.HEAT, heat);
            star(minecraft).setTrait(StarTrait.WEIGHT, weight);
            var staff = new ItemStack(RuneContent.RUNE_STAFF);
            staff.set(VoidHeartDataComponents.RUNE, StellarFangsLitany.ARRANGEMENT);
            RuneHolders.setCharge(staff, RuneHolders.element(staff), RuneHolders.capacity(staff));
            staff.set(VoidHeartDataComponents.STAR_LINK, new StarLink(player.getUUID(), "Somebody"));
            player.getInventory().setItem(0, staff);
            player.getInventory().setSelectedSlot(0);
        });
        tp(server, 0.5, Y, 0.5);
        aimCamera(server, 0.5, Y, 0.5, 0.5, Y + 1.6, 9.5);
        context.waitTicks(15);
    }

    private static void camera(ClientGameTestContext context, CameraType type)
    {
        context.runOnClient(minecraft -> minecraft.options.setCameraType(type));
    }

    // The staff

    private static void glint(ClientGameTestContext context, TestServerContext server, String time)
    {
        ready(context, server, 0, 0);
        // As anyone else sees it, held side on and dropped
        server.runOnServer(minecraft ->
        {
            var holder = spawn(minecraft, EntityTypes.HUSK, 0.5, Y, 3);
            holder.setNoAi(true);
            holder.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, player(minecraft).getMainHandItem().copy());
            holder.setYRot(90);
            holder.setYBodyRot(90);
            holder.setYHeadRot(90);
            var dropped = new net.minecraft.world.entity.item.ItemEntity(minecraft.overworld(), 2, Y, 3, player(minecraft).getMainHandItem().copy(), 0, 0, 0);
            dropped.setNeverPickUp();
            minecraft.overworld().addFreshEntity(dropped);
        });
        shown(context, server, "held", time);
        clearScene(server);
        shown(context, server, "even-full", time);
        context.waitTicks(10);
        expect(glimmer(context).equals(new StarGlimmer(StarGlimmer.STEPS, 0)), "Expected a whole, even star told, not " + glimmer(context));
        drawTo(server, 0.45);
        shown(context, server, "even-half", time);
        drawTo(server, 0);
        shown(context, server, "even-spent", time);
        expect(glimmer(context).brightness() == 0, "Expected a spent star told, not " + glimmer(context));
        ready(context, server, 1, 0);
        shown(context, server, "hot-full", time);
        ready(context, server, -1, 0);
        shown(context, server, "cold-full", time);
        expect(glimmer(context).heat() == -StarGlimmer.HEAT_STEPS, "Expected a cold star told, not " + glimmer(context));
        server.runOnServer(minecraft -> Stars.get(minecraft).forget(player(minecraft).getUUID()));
        shown(context, server, "gone", time);
        expect(glimmer(context) == null, "Expected a star that is gone to glimmer no more");
    }

    private static StarGlimmer glimmer(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft -> StaffGlintRender.shownBy(minecraft.player.getMainHandItem()));
    }

    private static void drawTo(TestServerContext server, double share)
    {
        server.runOnServer(minecraft ->
        {
            long now = Stars.now(minecraft);
            star(minecraft).draw(star(minecraft).brilliance(now) - share * star(minecraft).fullBrilliance(), now);
        });
    }

    private static void shown(ClientGameTestContext context, TestServerContext server, String name, String time)
    {
        context.waitTicks(16);
        context.takeScreenshot("staff-glint-" + name + "-" + time);
        if (!name.equals("even-full") && !name.equals("even-spent"))
            return;
        camera(context, CameraType.THIRD_PERSON_FRONT);
        context.waitTicks(3);
        context.takeScreenshot("staff-glint-" + name + "-" + time + "-outside");
        camera(context, CameraType.FIRST_PERSON);
    }

    // The fangs

    private static void fangs(ClientGameTestContext context, TestServerContext server, String time, String name, double heat, double weight)
    {
        ready(context, server, heat, weight);
        for (double x : new double[] { -4.5, 0.5, 5.5 })
            server.runOnServer(minecraft ->
            {
                var mob = spawn(minecraft, EntityTypes.HUSK, x, Y, 9.5);
                mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
                mob.setHealth(400);
                mob.setPersistenceRequired();
                mob.setNoAi(true);
            });
        context.waitTicks(5);
        context.getInput().holdKey(options -> options.keyUse);
        context.waitTicks(RuneBalance.CAST_WINDUP / 2);
        camera(context, CameraType.THIRD_PERSON_FRONT);
        context.waitTicks(1);
        context.takeScreenshot("staff-glint-" + name + "-" + time + "-raised");
        camera(context, CameraType.FIRST_PERSON);
        context.waitTicks(RuneBalance.CAST_WINDUP - RuneBalance.CAST_WINDUP / 2 + 1);
        context.getInput().releaseKey(options -> options.keyUse);
        waitForClient(context, 30, "Expected several hanging, one about to leave", minecraft ->
                seen(minecraft).stream().filter(fang -> fang.risen() && !fang.left()).anyMatch(fang -> fang.risenFor() >= 7));
        capture(context, server, "stellar-fangs-look-" + name + "-" + time + "-hang", true);
        waitForClient(context, 60, "Expected several in flight", minecraft -> seen(minecraft).stream().filter(fang -> fang.leftFor() > 5).count() >= 2);
        capture(context, server, "stellar-fangs-look-" + name + "-" + time + "-hunt", true);
        waitForClient(context, 60, "Expected a strike drawn", minecraft -> FangStrikeRender.shown() > 0);
        context.waitTicks(1);
        capture(context, server, "stellar-fangs-look-" + name + "-" + time + "-strike", false);
        context.waitTicks(2);
        capture(context, server, "stellar-fangs-look-" + name + "-" + time + "-strikes", false);
        server.runOnServer(minecraft -> minecraft.overworld().getEntities(VoidHeartEntities.STELLAR_FANG, fang -> true).forEach(Entity::discard));
        context.waitTicks(10);
    }

    /** Holds the game still for the length of a picture or two. */
    private static void capture(ClientGameTestContext context, TestServerContext server, String name, boolean outside)
    {
        server.runCommand("tick freeze");
        context.takeScreenshot(name);
        if (outside)
        {
            camera(context, CameraType.THIRD_PERSON_BACK);
            context.waitTicks(1);
            context.takeScreenshot(name + "-outside");
            camera(context, CameraType.FIRST_PERSON);
        }
        server.runCommand("tick unfreeze");
    }

    private static List<StellarFang> seen(net.minecraft.client.Minecraft minecraft)
    {
        return minecraft.level.getEntities(VoidHeartEntities.STELLAR_FANG, minecraft.player.getBoundingBox().inflate(40), fang -> true);
    }
}
