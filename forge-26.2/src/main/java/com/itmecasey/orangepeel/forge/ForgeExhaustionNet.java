package com.itmecasey.orangepeel.forge;

import com.itmecasey.orangepeel.ExhaustionSync;
import com.itmecasey.orangepeel.OrangePeel;
import com.itmecasey.orangepeel.ServerExhaustion;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.SimpleChannel;

/**
 * Sends a player's exhaustion from the server to that player's client, for the hunger bar's exhaustion underlay. The
 * channel is optional on both sides: a client without OrangePeel joins a server that has it (and the other way round),
 * and the client then simply has no exhaustion to draw.
 */
final class ForgeExhaustionNet {
    private static SimpleChannel channel;

    private ForgeExhaustionNet() {
    }

    /** The message: one float. */
    private record Message(float exhaustion) {
    }

    /** Forge wants channels made while mods load, so the mod constructor calls this. */
    static void install() {
        channel = ChannelBuilder.named(Identifier.fromNamespaceAndPath(OrangePeel.MODID, "exhaustion"))
                .networkProtocolVersion(1)
                .optional()
                .simpleChannel()
                .play()
                .clientbound()
                .add(Message.class,
                        StreamCodec.of((buf, message) -> buf.writeFloat(message.exhaustion()), buf -> new Message(buf.readFloat())),
                        (message, context) -> {
                            ExhaustionSync.set(message.exhaustion());
                            context.setPacketHandled(true);
                        })
                .build();
        TickEvent.PlayerTickEvent.Post.BUS.addListener((TickEvent.PlayerTickEvent.Post e) -> {
            if (e.player() instanceof ServerPlayer player) {
                ServerExhaustion.onPlayerTick(player.getUUID(), player.getFoodData(),
                        value -> channel.send(new Message(value), PacketDistributor.PLAYER.with(player)));
            }
        });
        PlayerEvent.PlayerLoggedOutEvent.BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) ->
                ServerExhaustion.onPlayerLeft(e.getEntity().getUUID()));
    }
}
