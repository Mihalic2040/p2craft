package com.mihalic2040.p2craft.client.sign;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;

import java.util.regex.Pattern;

public class SignLinkHandler {

    private static final String COMMAND_PREFIX = "/p2craft connect ";

    private static final Pattern P2P_ADDRESS =
            Pattern.compile("[A-Za-z0-9]{1,128}\\.p2p");

    private SignLinkHandler() {
    }

    public static void register() {
        UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {

            if (!level.isClientSide) {
                return InteractionResult.PASS;
            }

            if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) {
                return InteractionResult.PASS;
            }

            Minecraft client = Minecraft.getInstance();

            if (client.player == null || client.player != player) {
                return InteractionResult.PASS;
            }

            if (!(level.getBlockEntity(hitResult.getBlockPos())
                    instanceof SignBlockEntity sign)) {
                return InteractionResult.PASS;
            }

            if (!sign.isWaxed()) {
                return InteractionResult.PASS;
            }

            boolean front = sign.isFacingFrontText(player);
            SignText signText = sign.getText(front);

            for (int i = 0; i < SignText.LINES; i++) {
                Component line = signText.getMessage(i, false);

                ClickEvent clickEvent = line.getStyle().getClickEvent();

                if (clickEvent == null) {
                    continue;
                }

                if (clickEvent.getAction()
                        != ClickEvent.Action.SUGGEST_COMMAND) {
                    continue;
                }

                String address = parseAddress(clickEvent.getValue());

                if (address == null) {
                    continue;
                }

                String command = COMMAND_PREFIX + address;

                //client.setScreen(new ChatScreen(command));

                client.player.connection.sendCommand(command.substring(1));

                return InteractionResult.FAIL;
            }

            // Not a P2Craft link. Let Minecraft handle the interaction.
            return InteractionResult.PASS;
        });
    }

    private static String parseAddress(String value) {
        if (value == null || !value.startsWith(COMMAND_PREFIX)) {
            return null;
        }

        String address = value.substring(COMMAND_PREFIX.length());

        if (!P2P_ADDRESS.matcher(address).matches()) {
            return null;
        }

        return address;
    }
}
