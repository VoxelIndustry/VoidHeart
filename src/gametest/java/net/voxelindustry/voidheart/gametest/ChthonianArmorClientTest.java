package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.chthonian.ChthonianBalance;
import net.voxelindustry.voidheart.common.content.chthonian.ChthonianContent;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneHolders;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.curse.Corruption;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartRecipes;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The armour past netherite. Salvaged Plating falls from Underway walkers only for a killer who knows Chthonian Armor, and always from a head unit. The
 * smithing table refuses the Chthonian Upgrade until it is studied, then raises netherite keeping its enchantments, name, trim and rune; the altar raises
 * Chthonian to Firmament the same way. A Chthonian piece worn to nothing stays on, guarding nothing until mended. Firmament never wears where Chthonian does, slows corruption by half as a set, feeds its rune in the void, and is
 * on its wearer again after death while a Chthonian piece drops. Armour stands show netherite, Chthonian and Firmament side by side.
 */
public class ChthonianArmorClientTest implements FabricClientGameTest
{
    private static final Rune   WARD    = new Rune(SlateSize.LESSER, List.of(new Rune.Placement(Glyph.FIERY, 0, 0, 0), new Rune.Placement(Glyph.TOUCH, 2, 0, 0),
            new Rune.Placement(Glyph.WOUND, 3, 0, 0)));
    private static final String NAME    = "Old Faithful";
    private static final double KILL_X  = 30.5;
    private static final double DEATH_X = 12.5;
    private static final double STANDS_X = 50.5;
    private static final double SCENE_Z = 0.5;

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
                freezeTime(server, "noon");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamerule immediate_respawn true");
                server.runCommand("gamemode survival @a");
                server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 180 0");
                context.waitTicks(10);

                salvage(server, false);
                smithing(server);
                salvage(server, true);
                firmamentRite(server);
                wear(context, server);
                wornOut(context, server);
                corruption(server);
                runeFeed(context, server);
                death(context, server);
                looks(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** Wrecked walkers give a killer who knows nothing no plating, and one who knows the research some now and then; a head unit always gives three. */
    private static void salvage(TestServerContext server, boolean known)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var player = player(minecraft);
            int kills = known ? 40 : 10;
            int plating = 0;
            for (int kill = 0; kill < kills; kill++)
                plating += slayFor(minecraft, level, player, VoidHeartEntities.AUTOMATON);
            if (!known)
            {
                expect(plating == 0, "Expected no Salvaged Plating for a killer who never studied Chthonian Armor, got " + plating);
                return;
            }
            expect(plating > 0 && plating < kills, "Expected Salvaged Plating from some walkers but not all, got " + plating + " from " + kills);
            int fromHead = slayFor(minecraft, level, player, VoidHeartEntities.STOKER);
            expect(fromHead == ChthonianBalance.HEAD_UNIT_SALVAGE, "Expected a head unit to give " + ChthonianBalance.HEAD_UNIT_SALVAGE + " plating, gave " + fromHead);
        });
    }

    private static int slayFor(MinecraftServer minecraft, ServerLevel level, ServerPlayer player, EntityType<? extends Mob> type)
    {
        var mob = spawn(minecraft, type, KILL_X, FLAT_FEET, SCENE_Z);
        var source = level.damageSources().source(DamageTypes.GENERIC_KILL, player);
        for (int blow = 0; blow < 20 && mob.isAlive(); blow++)
        {
            mob.damageCooldownTime = 0;
            mob.hurtServer(level, source, 100_000);
        }
        expect(!mob.isAlive(), "Expected the " + type.getDescriptionId() + " to be wrecked");
        var box = new AABB(KILL_X - 6, FLAT_FEET - 2, SCENE_Z - 6, KILL_X + 6, FLAT_FEET + 4, SCENE_Z + 6);
        int count = 0;
        for (var item : level.getEntitiesOfClass(ItemEntity.class, box))
        {
            if (item.getItem().is(ChthonianContent.SALVAGED_PLATING))
                count += item.getItem().getCount();
            item.discard();
        }
        return count;
    }

    /** A netherite chestplate with everything a player might have set in it. */
    private static ItemStack dressed(ServerLevel level, Item item)
    {
        var stack = new ItemStack(item);
        var registries = level.registryAccess();
        stack.enchant(registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.PROTECTION), 4);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(NAME));
        stack.set(DataComponents.TRIM, new ArmorTrim(registries.lookupOrThrow(Registries.TRIM_MATERIAL).getOrThrow(TrimMaterials.REDSTONE),
                registries.lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(TrimPatterns.SENTRY)));
        stack.set(VoidHeartDataComponents.RUNE, WARD);
        RuneHolders.setCharge(stack, Glyph.FIERY, 50);
        return stack;
    }

    private static void expectKept(ItemStack made, Item item, String step)
    {
        expect(made.is(item), step + " made " + made + ", expected " + item);
        expect(made.getEnchantments().getLevel(made.getEnchantments().keySet().stream()
                       .filter(enchantment -> enchantment.is(Enchantments.PROTECTION)).findFirst().orElseThrow()) == 4,
                step + " should keep Protection IV, has " + made.getEnchantments());
        expect(NAME.equals(made.getHoverName().getString()), step + " should keep its name, is " + made.getHoverName().getString());
        expect(made.get(DataComponents.TRIM) != null && made.get(DataComponents.TRIM).material().is(TrimMaterials.REDSTONE), step + " should keep its trim");
        expect(WARD.equals(made.get(VoidHeartDataComponents.RUNE)), step + " should keep its rune");
        expect(RuneHolders.charge(made) == 50, step + " should keep its rune's charge, holds " + RuneHolders.charge(made));
    }

    /** The smithing table refuses the upgrade until it is studied, then raises netherite keeping everything set in it. */
    private static void smithing(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var player = player(minecraft);
            var menu = new SmithingMenu(0, player.getInventory(), ContainerLevelAccess.create(level, player.blockPosition()));
            menu.getSlot(0).set(new ItemStack(ChthonianContent.CHTHONIAN_UPGRADE_SMITHING_TEMPLATE));
            menu.getSlot(1).set(dressed(level, Items.NETHERITE_CHESTPLATE));
            menu.getSlot(2).set(new ItemStack(ChthonianContent.CHTHONIAN_PLATE));
            expect(menu.getSlot(menu.getResultSlot()).getItem().isEmpty(), "Expected the smithing table to refuse the Chthonian Upgrade before its research");

            knowledge(minecraft).grant(id("chthonian_armor"));
            menu.slotsChanged(menu.getSlot(0).container);
            expectKept(menu.getSlot(menu.getResultSlot()).getItem(), ChthonianContent.CHTHONIAN_ARMOR.get(ArmorType.CHESTPLATE), "The Chthonian Upgrade");
            menu.getSlot(0).set(ItemStack.EMPTY);
            menu.getSlot(1).set(ItemStack.EMPTY);
            menu.getSlot(2).set(ItemStack.EMPTY);
        });
    }

    /** The altar raises Chthonian to Firmament keeping everything, and Firmament never wears. */
    private static void firmamentRite(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (var type : ChthonianContent.PIECES)
            {
                var rite = VoidHeartRecipes.ALTAR_CATEGORY.getRecipe(id("altar/firmament_" + type.getName())).orElseThrow(() -> new AssertionError("No rite for " + type));
                var made = rite.resultFor(dressed(level, ChthonianContent.CHTHONIAN_ARMOR.get(type)));
                expectKept(made, ChthonianContent.FIRMAMENT_ARMOR.get(type), "The Firmament " + type.getName() + " rite");
                expect(!made.isDamageableItem(), "Expected a Firmament " + type.getName() + " never to wear");
            }
        });
    }

    /** A blow wears a Chthonian piece and leaves a Firmament one as it was. */
    private static void wear(ClientGameTestContext context, TestServerContext server)
    {
        // A peaceful world turns every mob's blow to nothing
        server.runCommand("difficulty normal");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ChthonianContent.CHTHONIAN_ARMOR.get(ArmorType.HELMET)));
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ChthonianContent.FIRMAMENT_ARMOR.get(ArmorType.CHESTPLATE)));
        });
        // Armour counts from the tick after it is put on
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var player = player(minecraft);
            var zombie = spawn(minecraft, EntityTypes.ZOMBIE, 3.5, FLAT_FEET, 0.5);
            for (int blow = 0; blow < 3; blow++)
            {
                player.damageCooldownTime = 0;
                player.hurtServer(level, level.damageSources().mobAttack(zombie), 3);
            }
            zombie.discard();
            player.setHealth(player.getMaxHealth());
            expect(player.getItemBySlot(EquipmentSlot.HEAD).getDamageValue() > 0, "Expected blows to wear a Chthonian helmet");
            expect(player.getItemBySlot(EquipmentSlot.CHEST).getDamageValue() == 0, "Expected a Firmament chestplate not to wear, at "
                                                                                      + player.getItemBySlot(EquipmentSlot.CHEST).getDamageValue());
            for (var slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST))
                player.setItemSlot(slot, ItemStack.EMPTY);
        });
        server.runCommand("difficulty peaceful");
    }

    /**
     * A Chthonian piece worn to nothing stays on its wearer: blows land on it without taking it, it gives no armour, its Protection sleeps and its
     * tooltip says so, and mended it guards again.
     */
    private static void wornOut(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("difficulty normal");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var chest = new ItemStack(ChthonianContent.CHTHONIAN_ARMOR.get(ArmorType.CHESTPLATE));
            chest.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.PROTECTION), 4);
            chest.setDamageValue(chest.getMaxDamage() - 1);
            player(minecraft).setItemSlot(EquipmentSlot.CHEST, chest);
        });
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var player = player(minecraft);
            expectGuards(level, player, true, "a Chthonian chestplate one blow from worn out");
            var zombie = spawn(minecraft, EntityTypes.ZOMBIE, 3.5, FLAT_FEET, 0.5);
            for (int blow = 0; blow < 3; blow++)
            {
                player.damageCooldownTime = 0;
                player.hurtServer(level, level.damageSources().mobAttack(zombie), 3);
            }
            zombie.discard();
            player.setHealth(player.getMaxHealth());
            var chest = player.getItemBySlot(EquipmentSlot.CHEST);
            expect(ChthonianContent.wornOut(chest), "Expected blows to wear the chestplate to nothing and leave it on, found " + chest + " at "
                                                    + chest.getDamageValue() + " of " + chest.getMaxDamage());
        });
        context.waitTicks(2);
        server.runOnServer(minecraft -> expectGuards(minecraft.overworld(), player(minecraft), false, "a worn-out Chthonian chestplate"));
        var worn = Component.translatable(VoidHeart.MODID + ".chthonian_armor.worn_out").getString();
        var told = context.computeOnClient(minecraft -> minecraft.player.getItemBySlot(EquipmentSlot.CHEST)
                .getTooltipLines(Item.TooltipContext.of(minecraft.level), minecraft.player, TooltipFlag.NORMAL).stream().map(Component::getString).toList());
        expect(told.contains(worn), "Expected a worn-out piece's tooltip to say so, says " + told);

        server.runOnServer(minecraft -> player(minecraft).getItemBySlot(EquipmentSlot.CHEST).setDamageValue(0));
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            expectGuards(minecraft.overworld(), player(minecraft), true, "a mended Chthonian chestplate");
            player(minecraft).setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        });
        server.runCommand("difficulty peaceful");
    }

    private static void expectGuards(ServerLevel level, ServerPlayer player, boolean guards, String piece)
    {
        int armour = player.getArmorValue();
        float protection = EnchantmentHelper.getDamageProtection(level, player, level.damageSources().generic());
        if (guards)
            expect(armour == ChthonianBalance.CHESTPLATE_ARMOR && protection > 0,
                    "Expected " + piece + " to give its armour and Protection, gives " + armour + " armour and " + protection + " protection");
        else
            expect(armour == 0 && protection == 0, "Expected " + piece + " to give nothing, gives " + armour + " armour and " + protection + " protection");
    }

    /** The whole Firmament set halves what corruption climbs; without it the climb is whole. */
    private static void corruption(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            wearFirmament(player);
            Corruption.set(player, 0);
            Corruption.raise(player, 40);
            int worn = Corruption.get(player);
            expect(worn >= 19 && worn <= 21, "Expected the Firmament set to halve a climb of 40, rose " + worn);

            stripArmour(player);
            Corruption.set(player, 0);
            Corruption.raise(player, 40);
            int bare = Corruption.get(player);
            expect(bare >= 39, "Expected a climb of 40 without Firmament, rose " + bare);
            Corruption.set(player, 0);
        });
    }

    /** In the void a Firmament piece's rune fills a little each second; in the overworld it holds. */
    private static void runeFeed(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var chest = new ItemStack(ChthonianContent.FIRMAMENT_ARMOR.get(ArmorType.CHESTPLATE));
            chest.set(VoidHeartDataComponents.RUNE, WARD);
            RuneHolders.setCharge(chest, Glyph.FIERY, 0);
            expect(RuneHolders.capacity(chest) > 0, "Expected a Firmament chestplate to carry an armour rune");
            player.setItemSlot(EquipmentSlot.CHEST, chest);
        });
        context.waitTicks(60);
        server.runOnServer(minecraft -> expect(RuneHolders.charge(player(minecraft).getItemBySlot(EquipmentSlot.CHEST)) == 0,
                "Expected the rune to stay empty outside the void"));

        server.runCommand("gamemode creative @a");
        server.runCommand("execute in " + VoidHeart.VOID_WORLD_KEY.identifier() + " run tp @a 8.5 140 8.5");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        });
        waitFor(context, server, 120, () -> "Expected the rune to fill in the void, holds "
                                              + server.computeOnServer(minecraft -> RuneHolders.charge(player(minecraft).getItemBySlot(EquipmentSlot.CHEST))),
                minecraft -> player(minecraft).level().dimension().equals(VoidHeart.VOID_WORLD_KEY)
                             && RuneHolders.charge(player(minecraft).getItemBySlot(EquipmentSlot.CHEST)) >= 2);
        server.runCommand("execute in minecraft:overworld run tp @a 0.5 " + FLAT_FEET + " 0.5 180 0");
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft -> stripArmour(player(minecraft)));
        context.waitTicks(10);
    }

    /** Firmament worn at death is on its wearer again when they stand; a Chthonian piece drops where they fell. */
    private static void death(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("tp @a " + DEATH_X + " " + FLAT_FEET + " " + SCENE_Z);
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var level = minecraft.overworld();
            player.getInventory().clearContent();
            for (var type : List.of(ArmorType.HELMET, ArmorType.CHESTPLATE, ArmorType.LEGGINGS))
                player.setItemSlot(type.getSlot(), dressed(level, ChthonianContent.FIRMAMENT_ARMOR.get(type)));
            player.setItemSlot(EquipmentSlot.FEET, new ItemStack(ChthonianContent.CHTHONIAN_ARMOR.get(ArmorType.BOOTS)));
            player.hurtServer(level, player.damageSources().genericKill(), 1000);
            expect(player.isDeadOrDying(), "Expected the player to die");
        });
        waitFor(context, server, 100, "Expected the player to respawn", minecraft -> player(minecraft).isAlive());
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            for (var type : List.of(ArmorType.HELMET, ArmorType.CHESTPLATE, ArmorType.LEGGINGS))
                expectKept(player.getItemBySlot(type.getSlot()), ChthonianContent.FIRMAMENT_ARMOR.get(type), "The Firmament " + type.getName() + " after death");
            expect(player.getItemBySlot(EquipmentSlot.FEET).isEmpty(), "Expected the Chthonian boots not to come back, wearing " + player.getItemBySlot(EquipmentSlot.FEET));
            var box = new AABB(DEATH_X - 4, FLAT_FEET - 2, SCENE_Z - 4, DEATH_X + 4, FLAT_FEET + 4, SCENE_Z + 4);
            var dropped = minecraft.overworld().getEntitiesOfClass(ItemEntity.class, box,
                    item -> item.getItem().is(ChthonianContent.CHTHONIAN_ARMOR.get(ArmorType.BOOTS)));
            expect(dropped.size() == 1, "Expected the Chthonian boots to drop where the player fell, found " + dropped.size());
            expect(minecraft.overworld().getEntitiesOfClass(ItemEntity.class, box, item -> ChthonianContent.isFirmament(item.getItem())).isEmpty(),
                    "Expected no Firmament piece left on the ground");
            dropped.forEach(ItemEntity::discard);
            stripArmour(player);
        });
    }

    /**
     * Netherite, Chthonian and Firmament on stands side by side, with a fourth Chthonian stand turned away whose chestplate is enchanted and trimmed,
     * then the pieces and materials in the hotbar. Close on the Chthonian's channels, on the trimmed chestplate's front, then on the Firmament's as its
     * pulse runs out from the heart, then the Firmament's and Chthonian's backs, then both at night, where the channels' void and the lines take no
     * world light.
     */
    private static void looks(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var sets = List.of(
                    List.of(Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS),
                    ChthonianContent.PIECES.stream().map(ChthonianContent.CHTHONIAN_ARMOR::get).toList(),
                    ChthonianContent.PIECES.stream().map(ChthonianContent.FIRMAMENT_ARMOR::get).toList(),
                    ChthonianContent.PIECES.stream().map(ChthonianContent.CHTHONIAN_ARMOR::get).toList());
            for (int i = 0; i < sets.size(); i++)
            {
                var stand = EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.COMMAND);
                stand.snapTo(STANDS_X + (i - 1) * 1.6, FLAT_FEET, SCENE_Z, i == 3 ? 0 : 180, 0);
                for (int piece = 0; piece < 4; piece++)
                {
                    var item = sets.get(i).get(piece);
                    var stack = i == 3 && piece == 1 ? dressed(level, item) : new ItemStack(item);
                    stand.setItemSlot(ChthonianContent.PIECES.get(piece).getSlot(), stack);
                }
                level.addFreshEntity(stand);
            }
            var player = player(minecraft);
            player.getInventory().clearContent();
            var hotbar = List.<Item>of(ChthonianContent.SALVAGED_PLATING, ChthonianContent.CHTHONIAN_PLATE, ChthonianContent.CHTHONIAN_UPGRADE_SMITHING_TEMPLATE,
                    ChthonianContent.CHTHONIAN_ARMOR.get(ArmorType.HELMET), ChthonianContent.CHTHONIAN_ARMOR.get(ArmorType.CHESTPLATE),
                    ChthonianContent.FIRMAMENT_ARMOR.get(ArmorType.HELMET), ChthonianContent.FIRMAMENT_ARMOR.get(ArmorType.CHESTPLATE),
                    ChthonianContent.FIRMAMENT_ARMOR.get(ArmorType.LEGGINGS), ChthonianContent.FIRMAMENT_ARMOR.get(ArmorType.BOOTS));
            for (int slot = 0; slot < hotbar.size(); slot++)
                player.getInventory().setItem(slot, new ItemStack(hotbar.get(slot)));
        });
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        hideGui(context, false);
        aimFrom(context, server, STANDS_X, FLAT_FEET, SCENE_Z - 3.2, STANDS_X, FLAT_FEET + 1.1, SCENE_Z, 10);
        context.takeScreenshot("chthonian-armor-stands");
        aimFrom(context, server, STANDS_X, FLAT_FEET + 0.3, SCENE_Z - 1.6, STANDS_X, FLAT_FEET + 1.2, SCENE_Z, 10);
        context.takeScreenshot("chthonian-armor-chthonian-close");
        aimFrom(context, server, STANDS_X + 3.2, FLAT_FEET + 0.3, SCENE_Z + 1.6, STANDS_X + 3.2, FLAT_FEET + 1.2, SCENE_Z, 10);
        context.takeScreenshot("chthonian-armor-trimmed");
        aimFrom(context, server, STANDS_X + 1.6, FLAT_FEET + 0.3, SCENE_Z - 1.6, STANDS_X + 1.6, FLAT_FEET + 1.2, SCENE_Z, 10);
        context.takeScreenshot("chthonian-armor-firmament-close");
        aimFrom(context, server, STANDS_X + 1.6, FLAT_FEET + 0.4, SCENE_Z - 1.0, STANDS_X + 1.6, FLAT_FEET + 1.25, SCENE_Z, 10);
        context.takeScreenshot("chthonian-armor-firmament-detail");
        // The pulse leaves the heart at each sixtieth tick and reaches the toes twenty ticks on: catch it a quarter, half and three quarters out
        for (int tick : new int[] { 5, 10, 15 })
        {
            waitForPulseTick(context, tick);
            context.takeScreenshot("chthonian-armor-firmament-pulse-" + tick);
        }
        // The backs with the HUD hidden, so neither the crosshair nor the stand's tooltip covers the spine and the helmet's nape
        hideGui(context, true);
        aimFrom(context, server, STANDS_X + 1.6, FLAT_FEET + 0.3, SCENE_Z + 1.6, STANDS_X + 1.6, FLAT_FEET + 1.2, SCENE_Z, 10);
        context.takeScreenshot("chthonian-armor-firmament-back");
        aimFrom(context, server, STANDS_X, FLAT_FEET + 0.3, SCENE_Z + 1.6, STANDS_X, FLAT_FEET + 1.2, SCENE_Z, 10);
        context.takeScreenshot("chthonian-armor-chthonian-back");
        hideGui(context, false);
        freezeTime(server, "midnight");
        context.waitTicks(5);
        aimFrom(context, server, STANDS_X + 0.8, FLAT_FEET + 0.3, SCENE_Z - 2.2, STANDS_X + 0.8, FLAT_FEET + 1.1, SCENE_Z, 10);
        context.takeScreenshot("chthonian-armor-night");
        freezeTime(server, "noon");
    }

    private static void waitForPulseTick(ClientGameTestContext context, int tick)
    {
        for (int waited = 0; waited < 80; waited++)
        {
            long now = context.computeOnClient(minecraft -> minecraft.level.getGameTime());
            if (now % 60 == tick)
                return;
            context.waitTick();
        }
        throw new AssertionError("The client's clock never reached tick " + tick + " of the pulse");
    }

    private static void wearFirmament(LivingEntity entity)
    {
        for (var type : ChthonianContent.PIECES)
            entity.setItemSlot(type.getSlot(), new ItemStack(ChthonianContent.FIRMAMENT_ARMOR.get(type)));
    }

    private static void stripArmour(LivingEntity entity)
    {
        for (var type : ChthonianContent.PIECES)
            entity.setItemSlot(type.getSlot(), ItemStack.EMPTY);
    }
}
