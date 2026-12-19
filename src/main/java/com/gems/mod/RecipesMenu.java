package com.gems.mod;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.util.function.Consumer;

/** /recipes - read-only chest menu. Clicking a button runs its action; nothing can be taken out. */
public class RecipesMenu extends AbstractContainerMenu {
    private final SimpleContainer c = new SimpleContainer(27);
    private final Runnable[] actions = new Runnable[27];

    private class Button extends Slot {
        final int idx;
        Button(Container cont, int idx, int x, int y) { super(cont, idx, x, y); this.idx = idx; }
        @Override public boolean mayPickup(Player p) { Runnable a = actions[idx]; if (a != null) Scheduler.later(1, a); return false; }
        @Override public boolean mayPlace(ItemStack s) { return false; }
    }

    private RecipesMenu(int id, Inventory inv) {
        super(MenuType.GENERIC_9x3, id);
        for (int r = 0; r < 3; r++) for (int col = 0; col < 9; col++) addSlot(new Button(c, col + r * 9, 8 + col * 18, 18 + r * 18));
        for (int r = 0; r < 3; r++) for (int col = 0; col < 9; col++) addSlot(new Slot(inv, col + r * 9 + 9, 8 + col * 18, 85 + r * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inv, col, 8 + col * 18, 143));
    }
    @Override public ItemStack quickMoveStack(Player p, int i) { return ItemStack.EMPTY; }
    @Override public boolean stillValid(Player p) { return true; }

    private void set(int slot, ItemStack s, Runnable action) { c.setItem(slot, s); actions[slot] = action; }

    private static ItemStack named(ItemStack s, String name) { s.set(DataComponents.CUSTOM_NAME, Component.literal(name)); return s; }
    private static ItemStack vanilla(String id, int count) { return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(id)), count); }

    private static void open(ServerPlayer p, String title, Consumer<RecipesMenu> build) {
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> { RecipesMenu m = new RecipesMenu(id, inv); build.accept(m); return m; }, Component.literal(title)));
    }

    public static void openMain(ServerPlayer p) {
        open(p, "Gem Recipes", m -> {
            int slot = 10;
            for (Gem g : Gem.values()) {
                m.set(slot++, named(new ItemStack(GemItems.GEMS.get(g)), g.display + " Gem - click for recipe"), () -> openGem(p, g, false));
            }
            m.set(21, named(new ItemStack(GemItems.SCYTHE), "The Scythe (mythic)"), () -> openMythic(p, "scythe"));
            m.set(23, named(new ItemStack(GemItems.POISON_SWORD), "Poison Sword (mythic)"), () -> openMythic(p, "poison_sword"));
        });
    }

    static void openGem(ServerPlayer p, Gem g, boolean ult) {
        String[] grid = (ult ? GemRecipes.ULTIMATE : GemRecipes.GEM).get(g.id());
        open(p, g.display + (ult ? " Ultimate" : " Gem") + " recipe", m -> {
            int[] cells = {3, 4, 5, 12, 13, 14, 21, 22, 23};
            for (int i = 0; i < 9; i++) m.set(cells[i], vanilla(grid[i], 1), null);
            m.set(16, new ItemStack((ult ? GemItems.ULTIMATES : GemItems.GEMS).get(g)), null);
            m.set(18, named(new ItemStack(Items.ARROW), "Back"), () -> openMain(p));
            m.set(25, named(new ItemStack((ult ? GemItems.GEMS : GemItems.ULTIMATES).get(g)), ult ? "Show gem recipe" : "Show ultimate recipe"), () -> openGem(p, g, !ult));
        });
    }

    static void openMythic(ServerPlayer p, String id) {
        open(p, (id.equals("scythe") ? "The Scythe" : "Poison Sword") + " - altar ingredients", m -> {
            int slot = 10;
            for (String[] e : GemRecipes.MYTHIC.get(id)) m.set(slot++, vanilla(e[0], Integer.parseInt(e[1])), null);
            m.set(22, new ItemStack(id.equals("scythe") ? GemItems.SCYTHE : GemItems.POISON_SWORD), null);
            m.set(18, named(new ItemStack(Items.ARROW), "Back"), () -> openMain(p));
        });
    }
}
