
package com.mihalic2040.p2craft.client.connection;

import com.mihalic2040.p2craft.client.nativebridge.P2CraftBridge;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.TransferState;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class P2CraftConnectionManager {

    private static final Logger LOGGER =
            LoggerFactory.getLogger("P2Craft");

    private static volatile String pendingPeerId;
    private static volatile String pendingEndpoint;

    // We dont want to block the game, kurwa...
    private static final ExecutorService NATIVE = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "P2Craft-native");
        t.setDaemon(true);
        return t;
    });

    private P2CraftConnectionManager() {}

    public static void connect(
            String peerId,
            Screen parent,
            Minecraft minecraft,
            ServerData serverData,
            boolean quickPlay,
            TransferState transferState
    ) {

        LOGGER.info("Connecting to P2Craft peer: {}", peerId);

        CompletableFuture
                .supplyAsync(() -> P2CraftBridge.createTunnel(peerId))
                .thenAccept(localEndpoint -> {

                    LOGGER.info(
                            "P2P connection established: {} -> {}",
                            peerId,
                            localEndpoint
                    );

                    pendingPeerId = peerId;
                    pendingEndpoint = (String) localEndpoint;

                    ServerAddress localAddress =
                            ServerAddress.parseString((String) localEndpoint);

                    minecraft.execute(() -> {
                        ConnectScreen.startConnecting(
                                parent,
                                minecraft,
                                localAddress,
                                serverData,
                                quickPlay,
                                transferState
                        );

                    });

                })
                .exceptionally(error -> {

                    LOGGER.error(
                            "Failed to connect to P2Craft peer: {}",
                            peerId,
                            error
                    );

                    minecraft.execute(() -> minecraft.setScreen(parent));

                    return null;
                });
    }

    public static void onJoin(Minecraft client) {
        ServerData server = client.getCurrentServer();
        if (server == null) {
            return; // singleplayer
        }

        String peerId = P2CraftAddress.getPeerId(ServerAddress.parseString(server.ip).getHost());
        String endpoint = pendingEndpoint;

        // Only react to a join that we started through connect().
        if (peerId == null || endpoint == null || !peerId.equals(pendingPeerId)) {
            return;
        }

        NATIVE.execute(() -> {
            try {
                int result = P2CraftBridge.protect(endpoint);
                if (result == 0) {
                    LOGGER.info("Protected tunnel {} -> {}", peerId, endpoint);
                } else {
                    LOGGER.warn("protect({}) failed with code {}", endpoint, result);
                }
            } catch (Throwable t) {
                LOGGER.error("protect failed", t);
            }
        });
    }

    public static void onLeave() {
        pendingPeerId = null;
        pendingEndpoint = null;

        NATIVE.execute(() -> {
            try {
                P2CraftBridge.unprotect(); // does nothing if nothing is protected
            } catch (Throwable t) {
                LOGGER.error("unprotect failed", t);
            }
        });
    }
}
