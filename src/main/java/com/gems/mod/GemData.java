package com.gems.mod;

import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/** Persistent server state saved to config/gemmod.json */
public class GemData {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("gemmod.json");

    public static class RitualRec { public String gem; public boolean ult; public String dim; public int x, y, z; public long endMillis; public String owner; }
    public static class AltarRec { public String id; public int x, y, z; public boolean shrine; public boolean refresh; }

    /** only ONE of each gem / ultimate may ever be crafted */
    public Set<String> craftedGems = new HashSet<>();
    public Set<String> craftedUltimates = new HashSet<>();
    public Map<String, Set<String>> trust = new HashMap<>();
    public List<RitualRec> rituals = new ArrayList<>();
    public Map<String, AltarRec> altars = new HashMap<>();
    public Set<String> mythicsForged = new HashSet<>();

    public static GemData INSTANCE = new GemData();

    public static void load() {
        try { if (Files.exists(FILE)) INSTANCE = GSON.fromJson(Files.readString(FILE), GemData.class); }
        catch (IOException | JsonParseException e) { GemMod.LOG.error("Could not load gem data", e); }
        if (INSTANCE == null) INSTANCE = new GemData();
        if (INSTANCE.rituals == null) INSTANCE.rituals = new ArrayList<>();
        if (INSTANCE.altars == null) INSTANCE.altars = new HashMap<>();
        if (INSTANCE.mythicsForged == null) INSTANCE.mythicsForged = new HashSet<>();
        AltarRec legacy = INSTANCE.altars.remove("poison_bow");           // the Poison Bow became the Poison Sword
        if (legacy != null) { legacy.id = "poison_sword"; legacy.refresh = true; INSTANCE.altars.put("poison_sword", legacy); }
        if (INSTANCE.mythicsForged.remove("poison_bow")) INSTANCE.mythicsForged.add("poison_sword");
    }

    public static void save() {
        try { Files.writeString(FILE, GSON.toJson(INSTANCE)); }
        catch (IOException e) { GemMod.LOG.error("Could not save gem data", e); }
    }

    public boolean trusts(UUID owner, UUID other) { return trust.getOrDefault(owner.toString(), Set.of()).contains(other.toString()); }
    public void addTrust(UUID owner, UUID other) { trust.computeIfAbsent(owner.toString(), k -> new HashSet<>()).add(other.toString()); save(); }
    public void removeTrust(UUID owner, UUID other) { trust.getOrDefault(owner.toString(), new HashSet<>()).remove(other.toString()); save(); }
}
