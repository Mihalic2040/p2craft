package com.mihalic2040.p2craft.client.command;

import com.mihalic2040.p2craft.client.connection.P2CraftConnectScreen;
import com.mihalic2040.p2craft.client.nativebridge.P2CraftBridge;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class P2CraftCommand {

    private static final Logger log = LoggerFactory.getLogger(P2CraftCommand.class);

    private P2CraftCommand() {}

    public static void register(
            CommandDispatcher<FabricClientCommandSource> dispatcher,
            CommandBuildContext buildContext
    ) {
        dispatcher.register(
                ClientCommandManager.literal("p2craft")
                        .executes(ctx -> {
                            String info = P2CraftBridge.getInfo();
                            for (String line : info.split("\\R", -1)) {
                                ctx.getSource().sendFeedback(Component.literal(line));
                            }
                            return 1;
                        })
                        .then(ClientCommandManager.literal("connect")
                              .then(ClientCommandManager.argument(
                                        "address",
                                        StringArgumentType.word()
                              ).executes(ctx -> {
                                    String address = StringArgumentType.getString(
                                            ctx, "address"
                                    );

                                    Minecraft client = Minecraft.getInstance();

                                    client.tell(() -> {
                                        client.setScreen(new P2CraftConnectScreen(
                                                client.screen,
                                                address
                                        ));
                                    });


                                    return 1;
                                }))
                        )
        );
    }
}