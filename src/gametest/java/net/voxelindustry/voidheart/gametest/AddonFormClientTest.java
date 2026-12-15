package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.render.mob.AbominationRender;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationStats;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameItem;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganTile;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganHymn;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganScores;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.testmod.TestAddon;

import java.util.ArrayList;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The test addon's frame form through the API: Coral, drawing Brine. A frame of it is registered in each size under the addon's namespace, and the organ
 * plays it the addon's own score. Spawned into a Medium body, its numbers are bent by the addon's, the client draws it in the addon's skin with its
 * trims, and it leaves prismarine shards when it dies.
 */
public class AddonFormClientTest implements FabricClientGameTest
{
    private static final double BODY_X = 0.5;
    private static final double BODY_Z = 6.5;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var coral = FrameForm.byId(Identifier.fromNamespaceAndPath(TestAddon.MOD_ID, "coral"));
        expect(coral != null && coral.kind() == null, "The addon's Coral should be registered as a frame form");
        expect(Component.translatable(coral.translationKey()).getString().equals("Coral"), "Coral should be named in the addon's words");
        for (var size : FrameSize.values())
        {
            var item = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(TestAddon.MOD_ID, size.getSerializedName() + "_coral_frame"));
            expect(item instanceof FrameItem frame && frame.form() == coral && frame.size() == size, "A " + size + " Coral frame should be registered, got " + item);
            expect(new ItemStack(item).getHoverName().getString().equals(capital(size) + " Coral Frame"),
                    "The " + size + " frame should be named by the addon");
        }
        expect(AmalgamationOrganTile.essenceOf(coral) == TestAddon.brine, "A Coral making should draw Brine");
        var score = OrganScores.get(coral.score());
        expect(score != null, "The addon's score should be read from its jar");
        int total = AbominationBalance.hymnTicks(FrameSize.MEDIUM);
        var struck = new ArrayList<OrganHymn.Note>();
        var seeded = new ArrayList<OrganHymn.Note>();
        for (int tick = 0; tick < total; tick++)
        {
            struck.addAll(OrganHymn.at(tick, total, 3, 3, coral));
            seeded.addAll(OrganHymn.at(tick, total, 3, 3));
        }
        expect(!struck.isEmpty() && !struck.equals(seeded), "The organ should play Coral the addon's own score");

        var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                run(context, server, coral);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static String capital(FrameSize size)
    {
        var name = size.getSerializedName();
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    private static void run(ClientGameTestContext context, TestServerContext server, FrameForm coral)
    {
        freezeTime(server, "noon");
        server.runCommand("gamerule spawn_mobs false");
        server.runCommand("gamemode creative @a");
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 0 0");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        hideGui(context, true);
        context.waitTicks(10);

        aimFrom(context, server, BODY_X + 1.8, FLAT_FEET + 2, BODY_Z - 2.2, BODY_X, FLAT_FEET + 0.5, BODY_Z, 5);
        server.runCommand("execute as @a at @a run voidheart abomination spawn medium \"voidheart_testmod:coral\" claws");
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var body = body(minecraft);
            body.teleportTo(BODY_X, FLAT_FEET, BODY_Z);
            body.setYRot(0);
            body.setYHeadRot(0);
            body.setNoAi(true);
            expect(body.design().form() == coral, "The spawned body should be of Coral, was " + body.design().form());
            var stats = AbominationStats.of(body.design());
            expect(Math.abs(body.getAttributeValue(Attributes.MAX_HEALTH) - stats.health()) < 1e-6, "The body's health should be Coral's");
            expect(Math.abs(stats.fireTaken() - TestAddon.CORAL_STATS.fireTaken()) < 1e-9 && Math.abs(stats.regen() - TestAddon.CORAL_STATS.regen()) < 1e-9,
                    "Coral should set the body's mending and fire taken");
            var flesh = AbominationStats.of(new net.voxelindustry.voidheart.common.content.abomination.AbominationDesign(body.design().size(), FrameForm.FLESH,
                    body.design().blood(), body.design().parts(), body.design().stops(), body.design().calling(), body.design().seed()));
            expect(Math.abs(stats.health() - flesh.health() * TestAddon.CORAL_STATS.health()) < 1e-6,
                    "Coral should bend the frame's health by its own, " + flesh.health() + " to " + stats.health());
        });
        waitForClient(context, 40, "The client should see the body as Coral", minecraft ->
        {
            var body = seen(minecraft);
            return body != null && body.design().form() == coral;
        });
        var skin = AbominationRender.texture(coral, BloodTier.MAKER);
        expect(skin.equals(Identifier.fromNamespaceAndPath(TestAddon.MOD_ID, "textures/entity/abomination/coral.png")), "Coral's skin should be the addon's, got " + skin);
        expect(context.computeOnClient(minecraft -> minecraft.getResourceManager().getResource(skin).isPresent()), "The addon's skin should be found");
        context.waitTicks(10);
        context.takeScreenshot("addon-form-coral");

        // Its remains are the addon's
        server.runOnServer(minecraft -> body(minecraft).kill(minecraft.overworld()));
        waitFor(context, server, 60, "A Coral body should leave prismarine shards", minecraft -> !minecraft.overworld().getEntitiesOfClass(ItemEntity.class,
                new AABB(BODY_X - 4, FLAT_FEET - 2, BODY_Z - 4, BODY_X + 4, FLAT_FEET + 4, BODY_Z + 4), item -> item.getItem().is(Items.PRISMARINE_SHARD)).isEmpty());
    }

    private static Abomination body(MinecraftServer minecraft)
    {
        var bodies = new ArrayList<>(minecraft.overworld().getEntities(Abomination.typeOf(FrameSize.MEDIUM), Abomination::isAlive));
        if (bodies.size() != 1)
            throw new AssertionError("Expected one Medium body, found " + bodies.size());
        return bodies.getFirst();
    }

    private static Abomination seen(Minecraft minecraft)
    {
        for (var entity : minecraft.level.entitiesForRendering())
            if (entity instanceof Abomination body && body.getType() == Abomination.typeOf(FrameSize.MEDIUM))
                return body;
        return null;
    }
}
