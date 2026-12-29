package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.pig.PigVariants;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.invasion.overgrowth.ChangelingGraft;
import net.voxelindustry.voidheart.common.invasion.overgrowth.ChangelingGraft.Mood;
import net.voxelindustry.voidheart.common.invasion.overgrowth.OvergrowthCommands;

import java.util.function.Predicate;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * How each host taken by a Thorned Stalk strain looks: from around, roused, at each moment of its motion, beside their untouched kind, in each hide, fleece and armour, from afar and at night.
 */
public class ChangelingLookClientTest implements FabricClientGameTest
{
    private static final int CLOSE_FOV = 45;
    private static final int DEFAULT_FOV = 70;
    private static final double Z = 0.5;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        int fov = context.computeOnClient(minecraft -> minecraft.options.fov().get());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                freezeTime(server, "noon");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode creative @a");
                clearArea(server, 0);
                context.waitTicks(20);
                context.runOnClient(minecraft ->
                {
                    minecraft.options.setCameraType(CameraType.FIRST_PERSON);
                    minecraft.options.fov().set(CLOSE_FOV);
                });
                hideGui(context, true);

                host(server, EntityTypes.COW, 0, 1, false, null);
                host(server, EntityTypes.COW, 6, 2, true, null);
                host(server, EntityTypes.VILLAGER, -6, 3, false, null);
                host(server, EntityTypes.VILLAGER, -12, 4, true, "farmer");
                context.waitTicks(10);
                server.runCommand("tick freeze");

                around(context, server, "cow", 0, 1.3, 3.8);
                around(context, server, "cow-roused", 6, 1.3, 3.8);
                around(context, server, "villager", -6, 1.7, 4);
                around(context, server, "villager-roused", -12, 1.7, 4);
                close(context, server, "cow", 0, 2.4, 0.4);
                close(context, server, "villager", -6, 2.7, 0);

                server.runCommand("time set midnight");
                context.waitTicks(5);
                aimFrom(context, server, 2.4, FLAT_FEET + 1.2, Z + 4, 0, FLAT_FEET + 1.4, Z);
                context.takeScreenshot("changeling-cow-night");
                server.runCommand("time set noon");
                server.runCommand("tick unfreeze");

                cleared(context, server);
                host(server, EntityTypes.SHEEP, 0, 5, false, null);
                host(server, EntityTypes.PIG, 6, 6, false, null);
                host(server, EntityTypes.ZOMBIE, -6, 7, false, null);
                context.waitTicks(10);
                server.runCommand("tick freeze");
                around(context, server, "sheep", 0, 1.3, 3.8);
                around(context, server, "pig", 6, 1.1, 3.6);
                around(context, server, "zombie", -6, 1.7, 4);
                close(context, server, "sheep", 0, 2.4, 0.4);
                close(context, server, "pig", 6, 2.1, 0.4);
                close(context, server, "zombie", -6, 2.7, 0);
                server.runCommand("tick unfreeze");
                kinds(context, server);

                // The moments of its motion, held
                cleared(context, server);
                host(server, EntityTypes.COW, 0, 1, false, null);
                host(server, EntityTypes.VILLAGER, 4, 3, false, "farmer");
                context.waitTicks(10);
                server.runCommand("tick freeze");
                context.waitTicks(5);
                moments(context, server, "", 2);
                server.runCommand("tick unfreeze");
                cleared(context, server);
                host(server, EntityTypes.SHEEP, 0, 5, false, null);
                host(server, EntityTypes.PIG, 3, 6, false, null);
                host(server, EntityTypes.ZOMBIE, 5.6, 7, false, null);
                context.waitTicks(10);
                server.runCommand("tick freeze");
                context.waitTicks(5);
                moments(context, server, "three-", 2.8);
                server.runCommand("tick unfreeze");

                // Beside their own kind, from twenty blocks
                cleared(context, server);
                for (int i = 0; i < 3; i++)
                {
                    host(server, EntityTypes.COW, i * 3, i, false, null);
                    host(server, EntityTypes.VILLAGER, -3 - i * 3, 20 + i, false, null);
                }
                plain(server, EntityTypes.COW, 9);
                plain(server, EntityTypes.VILLAGER, -12);
                context.waitTicks(10);
                server.runCommand("tick freeze");
                context.runOnClient(minecraft -> minecraft.options.fov().set(DEFAULT_FOV));
                aimFrom(context, server, -1.5, FLAT_FEET, Z + 20, -1.5, FLAT_FEET + 1.4, Z);
                context.takeScreenshot("changeling-herd-far");
                context.runOnClient(minecraft -> minecraft.options.fov().set(CLOSE_FOV));
                aimFrom(context, server, 3, FLAT_FEET + 0.6, Z + 8, 3, FLAT_FEET + 1.2, Z);
                context.takeScreenshot("changeling-herd-near");
                server.runCommand("tick unfreeze");
            }
            finally
            {
                context.runOnClient(minecraft -> minecraft.options.fov().set(fov));
                restoreClient(context, server, saved);
            }
        }
    }

    /** Every kind of pig, a shorn sheep and a dyed one, and a zombie in armour. */
    private static void kinds(ClientGameTestContext context, TestServerContext server)
    {
        cleared(context, server);
        host(server, EntityTypes.SHEEP, -4, 8, false, null);
        host(server, EntityTypes.SHEEP, -2, 9, false, null);
        host(server, EntityTypes.PIG, 0, 10, false, null);
        host(server, EntityTypes.PIG, 2, 11, false, null);
        host(server, EntityTypes.ZOMBIE, 4, 12, false, null);
        server.runOnServer(minecraft ->
        {
            var pigs = minecraft.registryAccess().lookupOrThrow(Registries.PIG_VARIANT);
            for (var mob : player(minecraft).level().getEntitiesOfClass(Mob.class, new AABB(-20, FLAT_FEET - 2, -20, 20, FLAT_FEET + 5, 20)))
            {
                if (mob instanceof Sheep sheep && mob.getX() < -3)
                    sheep.setSheared(true);
                else if (mob instanceof Sheep sheep)
                    sheep.setColor(DyeColor.BROWN);
                else if (mob instanceof Pig pig)
                    pig.setComponent(DataComponents.PIG_VARIANT, pigs.getOrThrow(mob.getX() < 1 ? PigVariants.COLD : PigVariants.WARM));
                else
                {
                    mob.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
                    mob.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
                    mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SHOVEL));
                }
            }
        });
        context.waitTicks(10);
        server.runCommand("tick freeze");
        aimFrom(context, server, 1.5, FLAT_FEET + 1, Z + 8, 0, FLAT_FEET + 1.2, Z);
        context.takeScreenshot("changeling-kinds-front");
        aimFrom(context, server, -1.5, FLAT_FEET + 1.9, Z - 8, 0, FLAT_FEET + 1.2, Z);
        context.takeScreenshot("changeling-kinds-back");
        server.runCommand("tick unfreeze");
    }

    static void cleared(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("kill @e[type=!player]");
        // Until they have fallen over and gone
        context.waitTicks(80);
        server.runCommand("kill @e[type=item]");
    }

    private static void moments(ClientGameTestContext context, TestServerContext server, String of, double middle)
    {
        moment(context, server, of + "roused", middle, Mood.WALKING, Mood.ROUSED, 10);
        moment(context, server, of + "strike", middle, Mood.ROUSED, Mood.WALKING, 2);
        moment(context, server, of + "regarding", middle, Mood.WALKING, Mood.REGARDING, 40);
        moment(context, server, of + "kneeling", middle, Mood.WALKING, Mood.KNEELING, 40);
        for (int ticks : new int[] { 8, 16, 22, 26, 30, 34, 38 })
            moment(context, server, of + "cut-" + ticks, middle, Mood.KNEELING, Mood.CUT, ticks);
        if (middle > 2)
            return;
        // Its plant falling apart, close and in small steps, all held still
        hold(context, server, Mood.KNEELING, Mood.CUT, 24);
        for (int step = 0; step < 5; step++)
        {
            aimFrom(context, server, 1.6 + step * 0.06, FLAT_FEET + 0.2, Z + 2.4 + step * 0.05, 0, FLAT_FEET + 1.2, Z, 2);
            context.takeScreenshot("changeling-cut-sweep-" + step);
        }
    }

    /** Holds every host so many ticks into a mood, by the client's own time, and pictures them from ahead and from the side. */
    private static void moment(ClientGameTestContext context, TestServerContext server, String name, double middle, Mood from, Mood mood, int ticks)
    {
        hold(context, server, from, mood, ticks);
        aimFrom(context, server, middle + 2, FLAT_FEET + 0.7, Z + (middle > 2 ? 7.5 : 6), middle, FLAT_FEET + 1.1, Z);
        context.takeScreenshot("changeling-moment-" + name);
        aimFrom(context, server, -4.5, FLAT_FEET + 1, Z + 2.6, 1.6, FLAT_FEET + 0.9, Z);
        context.takeScreenshot("changeling-moment-" + name + "-side");
        if (mood == Mood.KNEELING)
        {
            aimFrom(context, server, 2.6, FLAT_FEET + 0.3, Z + 1.6, 0, FLAT_FEET + 0.8, Z);
            context.takeScreenshot("changeling-moment-" + name + "-legs");
            if (middle > 2)
            {
                aimFrom(context, server, 3 + 2.4, FLAT_FEET + 0.3, Z + 1.4, 3, FLAT_FEET + 0.6, Z);
                context.takeScreenshot("changeling-moment-" + name + "-legs-pig");
                aimFrom(context, server, 5.6 + 2.6, FLAT_FEET + 0.5, Z + 0.6, 5.6, FLAT_FEET + 0.9, Z);
                context.takeScreenshot("changeling-moment-" + name + "-legs-zombie");
            }
        }
    }

    /** Holds every host so many ticks into a mood, by the client's own time. */
    static void hold(ClientGameTestContext context, TestServerContext server, Mood from, Mood mood, int ticks)
    {
        long now = context.computeOnClient(minecraft -> minecraft.level.getGameTime());
        server.runOnServer(minecraft ->
        {
            for (var mob : player(minecraft).level().getEntitiesOfClass(Mob.class, new AABB(-20, FLAT_FEET - 2, -20, 20, FLAT_FEET + 5, 20)))
            {
                var graft = mob.getAttached(ChangelingGraft.GRAFT);
                if (graft != null)
                    mob.setAttached(ChangelingGraft.GRAFT, new ChangelingGraft(graft.strain(), graft.seed(), from, mood, now - ticks));
            }
        });
        told(context, server, graft -> graft.from() == from && graft.mood() == mood && graft.since() == now - ticks);
    }

    /** Until the client knows every host's strain to be as it was just made. */
    static void told(ClientGameTestContext context, TestServerContext server, Predicate<ChangelingGraft> which)
    {
        var about = new AABB(-20, FLAT_FEET - 2, -20, 20, FLAT_FEET + 5, 20);
        var expected = server.computeOnServer(minecraft -> player(minecraft).level().getEntitiesOfClass(Mob.class, about, mob -> mob.hasAttached(ChangelingGraft.GRAFT)).stream().map(Mob::getUUID).toList());
        expect(!expected.isEmpty(), "there are no hosts to be told of");
        waitForClient(context, 60, "the client is never told of its hosts' strains", minecraft ->
        {
            return expected.stream().map(minecraft.level::getEntity).allMatch(host -> host != null && host.hasAttached(ChangelingGraft.GRAFT) && which.test(host.getAttached(ChangelingGraft.GRAFT)));
        });
        // And drawn it so
        context.waitTicks(2);
    }

    static void around(ClientGameTestContext context, TestServerContext server, String name, double x, double height, double reach)
    {
        double y = FLAT_FEET + height;
        aimFrom(context, server, x + reach * 0.55, y - 0.6, Z + reach * 0.85, x, y, Z);
        context.takeScreenshot("changeling-" + name + "-front");
        aimFrom(context, server, x + reach, y - 0.8, Z + 0.3, x, y, Z);
        context.takeScreenshot("changeling-" + name + "-side");
        aimFrom(context, server, x - reach * 0.6, y + 0.2, Z - reach * 0.8, x, y, Z);
        context.takeScreenshot("changeling-" + name + "-back");
    }

    private static void close(ClientGameTestContext context, TestServerContext server, String name, double x, double height, double ahead)
    {
        double y = FLAT_FEET + height;
        aimFrom(context, server, x + 0.7, y - 1.7, Z + ahead + 1.7, x, y - 0.2, Z + ahead);
        context.takeScreenshot("changeling-" + name + "-bud");
    }

    private static void host(TestServerContext server, EntityType<? extends Mob> type, double x, int seed, boolean roused, String profession)
    {
        host(server, type, OvergrowthCommands.stalk(Allele.THORNED), x, seed, roused, profession);
    }

    static void host(TestServerContext server, EntityType<? extends Mob> type, Genome strain, double x, int seed, boolean roused, String profession)
    {
        server.runOnServer(minecraft ->
        {
            var mob = still(spawn(minecraft, type, x, FLAT_FEET, Z));
            if (profession != null && mob instanceof Villager villager)
            {
                var jobs = minecraft.registryAccess().lookupOrThrow(Registries.VILLAGER_PROFESSION);
                villager.setVillagerData(villager.getVillagerData().withProfession(jobs.getOrThrow(VillagerProfession.FARMER)).withLevel(2));
            }
            mob.setAttached(ChangelingGraft.GRAFT, new ChangelingGraft(strain, seed, Mood.WALKING, roused ? Mood.ROUSED : Mood.WALKING, 0));
        });
    }

    private static void plain(TestServerContext server, EntityType<? extends Mob> type, double x)
    {
        server.runOnServer(minecraft -> still(spawn(minecraft, type, x, FLAT_FEET, Z)));
    }

    /** Facing south, where the camera stands. */
    private static <T extends Mob> T still(T mob)
    {
        mob.setNoAi(true);
        mob.snapTo(mob.getX(), mob.getY(), mob.getZ(), 0, 0);
        mob.setYHeadRot(0);
        mob.setYBodyRot(0);
        return mob;
    }
}
