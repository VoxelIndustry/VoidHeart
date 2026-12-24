package net.voxelindustry.voidheart.client.render.palatine;

import com.mojang.blaze3d.buffers.Std140Builder;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.palatine.keeper.PalatineKeeper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The dark the keepers of the palatine halls carry round them: the halls' lines of light go out near one and come back as it goes by, laid on the land by
 * the pass that draws the halls' breath ({@link BreathPass}).
 */
public final class KeeperShades
{
    /** How many are drawn at once, the nearest, as {@code palatine_breath.fsh} takes them. */
    static final int MOST = 8;
    static final int SIZE = 16 * (1 + MOST);
    /** How near the lines are out, how far off they are whole again, and how little of them is left. */
    private static final float OUT   = 12;
    private static final float WHOLE = 30;
    private static final float LEFT  = 0.06F;

    /** One, its place from the camera and how much of it is out of the stone. */
    record Shade(float x, float y, float z, float presence)
    {
    }

    private KeeperShades()
    {
    }

    static List<Shade> near(ClientLevel level, Vec3 camera, float reach, float partialTicks)
    {
        var shades = new ArrayList<Shade>();
        for (var entity : level.entitiesForRendering())
        {
            if (!(entity instanceof PalatineKeeper keeper) || keeper.isInvisible())
                continue;
            var at = keeper.heart(partialTicks).subtract(camera);
            float presence = keeper.presence(partialTicks);
            if (presence > 0 && at.length() < reach + WHOLE)
                shades.add(new Shade((float) at.x, (float) at.y, (float) at.z, presence));
        }
        shades.sort(Comparator.comparingDouble(shade -> shade.x * shade.x + shade.y * shade.y + shade.z * shade.z));
        return shades.size() > MOST ? shades.subList(0, MOST) : shades;
    }

    static void put(Std140Builder builder, List<Shade> shades)
    {
        builder.putVec4(OUT, WHOLE, LEFT, shades.size());
        for (int n = 0; n < MOST; n++)
        {
            if (n < shades.size())
                builder.putVec4(shades.get(n).x, shades.get(n).y, shades.get(n).z, shades.get(n).presence);
            else
                builder.putVec4(0, 0, 0, 0);
        }
    }
}
