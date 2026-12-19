package com.gems.mod;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import java.util.*;

/** 10 minute crafting rituals. Crafting a gem/ultimate at a crafting table starts one (see mixins). */
public class Rituals {
    private static final long DURATION_MS = 10 * 60 * 1000L;

    private static class Ritual {
        Gem gem; boolean ultimate; ServerLevel level; BlockPos pos; ServerBossEvent bar; long endMillis; String owner;
        GemData.RitualRec rec;
    }
    private static final List<Ritual> ACTIVE = new ArrayList<>();
    private record Purge(UUID player, Item item) {}
    private static final List<Purge> PURGE = new ArrayList<>();

    // ---------- crafting hooks (called from mixins) ----------
    /** crafted result is only allowed when this gem doesn't exist yet and the player is looking at a crafting table */
    public static boolean craftAllowed(ServerPlayer p, ItemStack result) {
        Gem g = GemItems.gemOf(result); boolean ult = false;
        if (g == null) { g = GemItems.ultimateOf(result); ult = true; }
        if (g == null) return true;
        var set = ult ? GemData.INSTANCE.craftedUltimates : GemData.INSTANCE.craftedGems;
        if (set.contains(g.id())) { p.sendSystemMessage(Component.literal("The " + g.display + (ult ? " Ultimate" : " Gem") + " has already been crafted - only one can exist.")); return false; }
        if (lookedTable(p) == null) { p.sendSystemMessage(Component.literal("Look at the crafting table you're using so the ritual can start.")); return false; }
        return true;
    }

    public static void onCrafted(ServerPlayer p, ItemStack result) {
        Gem g = GemItems.gemOf(result); boolean ult = false;
        if (g == null) { g = GemItems.ultimateOf(result); ult = true; }
        if (g == null) return;
        BlockPos table = lookedTable(p);
        if (table == null) return;
        start(p.level(), p.getName().getString(), g, ult, table, System.currentTimeMillis() + DURATION_MS, true);
        PURGE.add(new Purge(p.getUUID(), (ult ? GemItems.ULTIMATES : GemItems.GEMS).get(g))); // the crafted item vanishes next tick
    }

    public static BlockPos lookedTable(ServerPlayer p) {
        var eye = p.getEyePosition();
        BlockHitResult hit = p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(8)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        if (hit.getType() == HitResult.Type.BLOCK && p.level().getBlockState(hit.getBlockPos()).is(Blocks.CRAFTING_TABLE)) return hit.getBlockPos();
        return null;
    }

    // ---------- ritual lifecycle ----------
    static void start(ServerLevel level, String owner, Gem gem, boolean ult, BlockPos pos, long endMillis, boolean announce) {
        (ult ? GemData.INSTANCE.craftedUltimates : GemData.INSTANCE.craftedGems).add(gem.id());
        Ritual r = new Ritual();
        r.gem = gem; r.ultimate = ult; r.level = level; r.pos = pos; r.owner = owner; r.endMillis = endMillis;
        r.rec = new GemData.RitualRec();
        r.rec.gem = gem.id(); r.rec.ult = ult; r.rec.dim = level.dimension().toString(); r.rec.x = pos.getX(); r.rec.y = pos.getY(); r.rec.z = pos.getZ();
        r.rec.endMillis = endMillis; r.rec.owner = owner;
        GemData.INSTANCE.rituals.add(r.rec); GemData.save();
        r.bar = new ServerBossEvent(UUID.randomUUID(), title(r), gem.barColor, BossEvent.BossBarOverlay.PROGRESS);
        ACTIVE.add(r);
        if (announce) for (ServerPlayer sp : level.getServer().getPlayerList().getPlayers()) {       // loud sound for EVERYONE
            sp.playNotifySound(SoundEvents.WITHER_SPAWN, SoundSource.MASTER, 1.0f, 1.0f);
            sp.playNotifySound(SoundEvents.END_PORTAL_SPAWN, SoundSource.MASTER, 1.0f, 1.0f);
        }
        if (announce) level.getServer().getPlayerList().broadcastSystemMessage(gem.text(
            owner + " started a ritual for the " + gem.display + (ult ? " Ultimate" : " Gem") + " at "
            + pos.getX() + " " + pos.getY() + " " + pos.getZ() + "!"), false);
    }

    public static void restore(MinecraftServer server) {
        for (GemData.RitualRec rec : new ArrayList<>(GemData.INSTANCE.rituals)) {
            ServerLevel lvl = null;
            for (ServerLevel l : server.getAllLevels()) if (l.dimension().toString().equals(rec.dim)) lvl = l;
            if (lvl == null) { GemData.INSTANCE.rituals.remove(rec); continue; }
            GemData.INSTANCE.rituals.remove(rec); // start() re-adds it
            start(lvl, rec.owner, Gem.valueOf(rec.gem.toUpperCase()), rec.ult, new BlockPos(rec.x, rec.y, rec.z), rec.endMillis, false);
        }
    }

    private static Component title(Ritual r) {
        long s = Math.max(0, (r.endMillis - System.currentTimeMillis()) / 1000);
        return r.gem.text(String.format("Ritual: %s %s | X %d Y %d Z %d | %d:%02d",
            r.gem.display, r.ultimate ? "Ultimate" : "Gem", r.pos.getX(), r.pos.getY(), r.pos.getZ(), s / 60, s % 60));
    }

    private static void finish(Ritual r, boolean ok, MinecraftServer server) {
        r.bar.removeAllPlayers();
        GemData.INSTANCE.rituals.remove(r.rec);
        if (!ok) (r.ultimate ? GemData.INSTANCE.craftedUltimates : GemData.INSTANCE.craftedGems).remove(r.gem.id());
        GemData.save();
    }

    public static void tick(MinecraftServer server) {
        // remove the crafted item that came out of the crafting slot (ritual replaces it)
        for (Iterator<Purge> it = PURGE.iterator(); it.hasNext();) {
            Purge pg = it.next(); it.remove();
            ServerPlayer p = server.getPlayerList().getPlayer(pg.player());
            if (p == null) continue;
            ItemStack carried = p.containerMenu.getCarried();
            if (carried.is(pg.item())) carried.shrink(1);
            else for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
                ItemStack s = p.getInventory().getItem(i);
                if (s.is(pg.item())) { s.shrink(1); break; }
            }
            p.containerMenu.broadcastChanges();
        }

        long nowMs = System.currentTimeMillis();
        for (Iterator<Ritual> it = ACTIVE.iterator(); it.hasNext();) {
            Ritual r = it.next();
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) r.bar.addPlayer(sp);   // everyone sees it

            if (!r.level.getBlockState(r.pos).is(Blocks.CRAFTING_TABLE)) {                      // table broken -> ritual failed
                finish(r, false, server);
                server.getPlayerList().broadcastSystemMessage(Component.literal(
                    "The ritual for the " + r.gem.display + (r.ultimate ? " Ultimate" : " Gem") + " FAILED - the crafting table was destroyed!"), false);
                it.remove(); continue;
            }
            if (Scheduler.now % 4 == 0) {
                Fx.p(r.level, net.minecraft.core.particles.ParticleTypes.ENCHANT, r.pos.getX() + .5, r.pos.getY() + 1.3, r.pos.getZ() + .5, 15, 1.2, .9, 1.2, 0.2);
                Fx.p(r.level, net.minecraft.core.particles.ParticleTypes.END_ROD, r.pos.getX() + .5, r.pos.getY() + 1.0, r.pos.getZ() + .5, 2, .4, .6, .4, 0.02);
            }
            long left = r.endMillis - nowMs;
            if (left <= 0) {
                ItemStack stack = new ItemStack((r.ultimate ? GemItems.ULTIMATES : GemItems.GEMS).get(r.gem));
                r.level.addFreshEntity(new ItemEntity(r.level, r.pos.getX() + .5, r.pos.getY() + 1.1, r.pos.getZ() + .5, stack));
                finish(r, true, server);
                server.getPlayerList().broadcastSystemMessage(Component.literal("The " + r.gem.display + (r.ultimate ? " Ultimate" : " Gem") + " has been forged!"), false);
                it.remove();
            } else if (Scheduler.now % 20 == 0) {
                r.bar.setName(title(r));
                r.bar.setProgress(1f - (float) left / DURATION_MS);
            }
        }
    }
}
