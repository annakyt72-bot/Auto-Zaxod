package ru.autozaxod.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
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
    private static boolean loginPending = false;
    private static int loginRetryTicks = 0;
    private static int loginCooldownTicks = 0;
    private static int loginAttempts = 0;

    private static void handleServerMessage(Component message) {
        String text = message.getString().toLowerCase(java.util.Locale.ROOT);
        boolean asksForPassword = text.contains("парол") || text.contains("/login")
            || text.contains("/l ") || text.contains("please log in")
            || text.contains("please login") || text.contains("authenticate");
        boolean loginSucceeded = text.contains("успешно авториз")
            || text.contains("авторизация успеш") || text.contains("добро пожаловать")
            || text.contains("logged in") || text.contains("successfully logged")
            || text.contains("login successful");
        if (loginSucceeded) {
            loginPending = false; loginRetryTicks = 0; loginCooldownTicks = 0; loginAttempts = 0;
        } else if (asksForPassword && CONFIG.loginPassword != null
                && !CONFIG.loginPassword.isBlank() && loginAttempts < 3) {
            Minecraft.getInstance().execute(() -> {
                if (Minecraft.getInstance().player != null && !loginPending
                        && loginAttempts < 3 && loginCooldownTicks <= 0) {
                    loginPending = true;
                    loginRetryTicks = 0;
                }
            });
        }
    }
    private static boolean isModeSelectionScreen(AbstractContainerScreen<?> screen) {
        String title = screen.getTitle().getString().toLowerCase(java.util.Locale.ROOT);
        return title.contains("выбор") || title.contains("режим") || title.contains("сервер")
            || title.contains("гриф") || title.contains("поиск") || title.contains("игров") || title.contains("selector") || title.contains("game mode");
    }

    private static int findGriefSlot(Minecraft client) {
        if (client.player == null) return -1;
        var menu = client.player.containerMenu;
        int menuSlotCount = Math.max(0, menu.slots.size() - 36);
        for (int i = 0; i < menuSlotCount; i++) {
            var stack = menu.getSlot(i).getItem();
            if (stack.isEmpty()) continue;
            String name = stack.getHoverName().getString().toLowerCase(java.util.Locale.ROOT);
            if (name.contains("гриф") || name.contains("grief")) return i;
        }
        for (int i = 0; i < menu.slots.size(); i++) {
            var stack = menu.getSlot(i).getItem();
            if (stack.is(Items.LIME_CONCRETE) || stack.is(Items.GREEN_CONCRETE)
                    || stack.is(Items.EMERALD_BLOCK) || stack.is(Items.LIME_WOOL)
                    || stack.is(Items.SLIME_BLOCK) || stack.is(Items.LIME_STAINED_GLASS)
                    || stack.is(Items.GREEN_STAINED_GLASS)) return i;
        }
        return -1;
    }
    @Override public void onInitializeClient() {
        openMenu = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.autozaxod.open", GLFW.GLFW_KEY_GRAVE_ACCENT, KeyMapping.Category.MISC));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            hubStarDelay = 30;
            clickedHubStar = false;
            loginPending = false;
            loginRetryTicks = 0;
            loginCooldownTicks = 0;
            loginAttempts = 0;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            hubStarDelay = -1;
            clickedHubStar = false;
            loginPending = false;
            loginRetryTicks = 0;
            loginCooldownTicks = 0;
            loginAttempts = 0;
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
                    try {
                        if (client.player.connection != null && CONFIG.loginPassword != null
                                && !CONFIG.loginPassword.isBlank()) {
                            client.player.connection.sendCommand("login " + CONFIG.loginPassword);
                            loginAttempts++;
                            if (loginAttempts < 3) loginRetryTicks = 600;
                            else loginPending = false;
                        }
                    } catch (RuntimeException ignored) {
                        // Connection may have closed between the tick and command send.
                    } finally {
                        if (loginAttempts >= 3 || client.player == null) {
                            loginPending = false;
                            loginRetryTicks = 0;
                        }
                    }
                }
            }
            // Resource-pack confirmation is left to Minecraft's native screen
            // to avoid invoking button callbacks directly from the tick loop.
            if (hubStarDelay >= 0 && client.player != null && client.gameMode != null && !clickedHubStar) {
                if (hubStarDelay > 0) {
                    hubStarDelay--;
                } else {
                    try {
                        for (int slot = 0; slot < 9; slot++) {
                            if (client.player.getInventory().getItem(slot).is(Items.NETHER_STAR)) {
                                client.player.getInventory().setSelectedSlot(slot);
                                client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
                                clickedHubStar = true;
                                hubStarDelay = -1;
                                break;
                            }
                        }
                    } catch (RuntimeException ignored) {
                        // Ignore transient inventory/game-mode changes during server transitions.
                    }
                    if (!clickedHubStar) hubStarDelay = 10;
                }
            }
            if (client.player == null && client.level == null && reconnectTicks >= 0 && --reconnectTicks <= 0) {
                reconnectTicks = -1;
                try {
                    String address = CONFIG.serverAddress == null ? "" : CONFIG.serverAddress.trim();
                    if (!address.isEmpty()) {
                        ServerData server = new ServerData("CrystalCraft", address, ServerData.Type.OTHER);
                        ConnectScreen.startConnecting(new TitleScreen(), client, ServerAddress.parseString(address), server, false, null);
                    }
                } catch (RuntimeException ignored) {
                    reconnectTicks = Math.max(20, CONFIG.reconnectDelaySeconds * 20);
                }
            }
            if (client.player != null && client.screen instanceof AbstractContainerScreen<?> container
                    && isModeSelectionScreen(container)) {
                if (++modeMenuTicks >= 12 && !clickedMode && client.gameMode != null) {
                    try {
                        int targetSlot = findGriefSlot(client);
                        if (targetSlot >= 0) {
                            client.gameMode.handleInventoryMouseClick(client.player.containerMenu.containerId,
                                targetSlot, 0, ClickType.PICKUP, client.player);
                            clickedMode = true;
                        }
                    } catch (RuntimeException ignored) { }
                    modeMenuTicks = 0;
                }
            } else {
                modeMenuTicks = 0;
                if (client.screen == null) clickedMode = false;
            }
        });
    }
}
