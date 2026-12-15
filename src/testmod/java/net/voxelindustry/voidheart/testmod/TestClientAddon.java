package net.voxelindustry.voidheart.testmod;

import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.api.VoidHeartClientAddon;
import net.voxelindustry.voidheart.api.VoidHeartClientRegistrar;
import net.voxelindustry.voidheart.api.abomination.BodyRegion;

/**
 * The test addon's client side: the Barnacle Crust's look, plates of crust down the body's back and a lump over its brow, and the Coral form's trims,
 * branches of coral rising from the back.
 */
public class TestClientAddon implements VoidHeartClientAddon
{
    /** The id the client registrar named, once VoidHeart has called this addon. */
    public static volatile String registeredAs;

    @Override
    public void registerClient(VoidHeartClientRegistrar registrar)
    {
        registeredAs = registrar.addonId();
        registrar.abominationBody(Identifier.fromNamespaceAndPath(TestAddon.MOD_ID, "barnacle_crust"), (frame, random, body) ->
        {
            int plates = Math.max(2, Math.round(frame.length() / 5));
            for (int i = 0; i < plates; i++)
            {
                float z = -frame.length() / 2 + 1 + i * (frame.length() - 2) / plates;
                if (frame.saddled() && z + 3 > frame.seatFront() && z < frame.seatBack())
                    continue;
                float w = 2 + random.nextInt(2);
                body.onTorso("plate_" + i, BodyRegion.CARAPACE, -w / 2 + random.nextInt(3) - 1, -frame.height() / 2 - 1.5F, z, w, 1.5F, 2.5F);
            }
            body.onHead("brow", BodyRegion.CARAPACE, -1.5F, frame.headTop() - 1, frame.headFront() + 0.5F, 3, 1, 2);
        });
        registrar.abominationForm(Identifier.fromNamespaceAndPath(TestAddon.MOD_ID, "coral"), (frame, random, body) ->
        {
            int branches = 2 + random.nextInt(2);
            for (int i = 0; i < branches; i++)
            {
                float z = -frame.length() / 2 + 1.5F + i * (frame.length() - 3) / branches;
                if (frame.saddled() && z + 2 > frame.seatFront() && z < frame.seatBack())
                    continue;
                float x = random.nextInt(3) - 2;
                float tall = 2 + random.nextInt(3);
                body.onTorso("branch_" + i, BodyRegion.TRIM, x, -frame.height() / 2 - tall, z, 1.5F, tall, 1.5F);
                body.onTorso("twig_" + i, BodyRegion.TRIM, x + 1.5F, -frame.height() / 2 - tall + 0.5F, z + 0.25F, 1, 1, 1);
            }
        });
    }
}
