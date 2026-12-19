package com.gems.mod;

import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.BossEvent;

/** All gems. Cooldowns are in seconds. color = the gem's text colour (ability names, boss bars). */
public enum Gem {
    BLACKHOLE("Blackhole", "Nullify", 30, "Blackhole Continuity", 50, "Domain Expansion", 180, 0x9B59F0, BossEvent.BossBarColor.PURPLE),
    SOLAR("Solar", "Cozy Campfire", 25, "Bye Bye", 360, "Solarflare", 240, 0xFF9A1E, BossEvent.BossBarColor.YELLOW),
    CRYO("Cryo", "Freeze", 23, "Ice Touch", 30, "Absolute 0", 120, 0x78CDFF, BossEvent.BossBarColor.BLUE),
    AQUAMARINE("Aquamarine", "Water Bubble", 35, "Help!", 50, "Universal Solvent", 180, 0x28C8BE, BossEvent.BossBarColor.GREEN),
    WHIRLWIND("Whirlwind", "Flash Step", 15, "Wind Protection", 40, "Hurricane", 240, 0xCDEBE1, BossEvent.BossBarColor.WHITE),
    BLOOD("Blood", "Heart Stealer!", 30, "Bite", 120, "BloodMoon", 300, 0xDC1E32, BossEvent.BossBarColor.RED),
    NOVA("Nova", "Starry Night", 36, "Phase", 66, "SuperNova", 360, 0xB450F0, BossEvent.BossBarColor.PINK),
    RELIC("Relic", "Chipper", 30, "Relic Relish", 60, "Relic Enchantment", 300, 0xE2A53C, BossEvent.BossBarColor.YELLOW);

    public final String display;
    public final String ability1, ability2, ultimate;
    public final int cd1, cd2, cdUlt;
    public final int color;
    public final BossEvent.BossBarColor barColor;

    Gem(String display, String a1, int cd1, String a2, int cd2, String ult, int cdUlt, int color, BossEvent.BossBarColor barColor) {
        this.display = display; this.ability1 = a1; this.cd1 = cd1;
        this.ability2 = a2; this.cd2 = cd2; this.ultimate = ult; this.cdUlt = cdUlt;
        this.color = color; this.barColor = barColor;
    }

    public String id() { return name().toLowerCase(); }
    public String name(int slot) { return slot == 1 ? ability1 : slot == 2 ? ability2 : ultimate; }
    public int cooldown(int slot) { return slot == 1 ? cd1 : slot == 2 ? cd2 : cdUlt; }
    /** text in this gem's colour */
    public MutableComponent text(String s) { return Fx.colored(s, color); }
}
