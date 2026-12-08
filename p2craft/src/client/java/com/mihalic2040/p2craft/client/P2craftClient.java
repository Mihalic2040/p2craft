package com.mihalic2040.p2craft.client;

import com.mihalic2040.p2craft.client.command.P2CraftCommand;
import com.mihalic2040.p2craft.client.connection.P2CraftConnectionManager;
import com.mihalic2040.p2craft.client.nativebridge.P2CraftBridge;
import com.mihalic2040.p2craft.client.sign.SignLinkHandler;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class P2craftClient implements ClientModInitializer {

	private static final Logger LOGGER =
			LoggerFactory.getLogger("P2Craft");

	@Override
	public void onInitializeClient() {

		LOGGER.info("Starting P2Craft node...");

		int result = P2CraftBridge.connect();

		if (result != 0) {
			LOGGER.error(
					"Failed to start P2Craft node. Status: {}",
					P2CraftBridge.getStatus()
			);
			return;
		}

		ClientCommandRegistrationCallback.EVENT.register(P2CraftCommand::register);

		ClientPlayConnectionEvents.JOIN.register(
				(handler, sender, client) -> P2CraftConnectionManager.onJoin(client));

		ClientPlayConnectionEvents.DISCONNECT.register(
				(handler, client) -> P2CraftConnectionManager.onLeave());

		SignLinkHandler.register();

		LOGGER.info("P2Craft node started successfully.");
	}
}