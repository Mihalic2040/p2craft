package com.mihalic2040.p2craft.client.mixin;

import com.mihalic2040.p2craft.client.connection.P2CraftAddress;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ServerSelectionList.OnlineServerEntry.class)
public class OnlineServerEntry {



    @Shadow @Final
    private ServerData serverData;

    @ModifyArg(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)I",
                    ordinal = 0
            ),
            index = 1
    )
    public String p2craft$prefix_name(String name) {
        ServerAddress addr = ServerAddress.parseString(serverData.ip);

        if (!P2CraftAddress.isP2CraftHost(addr.getHost())) {
            return name;
        }
        return ChatFormatting.BLUE+"P2P"+ChatFormatting.RESET+": "+name;
    }

}
