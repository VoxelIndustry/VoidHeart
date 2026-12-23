package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.minecraft.world.entity.LivingEntity;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.MakingRules;
import net.voxelindustry.voidheart.common.content.abomination.jar.GlassJarItem;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganTile;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.api.glebe.TemperContact;
import net.voxelindustry.voidheart.testmod.TestAddon;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.content.glebe.WildStock;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A scion laid at the organ is a graft's reagent: a flesh frame refuses a strain that doesn't suit meat, an earth frame takes it and the body made keeps
 * the strain, and a body formed with a graft shows its strain to the client.
 */
public class AbominationGraftClientTest implements FabricClientGameTest
{
    private static final BlockPos CONSOLE = new BlockPos(0, FLAT_FEET, -3);
    /** A strain an earth body takes but a flesh body refuses: a carpet fed on light. */
    private static final Genome STRAIN = Genome.pure(Allele.CARPET, Allele.RUNNER, Allele.LIGHT, Allele.FRUIT, Allele.SNARING, Allele.YIELDS, Allele.FIXED);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode creative @a");
            server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 180 0");
            context.waitTicks(10);
            server.runOnServer(minecraft ->
            {
                var knowledge = knowledge(minecraft);
                for (var research : List.of("maker_of_life", "living_sod"))
                    knowledge.grant(id(research));
            });
            server.runCommand("execute as @a at @a run voidheart abomination organ 2");
            context.waitTicks(2);

            making(context, server);
            sent(context, server);
            tempers(context, server);
            yields(context, server);
            looks(context, server);
            sowing(context, server);
            jade(context, server);
            scionLine(context);
            pocketReserve(context, server);
        }
    }

    /** The flesh frame refuses the light-fed carpet; the earth frame takes it, plays, and its jar holds a body growing that very strain. */
    private static void making(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var organ = organ(minecraft);
            organ.setItem(AmalgamationOrganTile.FRAME, new ItemStack(AbominationContent.frameItem(FrameSize.SMALL, FrameForm.FLESH)));
            organ.setItem(AmalgamationOrganTile.REAGENT, ScionItem.of(STRAIN));
            organ.setItem(AmalgamationOrganTile.JAR, new ItemStack(AbominationContent.GLASS_JAR));
            organ.survey();
            int unfit = 1 << MakingRules.Refusal.UNFIT_GRAFT.ordinal();
            expect((organ.refusalsFor(player) & unfit) != 0, "Expected a flesh frame to refuse the light-fed carpet, refusals " + organ.refusalsFor(player));

            organ.setItem(AmalgamationOrganTile.FRAME, new ItemStack(AbominationContent.frameItem(FrameSize.SMALL, FrameForm.EARTH)));
            expect(organ.refusalsFor(player) == 0, "Expected an earth frame to take the graft, refusals " + organ.refusalsFor(player));
            expect(STRAIN.equals(organ.laidDesign().graft()), "Expected the laid design to grow the scion's strain, got " + organ.laidDesign().graft());

            organ.press(player, AmalgamationOrganTile.BUTTON_PLAY);
            expect(organ.isPlaying(), "Expected the grafted making to play");
            organ.receive(EssenceRegistry.STILLNESS, 100_000);
            organ.receive(EssenceRegistry.SUFFERING, 100_000);
        });
        server.runCommand("execute as @a at @a run voidheart abomination finish");
        waitFor(context, server, 1600, "Expected the grafted making to fill its jar",
                minecraft -> GlassJarItem.jarred(organ(minecraft).getItem(AmalgamationOrganTile.JAR)) != null);
        server.runOnServer(minecraft ->
        {
            var jarred = GlassJarItem.jarred(organ(minecraft).getItem(AmalgamationOrganTile.JAR));
            expect(jarred.design().has(AbominationPart.GRAFT) && STRAIN.equals(jarred.design().graft()),
                    "Expected the jarred body to grow the scion's strain, got " + jarred.design());
            organ(minecraft).setItem(AmalgamationOrganTile.JAR, ItemStack.EMPTY);
        });
        server.runCommand("execute as @a run voidheart abomination release small");
        context.waitTicks(5);
    }

    /** A body formed with a graft sends its strain's shown genes to the client. */
    private static void sent(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.OFF_HAND, ScionItem.of(STRAIN)));
        server.runCommand("execute as @a at @a run voidheart abomination spawn medium earth graft");
        waitForClient(context, 60, "Expected the client to see the body's graft", minecraft ->
                minecraft.level.getEntitiesOfClass(Abomination.class, minecraft.player.getBoundingBox().inflate(8)).stream()
                        .anyMatch(body -> STRAIN.equals(body.design().graft())));
        server.runCommand("execute as @a run voidheart abomination release medium");
    }

    /**
     * The feed decides when the graft works: a water-fed one only in water. Snaring slows what it strikes, Thorned pricks what stands against it,
     * Nourishing mends its maker, and Hungry eats loot no one threw while leaving a player's thrown things be.
     */
    private static void tempers(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode survival @a");
        server.runCommand("fill -6 " + (FLAT_FEET) + " 2 6 " + (FLAT_FEET + 3) + " 10 air");

        // Water-fed: dry it waits, in water its blows snare
        var watered = grafted(context, server, strain(Allele.WATER, Allele.SNARING));
        context.waitTicks(30);
        expect(!server.computeOnServer(minecraft -> body(minecraft, watered).graftFed()), "Expected a water-fed graft unfed on dry ground");
        server.runOnServer(minecraft ->
        {
            var at = body(minecraft, watered).blockPosition();
            minecraft.overworld().setBlockAndUpdate(at, net.minecraft.world.level.block.Blocks.WATER.defaultBlockState());
        });
        waitFor(context, server, 60, "Expected a water-fed graft fed standing in water", minecraft -> body(minecraft, watered).graftFed());
        server.runOnServer(minecraft ->
        {
            var creature = body(minecraft, watered);
            var zombie = spawn(minecraft, net.minecraft.world.entity.EntityTypes.ZOMBIE, creature.getX() + 1, creature.getY(), creature.getZ());
            zombie.setNoAi(true);
            creature.doHurtTarget(minecraft.overworld(), zombie);
            var slow = zombie.getEffect(net.minecraft.world.effect.MobEffects.SLOWNESS);
            expect(slow != null && slow.getAmplifier() == 1, "Expected a snaring blow to slow the zombie, has " + slow);
            zombie.discard();
            minecraft.overworld().setBlockAndUpdate(creature.blockPosition(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        });
        release(context, server);

        // Thorned, fed by the noon light: a zombie pressed against it is pricked
        var thorned = grafted(context, server, strain(Allele.LIGHT, Allele.THORNED));
        java.util.UUID pricked = server.computeOnServer(minecraft ->
        {
            var creature = body(minecraft, thorned);
            var zombie = spawn(minecraft, net.minecraft.world.entity.EntityTypes.ZOMBIE, creature.getX(), creature.getY(), creature.getZ());
            zombie.setNoAi(true);
            return zombie.getUUID();
        });
        waitFor(context, server, 80, "Expected the thorned graft to prick the zombie against it", minecraft ->
        {
            var zombie = (LivingEntity) minecraft.overworld().getEntity(pricked);
            return zombie != null && zombie.getHealth() < zombie.getMaxHealth();
        });
        server.runOnServer(minecraft -> minecraft.overworld().getEntity(pricked).discard());
        release(context, server);

        // Nourishing, fed by light: its hurt maker is given regeneration
        grafted(context, server, strain(Allele.LIGHT, Allele.NOURISHING));
        server.runOnServer(minecraft -> player(minecraft).setHealth(10));
        waitFor(context, server, AbominationBalance.GRAFT_NOURISH_TICKS + 40, "Expected the nourishing graft to mend its maker",
                minecraft -> player(minecraft).hasEffect(net.minecraft.world.effect.MobEffects.REGENERATION));
        release(context, server);

        // Hungry, fed by light: loot lying near is eaten, a player's thrown stack isn't
        var hungry = grafted(context, server, strain(Allele.LIGHT, Allele.HUNGRY));
        var drops = server.computeOnServer(minecraft ->
        {
            var creature = body(minecraft, hungry);
            var level = minecraft.overworld();
            var loot = new net.minecraft.world.entity.item.ItemEntity(level, creature.getX() + 1, creature.getY(), creature.getZ(),
                    new ItemStack(net.minecraft.world.item.Items.ROTTEN_FLESH));
            var thrown = new net.minecraft.world.entity.item.ItemEntity(level, creature.getX() - 1, creature.getY(), creature.getZ(),
                    new ItemStack(net.minecraft.world.item.Items.DIAMOND));
            thrown.setThrower(player(minecraft));
            loot.setPickUpDelay(400);
            thrown.setPickUpDelay(400);
            level.addFreshEntity(loot);
            level.addFreshEntity(thrown);
            return new java.util.UUID[] { loot.getUUID(), thrown.getUUID() };
        });
        waitFor(context, server, 80, "Expected the hungry graft to eat the loot", minecraft -> minecraft.overworld().getEntity(drops[0]) == null);
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getEntity(drops[1]) != null), "Expected the hungry graft to leave a thrown stack");
        server.runCommand("kill @e[type=item]");
        release(context, server);
        server.runCommand("gamemode creative @a");
    }

    /**
     * Fruit ripens on its back and is taken by hand, sap with a bottle; a Spores graft puffs its snaring temper over what stands near when struck, a Shade
     * graft hides it from a zombie beyond a few blocks, and a guardian's Essence graft pours into a storage beside it.
     */
    private static void yields(ClientGameTestContext context, TestServerContext server)
    {
        // Fruit, taken by hand once ripe
        var fruited = grafted(context, server, Genome.pure(Allele.CARPET, Allele.RUNNER, Allele.LIGHT, Allele.FRUIT, Allele.INERT, Allele.YIELDS, Allele.FIXED));
        ripen(context, server, fruited);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.interactOn(body(minecraft, fruited), InteractionHand.MAIN_HAND, body(minecraft, fruited).position());
            expect(player.getInventory().contains(new ItemStack(net.voxelindustry.voidheart.common.content.glebe.GlebeContent.GLEBE_FRUIT)),
                    "Expected the ripe fruit taken by hand");
            expect(!body(minecraft, fruited).graftRipe(), "Expected the fruit gone once taken");
            player.getInventory().clearContent();
        });
        release(context, server);

        // Sap, filling a glass bottle
        var sapped = grafted(context, server, Genome.pure(Allele.CARPET, Allele.RUNNER, Allele.LIGHT, Allele.SAP, Allele.INERT, Allele.YIELDS, Allele.FIXED));
        ripen(context, server, sapped);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.GLASS_BOTTLE));
            player.interactOn(body(minecraft, sapped), InteractionHand.MAIN_HAND, body(minecraft, sapped).position());
            expect(player.getInventory().contains(new ItemStack(net.voxelindustry.voidheart.common.content.glebe.GlebeContent.GLEBE_SAP)),
                    "Expected the sap bottled");
            player.getInventory().clearContent();

            // A Void Armor's wearer holds only its racks, so the bottle comes from their pack
            player.getInventory().setItem(20, new ItemStack(net.minecraft.world.item.Items.GLASS_BOTTLE, 2));
            var frame = new ItemStack(net.voxelindustry.voidheart.common.content.armor.VoidArmorContent.VOID_ARMOR);
            frame.set(net.voxelindustry.voidheart.common.content.armor.VoidArmorContent.ARMOR_GRIDS,
                    net.voxelindustry.voidheart.common.content.armor.ArmorGrids.EMPTY.with(net.voxelindustry.voidheart.common.content.armor.ArmorGridKind.CORE,
                            new net.voxelindustry.voidheart.common.content.armor.ArmorGrids.Placement(
                                    net.voxelindustry.voidheart.common.content.armor.ArmorModule.BATTERY_CELL, 0, 0, 0)));
            net.voxelindustry.voidheart.common.content.armor.ArmorWear.stepIn(player, frame, player.position());
        });
        // In survival, so the bottle is used up
        server.runCommand("gamemode survival @a");
        ripen(context, server, sapped);
        // Clicks are refused while the frame closes, so wait until it is on
        waitFor(context, server, net.voxelindustry.voidheart.common.content.armor.ArmorBalance.STEP_IN_TICKS + 20, "Expected the frame closed round its wearer",
                minecraft ->
                {
                    var worn = net.voxelindustry.voidheart.common.content.armor.ArmorWear.worn(player(minecraft));
                    return worn != null && worn.phase() == net.voxelindustry.voidheart.common.content.armor.WornArmor.Phase.WORN;
                });
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.interactOn(body(minecraft, sapped), InteractionHand.MAIN_HAND, body(minecraft, sapped).position());
            expect(player.getInventory().contains(new ItemStack(net.voxelindustry.voidheart.common.content.glebe.GlebeContent.GLEBE_SAP)),
                    "Expected a wearer to bottle the sap from their pack");
            expect(player.getInventory().getItem(20).getCount() == 1, "Expected one bottle taken from the pack, left "
                    + player.getInventory().getItem(20).getCount());
            net.voxelindustry.voidheart.common.content.armor.ArmorWear.stepOut(player);
            player.level().getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(net.voxelindustry.voidheart.common.content.armor.ParkedArmor.class),
                    parked -> true).forEach(net.minecraft.world.entity.Entity::discard);
            player.getInventory().clearContent();
        });
        server.runCommand("gamemode creative @a");
        release(context, server);

        // Spores of a snaring strain, puffed when struck
        var spored = grafted(context, server, Genome.pure(Allele.CARPET, Allele.RUNNER, Allele.LIGHT, Allele.SPORES, Allele.SNARING, Allele.YIELDS, Allele.FIXED));
        waitFor(context, server, 60, "Expected the spores graft fed", minecraft -> body(minecraft, spored).graftFed());
        server.runOnServer(minecraft ->
        {
            var creature = body(minecraft, spored);
            var zombie = spawn(minecraft, net.minecraft.world.entity.EntityTypes.ZOMBIE, creature.getX() + 1.5, creature.getY(), creature.getZ());
            zombie.setNoAi(true);
            creature.hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().mobAttack(zombie), 1);
            expect(zombie.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS), "Expected the struck graft's spores to snare the zombie");
            zombie.discard();
        });
        release(context, server);

        // An addon's temper, brought by the body's own blow and by its spores
        var brackish = Allele.byName(TestAddon.MOD_ID + ":brackish");
        var brought = grafted(context, server, Genome.pure(Allele.CARPET, Allele.RUNNER, Allele.LIGHT, Allele.SPORES, brackish, Allele.YIELDS, Allele.FIXED));
        waitFor(context, server, 60, "Expected the brackish graft fed", minecraft -> body(minecraft, brought).graftFed());
        server.runOnServer(minecraft ->
        {
            var creature = body(minecraft, brought);
            expect(creature.design().graft().expressed(net.voxelindustry.voidheart.common.content.glebe.Locus.TEMPER) == brackish, "Expected the body to keep the addon's gene");
            TestAddon.BRACKISH_FROM.clear();
            var struck = spawn(minecraft, net.minecraft.world.entity.EntityTypes.ZOMBIE, creature.getX() + 1, creature.getY(), creature.getZ());
            struck.setNoAi(true);
            creature.doHurtTarget(minecraft.overworld(), struck);
            expect(struck.entityTags().contains(TestAddon.SOAKED) && TestAddon.BRACKISH_FROM.equals(java.util.Set.of(TemperContact.Source.GRAFT)),
                    "Expected the graft's blow to soak the zombie, came from " + TestAddon.BRACKISH_FROM);
            struck.discard();
            var near = spawn(minecraft, net.minecraft.world.entity.EntityTypes.ZOMBIE, creature.getX() + 1.5, creature.getY(), creature.getZ());
            near.setNoAi(true);
            creature.hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().mobAttack(near), 1);
            expect(near.entityTags().contains(TestAddon.SOAKED) && TestAddon.BRACKISH_FROM.contains(TemperContact.Source.SPORES),
                    "Expected the struck graft's spores to soak the zombie, came from " + TestAddon.BRACKISH_FROM);
            near.discard();
        });
        waitForClient(context, 40, "Expected the client to be told the addon's gene", minecraft -> java.util.stream.StreamSupport
                .stream(minecraft.level.entitiesForRendering().spliterator(), false)
                .anyMatch(entity -> entity instanceof net.voxelindustry.voidheart.common.content.abomination.Abomination body && body.design().graft() != null
                                    && body.design().graft().expressed(net.voxelindustry.voidheart.common.content.glebe.Locus.TEMPER) == brackish));
        release(context, server);

        // Shade: a zombie sees it only from a few blocks
        var shaded = grafted(context, server, Genome.pure(Allele.CARPET, Allele.RUNNER, Allele.LIGHT, Allele.SHADE, Allele.INERT, Allele.YIELDS, Allele.FIXED));
        waitFor(context, server, 60, "Expected the shade graft fed", minecraft -> body(minecraft, shaded).graftFed());
        server.runOnServer(minecraft ->
        {
            var creature = body(minecraft, shaded);
            var zombie = spawn(minecraft, net.minecraft.world.entity.EntityTypes.ZOMBIE, creature.getX() + 10, creature.getY(), creature.getZ());
            zombie.setNoAi(true);
            double seen = creature.getVisibilityPercent(minecraft.overworld(), zombie);
            expect(seen < 0.5, "Expected the shaded body seen only from a few blocks, visibility " + seen);
            zombie.discard();
        });
        release(context, server);

        // Essence: a guardian pours Fiery, its light feed's, into a relay beside it
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.OFF_HAND,
                ScionItem.of(Genome.pure(Allele.CARPET, Allele.RUNNER, Allele.LIGHT, Allele.ESSENCE, Allele.INERT, Allele.YIELDS, Allele.FIXED))));
        server.runCommand("execute as @a at @a run voidheart abomination spawn medium earth graft guardian");
        context.waitTicks(5);
        var essenced = server.computeOnServer(minecraft ->
        {
            var creature = minecraft.overworld().getEntitiesOfClass(Abomination.class, player(minecraft).getBoundingBox().inflate(6)).getFirst();
            creature.setNoAi(true);
            return creature.getUUID();
        });
        var storage = server.computeOnServer(minecraft -> body(minecraft, essenced).blockPosition().east());
        server.runCommand("setblock " + storage.getX() + " " + storage.getY() + " " + storage.getZ() + " voidheart:ravenous_storage");
        waitFor(context, server, AbominationBalance.GRAFT_ESSENCE_TICKS * 3, "Expected the essence graft to pour into the storage beside it", minecraft ->
        {
            var receiver = net.voxelindustry.voidheart.common.content.essence.EssenceReceivers.at(minecraft.overworld(), storage);
            return receiver != null && receiver.amountOf(net.voxelindustry.voidheart.common.content.essence.EssenceRegistry.FIERY) > 0;
        });
        server.runCommand("setblock " + storage.getX() + " " + storage.getY() + " " + storage.getZ() + " air");
        release(context, server);
    }

    /** Each habit's look, three sizes to a shot, held still at noon in the open: a carpet's mantle, a creeper's trails, a stalk's fronds, a canopy's
     * crown and a small body's tuft, and a root graft's veins under a flesh hide. */
    private static void looks(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode creative @a");
        hideGui(context, true);
        shot(context, server, "graft-carpet-creeper-stalk",
                new Genome[] { habit(Allele.CARPET, Allele.LIGHT), habit(Allele.CREEPER, Allele.LEY), habit(Allele.STALK, Allele.WATER) },
                new String[] { "earth", "earth", "earth" });
        shot(context, server, "graft-flesh-canopy-root",
                new Genome[] { Genome.pure(Allele.CREEPER, Allele.RUNNER, Allele.CARRION, Allele.NOTHING, Allele.THORNED, Allele.YIELDS, Allele.FIXED),
                        habit(Allele.CANOPY, Allele.DARK),
                        Genome.pure(Allele.ROOT, Allele.RUNNER, Allele.SEEP, Allele.GLOW, Allele.HUNGRY, Allele.YIELDS, Allele.FIXED) },
                new String[] { "flesh", "earth", "flesh" });
        hideGui(context, false);
    }

    private static Genome habit(Allele habit, Allele feed)
    {
        return Genome.pure(habit, Allele.RUNNER, feed, Allele.NOTHING, Allele.INERT, Allele.YIELDS, Allele.FIXED);
    }

    /** Forms a small, a medium and a large body in a row before the player, each grafted with its strain, and captures them. */
    private static void shot(ClientGameTestContext context, TestServerContext server, String name, Genome[] strains, String[] forms)
    {
        String[] sizes = { "small", "medium", "large" };
        double[] xs = { -3, 0.5, 5 };
        for (int i = 0; i < 3; i++)
        {
            var strain = strains[i];
            server.runCommand("tp @a " + xs[i] + " " + FLAT_FEET + " 12.5 180 0");
            server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.OFF_HAND, ScionItem.of(strain)));
            server.runCommand("execute as @a at @a run voidheart abomination spawn " + sizes[i] + " " + forms[i] + " graft");
            context.waitTicks(3);
            double x = xs[i];
            server.runOnServer(minecraft ->
            {
                for (var body : minecraft.overworld().getEntitiesOfClass(Abomination.class, player(minecraft).getBoundingBox().inflate(4), body -> !body.isNoAi()))
                {
                    body.setNoAi(true);
                    body.snapTo(x, FLAT_FEET, 8.5, 70, 0);
                }
            });
        }
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY));
        aimFrom(context, server, 0.5, FLAT_FEET + 2.5, 15.5, 0.5, FLAT_FEET + 0.8, 8.5, 30);
        context.takeScreenshot(name);
        aimFrom(context, server, 7.5, FLAT_FEET + 3.5, 3.5, 0.5, FLAT_FEET + 0.8, 8.5, 10);
        context.takeScreenshot(name + "-behind");
        aimFrom(context, server, 2.5, FLAT_FEET + 1.6, 11, 0.5, FLAT_FEET + 0.6, 8.5, 10);
        context.takeScreenshot(name + "-medium");
        aimFrom(context, server, 8, FLAT_FEET + 2.2, 12, 5, FLAT_FEET + 0.8, 8.5, 10);
        context.takeScreenshot(name + "-large");
        for (var size : sizes)
            server.runCommand("execute as @a run voidheart abomination release " + size);
        context.waitTicks(5);
    }

    /**
     * A labourer bound to a chime whose graft spreads by runner sows its light-fed carpet where it stands, a second cell joins the same planting, and
     * outside the chime's ring it sows nothing.
     */
    private static void sowing(ClientGameTestContext context, TestServerContext server)
    {
        var chime = new BlockPos(-10, FLAT_FEET, 14);
        server.runCommand("setblock " + chime.getX() + " " + chime.getY() + " " + chime.getZ() + " voidheart:wind_chime");
        server.runCommand("tp @a -10.5 " + FLAT_FEET + " 18.5 180 0");
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.OFF_HAND,
                ScionItem.of(Genome.pure(Allele.CARPET, Allele.RUNNER, Allele.LIGHT, Allele.NOTHING, Allele.INERT, Allele.YIELDS, Allele.FIXED))));
        server.runCommand("execute as @a at @a run voidheart abomination spawn medium earth graft labourer");
        context.waitTicks(5);
        var id = server.computeOnServer(minecraft ->
        {
            var body = minecraft.overworld().getEntitiesOfClass(Abomination.class, player(minecraft).getBoundingBox().inflate(6)).getFirst();
            body.setNoAi(true);
            body.bindChime((net.voxelindustry.voidheart.common.content.abomination.chime.WindChimeTile) minecraft.overworld().getBlockEntity(chime));
            body.snapTo(-6.5, FLAT_FEET, 14.5, 0, 0);
            return body.getUUID();
        });
        var first = new BlockPos(-7, FLAT_FEET, 14);
        waitFor(context, server, AbominationBalance.GRAFT_RUNNER_TICKS + 40, "Expected the runner labourer to sow where it stands", minecraft ->
                net.voxelindustry.voidheart.common.content.glebe.GlebeState.get(minecraft.overworld()).glebe().cell(first.asLong()) != null);
        server.runOnServer(minecraft -> body(minecraft, id).snapTo(-12.5, FLAT_FEET, 16.5, 0, 0));
        var second = new BlockPos(-13, FLAT_FEET, 16);
        waitFor(context, server, AbominationBalance.GRAFT_RUNNER_TICKS + 40, "Expected the labourer to sow again where it moved", minecraft ->
                net.voxelindustry.voidheart.common.content.glebe.GlebeState.get(minecraft.overworld()).glebe().cell(second.asLong()) != null);
        server.runOnServer(minecraft ->
        {
            var glebe = net.voxelindustry.voidheart.common.content.glebe.GlebeState.get(minecraft.overworld()).glebe();
            expect(glebe.cell(first.asLong()).planting() == glebe.cell(second.asLong()).planting(), "Expected both sowings one planting");
            body(minecraft, id).snapTo(-10.5 + AbominationBalance.RING + 4, FLAT_FEET, 14.5, 0, 0);
        });
        var outside = new BlockPos((int) Math.floor(-10.5 + AbominationBalance.RING + 4), FLAT_FEET, 14);
        context.waitTicks(AbominationBalance.GRAFT_RUNNER_TICKS + 40);
        expect(server.computeOnServer(minecraft ->
                        net.voxelindustry.voidheart.common.content.glebe.GlebeState.get(minecraft.overworld()).glebe().cell(outside.asLong()) == null),
                "Expected nothing sown outside the chime's ring");
        context.takeScreenshot("graft-sown");
        server.runCommand("execute as @a run voidheart abomination release medium");
    }

    /** Jade names the graft's habit, feed, temper and yield, and says when it waits unfed: here a water-fed strain on dry ground. */
    private static void jade(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("tp @a 20.5 " + FLAT_FEET + " 20.5 180 0");
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.OFF_HAND, ScionItem.of(strain(Allele.WATER, Allele.SNARING))));
        server.runCommand("execute as @a at @a run voidheart abomination spawn medium earth graft");
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var body = minecraft.overworld().getEntitiesOfClass(Abomination.class, player(minecraft).getBoundingBox().inflate(6)).getFirst();
            body.setNoAi(true);
            body.snapTo(20.5, FLAT_FEET, 16.5, 0, 0);
            player(minecraft).setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        });
        aimFrom(context, server, 20.5, FLAT_FEET, 19.5, 20.5, FLAT_FEET + 0.8, 16.5, 40);
        context.takeScreenshot("graft-jade");
        server.runCommand("execute as @a run voidheart abomination release medium");
    }

    /** A scion's tooltip says which frames take it as a graft. */
    private static void scionLine(ClientGameTestContext context)
    {
        var meaty = Genome.pure(Allele.ROOT, Allele.RUNNER, Allele.CARRION, Allele.NOTHING, Allele.HUNGRY, Allele.YIELDS, Allele.FIXED);
        context.runOnClient(minecraft ->
        {
            var earthOnly = String.join("|", ScionItem.of(STRAIN).getTooltipLines(net.minecraft.world.item.Item.TooltipContext.EMPTY, minecraft.player,
                    net.minecraft.world.item.TooltipFlag.NORMAL).stream().map(net.minecraft.network.chat.Component::getString).toList());
            var both = String.join("|", ScionItem.of(meaty).getTooltipLines(net.minecraft.world.item.Item.TooltipContext.EMPTY, minecraft.player,
                    net.minecraft.world.item.TooltipFlag.NORMAL).stream().map(net.minecraft.network.chat.Component::getString).toList());
            expect(earthOnly.contains("flesh refuses it"), "Expected the light-fed carpet's scion to say flesh refuses it: " + earthOnly);
            expect(both.contains("an earth or a flesh body takes it"), "Expected the meaty scion to say flesh takes it: " + both);
        });
    }

    /** In a pocket, a Void-fed graft waits while its reserve holds no Void, and is fed once Void is poured in, the reserve paying for it. */
    private static void pocketReserve(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode creative @a");
        server.runCommand("voidheart pocket create @a");
        context.waitTicks(10);
        var heart = server.computeOnServer(minecraft -> net.voxelindustry.voidheart.common.world.VoidPocketState.getVoidPocketState(voidLevel(minecraft))
                .getHeartData(player(minecraft).getUUID()).pocketPos());
        server.runCommand("execute in voidheart:void run tp @a " + (heart.getX() + 0.5) + " " + (heart.getY() + 2) + " " + (heart.getZ() + 0.5));
        context.waitTicks(20);
        server.runOnServer(minecraft -> voidLevel(minecraft).setBlockAndUpdate(heart.offset(-3, 2, -3),
                net.voxelindustry.voidheart.common.setup.VoidHeartBlocks.RAVENOUS_STORAGE.defaultBlockState()));
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.OFF_HAND, ScionItem.of(strain(Allele.VOID, Allele.SNARING))));
        server.runCommand("execute as @a at @a run voidheart abomination spawn medium earth graft");
        context.waitTicks(5);
        var id = server.computeOnServer(minecraft ->
        {
            var body = voidLevel(minecraft).getEntitiesOfClass(Abomination.class, player(minecraft).getBoundingBox().inflate(6)).getFirst();
            body.setNoAi(true);
            return body.getUUID();
        });
        context.waitTicks(40);
        expect(!server.computeOnServer(minecraft -> ((Abomination) voidLevel(minecraft).getEntity(id)).graftFed()),
                "Expected a Void-fed graft unfed in a pocket whose reserve holds no Void");
        server.runCommand("execute as @a run voidheart hoard reserve voidheart:void 50");
        long poured = server.computeOnServer(AbominationGraftClientTest::reserveVoid);
        expect(poured > 0, "Expected the reserve to take the Void");
        waitFor(context, server, 60, "Expected the Void-fed graft fed on its pocket's reserve", minecraft -> ((Abomination) voidLevel(minecraft).getEntity(id)).graftFed());
        context.waitTicks(net.voxelindustry.voidheart.common.content.glebe.GlebeBalance.POCKET_VOID_TICKS + 40);
        long left = server.computeOnServer(AbominationGraftClientTest::reserveVoid);
        expect(left < poured, "Expected the reserve to pay for the graft's feed: " + poured + " before, " + left + " after");
        server.runCommand("execute as @a run voidheart abomination release medium");
    }

    private static net.minecraft.server.level.ServerLevel voidLevel(MinecraftServer minecraft)
    {
        return minecraft.getLevel(net.voxelindustry.voidheart.VoidHeart.VOID_WORLD_KEY);
    }

    private static long reserveVoid(MinecraftServer minecraft)
    {
        return net.voxelindustry.voidheart.common.content.hoard.PocketHoard.get(minecraft).of(player(minecraft).getUUID()).reserve()
                .amountOf(net.voxelindustry.voidheart.common.content.essence.EssenceRegistry.VOID);
    }

    /** Brings the graft to the edge of ripening and waits for it to ripen. */
    private static void ripen(ClientGameTestContext context, TestServerContext server, java.util.UUID id)
    {
        waitFor(context, server, 60, "Expected the graft fed", minecraft -> body(minecraft, id).graftFed());
        server.runOnServer(minecraft -> setIntField(body(minecraft, id), Abomination.class, "graftRipening", AbominationBalance.GRAFT_RIPEN_TICKS - 5));
        waitFor(context, server, 60, "Expected the graft ripe", minecraft -> body(minecraft, id).graftRipe());
    }

    private static Genome strain(Allele feed, Allele temper)
    {
        return Genome.pure(Allele.CARPET, Allele.RUNNER, feed, Allele.NOTHING, temper, Allele.YIELDS, Allele.FIXED);
    }

    /** Forms a Medium earth body grafted with the strain beside the player, standing still. */
    private static java.util.UUID grafted(ClientGameTestContext context, TestServerContext server, Genome strain)
    {
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.OFF_HAND, ScionItem.of(strain)));
        server.runCommand("execute as @a at @a run voidheart abomination spawn medium earth graft");
        context.waitTicks(5);
        return server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            var body = minecraft.overworld().getEntitiesOfClass(Abomination.class, player.getBoundingBox().inflate(6)).getFirst();
            body.setNoAi(true);
            return body.getUUID();
        });
    }

    private static Abomination body(MinecraftServer minecraft, java.util.UUID id)
    {
        return (Abomination) minecraft.overworld().getEntity(id);
    }

    private static void release(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart abomination release medium");
        context.waitTicks(5);
    }

    static AmalgamationOrganTile organ(MinecraftServer minecraft)
    {
        if (minecraft.overworld().getBlockEntity(CONSOLE) instanceof AmalgamationOrganTile organ)
            return organ;
        throw new AssertionError("Expected an organ at " + CONSOLE);
    }
}
