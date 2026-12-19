package com.gems.mod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** The two mythic weapons (Scythe, Poison Sword): abilities, altars and forging. */
public class Mythics {
    static final int SCYTHE_COLOR = 0xF0F0F0, POISON_COLOR = 0x9B30FF;

    static String title(String id) { return id.equals("scythe") ? "The Scythe" : "Poison Sword"; }

    // ================================================================ abilities
    public static int use(ServerPlayer p, int slot) {
        ItemStack main = p.getMainHandItem();
        String id; String[] names; int[] cds; int color; BossEvent.BossBarColor bar;
        if (main.is(GemItems.SCYTHE)) { id = "scythe"; names = new String[]{"Throw", "Dual Wield"}; cds = new int[]{30, 60}; color = SCYTHE_COLOR; bar = BossEvent.BossBarColor.WHITE; }
        else if (main.is(GemItems.POISON_SWORD)) { id = "poison_sword"; names = new String[]{"Poison Dart", "Body Poison"}; cds = new int[]{30, 60}; color = POISON_COLOR; bar = BossEvent.BossBarColor.PURPLE; }
        else { Abilities.msg(p, "Hold a gem in your offhand, or a mythic weapon in your main hand."); return 0; }
        if (slot == 3) { Abilities.msg(p, "Mythic weapons only have 2 abilities."); return 0; }
        String key = id + ":" + slot;
        if (Cooldowns.onCooldown(p, key)) { Abilities.msg(p, "That ability is on cooldown."); return 0; }
        boolean ok = id.equals("scythe") ? (slot == 1 ? scytheThrow(p) : dualWield(p)) : (slot == 1 ? poisonDart(p) : bodyPoison(p));
        if (!ok) { Abilities.msg(p, names[slot - 1] + " had no valid target."); return 0; }
        Cooldowns.start(p, key, Fx.colored(names[slot - 1] + " cooldown", color), bar, cds[slot - 1]);
        p.sendSystemMessage(Fx.colored(names[slot - 1] + "!", color), true);
        return 1;
    }

    static boolean scytheThrow(ServerPlayer p) {          // 5 block range, curves back; hit = 2 hearts + Slowness II 2s
        ServerLevel l = p.level(); Vec3 dir = p.getLookAngle().normalize(), start = p.getEyePosition().add(dir.scale(1.0)).add(0, -0.3, 0);
        Vec3[] cur = {start}, far = {start}; int[] st = {0, 0}; boolean[] done = {false};
        Scheduler.repeat(1, 24, i -> {
            if (done[0]) return;
            if (st[0] == 0) {
                st[1]++; cur[0] = start.add(dir.scale(0.5 * st[1]));
                var hit = Abilities.enemies(p, cur[0], 1.6);
                if (!hit.isEmpty()) { ServerPlayer t = hit.get(0); Abilities.hurt(p, t, 2f); t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1)); st[0] = 1; st[1] = 0; far[0] = cur[0]; }
                else if (st[1] >= 10) { st[0] = 1; st[1] = 0; far[0] = cur[0]; }
            } else {
                st[1]++; cur[0] = far[0].lerp(p.getEyePosition(), Math.min(1.0, st[1] / 10.0));
                if (st[1] >= 10) done[0] = true;
            }
            Vec3 c = cur[0];
            Fx.p(l, ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 1, 0, 0, 0, 0);
            Fx.p(l, Fx.dust(0xF0F0F0, 0.9f), c.x, c.y, c.z, 5, .25, .25, .25, 0);
            Fx.p(l, Fx.dust(0x202020, 0.9f), c.x, c.y, c.z, 3, .25, .25, .25, 0);
        }, null);
        return true;
    }

    static boolean dualWield(ServerPlayer p) {            // 10s: halved swing cooldown, 10% web at enemy feet, every hit crits
        Flags.set(p, "dualwield", 200);
        AttributeInstance a = p.getAttribute(Attributes.ATTACK_SPEED);
        Identifier id = Identifier.fromNamespaceAndPath(GemMod.ID, "dual_wield");
        a.addOrUpdateTransientModifier(new AttributeModifier(id, 1.6, AttributeModifier.Operation.ADD_VALUE));
        Scheduler.later(200, () -> a.removeModifier(id));
        return true;
    }

    /** Poison Dart: 3.5 hearts + Poison III for 5s on the first enemy in the line of fire. */
    static boolean poisonDart(ServerPlayer p) {
        ServerLevel l = p.level(); Vec3 eye = p.getEyePosition(), look = p.getLookAngle().normalize();
        for (double d = 1; d <= 30; d += 0.5) {
            Vec3 pt = eye.add(look.scale(d));
            if (d >= 3) {                                   // don't draw right in front of your own face
                Fx.p(l, Fx.dust(0x8A2BE2, 0.9f), pt.x, pt.y, pt.z, 2, .05, .05, .05, 0);
                Fx.p(l, Fx.dust(0x3CFF3C, 0.7f), pt.x, pt.y, pt.z, 1, .05, .05, .05, 0);
            }
            var hit = Abilities.enemies(p, pt, 1.3);
            if (!hit.isEmpty()) {
                ServerPlayer t = hit.get(0);
                Abilities.hurt(p, t, 3.5f);
                t.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 2));
                break;
            }
            if (!l.getBlockState(BlockPos.containing(pt)).isAir()) break;
        }
        return true;
    }

    /** Body Poison: Poison V for 10s, and for 15s the opponent's weapon attacks can't hurt you. */
    static boolean bodyPoison(ServerPlayer p) {
        ServerPlayer t = Abilities.lookTarget(p, 20);
        if (t == null) {
            ServerPlayer nearest = null; double best = 1e9;
            for (ServerPlayer e : Abilities.enemiesNear(p, 8)) { double d = e.distanceToSqr(p); if (d < best) { best = d; nearest = e; } }
            t = nearest;
        }
        if (t == null) return false;
        t.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 4));
        Flags.set(p, "nohit:" + t.getUUID(), 300);
        Abilities.msg(t, p.getName().getString() + " poisoned you - you can't swing at them for 15s!");
        ServerLevel l = p.level(); UUID id = t.getUUID();
        Scheduler.repeat(10, 300, i -> {
            ServerPlayer x = l.getServer().getPlayerList().getPlayer(id);
            if (x != null) Fx.ring(l, x.position(), Fx.dust(0x3CFF3C, 0.8f), 4, 1.5, 2.2, 0.2, 2.0);
        }, null);
        return true;
    }

    // ================================================================ altars
    private static final int RADIUS = 1500;

    public static void ensureAltars(MinecraftServer server) {
        ServerLevel ow = server.overworld();
        for (String id : GemRecipes.MYTHIC.keySet()) if (!GemData.INSTANCE.altars.containsKey(id)) spawnAltar(ow, id);
        for (GemData.AltarRec a : GemData.INSTANCE.altars.values()) {
            if (!a.shrine) {                                          // altars built before shrines existed
                ow.getChunk(a.x >> 4, a.z >> 4);
                buildShrine(ow, a.id, new BlockPos(a.x, a.y, a.z));
                a.shrine = true; GemData.save();
            }
            if (a.refresh) {                                          // the Poison Bow altar becomes a Poison Sword altar
                ow.setChunkForced(a.x >> 4, a.z >> 4, true);
                Scheduler.later(80, () -> {
                    AABB box = new AABB(a.x - 2, a.y, a.z - 2, a.x + 3, a.y + 9, a.z + 3);
                    for (ItemEntity e : ow.getEntitiesOfClass(ItemEntity.class, box)) e.discard();
                    for (ArmorStand e : ow.getEntitiesOfClass(ArmorStand.class, box)) e.discard();
                    spawnDisplay(ow, a.id, new BlockPos(a.x, a.y, a.z));
                    a.refresh = false; GemData.save();
                    ow.setChunkForced(a.x >> 4, a.z >> 4, false);
                });
            }
        }
    }

    private static void spawnAltar(ServerLevel l, String id) {
        Random r = new Random();
        for (int attempt = 0; attempt < 120; attempt++) {
            double ang = r.nextDouble() * Math.PI * 2, dist = Math.sqrt(r.nextDouble()) * RADIUS;   // never beyond 1.5k blocks
            int x = (int) (Math.cos(ang) * dist), z = (int) (Math.sin(ang) * dist);
            l.getChunk(x >> 4, z >> 4);
            int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos ground = new BlockPos(x, y - 1, z);
            if (y <= l.getMinY() + 5 || y > l.getMaxY() - 12) continue;
            if (!l.getFluidState(ground).isEmpty() || !l.getFluidState(ground.above()).isEmpty()) continue;
            if (l.getBlockState(ground).isAir()) continue;
            build(l, id, new BlockPos(x, y, z));
            return;
        }
        GemMod.LOG.warn("Could not find a spot for the {} altar", id);
    }

    private static Item showItem(String id) { return id.equals("scythe") ? GemItems.SCYTHE : GemItems.POISON_SWORD; }

    private static void build(ServerLevel l, String id, BlockPos base) {
        buildShrine(l, id, base);
        l.setBlock(base, Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState(), 3);
        l.setBlock(base.above(1), Blocks.QUARTZ_PILLAR.defaultBlockState(), 3);
        l.setBlock(base.above(2), Blocks.QUARTZ_PILLAR.defaultBlockState(), 3);
        l.setBlock(base.above(3), Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState(), 3);
        spawnDisplay(l, id, base);
        GemData.AltarRec rec = new GemData.AltarRec(); rec.id = id; rec.x = base.getX(); rec.y = base.getY(); rec.z = base.getZ(); rec.shrine = true;
        GemData.INSTANCE.altars.put(id, rec); GemData.save();
        GemMod.LOG.info("Mythic altar '{}' built at {} {} {}", id, rec.x, rec.y, rec.z);
    }

    /** the rotating weapon + the recipe text floating above the pillar */
    private static void spawnDisplay(ServerLevel l, String id, BlockPos base) {
        ItemEntity ie = new ItemEntity(l, base.getX() + .5, base.getY() + 4.4, base.getZ() + .5, new ItemStack(showItem(id)));
        ie.setNoGravity(true); ie.setUnlimitedLifetime(); ie.setPickUpDelay(32767);
        ie.setDeltaMovement(Vec3.ZERO); ie.addTag("gemmod_altar");
        l.addFreshEntity(ie);

        List<String> lines = new ArrayList<>();
        lines.add("§d§l" + title(id).toUpperCase() + " §7(Mythic)");
        for (String[] e : GemRecipes.MYTHIC.get(id)) lines.add("§f" + e[1] + "x " + new ItemStack(item(e[0])).getHoverName().getString());
        lines.add("§7Crouch + right-click the pillar");
        for (int i = 0; i < lines.size(); i++) {
            ArmorStand as = new ArmorStand(l, base.getX() + .5, base.getY() + 5.0 + (lines.size() - 1 - i) * 0.27, base.getZ() + .5);
            as.setInvisible(true); as.setNoGravity(true);
            as.setCustomName(Component.literal(lines.get(i))); as.setCustomNameVisible(true); as.addTag("gemmod_altar");
            l.addFreshEntity(as);
        }
    }

    /** Quartz shrine (7x7 platform, 4 lit corner pillars) with a coloured beacon beam next to the altar. */
    private static void buildShrine(ServerLevel l, String id, BlockPos b) {
        int y = b.getY(), cx = b.getX(), cz = b.getZ();
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            BlockPos floor = new BlockPos(cx + dx, y - 1, cz + dz);
            for (int h = 0; h <= 9; h++) {                                        // clear trees / hills above the platform
                if (dx == 0 && dz == 0 && h <= 3) continue;                       // keep the altar pillar itself
                BlockPos q = floor.above(1 + h);
                if (!l.getBlockState(q).isAir()) l.setBlock(q, Blocks.AIR.defaultBlockState(), 3);
            }
            l.setBlock(floor, Blocks.SMOOTH_QUARTZ.defaultBlockState(), 3);
            for (int d = 1; d <= 8; d++) {                                        // no floating edges on slopes
                BlockPos under = floor.below(d);
                if (l.getBlockState(under).isAir() || !l.getFluidState(under).isEmpty()) l.setBlock(under, Blocks.QUARTZ_BLOCK.defaultBlockState(), 3);
                else break;
            }
        }
        for (int sx : new int[]{-3, 3}) for (int sz : new int[]{-3, 3}) {         // corner pillars with lights
            for (int h = 0; h <= 3; h++) l.setBlock(new BlockPos(cx + sx, y + h, cz + sz), Blocks.QUARTZ_PILLAR.defaultBlockState(), 3);
            l.setBlock(new BlockPos(cx + sx, y + 4, cz + sz), Blocks.SEA_LANTERN.defaultBlockState(), 3);
        }
        for (int dx = 1; dx <= 3; dx++) for (int dz = -1; dz <= 1; dz++)         // beacon base (3x3 iron blocks)
            l.setBlock(new BlockPos(cx + dx, y - 1, cz + dz), Blocks.IRON_BLOCK.defaultBlockState(), 3);
        l.setBlock(new BlockPos(cx + 2, y, cz), Blocks.BEACON.defaultBlockState(), 3);
        // coloured glass on top tints the beam: white for the Scythe, purple for the Poison Sword
        l.setBlock(new BlockPos(cx + 2, y + 1, cz), BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(id.equals("scythe") ? "white_stained_glass" : "purple_stained_glass")).defaultBlockState(), 3);
    }

    private static Item item(String id) { return BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(id)); }

    private static GemData.AltarRec altarAt(BlockPos pos) {
        for (GemData.AltarRec a : GemData.INSTANCE.altars.values())
            if (Math.abs(pos.getX() - a.x) <= 1 && Math.abs(pos.getZ() - a.z) <= 1 && pos.getY() >= a.y && pos.getY() <= a.y + 6) return a;
        return null;
    }
    public static boolean isAltarBlock(BlockPos pos) { return altarAt(pos) != null; }

    public static InteractionResult tryForge(ServerPlayer p, BlockPos pos) {
        GemData.AltarRec a = altarAt(pos); if (a == null) return InteractionResult.PASS;
        if (GemData.INSTANCE.mythicsForged.contains(a.id)) { Abilities.msg(p, "This mythic has already been claimed."); return InteractionResult.FAIL; }
        List<String> missing = new ArrayList<>();
        for (String[] e : GemRecipes.MYTHIC.get(a.id)) {
            int need = Integer.parseInt(e[1]), have = 0; Item it = item(e[0]);
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) { ItemStack s = p.getInventory().getItem(i); if (s.is(it)) have += s.getCount(); }
            if (have < need) missing.add((need - have) + "x " + new ItemStack(it).getHoverName().getString());
        }
        if (!missing.isEmpty()) { p.sendSystemMessage(Component.literal("Missing: " + String.join(", ", missing)), true); return InteractionResult.FAIL; }
        for (String[] e : GemRecipes.MYTHIC.get(a.id)) {
            int need = Integer.parseInt(e[1]); Item it = item(e[0]);
            for (int i = 0; i < p.getInventory().getContainerSize() && need > 0; i++) {
                ItemStack s = p.getInventory().getItem(i);
                if (s.is(it)) { int t = Math.min(need, s.getCount()); s.shrink(t); need -= t; }
            }
        }
        ItemStack out = a.id.equals("scythe") ? GemItems.makeScythe(p.level()) : GemItems.makePoisonSword(p.level());
        if (!p.getInventory().add(out)) p.level().addFreshEntity(new ItemEntity(p.level(), p.getX(), p.getY() + 0.5, p.getZ(), out));
        GemData.INSTANCE.mythicsForged.add(a.id); GemData.save();
        Fx.p(p.level(), ParticleTypes.END_ROD, a.x + .5, a.y + 4.4, a.z + .5, 80, .5, .5, .5, .2);
        p.level().getServer().getPlayerList().broadcastSystemMessage(Component.literal(p.getName().getString() + " claimed the mythic " + title(a.id) + "!"), false);
        return InteractionResult.SUCCESS;
    }
}
