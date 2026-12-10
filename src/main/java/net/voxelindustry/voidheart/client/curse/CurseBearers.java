package net.voxelindustry.voidheart.client.curse;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.voxelindustry.voidheart.common.curse.CursePayloads;

/**
 * Hands each player seen bearing a curse others see to whatever draws that curse on them.
 */
public final class CurseBearers
{
    private CurseBearers()
    {
    }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(CursePayloads.Bear.TYPE, (payload, context) ->
        {
            switch (payload.kind())
            {
                case TITHE -> TitheBearers.begin(payload.entityId(), payload.seed(), payload.age());
                case STIGMA -> StigmaPresences.begin(payload.entityId(), payload.seed(), payload.age());
                default ->
                {
                }
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(CursePayloads.Unbear.TYPE, (payload, context) ->
        {
            TitheBearers.end(payload.entityId());
            StigmaPresences.end(payload.entityId());
        });
    }
}
