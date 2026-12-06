package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.armor.ArmorBalance;
import net.voxelindustry.voidheart.common.content.armor.ArmorDrain;
import net.voxelindustry.voidheart.common.content.armor.ArmorGridKind;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids.Placement;
import net.voxelindustry.voidheart.common.content.armor.ArmorHotbar;
import net.voxelindustry.voidheart.common.content.armor.ArmorModule;
import net.voxelindustry.voidheart.common.content.armor.ArmorWear;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorBaseBlock;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorBaseTile;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorContent;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorItem;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorMenu;
import net.voxelindustry.voidheart.common.content.armor.WornArmor;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GravingMenu;
import net.voxelindustry.voidheart.common.content.rune.GravingTableBlock;
import net.voxelindustry.voidheart.common.content.rune.GravingTableTile;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.RuneHolders;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.energy.storage.RubrumContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Runes on the Void Armor's Rune Mounts. A blank mount laid on the Graving Table takes a slate with no memoriam or ink, since it was made with memoriam. Set
 * in the frame's core on its base, it keeps its rune, comes back out with it, and a third mount is refused. Worn, a Cast mount's key after the racks' lets a
 * Fiery Bolt go at a zombie, paid from the frame's charge, then rests; a Wound mount stills a zombie that hits the wearer. A frame running low cuts its
 * runes and says so. Captures show the bolt leaving, the hotbar's rune key and the frame's screen with both mounts set.
 */
public class VoidArmorRuneClientTest implements FabricClientGameTest
{
    private static final Vec3     STAND = new Vec3(0.5, FLAT_FEET, 0.5);
    private static final BlockPos TABLE = new BlockPos(-6, FLAT_FEET, 0);
    private static final BlockPos BASE  = new BlockPos(6, FLAT_FEET, 0);
    private static final String   CUT   = "The frame has cut its runes to save charge";

    private static final Rune CAST  = GearRuneClientTest.rune(SlateSize.GREATER, RuneCarrier.VOID_ARMOR, Glyph.FIERY, Glyph.BOLT, Glyph.CAST);
    private static final Rune WOUND = GearRuneClientTest.rune(SlateSize.GREATER, RuneCarrier.VOID_ARMOR, Glyph.STILLNESS, Glyph.TOUCH, Glyph.WOUND);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode survival @a");
                server.runCommand("clear @a");
                clearArea(server, 0);
                clearScene(server);
                server.runOnServer(minecraft -> knowledge(minecraft).attune(3));
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                tp(server, STAND.x, STAND.y, STAND.z);
                context.waitTicks(10);

                graving(context, server);
                mounting(context, server);
                stepIn(context, server);
                cast(context, server);
                wound(context, server);
                cut(context, server);
                clearScene(server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    // The Graving Table

    private static void graving(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            minecraft.overworld().setBlockAndUpdate(TABLE, RuneContent.GRAVING_TABLE.defaultBlockState());
            table(minecraft).setOwner(UUID.randomUUID());
            table(minecraft).work().setItem(0, mount(null));
            player(minecraft).getInventory().clearContent();
            GravingTableBlock.open(player(minecraft), TABLE);
        });
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var menu = (GravingMenu) player(minecraft).containerMenu;
            expect(menu.carrier() == RuneCarrier.VOID_ARMOR, "A Rune Mount on the table should be read as the Void Armor's, got " + menu.carrier());
            var slate = new ItemStack(RuneContent.slate(CAST.slate()));
            slate.set(VoidHeartDataComponents.RUNE, CAST);
            menu.setCarried(slate);
            expect(menu.setRefusal() == null, "A mount should take a Greater slate with no memoriam or ink, refused for " + menu.setRefusal());
            menu.clickMenuButton(player(minecraft), GravingMenu.setSlateButton());
            expect(CAST.equals(menu.workStack().get(VoidHeartDataComponents.RUNE)), "The mount should take the slate's rune");
            expect(!RuneHolders.keepsCharge(menu.workStack()), "A mount keeps no charge of its own for a pedestal to fill");
            menu.setCarried(ItemStack.EMPTY);
            player(minecraft).closeContainer();
        });
        context.waitTicks(2);
    }

    // The frame's grids on its base

    private static void mounting(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            VoidArmorBaseBlock.build(level, BASE, Direction.NORTH);
            base(minecraft).dock(VoidArmorItem.full(VoidArmorContent.VOID_ARMOR));
            var menu = new VoidArmorMenu(0, player(minecraft).getInventory(), BASE);

            menu.setCarried(mount(CAST));
            expect(menu.clickMenuButton(player(minecraft), VoidArmorMenu.placeButton(ArmorGridKind.CORE, 3, 0, 0)), "The core should take a mount");
            menu.setCarried(mount(WOUND));
            expect(menu.clickMenuButton(player(minecraft), VoidArmorMenu.placeButton(ArmorGridKind.CORE, 0, 3, 0)), "The core should take a second mount");
            expect(base(minecraft).grids().mounts().equals(List.of(new Placement(ArmorModule.RUNE_MOUNT, 3, 0, 0, CAST),
                    new Placement(ArmorModule.RUNE_MOUNT, 0, 3, 0, WOUND))), "The frame should keep both mounts' runes, holds " + base(minecraft).grids());

            var third = base(minecraft).grids().refusal(ArmorGridKind.CORE, new Placement(ArmorModule.RUNE_MOUNT, 0, 0, 0, CAST));
            expect(third == ArmorGrids.Refusal.LIMIT, "A third mount should be refused, got " + third);

            expect(menu.clickMenuButton(player(minecraft), VoidArmorMenu.takeButton(ArmorGridKind.CORE, 3, 0, false, ArmorModule.RUNE_MOUNT)),
                    "The mount should come back out");
            expect(CAST.equals(menu.getCarried().get(VoidHeartDataComponents.RUNE)), "The mount should come back with its rune, got " + menu.getCarried());
            expect(menu.clickMenuButton(player(minecraft), VoidArmorMenu.placeButton(ArmorGridKind.CORE, 3, 0, 0)), "The mount should go back in");
            expect(base(minecraft).grids().mounts().size() == 2, "Both mounts should be set again");
        });
        context.waitTicks(2);
    }

    // Worn

    private static ItemStack frame()
    {
        var grids = ArmorGrids.EMPTY
                .with(ArmorGridKind.CORE, new Placement(ArmorModule.BATTERY_CELL, 0, 0, 0))
                .with(ArmorGridKind.CORE, new Placement(ArmorModule.RUNE_MOUNT, 3, 0, 0, CAST))
                .with(ArmorGridKind.CORE, new Placement(ArmorModule.RUNE_MOUNT, 0, 3, 0, WOUND));
        expect(grids.mounts().size() == 2, "The test frame should hold both mounts, holds " + grids);
        var frame = new ItemStack(VoidArmorContent.VOID_ARMOR);
        frame.set(VoidArmorContent.ARMOR_GRIDS, grids);
        frame.set(RubrumContent.VOID_CHARGE, grids.stats().capacity());
        return frame;
    }

    private static void stepIn(ClientGameTestContext context, TestServerContext server)
    {
        tp(server, STAND.x, STAND.y, STAND.z);
        server.runOnServer(minecraft ->
        {
            // No resistance: a Wound mount answers only a hit that hurts
            ArmorWear.stepIn(player(minecraft), frame(), STAND);
        });
        context.waitTicks(ArmorBalance.STEP_IN_TICKS + 5);
        var phase = server.computeOnServer(minecraft -> ArmorWear.worn(player(minecraft)) == null ? null : ArmorWear.worn(player(minecraft)).phase());
        expect(phase == WornArmor.Phase.WORN, "Expected the frame worn, got " + phase);
        var keys = server.computeOnServer(minecraft -> ArmorHotbar.capabilities(ArmorWear.worn(player(minecraft)).frame()));
        expect(keys.size() == 1 && keys.getFirst().mount() != null && CAST.equals(keys.getFirst().mount().rune()),
                "Only the Cast mount should take a key, keys " + keys);
    }

    private static void cast(ClientGameTestContext context, TestServerContext server)
    {
        var zombie = zombie(server, 0.5, 7.5);
        aimFrom(context, server, STAND.x, STAND.y, STAND.z, 0.5, FLAT_FEET + 0.6, 7.5, 5);
        hideGui(context, false);
        context.takeScreenshot("void-armor-rune-key");
        long before = charge(server);
        context.getInput().pressKey(options -> options.keyHotbarSlots[ArmorHotbar.RACKS]);
        context.waitTicks(2);
        hideGui(context, true);
        context.takeScreenshot("void-armor-rune-bolt");
        waitFor(context, server, 40, "The Cast mount's Fiery Bolt should set the zombie alight", minecraft -> living(minecraft, zombie).isOnFire());
        long cost = before - charge(server);
        long price = ArmorDrain.runeCost(RuneBalance.castCost(CAST));
        expect(cost >= price && cost < price + 500, "The bolt should cost the frame " + price + ", cost " + cost);

        // Pressed again at once, the mount rests
        long afterFirst = charge(server);
        context.getInput().pressKey(options -> options.keyHotbarSlots[ArmorHotbar.RACKS]);
        context.waitTicks(2);
        expect(afterFirst - charge(server) < price, "A resting mount should not cast again, cost " + (afterFirst - charge(server)));
        hideGui(context, false);
        clearScene(server);
        context.waitTicks(RuneBalance.cooldown(CAST) + 5);
    }

    private static void wound(ClientGameTestContext context, TestServerContext server)
    {
        var zombie = zombie(server, 0.5, 2.5);
        long before = charge(server);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var player = player(minecraft);
            player.damageCooldownTime = 0;
            player.hurtServer(level, level.damageSources().mobAttack(living(minecraft, zombie)), 2);
        });
        context.waitTicks(3);
        expect(server.computeOnServer(minecraft -> living(minecraft, zombie).hasEffect(RuneContent.STILLED)),
                "A zombie's hit should answer the Wound mount and still it");
        long cost = before - charge(server);
        long price = ArmorDrain.runeCost(RuneBalance.castCost(WOUND));
        expect(cost >= price && cost < price + 500, "The Wound mount should cost the frame " + price + ", cost " + cost);
        clearScene(server);
        context.waitTicks(5);
    }

    private static void cut(ClientGameTestContext context, TestServerContext server)
    {
        var zombie = zombie(server, 0.5, 7.5);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            long capacity = VoidArmorItem.stats(ArmorWear.worn(player).frame()).capacity();
            ArmorWear.setCharge(player, (long) (capacity * ArmorBalance.SHED_NIGHT_VISION + 1000));
        });
        aimFrom(context, server, STAND.x, STAND.y, STAND.z, 0.5, FLAT_FEET + 0.6, 7.5, 3);
        expect(server.computeOnServer(minecraft -> !ArmorWear.stage(player(minecraft)).keeps(ArmorModule.RUNE_MOUNT)), "A frame this low should cut its runes");
        context.getInput().pressKey(options -> options.keyHotbarSlots[ArmorHotbar.RACKS]);
        context.waitTicks(5);
        expect(!server.computeOnServer(minecraft -> living(minecraft, zombie).isOnFire()), "A cut rune should not cast");
        var shown = overlay(context);
        expect(shown.contains(CUT), "The wearer should be told the runes are cut, overlay shows '" + shown + "'");
        context.takeScreenshot("void-armor-rune-cut");
    }

    // Scene

    private static ItemStack mount(@Nullable Rune rune)
    {
        var stack = new ItemStack(VoidArmorContent.MODULES.get(ArmorModule.RUNE_MOUNT));
        if (rune != null)
            stack.set(VoidHeartDataComponents.RUNE, rune);
        return stack;
    }

    private static UUID zombie(TestServerContext server, double x, double z)
    {
        return server.computeOnServer(minecraft ->
        {
            var zombie = spawn(minecraft, EntityTypes.ZOMBIE, x, FLAT_FEET, z);
            zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
            zombie.setHealth(200);
            zombie.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            zombie.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(0);
            // Shaded from the noon sun, so only a rune sets it alight
            zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
            zombie.setPersistenceRequired();
            return zombie.getUUID();
        });
    }

    private static LivingEntity living(MinecraftServer minecraft, UUID id)
    {
        if (!(minecraft.overworld().getEntity(id) instanceof LivingEntity living))
            throw new AssertionError("Expected the creature " + id + " to be there");
        return living;
    }

    private static long charge(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> ArmorWear.charge(player(minecraft)));
    }

    private static GravingTableTile table(MinecraftServer minecraft)
    {
        return (GravingTableTile) minecraft.overworld().getBlockEntity(TABLE);
    }

    private static VoidArmorBaseTile base(MinecraftServer minecraft)
    {
        return (VoidArmorBaseTile) minecraft.overworld().getBlockEntity(BASE);
    }
}
