package com.gems.mod;

/** All gems. Cooldowns are in seconds. -1 = not defined here. */
public enum Gem {
    BLACKHOLE("Blackhole", "Nullify", 30, "Blackhole Continuity", 50, "Domain Expansion", 180),
    SOLAR("Solar", "Cozy Campfire", 25, "Bye Bye", 360, "Solarflare", 240),
    CRYO("Cryo", "Freeze", 23, "Ice Touch", 30, "Absolute 0", 120),
    AQUAMARINE("Aquamarine", "Water Bubble", 35, "Help!", 50, "Universal Solvent", 180),
    WHIRLWIND("Whirlwind", "Flash Step", 15, "Wind Protection", 40, "Hurricane", 240),
    BLOOD("Blood", "Heart Stealer!", 30, "Bite", 120, "BloodMoon", 300),
    NOVA("Nova", "Starry Night", 36, "Phase", 66, "SuperNova", 360),
    RELIC("Relic", "Chipper", 30, "Relic Relish", 60, "Relic Enchantment", 300);

    public final String display;
    public final String ability1, ability2, ultimate;
    public final int cd1, cd2, cdUlt;

    Gem(String display, String a1, int cd1, String a2, int cd2, String ult, int cdUlt) {
        this.display = display; this.ability1 = a1; this.cd1 = cd1;
        this.ability2 = a2; this.cd2 = cd2; this.ultimate = ult; this.cdUlt = cdUlt;
    }

    public String id() { return name().toLowerCase(); }
    public String name(int slot) { return slot == 1 ? ability1 : slot == 2 ? ability2 : ultimate; }
    public int cooldown(int slot) { return slot == 1 ? cd1 : slot == 2 ? cd2 : cdUlt; }
}
