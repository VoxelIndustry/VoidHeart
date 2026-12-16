package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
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

    static AmalgamationOrganTile organ(MinecraftServer minecraft)
    {
        if (minecraft.overworld().getBlockEntity(CONSOLE) instanceof AmalgamationOrganTile organ)
            return organ;
        throw new AssertionError("Expected an organ at " + CONSOLE);
    }
}
