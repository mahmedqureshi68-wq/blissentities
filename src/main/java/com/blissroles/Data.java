package com.blissroles;

import com.google.gson.Gson;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Saved to config/blissroles.json so roles survive restarts. */
public class Data {
    public enum Role { MANIFESTATION, PROPHET }

    public static class Member {
        public Role role;
        public String name;
        public boolean entityForm;
        public Set<UUID> selected = new HashSet<>();
    }

    public Map<UUID, Member> members = new HashMap<>();

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("blissroles.json");

    public static Data load() {
        try {
            if (Files.exists(FILE)) {
                // Gson needs the typed fields above to rebuild UUID keys.
                return new Gson().fromJson(Files.readString(FILE), Data.class);
            }
        } catch (IOException e) {
            throw new RuntimeException("Could not read " + FILE, e);
        }
        return new Data();
    }

    public void save() {
        try {
            Files.writeString(FILE, new Gson().toJson(this));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
