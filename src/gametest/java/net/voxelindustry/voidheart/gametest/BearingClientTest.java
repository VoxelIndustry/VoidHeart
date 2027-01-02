package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.armor.ArmorBalance;
import net.voxelindustry.voidheart.common.content.armor.ArmorWear;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorContent;
import net.voxelindustry.voidheart.common.content.armor.WornArmor;
import net.voxelindustry.voidheart.common.content.body.Body;
import net.voxelindustry.voidheart.common.content.body.BodyContent;
import net.voxelindustry.voidheart.common.content.body.BodyExtension;
import net.voxelindustry.voidheart.common.content.body.Hunts;
import net.voxelindustry.voidheart.common.content.body.bearing.Bearing;
import net.voxelindustry.voidheart.common.content.body.bearing.Manner;
import net.voxelindustry.voidheart.common.energy.storage.RubrumContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Bearing, in survival: eaten once and refused after. Monsters that see its bearer go down and hunt nobody, each lighting a splinter, while one behind a
 * wall, a boss and the void's own don't. A blow on one has all that saw it up and after the player for a minute, and only those; somebody else's gets just the
 * one it lands on to its feet. A villager kneels a few seconds and no more. Captures show a crowd, every kind on its knees, and the splinters from all sides.
 */
public class BearingClientTest implements FabricClientGameTest
{
    private static final Vec3 HOME = new Vec3(0.5, FLAT_FEET, 0.5);
    private static final int  SETTLES = 45;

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
                freezeTime(server, "noon");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamerule show_advancement_messages false");
                server.runCommand("gamerule fire_damage false");
                server.runCommand("difficulty normal");
                server.runCommand("gamemode survival @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                stand(context, server, HOME, HOME.add(0, 1.6, 10));

                eaten(context, server);
                splinters(context, server);
                crowd(context, server);
                roused(context, server);
                startled(context, server);
                villager(context, server);
                kinds(context, server);
            }
            finally
            {
                context.runOnClient(minecraft -> SideView.eye = null);
                hideGui(context, false);
                restoreClient(context, server, saved);
            }
        }
    }

    private static void stand(ClientGameTestContext context, TestServerContext server, Vec3 feet, Vec3 toward)
    {
        aimCamera(server, feet.x, feet.y, feet.z, toward.x, toward.y, toward.z);
        context.waitTicks(4);
        waitForClient(context, 40, "The player should stand on the ground", minecraft -> minecraft.player.onGround());
    }

    private static void side(ClientGameTestContext context, Vec3 from, Vec3 to, String name)
    {
        var feet = context.computeOnClient(minecraft -> minecraft.player.position());
        SideView.capture(context, from.subtract(feet), to.subtract(feet), name);
    }

    private static void quiet(ClientGameTestContext context)
    {
        context.runOnClient(minecraft ->
        {
            minecraft.gui.hud.setOverlayMessage(Component.empty(), false);
            minecraft.gui.hud.getChat().clearMessages(false);
        });
    }

    private static Mob mob(MinecraftServer server, int id)
    {
        return (Mob) server.overworld().getEntity(id);
    }

    private static <T extends Mob> T put(MinecraftServer minecraft, EntityType<T> type, double x, double z)
    {
        var mob = spawn(minecraft, type, x, FLAT_FEET, z);
        mob.setPersistenceRequired();
        if (mob instanceof AbstractPiglin piglin)
            piglin.setImmuneToZombification(true);
        if (mob instanceof Hoglin hoglin)
            hoglin.setImmuneToZombification(true);
        // Or it burns, pictured at noon
        if (mob.getItemBySlot(EquipmentSlot.HEAD).isEmpty() && mob.is(EntityTypeTags.BURN_IN_DAYLIGHT))
            mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        return mob;
    }

    private static int[] ids(List<? extends Mob> mobs)
    {
        return mobs.stream().mapToInt(Mob::getId).toArray();
    }

    private static boolean kneel(MinecraftServer minecraft, int... ids)
    {
        for (int id : ids)
            if (!Bearing.isKneeling(mob(minecraft, id)))
                return false;
        return true;
    }

    private static String standing(MinecraftServer minecraft, int... ids)
    {
        var names = new ArrayList<String>();
        for (int id : ids)
            if (!Bearing.isKneeling(mob(minecraft, id)))
                names.add(mob(minecraft, id).getType().toShortString());
        return String.join(", ", names);
    }

    private static int lit(MinecraftServer minecraft)
    {
        return Integer.bitCount(player(minecraft).getAttachedOrElse(Bearing.LIT, 0));
    }

    private static void clear(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            for (var mob : minecraft.overworld().getEntitiesOfClass(Mob.class, player(minecraft).getBoundingBox().inflate(60)))
                mob.discard();
            player(minecraft).setHealth(player(minecraft).getMaxHealth());
        });
        server.runCommand("execute as @a run voidheart conquest body settle");
        waitFor(context, server, 20, "With nobody left every splinter should go out", minecraft -> lit(minecraft) == 0);
    }

    private static void eaten(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var stack = new ItemStack(BodyContent.BEARING);
            expect(stack.getItem().finishUsingItem(stack, player.level(), player).isEmpty(), "The Bearing should be eaten");
            expect(Body.bears(player, BodyExtension.BEARING), "Eating it should have it borne");
            var second = new ItemStack(BodyContent.BEARING);
            expect(!second.getItem().finishUsingItem(second, player.level(), player).isEmpty(), "A second one should be refused and kept");

            var level = minecraft.overworld();
            for (var type : List.of(EntityTypes.WARDEN, EntityTypes.WITHER, EntityTypes.ELDER_GUARDIAN, VoidHeartEntities.VOID_SKELETON, EntityTypes.COW,
                    EntityTypes.IRON_GOLEM))
                expect(Manner.of((Mob) type.create(level, EntitySpawnReason.COMMAND)) == Manner.NEVER, type + " should never kneel");
            for (var type : List.of(EntityTypes.VILLAGER, EntityTypes.WANDERING_TRADER, EntityTypes.PIGLIN))
                expect(Manner.of((Mob) type.create(level, EntitySpawnReason.COMMAND)) == Manner.BRIEFLY, type + " should kneel briefly");
        });
        context.waitTicks(3);
        context.takeScreenshot("bearing-eaten-eyes");
        server.runOnServer(minecraft -> player(minecraft).removeAllEffects());
        context.waitTicks(30);
        quiet(context);
    }

    private static void splinters(ClientGameTestContext context, TestServerContext server)
    {
        hideGui(context, true);
        var head = HOME.add(0, 1.65, 0);
        side(context, HOME.add(0.3, 1.9, 2.1), head, "bearing-dark-front");
        side(context, HOME.add(0.9, 2, -2), head, "bearing-dark-back");
        side(context, HOME.add(2.2, 1.8, 0.1), head, "bearing-dark-side");
        side(context, HOME.add(0.3, 1.9, 9), head, "bearing-dark-far");
        // Out of every picture, and behind the player
        int[] crowd = server.computeOnServer(minecraft ->
        {
            var mobs = new ArrayList<Mob>();
            for (int i = 0; i < 6; i++)
                mobs.add(put(minecraft, EntityTypes.SPIDER, -5 + i * 2.2, -8.5));
            return ids(mobs);
        });
        waitFor(context, server, 80, "Six spiders should kneel", minecraft -> kneel(minecraft, crowd));
        context.waitTicks(SETTLES);
        server.runOnServer(minecraft -> expect(lit(minecraft) == 6, "Six kneeling should light six splinters, not " + lit(minecraft)));
        side(context, HOME.add(0.3, 1.9, 2.1), head, "bearing-lit-front");
        side(context, HOME.add(0.9, 2, -2), head, "bearing-lit-back");
        side(context, HOME.add(2.2, 1.8, 0.1), head, "bearing-lit-side");
        side(context, HOME.add(0.3, 1.9, 9), head, "bearing-lit-far");
        freezeTime(server, "midnight");
        context.waitTicks(20);
        side(context, HOME.add(0.3, 1.9, 2.1), head, "bearing-night-front");
        side(context, HOME.add(-1.1, 2, -1.9), head, "bearing-night-back");
        side(context, HOME.add(0.3, 1.9, 9), head, "bearing-night-far");
        freezeTime(server, "noon");
        for (var piece : new String[][]{{"head", "helmet"}, {"chest", "chestplate"}, {"legs", "leggings"}, {"feet", "boots"}})
            server.runCommand("item replace entity @a armor.%s with netherite_%s".formatted(piece[0], piece[1]));
        context.waitTicks(20);
        side(context, HOME.add(0.3, 1.9, 2.1), head, "bearing-armoured-front");
        side(context, HOME.add(0.9, 2, -2), head, "bearing-armoured-back");
        server.runCommand("item replace entity @a armor.chest with elytra");
        context.waitTicks(4);
        side(context, HOME.add(1.2, 1.9, -2.2), HOME.add(0, 1.3, 0), "bearing-elytra-back");
        server.runCommand("clear @a");
        context.waitTicks(4);
        // A hard turn of the head, which the splinters trail
        context.runOnClient(minecraft -> minecraft.player.setYRot(minecraft.player.getYRot() + 80));
        for (int tick = 0; tick < 6; tick++)
        {
            side(context, HOME.add(0, 3.6, 0.1), head, "bearing-turns-" + tick);
            context.waitTicks(1);
        }
        context.runOnClient(minecraft -> minecraft.player.setYRot(0));
        context.runOnClient(minecraft -> minecraft.player.setXRot(60));
        context.waitTicks(20);
        side(context, HOME.add(2.2, 1.8, 0.1), head, "bearing-looks-down");
        context.runOnClient(minecraft -> minecraft.player.setXRot(-60));
        context.waitTicks(6);
        side(context, HOME.add(2.2, 1.8, 0.1), head, "bearing-looks-up");
        context.runOnClient(minecraft -> minecraft.player.setXRot(0));

        server.runOnServer(minecraft ->
        {
            var frame = new ItemStack(VoidArmorContent.VOID_ARMOR);
            frame.set(RubrumContent.VOID_CHARGE, ArmorBalance.FRAME_CAPACITY);
            player(minecraft).setAttached(ArmorWear.WORN, new WornArmor(frame, WornArmor.Phase.WORN, minecraft.overworld().getGameTime() - 200));
        });
        context.waitTicks(10);
        side(context, HOME.add(1.2, 2.4, -3.6), HOME.add(0, 1.6, 0), "bearing-frame-back");
        server.runOnServer(minecraft ->
        {
            expect(kneel(minecraft, crowd), "They should go on kneeling to somebody in a Void Armor");
            player(minecraft).removeAttached(ArmorWear.WORN);
        });
        hideGui(context, false);
        context.waitTicks(4);
        clear(context, server);
    }

    private static void crowd(ClientGameTestContext context, TestServerContext server)
    {
        // Something they can't see past, and something within it
        server.runCommand("fill -9 %d 5 -5 %d 5 stone".formatted(FLAT_FEET, FLAT_FEET + 3));
        server.runCommand("fill -5 %d 5 -5 %d 9 stone".formatted(FLAT_FEET, FLAT_FEET + 3));
        int[] crowd = server.computeOnServer(minecraft ->
        {
            var mobs = new ArrayList<Mob>();
            mobs.add(put(minecraft, EntityTypes.ZOMBIE, 0.5, 9));
            mobs.add(put(minecraft, EntityTypes.SKELETON, -2.5, 10));
            mobs.add(put(minecraft, EntityTypes.CREEPER, 3, 8.5));
            mobs.add(put(minecraft, EntityTypes.SPIDER, 5.5, 9.5));
            mobs.add(put(minecraft, EntityTypes.PILLAGER, 2, 11));
            mobs.add(put(minecraft, EntityTypes.PIGLIN_BRUTE, -4, 7));
            mobs.add(put(minecraft, EntityTypes.ENDERMAN, 7, 6));
            return ids(mobs);
        });
        int walled = server.computeOnServer(minecraft -> put(minecraft, EntityTypes.HUSK, -7.5, 7.5).getId());
        waitFor(context, server, 200, () -> "All that see the player should kneel, not " + server.computeOnServer(minecraft -> standing(minecraft, crowd)),
                minecraft -> kneel(minecraft, crowd));
        context.waitTicks(SETTLES);
        server.runOnServer(minecraft ->
        {
            for (int id : crowd)
            {
                var mob = mob(minecraft, id);
                expect(mob.getTarget() == null && !Hunts.isAfter(mob, player(minecraft)), mob + " should hunt nobody");
                expect(mob.distanceTo(player(minecraft)) <= Bearing.REACH + 1, mob + " should have come as near as it kneels");
                float toward = (float) Math.toDegrees(Mth.atan2(player(minecraft).getZ() - mob.getZ(), player(minecraft).getX() - mob.getX())) - 90;
                expect(Math.abs(Mth.wrapDegrees(toward - mob.getYRot())) < 30, mob + " should be turned toward them");
            }
            expect(!Bearing.isKneeling(mob(minecraft, walled)), "One behind a wall should not kneel");
            expect(lit(minecraft) == crowd.length, "Each should light a splinter, not " + lit(minecraft));
            expect(player(minecraft).getHealth() == player(minecraft).getMaxHealth(), "None should have touched the player");
        });
        context.takeScreenshot("bearing-crowd-eyes");
        hideGui(context, true);
        side(context, HOME.add(-3.5, 3.4, 15.5), HOME.add(0.5, 0.8, 4), "bearing-crowd");
        side(context, HOME.add(3, 2.6, -4.5), HOME.add(0.5, 0.9, 5), "bearing-crowd-behind");
        hideGui(context, false);
        // They stay down as the player walks among them
        stand(context, server, HOME.add(0.5, 0, 6), HOME.add(0.5, 0.5, 12));
        context.waitTicks(40);
        server.runOnServer(minecraft ->
        {
            expect(kneel(minecraft, crowd), "They should stay down with the player among them, not " + standing(minecraft, crowd));
            expect(player(minecraft).getHealth() == player(minecraft).getMaxHealth(), "None should have touched the player from near");
        });
        context.takeScreenshot("bearing-among-eyes");
        stand(context, server, HOME, HOME.add(0, 1.6, 10));
        clear(context, server);
    }

    private static void roused(ClientGameTestContext context, TestServerContext server)
    {
        int[] foes = server.computeOnServer(minecraft ->
        {
            var mobs = List.of(put(minecraft, EntityTypes.ZOMBIE, 0.5, 7), put(minecraft, EntityTypes.HUSK, 3.5, 8), put(minecraft, EntityTypes.STRAY, -1.5, 9));
            return ids(mobs);
        });
        int walled = server.computeOnServer(minecraft ->
        {
            // No zombie, as those call one another up by themselves
            var creeper = put(minecraft, EntityTypes.CREEPER, -7.5, 7.5);
            creeper.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            return creeper.getId();
        });
        waitFor(context, server, 100, "All three should kneel", minecraft -> kneel(minecraft, foes));
        context.waitTicks(SETTLES);
        server.runOnServer(minecraft -> mob(minecraft, foes[0]).hurtServer(minecraft.overworld(), player(minecraft).damageSources().playerAttack(player(minecraft)), 1));
        hideGui(context, true);
        for (int tick = 0; tick < 5; tick++)
        {
            context.waitTicks(2);
            side(context, HOME.add(4, 1.7, 3.5), HOME.add(0.5, 0.8, 7), "bearing-rises-" + tick);
        }
        hideGui(context, false);
        context.takeScreenshot("bearing-roused-eyes");
        waitFor(context, server, 20, "All that saw the blow should be up and after the player", minecraft ->
        {
            for (int id : foes)
                if (Bearing.isKneeling(mob(minecraft, id)) || !Hunts.isAfter(mob(minecraft, id), player(minecraft)))
                    return false;
            return true;
        });
        waitFor(context, server, 200, "They should hurt the player", minecraft -> player(minecraft).getHealth() < player(minecraft).getMaxHealth());
        server.runOnServer(minecraft -> expect(!Hunts.isAfter(mob(minecraft, walled), player(minecraft)), "One behind a wall should know nothing of it"));
        // Out of their hands for the rest of the minute
        server.runCommand("gamemode creative @a");
        context.waitTicks(Bearing.GRUDGE_TICKS / 2);
        server.runOnServer(minecraft ->
        {
            for (int id : foes)
                expect(!Bearing.isKneeling(mob(minecraft, id)), "None should kneel again within the minute");
        });
        for (int id : foes)
            server.runOnServer(minecraft -> mob(minecraft, id).teleportTo(HOME.x + id % 3, HOME.y, HOME.z + 5));
        waitFor(context, server, Bearing.GRUDGE_TICKS / 2 + 100, "All of them should kneel again after it", minecraft ->
        {
            for (int id : foes)
                if (mob(minecraft, id).distanceTo(player(minecraft)) > 10)
                    mob(minecraft, id).teleportTo(HOME.x, HOME.y, HOME.z + 5);
            return kneel(minecraft, foes);
        });
        server.runCommand("gamemode survival @a");
        clear(context, server);
    }

    private static void startled(ClientGameTestContext context, TestServerContext server)
    {
        int[] foes = server.computeOnServer(minecraft ->
                ids(List.of(put(minecraft, EntityTypes.ZOMBIE, 0.5, 6), put(minecraft, EntityTypes.HUSK, 3.5, 6), put(minecraft, EntityTypes.CREEPER, -2, 7))));
        waitFor(context, server, 100, "All three should kneel", minecraft -> kneel(minecraft, foes));
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            var golem = EntityTypes.IRON_GOLEM.create(minecraft.overworld(), EntitySpawnReason.COMMAND);
            mob(minecraft, foes[0]).hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().mobAttack(golem), 1);
        });
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            expect(!Bearing.isKneeling(mob(minecraft, foes[0])), "The one struck by another should be up");
            expect(!Hunts.isAfter(mob(minecraft, foes[0]), player(minecraft)) && !mob(minecraft, foes[0]).canAttack(player(minecraft)), "It should leave the player be");
            expect(kneel(minecraft, foes[1], foes[2]), "The others should stay down");
            // One killed outright rouses them as one struck does
            mob(minecraft, foes[1]).hurtServer(minecraft.overworld(), player(minecraft).damageSources().playerAttack(player(minecraft)), 1000);
        });
        waitFor(context, server, 30, "One killed should have the last one up and after the player", minecraft ->
                !Bearing.isKneeling(mob(minecraft, foes[2])) && Hunts.isAfter(mob(minecraft, foes[2]), player(minecraft)));
        clear(context, server);
    }

    private static void villager(ClientGameTestContext context, TestServerContext server)
    {
        int villager = server.computeOnServer(minecraft -> put(minecraft, EntityTypes.VILLAGER, 1.5, 4.5).getId());
        waitFor(context, server, 40, "A villager should kneel", minecraft -> kneel(minecraft, villager));
        context.waitTicks(30);
        hideGui(context, true);
        side(context, HOME.add(3.2, 1.5, 2.2), HOME.add(1, 0.7, 3.8), "bearing-villager");
        hideGui(context, false);
        waitFor(context, server, 100, "It should be up again in a few seconds", minecraft -> !kneel(minecraft, villager));
        for (int i = 0; i < 20; i++)
        {
            context.waitTicks(10);
            server.runOnServer(minecraft -> expect(!kneel(minecraft, villager), "It should get on with its day after that"));
        }
        clear(context, server);
    }

    /** Every kind of them in rows, each pictured from near. */
    private static void kinds(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("fill -9 %d 5 -5 %d 9 air".formatted(FLAT_FEET, FLAT_FEET + 3));
        server.runCommand("gamemode creative @a");
        hideGui(context, true);
        picture(context, server, "upright", List.of(EntityTypes.ZOMBIE, EntityTypes.SKELETON, EntityTypes.WITHER_SKELETON, EntityTypes.ENDERMAN, EntityTypes.CREAKING));
        picture(context, server, "robed", List.of(EntityTypes.WITCH, EntityTypes.PILLAGER, EntityTypes.EVOKER, EntityTypes.ZOMBIE_VILLAGER, EntityTypes.PIGLIN_BRUTE));
        picture(context, server, "beasts", List.of(EntityTypes.CREEPER, EntityTypes.HOGLIN, EntityTypes.RAVAGER, EntityTypes.SPIDER, EntityTypes.CAVE_SPIDER));
        picture(context, server, "odd", List.of(EntityTypes.SLIME, EntityTypes.MAGMA_CUBE, EntityTypes.SILVERFISH, EntityTypes.ENDERMITE, EntityTypes.SHULKER));
        picture(context, server, "floating", List.of(EntityTypes.BLAZE, EntityTypes.VEX, EntityTypes.PHANTOM, EntityTypes.BREEZE, EntityTypes.GHAST));
        hideGui(context, false);
    }

    private static void picture(ClientGameTestContext context, TestServerContext server, String name, List<? extends EntityType<? extends Mob>> types)
    {
        int[] row = server.computeOnServer(minecraft ->
        {
            var mobs = new ArrayList<Mob>();
            for (int i = 0; i < types.size(); i++)
            {
                var mob = put(minecraft, types.get(i), (i - 2) * 2.8 + 0.5, 7.5);
                if (mob instanceof net.minecraft.world.entity.monster.cubemob.AbstractCubeMob cube)
                    cube.setSize(3, true);
                if (i == 0 && types.get(i) == EntityTypes.ZOMBIE)
                    for (var slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET))
                        mob.setItemSlot(slot, new ItemStack(List.of(Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS).get(
                                List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET).indexOf(slot))));
                if (mob instanceof Creeper creeper)
                    creeper.setSwellDir(-1);
                mobs.add(mob);
            }
            return ids(mobs);
        });
        waitFor(context, server, 200, () -> "All should kneel, not " + server.computeOnServer(minecraft -> standing(minecraft, row)), minecraft -> kneel(minecraft, row));
        context.waitTicks(SETTLES);
        side(context, HOME.add(-5.5, 2.4, 2.6), HOME.add(0, 0.6, 6.6), "bearing-" + name);
        side(context, HOME.add(4.5, 2, 11.5), HOME.add(-0.5, 0.6, 6.6), "bearing-" + name + "-behind");
        side(context, HOME.add(0, 1.2, 1), HOME.add(0, 0.9, 7), "bearing-" + name + "-front");
        clear(context, server);
    }
}
