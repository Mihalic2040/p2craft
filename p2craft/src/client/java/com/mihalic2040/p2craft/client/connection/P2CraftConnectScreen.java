package com.mihalic2040.p2craft.client.connection;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.client.multiplayer.TransferState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.net.UnknownHostException;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public final class P2CraftConnectScreen extends Screen {

    private static final int BUTTON_WIDTH = 100;
    private static final int BUTTON_HEIGHT = 20;

    private final Screen parent;
    private final String address;

    private final ServerData serverData;
    private final ServerList temporaryServerList;

    /*
     * ServerSelectionList requires a JoinMultiplayerScreen
     * as its ping/status handler.
     *
     * We use it as a helper, not as the displayed screen.
     */
    private final JoinMultiplayerScreen pingOwner;

    private ServerSelectionList serverSelectionList;

    public P2CraftConnectScreen(
            Screen parent,
            String address
    ) {
        super(Component.literal("P2Craft"));

        this.parent = parent;
        this.address = address;

        Minecraft client = Minecraft.getInstance();

        // This becomes the first line in the vanilla server-list entry.
        this.serverData = new ServerData(
                "Connect to: " + address,
                address,
                ServerData.Type.OTHER
        );

        // Keep this list temporary. Do not modify the user's saved servers.
        this.temporaryServerList = new ServerList(client);
        this.temporaryServerList.add(this.serverData, false);

        // Supplies the ServerStatusPinger used by ServerSelectionList.
        this.pingOwner = new JoinMultiplayerScreen(parent);
    }


    @Override
    protected void init() {
        int centerX = this.width / 2;
        int rowWidth = Math.min(760, this.width - 40);
        int rowTop = this.height / 2 - 18;

        // Initialize the ping owner first.
        this.pingOwner.init(this.minecraft, this.width, this.height);

        // Single-entry vanilla server list.
        this.serverSelectionList = new ServerSelectionList(
                this.pingOwner,
                this.minecraft,
                rowWidth,
                this.height,
                rowTop,
                rowTop + 36
        ) {
            @Override
            public int getRowWidth() {
                return rowWidth - 20;
            }

            @Override
            protected int getScrollbarPosition() {
                return this.getRowRight() + 100;
            }

            // Hide scrollbar.
            @Override
            protected boolean scrollbarVisible() {
                return false;
            }

            // Remove horizontal separator lines.
            @Override
            protected void renderListSeparators(GuiGraphics graphics) {
            }

            // Remove list background.
            @Override
            protected void renderListBackground(GuiGraphics graphics) {
            }

            // Remove selection highlight.
            @Override
            protected void renderSelection(
                    GuiGraphics graphics,
                    int y,
                    int entryWidth,
                    int entryHeight,
                    int borderColor,
                    int fillColor
            ) {
            }

            // Prevent vanilla server joining via double-click.
            @Override
            public boolean mouseClicked(
                    double mouseX,
                    double mouseY,
                    int button
            ) {
                return false;
            }

            @Override
            public boolean keyPressed(
                    int keyCode,
                    int scanCode,
                    int modifiers
            ) {
                return false;
            }
        };

        // Center the widget horizontally.
        this.serverSelectionList.setX(
                (this.width - rowWidth) / 2
        );

        this.serverSelectionList.updateOnlineServers(
                this.temporaryServerList
        );

        this.addRenderableWidget(this.serverSelectionList);

        int buttonWidth = 90;
        int buttonGap = 6;
        int totalWidth = buttonWidth * 3 + buttonGap * 2;

        int startX = (this.width - totalWidth) / 2;
        int buttonY = this.height - 40;



        // Cancel
        this.addRenderableWidget(
                Button.builder(
                        Component.literal("Cancel"),
                        button -> this.minecraft.setScreen(this.parent)
                ).bounds(
                        startX,
                        buttonY,
                        buttonWidth,
                        BUTTON_HEIGHT
                ).build()
        );

        // Refresh
        this.addRenderableWidget(
                Button.builder(
                        Component.literal("Refresh"),
                        button -> this.refreshPing()
                ).bounds(
                        startX + buttonGap + buttonWidth,
                        buttonY,
                        buttonWidth,
                        BUTTON_HEIGHT
                ).build()
        );
        // Connect
        this.addRenderableWidget(
                Button.builder(
                        Component.literal("Connect"),
                        button -> this.connect()
                ).bounds(
                        startX + (buttonWidth + buttonGap) * 2,
                        buttonY,
                        buttonWidth,
                        BUTTON_HEIGHT
                ).build()
        );
    }

    @Override
    public void tick() {
        super.tick();

        // Tick the helper's existing ServerStatusPinger.
        this.pingOwner.getPinger().tick();
    }

    @Override
    public void removed() {
        if (this.serverSelectionList != null) {
            this.serverSelectionList.removed();
        }

        // Close outstanding status-ping connections.
        this.pingOwner.removed();

        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(
            GuiGraphics graphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
        this.renderBackground(
                graphics,
                mouseX,
                mouseY,
                partialTick
        );

        // Render the server entry and buttons first.
        super.render(graphics, mouseX, mouseY, partialTick);

        // Draw the heading on top of everything.
        graphics.drawCenteredString(
                this.font,
                "Connect to P2Craft server?",
                this.width / 2,
                this.height / 2 - 55,
                0xFFFFFF
        );

    }


    private void refreshPing() {
        // Cancel outstanding ping requests.
        this.pingOwner.getPinger().removeAll();

        // Reset the previous result.
        this.serverData.setState(ServerData.State.INITIAL);
        this.serverData.motd = Component.literal("Pinging...");
        this.serverData.players = null;
        this.serverData.ping = -1L;
        this.serverData.version = null;

        // Rebuild the vanilla server entry and start a new ping.
        this.serverSelectionList.updateOnlineServers(
                this.temporaryServerList
        );
    }

    private void connect() {
        String peerId = this.address.endsWith(".p2p")
                ? this.address.substring(0, this.address.length() - 4)
                : this.address;

        P2CraftConnectionManager.connect(
                peerId,
                this,
                this.minecraft,
                this.serverData,
                false,
                new TransferState(Map.of())
        );
    }
}