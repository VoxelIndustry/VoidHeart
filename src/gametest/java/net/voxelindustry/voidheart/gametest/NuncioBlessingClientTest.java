package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.rune.RuneAllies;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Blessing;
import net.voxelindustry.voidheart.common.invasion.overgrowth.BlessingRules;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What the Nuncio's Blessing does to a creature, laid without its litany, which {@link FoughtLitaniesClientTest} casts. Every kind that bears one gets up as
 * two, which strike a husk; who bears none is refused; one left to lapse gives nothing; the two leave their lender's own and what is at peace be, take on
 * what they fight, leave nothing and crumble in time. Captured over a few kinds, dying, and as the two stand by, by day and at night.
 */
public class NuncioBlessingClientTest implements FabricClientGameTest
{
    private static final int Y = FLAT_FEET, BATCH = 16, CELL = 9;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                freezeTime(server, "noon");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamerule mob_griefing false");
                server.runCommand("gamemode creative @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);
                refuses(context, server);
                sides(context, server);
                looks(context, server);
                kinds(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void reset(ClientGameTestContext context, TestServerContext server)
    {
        clearScene(server);
        clearArea(server, 0);
        tpFlying(server, 0.5, Y, 0.5);
        context.waitTicks(10);
    }

    private static Mob bless(MinecraftServer minecraft, EntityType<? extends Mob> type, double x, double z)
    {
        var mob = spawn(minecraft, type, x, Y, z);
        mob.setNoAi(true);
        Blessing.lay(minecraft.overworld(), player(minecraft), mob);
        return mob;
    }

    private static void slay(MinecraftServer minecraft, LivingEntity creature)
    {
        creature.hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().genericKill(), Float.MAX_VALUE);
    }

    private static List<Mob> twins(MinecraftServer minecraft)
    {
        var twins = new ArrayList<Mob>();
        for (var entity : minecraft.overworld().getAllEntities())
            if (entity instanceof Mob mob && mob.isAlive() && Blessing.lent(mob))
                twins.add(mob);
        return twins;
    }

    private static void refuses(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        server.runOnServer(minecraft ->
        {
            expect(Blessing.bears(spawn(minecraft, EntityTypes.ZOMBIE, 3.5, Y, 6.5)), "a zombie bears no blessing");
            var named = spawn(minecraft, EntityTypes.COW, 5.5, Y, 6.5);
            named.setCustomName(Component.literal("Bell"));
            expect(!Blessing.bears(named), "a creature with a name bears one");
            var wolf = spawn(minecraft, EntityTypes.WOLF, 7.5, Y, 6.5);
            wolf.tame(player(minecraft));
            expect(!Blessing.bears(wolf), "a pet bears one");
            for (var type : List.of(EntityTypes.VILLAGER, EntityTypes.IRON_GOLEM, EntityTypes.GHAST, EntityTypes.WITHER, EntityTypes.SQUID, VoidHeartEntities.NUNCIO, VoidHeartEntities.APOSTLE,
                    VoidHeartEntities.WEEPER, VoidHeartEntities.KEEP_BALLISTA, VoidHeartEntities.CAPTIVE, VoidHeartEntities.LEGIONARY, VoidHeartEntities.WRAITH_BEAST))
                expect(!Blessing.bears((LivingEntity) type.create(minecraft.overworld(), EntitySpawnReason.COMMAND)), type.toShortString() + " bears one");
            expect(!Blessing.bears(player(minecraft)), "a player bears one");
        });
        // One let lapse gives nothing
        reset(context, server);
        int pig = server.computeOnServer(minecraft -> bless(minecraft, EntityTypes.PIG, 0.5, 6.5).getId());
        context.waitTicks(BlessingRules.BLESSED + 5);
        server.runOnServer(minecraft -> slay(minecraft, (LivingEntity) minecraft.overworld().getEntity(pig)));
        context.waitTicks(30);
        expect(server.computeOnServer(minecraft -> twins(minecraft).isEmpty()), "a blessing that had lapsed still had it get up");
    }

    private static void sides(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        server.runCommand("gamemode survival @a");
        server.runCommand("effect give @a resistance 120 4 true");
        int cow = server.computeOnServer(minecraft ->
        {
            spawn(minecraft, EntityTypes.SHEEP, 3.5, Y, 7.5).setNoAi(true);
            var pig = spawn(minecraft, VoidHeartEntities.VOID_GHOUL, 0.5, Y, 6.5);
            pig.setNoAi(true);
            Blessing.lay(minecraft.overworld(), player(minecraft), pig);
            return pig.getId();
        });
        server.runOnServer(minecraft -> slay(minecraft, (LivingEntity) minecraft.overworld().getEntity(cow)));
        waitFor(context, server, 30, "no two got up", minecraft -> twins(minecraft).size() == 2);
        server.runOnServer(minecraft ->
        {
            for (var twin : twins(minecraft))
            {
                expect(RuneAllies.allied(minecraft.overworld(), player(minecraft).getUUID(), twin), "a twin doesn't stand with its lender");
                expect(!Blessing.bears(twin), "a twin could get up again");
                expect(twin.getMaxHealth() <= 20 && twin.getAttributeValue(Attributes.SCALE) < 0.6, "a twin has " + twin.getMaxHealth() + " health at scale " + twin.getAttributeValue(Attributes.SCALE));
            }
        });
        context.waitTicks(60);
        server.runOnServer(minecraft ->
        {
            var sheep = minecraft.overworld().getEntities(EntityTypes.SHEEP, any -> true);
            expect(sheep.size() == 1 && sheep.getFirst().getHealth() == sheep.getFirst().getMaxHealth(), "they went for a sheep at peace");
            for (var twin : twins(minecraft))
                expect(twin.distanceTo(player(minecraft)) < 7, "with nobody to fight one stands " + twin.distanceTo(player(minecraft)) + " blocks from its lender");
        });
        // What falls to the first blow of theirs is its lender's as well, and so leaves experience
        expect(server.computeOnServer(minecraft -> experience(minecraft)) == 0, "there is experience about already");
        server.runOnServer(minecraft ->
        {
            var weak = spawn(minecraft, EntityTypes.HUSK, 0.5, Y, 12.5);
            weak.setHealth(0.5F);
            weak.setTarget(player(minecraft));
        });
        waitFor(context, server, 120, "they never slew a husk after their lender", minecraft -> minecraft.overworld().getEntities(EntityTypes.HUSK, LivingEntity::isAlive).isEmpty());
        waitFor(context, server, 40, "what they slew at one blow wasn't their lender's to have slain", minecraft -> experience(minecraft) > 0);
        // A monster that hunts its lender turns on the two once struck
        int zombie = server.computeOnServer(minecraft ->
        {
            var it = spawn(minecraft, EntityTypes.HUSK, 0.5, Y, 12.5);
            it.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
            it.setHealth(200);
            it.setTarget(player(minecraft));
            return it.getId();
        });
        waitFor(context, server, 120, "they never struck a husk after their lender", minecraft -> ((LivingEntity) minecraft.overworld().getEntity(zombie)).getHealth() < 200);
        waitFor(context, server, 60, "it never turned on them", minecraft -> minecraft.overworld().getEntity(zombie) instanceof Mob mob && mob.getTarget() != null && Blessing.lent(mob.getTarget()));
        expect(server.computeOnServer(minecraft -> ((LivingEntity) minecraft.overworld().getEntity(zombie)).getLastHurtByPlayer() == player(minecraft)), "what they strike isn't their lender's to have slain");
        server.runOnServer(minecraft -> slay(minecraft, twins(minecraft).getFirst()));
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            expect(twins(minecraft).size() == 1, "one slain left " + twins(minecraft).size());
            minecraft.overworld().getEntity(zombie).discard();
        });
        waitFor(context, server, BlessingRules.LASTS, "the other never crumbled", minecraft -> twins(minecraft).isEmpty());
        server.runCommand("gamemode creative @a");
    }

    /** What the player has gained and what still lies about. */
    private static int experience(MinecraftServer minecraft)
    {
        return player(minecraft).totalExperience + minecraft.overworld().getEntities(EntityTypes.EXPERIENCE_ORB, any -> true).size();
    }

    private static void looks(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        server.runOnServer(minecraft ->
        {
            bless(minecraft, EntityTypes.COW, -3.5, 5.5);
            bless(minecraft, EntityTypes.HUSK, -1, 5.5);
            bless(minecraft, VoidHeartEntities.VOID_GHOUL, 1.5, 5.5);
            bless(minecraft, EntityTypes.CHICKEN, 3.5, 5.5);
            for (var mob : minecraft.overworld().getEntitiesOfClass(Mob.class, player(minecraft).getBoundingBox().inflate(20)))
            {
                mob.setYRot(180);
                mob.setYBodyRot(180);
                mob.setYHeadRot(180);
            }
        });
        aimFrom(context, server, 0.2, Y + 0.6, 0.2, 0, Y + 1.2, 5.5, 30);
        context.takeScreenshot("blessing-laid");
        aimFrom(context, server, -3.5, Y + 0.4, 2.4, -3.5, Y + 1.5, 5.5);
        context.takeScreenshot("blessing-cow");
        server.runCommand("time set midnight");
        aimFrom(context, server, 0.2, Y + 0.6, 0.2, 0, Y + 1.2, 5.5, 5);
        context.takeScreenshot("blessing-laid-night");
        server.runCommand("time set noon");
        server.runOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(Mob.class, player(minecraft).getBoundingBox().inflate(20)).forEach(mob -> slay(minecraft, mob)));
        context.waitTicks(4);
        context.takeScreenshot("blessing-dies-early");
        context.waitTicks(5);
        context.takeScreenshot("blessing-dies-late");
        waitFor(context, server, 30, "not all of them got up", minecraft -> twins(minecraft).size() == 8);
        context.waitTicks(6);
        context.takeScreenshot("blessing-twins");
        context.waitTicks(60);
        context.takeScreenshot("blessing-twins-by");
    }

    /** Every kind of the world's and the void's that bears one, a few at a time, each beside a husk of its own. */
    private static void kinds(ClientGameTestContext context, TestServerContext server)
    {
        List<EntityType<?>> bearing = server.computeOnServer(minecraft ->
        {
            var found = new ArrayList<EntityType<?>>();
            for (var type : BuiltInRegistries.ENTITY_TYPE)
            {
                var namespace = BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace();
                if ((namespace.equals("minecraft") || namespace.equals(VoidHeart.MODID)) && type != EntityTypes.PLAYER
                        && type.create(minecraft.overworld(), EntitySpawnReason.COMMAND) instanceof Mob mob && Blessing.bears(mob))
                    found.add(type);
            }
            return found;
        });
        expect(bearing.size() > 40, "only " + bearing.size() + " kinds bear one");
        var none = new ArrayList<String>();
        var idle = new ArrayList<String>();
        for (int from = 0; from < bearing.size(); from += BATCH)
        {
            var batch = bearing.subList(from, Math.min(bearing.size(), from + BATCH));
            reset(context, server);
            tpFlying(server, 0.5, Y + 12, 0.5);
            var husks = new int[batch.size()];
            server.runOnServer(minecraft ->
            {
                for (int i = 0; i < batch.size(); i++)
                {
                    double x = (i % 4 - 1.5) * CELL, z = (i / 4 - 1.5) * CELL;
                    @SuppressWarnings("unchecked") var type = (EntityType<? extends Mob>) batch.get(i);
                    var mob = bless(minecraft, type, x, z);
                    var husk = spawn(minecraft, EntityTypes.HUSK, x + 3, Y, z);
                    husk.setNoAi(true);
                    husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
                    husk.setHealth(500);
                    husks[i] = husk.getId();
                    slay(minecraft, mob);
                }
            });
            context.waitTicks(25);
            server.runOnServer(minecraft ->
            {
                for (var type : batch)
                {
                    long many = twins(minecraft).stream().filter(twin -> twin.getType() == type).count();
                    if (many != 2)
                        none.add(type.toShortString() + " " + many);
                }
            });
            context.waitTicks(110);
            server.runOnServer(minecraft ->
            {
                for (int i = 0; i < batch.size(); i++)
                    if (minecraft.overworld().getEntity(husks[i]) instanceof LivingEntity husk && husk.getHealth() >= 500)
                        idle.add(batch.get(i).toShortString());
            });
        }
        expect(none.isEmpty(), "not two of each got up: " + none);
        expect(idle.isEmpty(), "their twins never struck: " + idle);
    }
}
