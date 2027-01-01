package ru.autozaxod.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.world.inventory.ClickType;
import org.lwjgl.glfw.GLFW;

public class AutoZaxodClient implements ClientModInitializer {
    public static final AutoZaxodConfig CONFIG = AutoZaxodConfig.load();
    private static KeyMapping openMenu;
    private static int reconnectTicks = -1;
    private static int modeMenuTicks = 0;
    private static boolean clickedMode = false;

    @Override public void onInitializeClient() {
        openMenu = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.autozaxod.open", GLFW.GLFW_KEY_GRAVE_ACCENT, KeyMapping.Category.MISC));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            if (CONFIG.autoReconnect) {
                reconnectTicks = Math.max(20, CONFIG.reconnectDelaySeconds * 20);
                clickedMode = false;
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openMenu.consumeClick()) client.setScreen(new AutoZaxodScreen());
            if (client.player == null && client.level == null && reconnectTicks >= 0 && --reconnectTicks <= 0) {
                reconnectTicks = -1;
                ServerData server = new ServerData("CrystalCraft", CONFIG.serverAddress, ServerData.Type.OTHER);
                ConnectScreen.startConnecting(new TitleScreen(), client, ServerAddress.parseString(CONFIG.serverAddress), server, false, null);
            }
            if (client.player != null && client.screen != null && client.screen.getTitle().getString().toLowerCase().contains("выбор режима")) {
                if (++modeMenuTicks >= 8 && !clickedMode && client.gameMode != null) {
                    client.gameMode.handleInventoryMouseClick(client.player.containerMenu.containerId, 22, 0, ClickType.PICKUP, client.player);
                    clickedMode = true;
                    modeMenuTicks = 0;
                }
            } else {
                modeMenuTicks = 0;
                if (client.screen == null) clickedMode = false;
            }
        });
    }
}
