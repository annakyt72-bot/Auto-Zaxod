package ru.autozaxod.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.Files;
import java.nio.file.Path;

public class AutoZaxodConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("autozaxod.json");
    public String serverAddress = "mc.crystalcraft.fun";
    public String loginPassword = "";
    public boolean autoJoin = true;
    public boolean autoReconnect = true;
    public int reconnectDelaySeconds = 5;
    public static AutoZaxodConfig load() {
        try {
            if (Files.exists(FILE)) {
                AutoZaxodConfig loaded = GSON.fromJson(Files.readString(FILE), AutoZaxodConfig.class);
                if (loaded != null) return loaded;
            }
        } catch (Exception ignored) {}
        AutoZaxodConfig config = new AutoZaxodConfig();
        config.save();
        return config;
    }
    public void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(this));
        } catch (Exception ignored) {}
    }
}
