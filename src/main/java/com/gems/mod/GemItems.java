package com.gems.mod;

import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.Weapon;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import java.util.*;

public class GemItems {
    public static final Map<Gem, Item> GEMS = new EnumMap<>(Gem.class);
    public static final Map<Gem, Item> ULTIMATES = new EnumMap<>(Gem.class);
    public static Item SCYTHE, POISON_BOW, POISON_SWORD;

    private static ResourceKey<Item> key(String path) { return ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(GemMod.ID, path)); }
    private static Item reg(String path, java.util.function.Function<Item.Properties, Item> factory, Item.Properties props) {
        ResourceKey<Item> k = key(path);
        return Registry.register(BuiltInRegistries.ITEM, k, factory.apply(props.setId(k)));
    }

    public static void register() {
        for (Gem g : Gem.values()) {
            GEMS.put(g, reg(g.id() + "_gem", Item::new, new Item.Properties().stacksTo(1)));
            ULTIMATES.put(g, reg(g.id() + "_ultimate", Item::new, new Item.Properties().stacksTo(1)));
        }
        SCYTHE = reg("scythe", Item::new, new Item.Properties().sword(ToolMaterial.NETHERITE, 3.0f, -2.4f)
                .component(DataComponents.WEAPON, new Weapon(1, 5.0f)));     // sword cooldown, but disables shields like an axe
        POISON_BOW = reg("poison_bow", BowItem::new, new Item.Properties().durability(384));
        POISON_SWORD = reg("poison_sword", Item::new, new Item.Properties().sword(ToolMaterial.DIAMOND, 3.0f, -2.4f));
    }

    public static Gem gemOf(ItemStack s) { for (var e : GEMS.entrySet()) if (s.is(e.getValue())) return e.getKey(); return null; }
    public static Gem ultimateOf(ItemStack s) { for (var e : ULTIMATES.entrySet()) if (s.is(e.getValue())) return e.getKey(); return null; }

    private static void ench(ServerLevel l, ItemStack s, ResourceKey<Enchantment> e, int lvl) {
        s.enchant(l.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(e), lvl);
    }
    public static ItemStack makeScythe(ServerLevel l) {
        ItemStack s = new ItemStack(SCYTHE);
        ench(l, s, Enchantments.SHARPNESS, 5); ench(l, s, Enchantments.FIRE_ASPECT, 2); ench(l, s, Enchantments.SWEEPING_EDGE, 3);
        ench(l, s, Enchantments.LOOTING, 3); ench(l, s, Enchantments.UNBREAKING, 3); ench(l, s, Enchantments.MENDING, 1);
        return s;
    }
    public static ItemStack makePoisonBow(ServerLevel l) {
        ItemStack s = new ItemStack(POISON_BOW);
        ench(l, s, Enchantments.POWER, 5); ench(l, s, Enchantments.PUNCH, 2); ench(l, s, Enchantments.FLAME, 1);
        ench(l, s, Enchantments.INFINITY, 1); ench(l, s, Enchantments.UNBREAKING, 3); ench(l, s, Enchantments.MENDING, 1);
        return s;
    }
    /** max sword enchants without Knockback II */
    public static ItemStack makePoisonSword(ServerLevel l) {
        ItemStack s = new ItemStack(POISON_SWORD);
        ench(l, s, Enchantments.SHARPNESS, 5); ench(l, s, Enchantments.FIRE_ASPECT, 2); ench(l, s, Enchantments.SWEEPING_EDGE, 3);
        ench(l, s, Enchantments.LOOTING, 3); ench(l, s, Enchantments.UNBREAKING, 3); ench(l, s, Enchantments.MENDING, 1);
        return s;
    }
}
