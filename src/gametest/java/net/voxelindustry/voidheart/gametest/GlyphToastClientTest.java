package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.screen.GlyphToast;
import net.voxelindustry.voidheart.client.screen.ResearchToast;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.KnowledgeState;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GlyphCarving;
import net.voxelindustry.voidheart.common.content.rune.GlyphReading;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Glyphs come with a toast: those a finished research teaches once the research's own toast leaves, and those read from a carving. Nothing comes for glyphs
 * already known.
 */
public class GlyphToastClientTest implements FabricClientGameTest
{
    private static final int      GROUND = -61;
    private static final BlockPos WALL   = new BlockPos(0, GROUND + 1, 3);

    private static final Identifier ARMS       = Identifier.fromNamespaceAndPath("voidheart", "inscribed_arms");
    private static final Identifier LEY_SENSE  = Identifier.fromNamespaceAndPath("voidheart", "ley_sense");
    private static final Identifier TRIA_PRIMA = Identifier.fromNamespaceAndPath("voidheart", "tria_prima");

    private static final double SHORT_NOTIFICATIONS = 0.5;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        boolean hidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        double notifications = context.computeOnClient(minecraft -> minecraft.options.notificationDisplayTime().get());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            context.waitTicks(20);
            context.runOnClient(minecraft ->
            {
                minecraft.options.setCameraType(CameraType.FIRST_PERSON);
                minecraft.gui.toastManager().clear();
            });
            hideGui(context, false);
            aimFrom(context, server, 0.5, GROUND + 1, 0.5, 0.5, GROUND + 1.5, 10, 3);

            // At half the notification time, a research teaching many glyphs still shows each before its toast goes
            context.runOnClient(minecraft -> minecraft.options.notificationDisplayTime().set(SHORT_NOTIFICATIONS));
            server.runOnServer(minecraft ->
            {
                var data = Knowledge.of(minecraft, player(minecraft).getUUID());
                data.grant(LEY_SENSE);
                data.grant(TRIA_PRIMA);
            });
            finishSoon(server, GlyphReading.LEY_GLYPHS);
            var script = researchGlyphs(context);
            if (script.glyphs().size() != 7)
                throw new AssertionError("The ley script should teach seven glyphs, not " + script.glyphs());
            context.waitFor(client -> client.gui.toastManager().getToast(GlyphToast.class, Toast.NO_TOKEN) == null, 400);
            if (script.reached() != script.glyphs().size() - 1)
                throw new AssertionError("At half the notification time the toast should reach its last glyph, not stop at " + script.reached());
            context.runOnClient(minecraft -> minecraft.options.notificationDisplayTime().set(1.0));

            // A finished research brings its own toast, then one for the glyphs it teaches
            finishSoon(server, ARMS);
            var arms = researchGlyphs(context);
            if (!arms.glyphs().equals(List.of(Glyph.STRIKE, Glyph.WOUND)))
                throw new AssertionError("The toast for the research should show Strike and Wound, not " + arms.glyphs());
            context.waitTicks(10);
            context.takeScreenshot("glyph-toast-research-first");
            context.waitTicks(40);
            context.takeScreenshot("glyph-toast-research-second");
            context.waitFor(client -> client.gui.toastManager().getToast(GlyphToast.class, Toast.NO_TOKEN) == null, 400);

            // Reading a carving brings one toast for what it taught
            server.runOnServer(minecraft -> player(minecraft).level().setBlockAndUpdate(WALL, VoidHeartBlocks.VOIDSTONE_GLYPHS.defaultBlockState()));
            read(server);
            context.waitFor(client -> client.gui.toastManager().getToast(GlyphToast.class, Toast.NO_TOKEN) != null, 100);
            expectGlyphs(context, GlyphCarving.MONOLITH.glyphs(), "the carving");
            context.waitTicks(10);
            context.takeScreenshot("glyph-toast-carving");
            context.waitFor(client -> client.gui.toastManager().getToast(GlyphToast.class, Toast.NO_TOKEN) == null, 400);

            // Read again, it teaches nothing and nothing comes
            read(server);
            context.waitTicks(20);
            if (context.computeOnClient(client -> client.gui.toastManager().getToast(GlyphToast.class, Toast.NO_TOKEN) != null))
                throw new AssertionError("A carving whose glyphs are known should bring no toast");
        }
        finally
        {
            context.runOnClient(minecraft ->
            {
                minecraft.options.setCameraType(camera);
                minecraft.options.notificationDisplayTime().set(notifications);
            });
            hideGui(context, hidden);
        }
    }

    private static void read(TestServerContext server)
    {
        server.runOnServer(minecraft -> GlyphReading.read(player(minecraft), GlyphCarving.MONOLITH,
                new BlockHitResult(Vec3.atCenterOf(WALL).add(0, 0, -0.5), Direction.NORTH, WALL, false)));
    }

    /**
     * Waits through a finished research's toast for the glyph toast that follows it, which may only come once the research's is leaving.
     */
    private static GlyphToast researchGlyphs(ClientGameTestContext context)
    {
        context.waitFor(client -> client.gui.toastManager().getToast(ResearchToast.class, Toast.NO_TOKEN) != null, 200);
        for (int tick = 0; ; tick++)
        {
            if (tick > 600)
                throw new AssertionError("A glyph toast should follow the research's");
            var glyphs = context.computeOnClient(client -> client.gui.toastManager().<GlyphToast>getToast(GlyphToast.class, Toast.NO_TOKEN));
            if (glyphs != null)
            {
                var research = context.computeOnClient(client -> client.gui.toastManager().<ResearchToast>getToast(ResearchToast.class, Toast.NO_TOKEN));
                if (research != null && research.getWantedVisibility() == Toast.Visibility.SHOW)
                    throw new AssertionError("The glyph toast should wait for the research's to leave");
                return glyphs;
            }
            context.waitTicks(1);
        }
    }

    private static void expectGlyphs(ClientGameTestContext context, List<Glyph> expected, String from)
    {
        var shown = context.computeOnClient(client -> client.gui.toastManager().getToast(GlyphToast.class, Toast.NO_TOKEN).glyphs());
        if (!shown.equals(expected))
            throw new AssertionError("The toast for " + from + " should show " + expected + ", not " + shown);
    }

    private static void finishSoon(TestServerContext server, Identifier id)
    {
        server.runOnServer(minecraft ->
        {
            var data = Knowledge.of(minecraft, player(minecraft).getUUID());
            var research = Knowledge.tree(minecraft.registryAccess()).get(id);
            data.addKnowledge(10_000);
            data.getRevealed().add(id);
            data.getProgress().put(id, data.knowledgeCostOf(id, research) - 0.2);
            if (data.getActive().filter(id::equals).isEmpty())
                data.toggleActive(id);
        });
        if (server.computeOnServer(minecraft -> KnowledgeState.get(minecraft).of(player(minecraft).getUUID()).getCompleted().contains(id)))
            throw new AssertionError("The research should not be finished before it runs");
    }
}
