package ru.autozaxod.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

public class AutoZaxodClient implements ClientModInitializer {
    public static final AutoZaxodConfig CONFIG = AutoZaxodConfig.load();
    private static KeyMapping openMenu;
    private static int reconnectTicks = -1;
    private static int modeMenuTicks = 0;
    private static boolean clickedMode = false;
    private static int hubStarDelay = -1;
    private static boolean clickedHubStar = false;
    private static boolean acceptedResourcePack = false;
    private static boolean loginPending = false;
    private static int loginRetryTicks = 0;
    private static int loginCooldownTicks = 0;
    private static boolean loginAttempted = false;

    private static void handleServerMessage(Component message) {
        String text = message.getString().toLowerCase(java.util.Locale.ROOT);
        boolean asksForPassword = text.contains("парол")
            || text.contains("/login")
            || text.contains("/l ")
            || text.contains("please log in")
            || text.contains("please login")
            || text.contains("authenticate");
        boolean loginSucceeded = text.contains("успешно авториз")
            || text.contains("авторизация успеш")
            || text.contains("добро пожаловать")
            || text.contains("logged in")
            || text.contains("successfully logged")
            || text.contains("login successful");
        if (loginSucceeded) {
            loginPending = false;
            loginRetryTicks = 0;
            loginCooldownTicks = 0;
        } else if (asksForPassword && CONFIG.loginPassword != null
                && !CONFIG.loginPassword.isBlank() && !loginAttempted) {
            Minecraft.getInstance().execute(() -> {
                if (Minecraft.getInstance().player != null
                        && !loginPending && !loginAttempted && loginCooldownTicks <= 0) {
                    loginPending = true;
                    loginRetryTicks = 500;
                }
            });
        }
    }

    @Override public void onInitializeClient() {
        openMenu = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.autozaxod.open", GLFW.GLFW_KEY_GRAVE_ACCENT, KeyMapping.Category.MISC));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            hubStarDelay = 30;
            clickedHubStar = false;
            acceptedResourcePack = false;
            loginPending = false;
            loginRetryTicks = 0;
            loginCooldownTicks = 0;
            loginAttempted = false;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            hubStarDelay = -1;
            clickedHubStar = false;
            acceptedResourcePack = false;
            loginPending = false;
            loginRetryTicks = 0;
            loginCooldownTicks = 0;
            loginAttempted = false;
            if (CONFIG.autoReconnect) {
                reconnectTicks = Math.max(20, CONFIG.reconnectDelaySeconds * 20);
                clickedMode = false;
            }
        });
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> handleServerMessage(message));
        ClientReceiveMessageEvents.CHAT.register((message, signedMessage, sender, params, receptionTimestamp) ->
            handleServerMessage(message));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openMenu.consumeClick()) client.setScreen(new AutoZaxodScreen());
            if (loginCooldownTicks > 0) loginCooldownTicks--;
            if (loginPending && client.player != null) {
                if (loginRetryTicks > 0) {
                    loginRetryTicks--;
                } else {
                    client.player.connection.sendCommand("login " + CONFIG.loginPassword);
                    loginPending = false;
                    loginAttempted = true;
                    loginCooldownTicks = 0;
                }
            }
            if (client.screen instanceof ConfirmScreen && !acceptedResourcePack) {
                for (var element : client.screen.children()) {
                    if (element instanceof Button button) {
                        String label = button.getMessage().getString().trim().toLowerCase();
                        if (label.equals("да") || label.equals("yes")) {
                            client.screen.setFocused(button);
                            button.onPress(new KeyEvent(GLFW.GLFW_KEY_ENTER, 0, 0));
                            acceptedResourcePack = true;
                            break;
                        }
                    }
                }
            }
            if (hubStarDelay >= 0 && client.player != null && client.gameMode != null && !clickedHubStar) {
                if (hubStarDelay > 0) {
                    hubStarDelay--;
                } else {
                    for (int slot = 0; slot < 9; slot++) {
                        if (client.player.getInventory().getItem(slot).is(Items.NETHER_STAR)) {
                            client.player.getInventory().setSelectedSlot(slot);
                            client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
                            clickedHubStar = true;
                            hubStarDelay = -1;
                            break;
                        }
                    }
                    if (!clickedHubStar) hubStarDelay = 10;
                }
            }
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
