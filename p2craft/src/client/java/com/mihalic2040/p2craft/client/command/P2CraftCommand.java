package com.mihalic2040.p2craft.client.command;

import com.mihalic2040.p2craft.client.nativebridge.P2CraftBridge;
import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.network.chat.Component;

public final class P2CraftCommand {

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
        );
    }
}