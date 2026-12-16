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
