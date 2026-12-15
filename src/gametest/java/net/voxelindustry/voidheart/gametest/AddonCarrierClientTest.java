package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.api.VoidHeartApi;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneForetelling;
import net.voxelindustry.voidheart.common.content.rune.RuneHolders;
import net.voxelindustry.voidheart.common.content.rune.RunePacking;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.testmod.TestAddon;

import java.util.List;
import java.util.stream.Collectors;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The test addon's rune carrier through the API: the Conch, a nautilus shell by the addon's tag, whose rune answers on the addon's Sound trigger when the
 * addon sets it off, here as its holder blows it. A stick naming the weapon carrier in its component is a weapon, as a variant of the mod's own carriers.
 */
public class AddonCarrierClientTest implements FabricClientGameTest
{
    private static final int GROUND_Y = -60;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var conch = RuneCarrier.byId(Identifier.fromNamespaceAndPath(TestAddon.MOD_ID, "conch"));
        var sound = Glyph.byId(TestAddon.soundGlyph);
        var brine = Glyph.byId(TestAddon.brineGlyph);
        var harpoon = Glyph.byId(TestAddon.harpoonGlyph);
        expect(conch != null && conch.kind() == null, "The addon's Conch should be registered as a carrier");
        expect(sound != null && conch.triggers().equals(java.util.Set.of(sound)) && conch.defaultTrigger() == null, "The Conch should offer the addon's Sound alone");
        expect(conch.largest() == SlateSize.LESSER && RuneHolders.capacity(conch) == 60, "The Conch should take a lesser slate and hold 60");
        var rune = RunePacking.pack(List.of(brine, harpoon, sound), conch, SlateSize.LESSER, SlateSize.LESSER);
        expect(rune != null, "Brine, Harpoon and Sound should read on a lesser slate on the Conch");
        var silent = RunePacking.pack(List.of(brine, harpoon), RuneCarrier.STAFF, SlateSize.LESSER, SlateSize.LESSER);

        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            freezeTime(server, "midnight");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode survival @a");
            server.runCommand("clear @a");
            // Enough to bear a rune of Brine, Harpoon and Sound
            server.runOnServer(minecraft -> knowledge(minecraft).attune(3));

            server.runOnServer(minecraft ->
            {
                // The shell is the Conch by the addon's tag; a stick naming the weapon carrier is a weapon
                var shell = new ItemStack(Items.NAUTILUS_SHELL);
                expect(RuneHolders.carrierOf(shell) == conch, "A nautilus shell should be the addon's Conch by its tag");
                expect(VoidHeartApi.runes().carrierOf(shell).orElseThrow().equals(conch.id()), "The API should name the shell's carrier");
                var stick = new ItemStack(Items.STICK);
                expect(RuneHolders.carrierOf(stick) == null, "A plain stick should carry nothing");
                stick.set(VoidHeartDataComponents.RUNE_CARRIER, RuneCarrier.WEAPON.id());
                expect(RuneHolders.carrierOf(stick) == RuneCarrier.WEAPON, "A stick naming the weapon carrier should be a weapon");
                stick.set(VoidHeartDataComponents.RUNE_CARRIER, RuneCarrier.FACE.id());
                expect(RuneHolders.carrierOf(stick) == null, "An item may not name a carrier laid in the world");

                // A rune naming no Sound doesn't read on the Conch, and VoidHeart's own triggers are refused
                shell.set(VoidHeartDataComponents.RUNE, silent);
                expect(!VoidHeartApi.runes().hasRune(shell), "A rune with no trigger shouldn't read on the Conch");
                boolean refused;
                try
                {
                    VoidHeartApi.runes().fire(player(minecraft), shell, Glyph.CAST.id(), null);
                    refused = false;
                }
                catch (IllegalArgumentException expected)
                {
                    refused = true;
                }
                expect(refused, "Firing one of VoidHeart's own triggers through the API should be refused");
            });

            var foretold = context.computeOnClient(minecraft -> RuneForetelling.lines(rune, conch, new ItemStack(Items.NAUTILUS_SHELL), false, null, null)
                    .stream().map(Component::getString).collect(Collectors.joining("\n")));
            expect(foretold.contains("when the conch sounds") && foretold.contains("answers when full"),
                    "The foretelling should name the addon's trigger and the Conch's charge, got:\n" + foretold);

            tp(server, 0.5, GROUND_Y, 0.5);
            server.runOnServer(minecraft ->
            {
                var shell = new ItemStack(Items.NAUTILUS_SHELL);
                shell.set(VoidHeartDataComponents.RUNE, rune);
                RuneHolders.setCharge(shell, brine, 60);
                var player = player(minecraft);
                player.getInventory().setItem(0, shell);
                player.getInventory().setSelectedSlot(0);
                expect(VoidHeartApi.runes().triggerOf(shell).orElseThrow().equals(TestAddon.soundGlyph), "The shell's rune should answer on Sound");
            });
            double distance = 6;
            var zombie = server.computeOnServer(minecraft ->
            {
                var mob = spawn(minecraft, EntityTypes.ZOMBIE, 0.5, GROUND_Y, 0.5 + distance);
                mob.setNoAi(true);
                return mob.getUUID();
            });
            aimCamera(server, 0.5, GROUND_Y, 0.5, 0.5, GROUND_Y + 1.5, 0.5 + distance);
            context.waitTicks(5);
            // Blowing it is the addon's own hook, which sets the rune off at the nearest monster
            context.getInput().pressKey(options -> options.keyUse);
            context.waitTicks(4);
            context.takeScreenshot("addon-carrier-conch");
            waitFor(context, server, 100, "Blowing the Conch should send its Brine Harpoon at the zombie and soak it",
                    minecraft -> minecraft.overworld().getEntity(zombie) instanceof LivingEntity mob && mob.entityTags().contains(TestAddon.SOAKED));
            int left = server.computeOnServer(minecraft -> RuneHolders.charge(player(minecraft).getMainHandItem()));
            expect(left < 60, "The answer should be paid from the Conch's charge, left " + left);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
        }
    }
}
