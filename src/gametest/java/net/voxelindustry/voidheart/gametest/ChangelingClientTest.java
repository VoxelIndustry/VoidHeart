package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.invasion.overgrowth.ChangelingGraft;
import net.voxelindustry.voidheart.common.invasion.overgrowth.ChangelingGraft.Mood;
import net.voxelindustry.voidheart.common.invasion.overgrowth.ChangelingRules;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Changelings;
import net.voxelindustry.voidheart.common.invasion.overgrowth.OvergrowthCommands;
import net.voxelindustry.voidheart.common.invasion.overgrowth.OvergrowthTruce;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Changelings at work: they go for a player, draw back before each blow and charge if Thorned; nothing can be done with one but what a sickle does to one
 * on its knees; a blow too hard only brings one down, and one more kills it; a villager cut free has its trades, its name and no grudge; each temper does
 * what it says; whoever they spare is leaned to until they strike one; and one saved is loaded as it was. Every kind of host is
 * taken, brought down and cut free as itself; and a zombie held neither burns, drowns into another kind nor comes and goes.
 */
public class ChangelingClientTest implements FabricClientGameTest
{
    private static final double Z = 0.5;
    private static final AtomicReference<Mob> HOST = new AtomicReference<>();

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
                server.runCommand("gamerule natural_health_regeneration false");
                server.runCommand("difficulty normal");
                clearArea(server, 0);
                context.waitTicks(20);

                hosts(server);
                hunts(context, server);
                turnsOnItsStriker(context, server);
                charges(context, server);
                asleep(context, server);
                broughtDownNotKilled(context, server);
                cured(context, server);
                tempers(context, server);
                spared(context, server);
                kept(server);
                eachKind(context, server);
                dead(context, server);
            }
            finally
            {
                server.runCommand("gamemode creative @a");
                restoreClient(context, server, saved);
            }
        }
    }

    /** What a strain takes and what it never does. */
    private static void hosts(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = player(minecraft).level();
            var calf = spawn(minecraft, EntityTypes.COW, 0, FLAT_FEET, Z);
            calf.setBaby(true);
            expect(!Changelings.takes(calf), "a strain would take a calf");
            Wolf wolf = spawn(minecraft, EntityTypes.WOLF, 0, FLAT_FEET, Z);
            wolf.tame(player(minecraft));
            expect(!Changelings.takes(wolf), "a strain would take a pet");
            var cow = spawn(minecraft, EntityTypes.COW, 0, FLAT_FEET, Z);
            float own = cow.getMaxHealth();
            expect(Changelings.graft(level, cow, OvergrowthCommands.stalk(Allele.INERT)), "no strain took a cow");
            expect(!Changelings.takes(cow), "a strain would take a cow twice");
            expect(cow.getMaxHealth() == own * ChangelingRules.HARDIER && cow.getHealth() == cow.getMaxHealth(), "a taken cow has " + cow.getHealth() + " of " + cow.getMaxHealth());
        });
        gone(server);
    }

    /** Walks up to a player it sees, draws back, and only then strikes. */
    private static void hunts(ClientGameTestContext context, TestServerContext server)
    {
        prey(context, server, 0, Z + 9);
        host(server, EntityTypes.COW, 0, Allele.INERT);
        waitFor(context, server, 200, "a Changeling to draw back at a player", minecraft -> mood() == Mood.ROUSED);
        int id = server.computeOnServer(minecraft -> HOST.get().getId());
        waitForClient(context, 5, "the client to be told it drew back", minecraft ->
        {
            var seen = minecraft.level.getEntity(id);
            return seen != null && seen.hasAttached(ChangelingGraft.GRAFT) && seen.getAttached(ChangelingGraft.GRAFT).mood() == Mood.ROUSED;
        });
        server.runOnServer(minecraft -> expect(player(minecraft).getHealth() == player(minecraft).getMaxHealth(), "it struck before it drew back"));
        waitFor(context, server, ChangelingRules.WIND_UP_TICKS + 10, "its blow to land", minecraft -> player(minecraft).getHealth() < player(minecraft).getMaxHealth());
        server.runOnServer(minecraft -> expect(HOST.get().getTarget() == player(minecraft), "nothing else can tell what it hunts"));

        // Stepped back from as it draws back, it misses
        waitFor(context, server, 100, "it to draw back again", minecraft -> mood() == Mood.ROUSED);
        server.runOnServer(GameTestKit::heal);
        tp(server, 0, FLAT_FEET, Z + 24);
        waitFor(context, server, 40, "its blow to pass", minecraft -> mood() == Mood.WALKING);
        server.runOnServer(minecraft -> expect(player(minecraft).getHealth() == player(minecraft).getMaxHealth(), "a blow landed on a player far out of reach"));
        gone(server);
    }

    /** Struck from afar by something it wouldn't hunt while it is after someone nearer, it goes for that once they are gone. */
    private static void turnsOnItsStriker(ClientGameTestContext context, TestServerContext server)
    {
        prey(context, server, 0, Z + 6);
        host(server, EntityTypes.COW, 0, Allele.INERT);
        waitFor(context, server, 200, "a Changeling to hunt a player", minecraft -> HOST.get().getTarget() == player(minecraft));
        server.runOnServer(minecraft ->
        {
            var wolf = spawn(minecraft, EntityTypes.WOLF, 0, FLAT_FEET, Z + 14);
            wolf.setNoAi(true);
            HOST.get().hurtServer(player(minecraft).level(), wolf.damageSources().mobAttack(wolf), 1);
            expect(HOST.get().getTarget() == player(minecraft), "it left a nearer foe for whoever struck it");
        });
        tp(server, 0, FLAT_FEET, Z + 60);
        waitFor(context, server, 60, "it to turn on whoever struck it", minecraft -> HOST.get().getTarget() instanceof Wolf);
        gone(server);
    }

    /** A Thorned one runs at a player from further off than it reaches, and throws them. */
    private static void charges(ClientGameTestContext context, TestServerContext server)
    {
        prey(context, server, 0, Z + 8.5);
        host(server, EntityTypes.COW, 0, Allele.THORNED);
        waitFor(context, server, 200, "a Thorned one to draw back to charge", minecraft -> mood() == Mood.ROUSED);
        server.runOnServer(minecraft ->
        {
            double away = HOST.get().distanceTo(player(minecraft));
            expect(away > ChangelingRules.CHARGES_FROM, "it drew back to charge " + away + " blocks off");
        });
        waitFor(context, server, 40, "the charge to land", minecraft -> player(minecraft).getHealth() < player(minecraft).getMaxHealth());
        server.runOnServer(minecraft ->
        {
            float lost = player(minecraft).getMaxHealth() - player(minecraft).getHealth();
            expect(lost > ChangelingRules.charge() - 0.5F && lost < ChangelingRules.charge() + 0.5F, "a charge took " + lost);
        });
        gone(server);
    }

    /** It can't be milked, led or traded with, and a sickle won't take on one still standing. */
    private static void asleep(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode creative @a");
        tp(server, 0, FLAT_FEET, Z + 2);
        host(server, EntityTypes.COW, 0, Allele.INERT);
        server.runOnServer(minecraft ->
        {
            use(minecraft, Items.BUCKET);
            expect(player(minecraft).getInventory().countItem(Items.MILK_BUCKET) == 0, "a Changeling was milked");
            use(minecraft, Items.LEAD);
            expect(!HOST.get().isLeashed(), "a Changeling was led");
            use(minecraft, GlebeContent.SICKLE);
            expect(mood() != Mood.CUT, "a standing Changeling was cut");
            var tag = new ItemStack(Items.NAME_TAG);
            tag.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal("Daisy"));
            use(minecraft, tag);
            expect(HOST.get().hasCustomName(), "a Changeling couldn't be named");
        });
        gone(server);
        host(server, EntityTypes.VILLAGER, 0, Allele.INERT);
        server.runOnServer(minecraft ->
        {
            job((Villager) HOST.get(), minecraft);
            use(minecraft, Items.AIR);
            expect(((Villager) HOST.get()).getTradingPlayer() == null, "a Changeling traded");
        });
        gone(server);
    }

    /** However hard the blow, one standing goes to its knees; one more kills it, or, left alone, it gets up. */
    private static void broughtDownNotKilled(ClientGameTestContext context, TestServerContext server)
    {
        host(server, EntityTypes.COW, 0, Allele.INERT);
        server.runOnServer(minecraft ->
        {
            blow(minecraft, 500);
            expect(HOST.get().isAlive() && mood() == Mood.KNEELING, "a hard blow left it " + mood() + ", alive " + HOST.get().isAlive());
            HOST.get().damageCooldownTime = 0;
            blow(minecraft, 500);
            expect(HOST.get().isAlive(), "the same flurry killed it");
        });
        waitFor(context, server, ChangelingRules.KNEELS_TICKS + 20, "it to get up again", minecraft -> mood() == Mood.WALKING);
        server.runOnServer(minecraft -> blow(minecraft, 500));
        context.waitTicks(ChangelingRules.GRACE_TICKS + 10);
        server.runOnServer(minecraft ->
        {
            expect(mood() == Mood.KNEELING, "it didn't go down again");
            blow(minecraft, 500);
            expect(!HOST.get().isAlive(), "a blow on one kneeling didn't kill it");
        });
        gone(server);
    }

    /** A villager beaten down and cut free is the villager it was, and holds nothing against whoever did it. */
    private static void cured(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft ->
        {
            Villager villager = spawn(minecraft, EntityTypes.VILLAGER, 0, FLAT_FEET, Z);
            job(villager, minecraft);
            villager.setCustomName(Component.literal("Odo"));
            villager.getOffers();
            HOST.set(villager);
            Changelings.graft(player(minecraft).level(), villager, OvergrowthCommands.stalk(Allele.THORNED));
            blow(minecraft, 30);
            blow(minecraft, 500);
            expect(mood() == Mood.KNEELING, "the villager is " + mood());
            use(minecraft, GlebeContent.SICKLE);
            expect(mood() == Mood.CUT, "a sickle left a kneeling one " + mood());
            expect(player(minecraft).getMainHandItem().getDamageValue() == 1, "the cut didn't wear the sickle");
            blow(minecraft, 500);
            expect(villager.isAlive(), "a host just cut free was killed with the plant still on it");
        });
        waitFor(context, server, ChangelingRules.FALL_TICKS + 10, "the plant to fall", minecraft -> !HOST.get().hasAttached(ChangelingGraft.GRAFT));
        server.runOnServer(minecraft ->
        {
            var villager = (Villager) HOST.get();
            float own = (float) villager.getAttributeBaseValue(Attributes.MAX_HEALTH);
            expect(villager.getMaxHealth() == own && Math.abs(villager.getHealth() - own * ChangelingRules.WAKES_AT) < 1.5F,
                    "the host woke with " + villager.getHealth() + " of " + villager.getMaxHealth());
            expect(villager.hasCustomName() && villager.getVillagerData().profession().is(VillagerProfession.FARMER) && !villager.getOffers().isEmpty(), "the host isn't who it was");
            expect(villager.getPlayerReputation(player(minecraft)) == 0, "it holds " + villager.getPlayerReputation(player(minecraft)) + " against its curer");
            use(minecraft, Items.AIR);
            expect(villager.getTradingPlayer() == player(minecraft), "the host won't trade");
            player(minecraft).closeContainer();
        });
        context.waitTicks(5);
        gone(server);
    }

    private static void tempers(ClientGameTestContext context, TestServerContext server)
    {
        prey(context, server, 0, Z + 8);
        host(server, EntityTypes.COW, 0, Allele.SNARING);
        waitFor(context, server, 200, "a Snaring one to slow a player", minecraft -> player(minecraft).hasEffect(MobEffects.SLOWNESS));
        gone(server);

        prey(context, server, 0, Z + 8);
        host(server, EntityTypes.COW, 0, Allele.SOPORIFIC);
        waitFor(context, server, 200, "a Soporific one to weaken a player", minecraft -> player(minecraft).hasEffect(MobEffects.WEAKNESS));
        gone(server);

        prey(context, server, 0, Z + 3);
        host(server, EntityTypes.COW, 0, Allele.HUNGRY);
        server.runOnServer(minecraft ->
        {
            HOST.get().setHealth(HOST.get().getMaxHealth() / 2);
            player(minecraft).setHealth(4);
        });
        waitFor(context, server, 200, "a Hungry one to devour a player nearly dead", minecraft -> !player(minecraft).isAlive());
        server.runOnServer(minecraft -> expect(HOST.get().getHealth() > HOST.get().getMaxHealth() / 2, "it wasn't fed by what it devoured"));
        context.waitForScreen(net.minecraft.client.gui.screens.DeathScreen.class);
        context.runOnClient(minecraft -> minecraft.player.respawn());
        context.waitFor(minecraft -> minecraft.player != null && minecraft.player.isAlive() && minecraft.gui.screen() == null);
        gone(server);

        // A Nourishing one has another on its knees up again long before it would get up alone
        server.runCommand("gamemode creative @a");
        host(server, EntityTypes.COW, 0, Allele.NOURISHING);
        host(server, EntityTypes.COW, 3, Allele.INERT);
        server.runOnServer(minecraft -> blow(minecraft, 500));
        waitFor(context, server, ChangelingRules.KNEELS_TICKS / 2, "another to be mended back to its feet", minecraft -> mood() == Mood.WALKING);
        gone(server);
    }

    /** Whoever planted it is leaned to and left alone, until they strike one. */
    private static void spared(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart invasion overgrowth truce spare");
        prey(context, server, 0, Z + 4);
        host(server, EntityTypes.COW, 0, Allele.INERT);
        waitFor(context, server, 60, "it to lean to whoever it spares", minecraft -> mood() == Mood.REGARDING);
        context.waitTicks(100);
        server.runOnServer(minecraft ->
        {
            expect(HOST.get().getTarget() == null && player(minecraft).getHealth() == player(minecraft).getMaxHealth(), "it went for whoever it spares");
            blow(minecraft, 1);
            expect(!OvergrowthTruce.get(player(minecraft).level()).spares(player(minecraft).getUUID()), "a blow didn't end the truce");
        });
        context.waitTicks(3);
        var told = overlay(context);
        expect(told.contains("You cut us"), "the voice said \"" + told + "\"");
        waitFor(context, server, 200, "it to turn on them", minecraft -> player(minecraft).getHealth() < player(minecraft).getMaxHealth());
        server.runOnServer(minecraft ->
                expect(!OvergrowthTruce.get(player(minecraft).level()).spare(player(minecraft).getUUID()), "whoever broke the truce was spared again"));
        server.runCommand("execute as @a run voidheart invasion overgrowth truce forget");
        gone(server);
    }

    /** One saved and loaded again is held by the same strain, as it was. */
    private static void kept(TestServerContext server)
    {
        server.runCommand("gamemode creative @a");
        host(server, EntityTypes.COW, 0, Allele.HUNGRY);
        server.runOnServer(minecraft ->
        {
            var level = player(minecraft).level();
            blow(minecraft, 500);
            var graft = HOST.get().getAttachedOrThrow(ChangelingGraft.GRAFT);
            var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            HOST.get().saveWithoutId(output);
            var again = EntityTypes.COW.create(level, EntitySpawnReason.LOAD);
            again.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), output.buildResult()));
            expect(graft.equals(again.getAttached(ChangelingGraft.GRAFT)), "loaded again its graft is " + again.getAttached(ChangelingGraft.GRAFT));
            expect(again.getMaxHealth() == HOST.get().getMaxHealth(), "loaded again it has " + again.getMaxHealth() + " health");
        });
        gone(server);
    }

    /** Each other kind is taken, brought down and cut free as itself, and nothing of it is had meanwhile. */
    private static void eachKind(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode creative @a");
        tp(server, 0, FLAT_FEET, Z + 2);
        for (EntityType<? extends Mob> type : List.of(EntityTypes.SHEEP, EntityTypes.PIG, EntityTypes.ZOMBIE))
        {
            var name = type.toShortString();
            server.runOnServer(minecraft -> minecraft.setDifficulty(net.minecraft.world.Difficulty.HARD, true));
            host(server, type, 0, Allele.INERT);
            server.runOnServer(minecraft ->
            {
                if (HOST.get() instanceof Sheep sheep)
                {
                    use(minecraft, Items.SHEARS);
                    expect(!sheep.isSheared(), "a Changeling was shorn");
                }
                blow(minecraft, 500);
                expect(mood() == Mood.KNEELING, "a " + name + " is " + mood());
                use(minecraft, GlebeContent.SICKLE);
                expect(mood() == Mood.CUT, "a sickle left a kneeling " + name + " " + mood());
            });
            waitFor(context, server, ChangelingRules.FALL_TICKS + 10, "the plant to fall off a " + name, minecraft -> !HOST.get().hasAttached(ChangelingGraft.GRAFT));
            server.runOnServer(minecraft -> expect(HOST.get().isAlive() && HOST.get().getType() == type
                    && HOST.get().getMaxHealth() == (float) HOST.get().getAttributeBaseValue(Attributes.MAX_HEALTH), "a " + name + " wasn't given back as it was"));
            gone(server);
        }
        server.runCommand("difficulty normal");
    }

    /** By day a zombie burns, in water it drowns and far off it goes; held, it does none of them, takes nothing up, and hunts as any other. */
    private static void dead(ClientGameTestContext context, TestServerContext server)
    {
        var plain = new AtomicReference<Mob>();
        server.runOnServer(minecraft -> plain.set(spawn(minecraft, EntityTypes.ZOMBIE, 5, FLAT_FEET, Z)));
        host(server, EntityTypes.ZOMBIE, 0, Allele.INERT);
        server.runOnServer(minecraft ->
        {
            HOST.get().setCanPickUpLoot(true);
            var level = player(minecraft).level();
            level.addFreshEntity(new ItemEntity(level, HOST.get().getX(), FLAT_FEET, HOST.get().getZ(), new ItemStack(Items.IRON_SWORD), 0, 0, 0));
        });
        waitFor(context, server, 600, "the untouched zombie to burn", minecraft -> plain.get().isOnFire());
        context.waitTicks(200);
        server.runOnServer(minecraft ->
        {
            var host = HOST.get();
            expect(!host.isOnFire() && host.getHealth() == host.getMaxHealth(), "a held zombie burnt by day, at " + host.getHealth());
            expect(host.getMainHandItem().isEmpty(), "a held zombie took up " + host.getMainHandItem());
            expect(host.requiresCustomPersistence(), "a held zombie would come and go");
        });
        gone(server);

        prey(context, server, 0, Z + 8);
        host(server, EntityTypes.ZOMBIE, 0, Allele.INERT);
        waitFor(context, server, 200, "a held zombie's blow to land", minecraft -> player(minecraft).getHealth() < player(minecraft).getMaxHealth());
        gone(server);

        // Its head under water, in a pit no deeper than itself
        server.runCommand("gamemode creative @a");
        server.runCommand("fill -1 " + (int) FLAT_FEET + " -1 1 " + (int) (FLAT_FEET + 3) + " 1 glass hollow");
        server.runCommand("fill 0 " + (int) (FLAT_FEET + 1) + " 0 0 " + (int) (FLAT_FEET + 2) + " 0 water");
        server.runCommand("setblock 0 " + (int) FLAT_FEET + " 0 glass");
        server.runOnServer(minecraft ->
        {
            var mob = spawn(minecraft, EntityTypes.ZOMBIE, 0.5, FLAT_FEET + 1, Z);
            expect(Changelings.graft(player(minecraft).level(), mob, OvergrowthCommands.stalk(Allele.INERT)), "no strain took it");
            HOST.set(mob);
        });
        context.waitTicks(700);
        server.runOnServer(minecraft -> 
        {
            expect(HOST.get().isUnderWater(), "the zombie's head wasn't under water");
            expect(HOST.get().isAlive() && !((Zombie) HOST.get()).isUnderWaterConverting(), "a held zombie drowned");
        });
        gone(server);
        server.runCommand("fill -1 " + (int) FLAT_FEET + " -1 1 " + (int) (FLAT_FEET + 3) + " 1 air");
    }

    private static Mood mood()
    {
        var graft = HOST.get().getAttached(ChangelingGraft.GRAFT);
        return graft == null ? null : graft.mood();
    }

    private static void prey(ClientGameTestContext context, TestServerContext server, double x, double z)
    {
        server.runCommand("gamemode survival @a");
        server.runCommand("effect clear @a");
        tp(server, x, FLAT_FEET, z);
        server.runOnServer(GameTestKit::heal);
        context.waitTicks(2);
    }

    private static void host(TestServerContext server, EntityType<? extends Mob> type, double x, Allele temper)
    {
        server.runOnServer(minecraft ->
        {
            var mob = spawn(minecraft, type, x, FLAT_FEET, Z);
            expect(Changelings.graft(player(minecraft).level(), mob, OvergrowthCommands.stalk(temper)), "no strain took it");
            HOST.set(mob);
        });
    }

    private static void job(Villager villager, MinecraftServer minecraft)
    {
        var jobs = minecraft.registryAccess().lookupOrThrow(Registries.VILLAGER_PROFESSION);
        villager.setVillagerData(villager.getVillagerData().withProfession(jobs.getOrThrow(VillagerProfession.FARMER)).withLevel(2));
        villager.setVillagerXp(20);
    }

    private static void blow(MinecraftServer minecraft, float harm)
    {
        var player = player(minecraft);
        HOST.get().damageCooldownTime = 0;
        HOST.get().hurtServer(player.level(), player.damageSources().playerAttack(player), harm);
    }

    private static void use(MinecraftServer minecraft, Item item)
    {
        use(minecraft, new ItemStack(item));
    }

    private static void use(MinecraftServer minecraft, ItemStack stack)
    {
        ServerPlayer player = player(minecraft);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.interactOn(HOST.get(), InteractionHand.MAIN_HAND, HOST.get().position());
    }

    private static void gone(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            // Listed first, as discarding one changes what is being gone through
            var left = new ArrayList<Entity>();
            player(minecraft).level().getAllEntities().forEach(left::add);
            left.stream().filter(entity -> !(entity instanceof Player)).forEach(Entity::discard);
        });
    }
}
