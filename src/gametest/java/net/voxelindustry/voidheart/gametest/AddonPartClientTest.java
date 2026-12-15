package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.testmod.TestAddon;

import java.util.ArrayList;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The test addon's abomination part through the API: the Barnacle Crust, its reagent a tag of the addon's and its research the addon's data. Spawned into a
 * Medium body beside claws, it raises the body's health and armor by its numbers, is sent to the client with the body's parts and drawn by the addon's
 * look, ticks with the body and crusts over whatever the body strikes.
 */
public class AddonPartClientTest implements FabricClientGameTest
{
    private static final double BODY_X = 0.5;
    private static final double BODY_Z = 6.5;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var crust = AbominationPart.byId(Identifier.fromNamespaceAndPath(TestAddon.MOD_ID, "barnacle_crust"));
        expect(crust != null && crust.kind() == null && crust.weight() == 1, "The addon's Barnacle Crust should be registered as a part of weight 1");
        expect(crust.research().equals(Identifier.fromNamespaceAndPath(TestAddon.MOD_ID, "crust_lore")), "The crust should be taught by Crust Lore");
        expect(Component.translatable(crust.translationKey()).getString().equals("Barnacle Crust"), "The crust should be named in the addon's words");

        var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                run(context, server, crust);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void run(ClientGameTestContext context, TestServerContext server, AbominationPart crust)
    {
        freezeTime(server, "noon");
        server.runCommand("gamerule spawn_mobs false");
        server.runCommand("gamemode creative @a");
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 0 0");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        hideGui(context, true);
        context.waitTicks(10);
        server.runOnServer(minecraft -> expect(AbominationPart.ofReagent(new ItemStack(Items.PRISMARINE_CRYSTALS)) == crust,
                "Prismarine crystals should pay for the crust by the addon's tag"));

        // The same body bare and crusted, its numbers tuned by the addon's
        aimFrom(context, server, BODY_X + 1.8, FLAT_FEET + 2, BODY_Z - 2.2, BODY_X, FLAT_FEET + 0.5, BODY_Z, 5);
        place(context, server, "claws");
        double[] bare = server.computeOnServer(minecraft -> numbers(body(minecraft)));
        context.waitTicks(10);
        context.takeScreenshot("addon-part-bare");
        place(context, server, "\"claws+voidheart_testmod:barnacle_crust\"");
        double[] crusted = server.computeOnServer(minecraft -> numbers(body(minecraft)));
        context.waitTicks(10);
        context.takeScreenshot("addon-part-crust");
        expect(Math.abs(crusted[0] - bare[0] * 1.25) < 1e-6, "The crust should raise health by a quarter, from " + bare[0] + " to " + crusted[0]);
        expect(Math.abs(crusted[1] - (bare[1] + 4)) < 1e-6, "The crust should add 4 armor, from " + bare[1] + " to " + crusted[1]);
        expect(crusted[2] < bare[2], "The crust should slow the body, from " + bare[2] + " to " + crusted[2]);

        server.runOnServer(minecraft -> expect(body(minecraft).design().parts().contains(crust), "The spawned body should hold the crust"));
        waitFor(context, server, 20, "The crust should tick with its body", minecraft -> body(minecraft).entityTags().contains(TestAddon.CRUST_WORKS));
        waitForClient(context, 40, "The client should see the crust among the body's parts", minecraft ->
        {
            var body = seen(minecraft);
            return body != null && body.design().parts().contains(crust);
        });

        // Its blow crusts over the husk it lands on
        server.runOnServer(minecraft ->
        {
            body(minecraft).setNoAi(false);
            var husk = spawn(minecraft, EntityTypes.HUSK, BODY_X + 2, FLAT_FEET, BODY_Z);
            husk.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20000, 9, false, false));
            husk.setPersistenceRequired();
            husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
            husk.setHealth(500);
            body(minecraft).setTarget(husk);
        });
        waitFor(context, server, 200, "The crusted body's blow should crust over the husk", minecraft ->
                minecraft.overworld().getEntities(EntityTypes.HUSK, entity -> entity.entityTags().contains(TestAddon.ENCRUSTED)).size() == 1);
        server.runOnServer(minecraft -> expect(minecraft.overworld().getEntities(EntityTypes.HUSK, LivingEntity::isAlive).getFirst().hasEffect(MobEffects.SLOWNESS),
                "The crusted husk should be slowed"));
        server.runOnServer(minecraft ->
        {
            for (var husk : minecraft.overworld().getEntities(EntityTypes.HUSK, entity -> true))
                husk.discard();
            for (var old : minecraft.overworld().getEntities(Abomination.typeOf(FrameSize.MEDIUM), entity -> true))
                old.discard();
        });
    }

    private static double[] numbers(Abomination body)
    {
        return new double[]{body.getAttributeValue(Attributes.MAX_HEALTH), body.getAttributeValue(Attributes.ARMOR),
                body.getAttributeValue(Attributes.MOVEMENT_SPEED)};
    }

    private static void place(ClientGameTestContext context, TestServerContext server, String parts)
    {
        server.runOnServer(minecraft ->
        {
            for (var old : minecraft.overworld().getEntities(Abomination.typeOf(FrameSize.MEDIUM), Abomination::isAlive))
                old.discard();
        });
        server.runCommand("execute as @a at @a run voidheart abomination spawn medium flesh " + parts);
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var body = body(minecraft);
            body.teleportTo(BODY_X, FLAT_FEET, BODY_Z);
            body.setYRot(0);
            body.setYHeadRot(0);
            body.setNoAi(true);
        });
        context.waitTicks(2);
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
