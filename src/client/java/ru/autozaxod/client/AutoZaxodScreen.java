package ru.autozaxod.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

public class AutoZaxodScreen extends Screen {
    private EditBox address, delay, password;
    private boolean join, reconnect;

    public AutoZaxodScreen() { super(Component.literal("AutoZaxod")); }

    @Override protected void init() {
        int cx = width / 2;
        int top = height / 2 - 112;

        address = new EditBox(font, cx - 105, top + 48, 210, 20, Component.literal("IP сервера"));
        address.setValue(AutoZaxodClient.CONFIG.serverAddress);
        addRenderableWidget(address);

        password = new EditBox(font, cx - 105, top + 88, 210, 20, Component.literal("Пароль CrystalCraft"));
        password.setValue(AutoZaxodClient.CONFIG.loginPassword == null ? "" : AutoZaxodClient.CONFIG.loginPassword);
        password.setHint(Component.literal("Пароль для команды /l"));
        password.setFormatter((value, cursor) ->
            FormattedCharSequence.forward("*".repeat(value.length()), Style.EMPTY));
        addRenderableWidget(password);

        delay = new EditBox(font, cx - 105, top + 128, 65, 20, Component.literal("Секунды"));
        delay.setValue(String.valueOf(AutoZaxodClient.CONFIG.reconnectDelaySeconds));
        addRenderableWidget(delay);

        join = AutoZaxodClient.CONFIG.autoJoin;
        reconnect = AutoZaxodClient.CONFIG.autoReconnect;
        addRenderableWidget(Button.builder(toggle("Автовход", join), b -> {
            join = !join; b.setMessage(toggle("Автовход", join));
        }).bounds(cx - 105, top + 156, 102, 20).build());
        addRenderableWidget(Button.builder(toggle("Автовозврат", reconnect), b -> {
            reconnect = !reconnect; b.setMessage(toggle("Автовозврат", reconnect));
        }).bounds(cx + 3, top + 156, 102, 20).build());

        addRenderableWidget(Button.builder(Component.literal("СОХРАНИТЬ"), b -> {
            AutoZaxodClient.CONFIG.serverAddress = address.getValue().trim();
            AutoZaxodClient.CONFIG.loginPassword = password.getValue();
            AutoZaxodClient.CONFIG.autoJoin = join;
            AutoZaxodClient.CONFIG.autoReconnect = reconnect;
            try {
                AutoZaxodClient.CONFIG.reconnectDelaySeconds =
                    Math.max(1, Math.min(120, Integer.parseInt(delay.getValue())));
            } catch (NumberFormatException ignored) {}
            AutoZaxodClient.CONFIG.save();
            onClose();
        }).bounds(cx - 105, top + 184, 210, 22).build());
    }

    private Component toggle(String name, boolean on) {
        return Component.literal(name + ": " + (on ? "ВКЛ" : "ВЫКЛ"));
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, width, height, 0x9905000B);
        int cx = width / 2, top = height / 2 - 124;
        g.fill(cx - 125, top, cx + 125, top + 226, 0xE8171022);
        g.fill(cx - 125, top, cx + 125, top + 2, 0xFF9B4DDB);
        g.drawCenteredString(font, "AutoZaxod", cx, top + 12, 0xFFD8B4FE);
        g.drawCenteredString(font, "CRYSTALCRAFT • AUTO CONNECT", cx, top + 29, 0xFFB99AD8);
        g.drawString(font, "IP сервера", cx - 105, top + 38, 0xFFE9D5FF);
        g.drawString(font, "Пароль (/l пароль)", cx - 105, top + 78, 0xFFE9D5FF);
        g.drawString(font, "Задержка (сек.)", cx - 105, top + 118, 0xFFE9D5FF);
        g.drawString(font, "Пароль хранится локально в config/autozaxod.json", cx - 116, top + 212, 0xFFC9A7E8);
        super.render(g, mouseX, mouseY, delta);
    }
}
