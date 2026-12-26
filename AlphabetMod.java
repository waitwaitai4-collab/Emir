package ru.alphabet;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.Channel;
import net.minecraftforge.network.ChannelBuilder;

@Mod("alphabetblocks")
public class AlphabetMod {
    public static final Channel<CustomPacketPayload> CHANNEL = ChannelBuilder
            .named(Identifier.fromNamespaceAndPath("alphabetblocks", "main"))
            .networkProtocolVersion(1)
            .payloadChannel()
            .play()
            .serverbound()
            .addMain(StartPayload.TYPE, StartPayload.CODEC, (payload, context) -> {
                ServerPlayer player = context.getSender();
                if (payload.rounds() == 0) Game.stop();
                else if (player != null) Game.start(player, payload);
            })
            .build();

    public AlphabetMod(FMLJavaModLoadingContext context) {
        TickEvent.ServerTickEvent.Post.BUS.addListener(event -> Game.tick());
        PlayerEvent.PlayerLoggedOutEvent.BUS.addListener(event -> {
            if (event.getEntity() instanceof ServerPlayer player) Game.leave(player);
        });
        ServerStoppingEvent.BUS.addListener(event -> Game.stop());
        if (FMLEnvironment.dist == Dist.CLIENT) AlphabetClient.init();
    }
}
