package com.gems.mod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** All 8 gems: ability 1, ability 2 and ultimate. */
public class Abilities {

    /** slot: 1, 2 or 3 (ultimate). Works with a gem in the offhand, or a mythic weapon in the main hand. */
    public static int use(ServerPlayer p, int slot) {
        Gem gem = GemItems.gemOf(p.getOffhandItem());
        if (gem == null) return Mythics.use(p, slot);
        if (Cooldowns.gemsDisabled(p)) { msg(p, "Your gem is nullified!"); return 0; }
        if (slot == 3) {
            var ult = GemItems.ULTIMATES.get(gem);
            if (!p.getInventory().contains(s -> s.is(ult))) { msg(p, "You need the " + gem.display + " Ultimate item in your inventory."); return 0; }
        }
        String key = gem.id() + ":" + slot;
        if (Cooldowns.onCooldown(p, key)) { msg(p, "That ability is on cooldown."); return 0; }
        if (!run(gem, slot, p)) { msg(p, gem.name(slot) + " had no valid target."); return 0; }
        Cooldowns.start(p, key, gem.text(gem.name(slot) + " cooldown"), gem.barColor, gem.cooldown(slot));
        p.sendSystemMessage(gem.text(gem.name(slot) + "!"), true);
        return 1;
    }

    /** push a velocity change to the client */
    static void sync(ServerPlayer t) { t.connection.send(new ClientboundSetEntityMotionPacket(t)); }

    static void msg(ServerPlayer p, String s) { p.sendSystemMessage(Component.literal(s), true); }

    private static boolean run(Gem g, int slot, ServerPlayer p) {
        return switch (g) {
            case BLACKHOLE -> slot == 1 ? nullify(p) : slot == 2 ? blackholeBeam(p) : domain(p);
            case SOLAR -> slot == 1 ? campfire(p) : slot == 2 ? byeBye(p) : solarflare(p);
            case CRYO -> slot == 1 ? cryoFreeze(p) : slot == 2 ? iceTouch(p) : absoluteZero(p);
            case AQUAMARINE -> slot == 1 ? waterBubble(p) : slot == 2 ? help(p) : solvent(p);
            case WHIRLWIND -> slot == 1 ? flashStep(p) : slot == 2 ? windProtection(p) : hurricane(p);
            case BLOOD -> slot == 1 ? heartStealer(p) : slot == 2 ? bite(p) : bloodMoon(p);
            case NOVA -> slot == 1 ? starryNight(p) : slot == 2 ? phase(p) : supernova(p);
            case RELIC -> slot == 1 ? chipper(p) : slot == 2 ? relish(p) : relicEnchantment(p);
        };
    }

    // ================================================================ helpers
    static List<ServerPlayer> enemies(ServerPlayer p, Vec3 c, double r) {
        return p.level().getEntitiesOfClass(ServerPlayer.class, new AABB(c.subtract(r, r, r), c.add(r, r, r)),
            t -> t != p && t.isAlive() && !t.isSpectator() && !GemMod.isTrusted(p, t) && t.position().add(0, 1, 0).distanceTo(c) <= r);
    }
    static List<ServerPlayer> enemiesNear(ServerPlayer p, double r) { return enemies(p, p.position().add(0, 1, 0), r); }

    /** Ability damage in HEARTS. Uses a damage type that ignores armor, Protection and resistance, so "3 hearts"
     *  really is 3 hearts even against full protected netherite. (Absorption hearts still soak it up.) */
    static final float DAMAGE_MULT = 1.0f;      // raise to make every ability hit harder
    static void hurt(ServerPlayer a, net.minecraft.world.entity.LivingEntity t, float hearts) {
        ServerLevel l = a.level();
        t.hurtServer(l, l.damageSources().sonicBoom(a), hearts * 2f * DAMAGE_MULT);
    }
    static ServerPlayer lookTarget(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        for (double d = 0.5; d <= range; d += 0.5) {
            Vec3 pt = eye.add(look.scale(d));
            for (ServerPlayer t : enemies(p, pt, 2.0)) if (t.getBoundingBox().inflate(0.35).contains(pt)) return t;
        }
        return null;
    }
    static void sphere(ServerLevel l, Vec3 c, double r, ParticleOptions o, int n) {
        for (int i = 0; i < n; i++) {
            double u = l.getRandom().nextDouble() * 2 - 1, th = l.getRandom().nextDouble() * Math.PI * 2, s = Math.sqrt(1 - u * u);
            Fx.p(l, o, c.x + r * s * Math.cos(th), c.y + r * u, c.z + r * s * Math.sin(th), 1, 0, 0, 0, 0);
        }
    }
    static void healArmor(ServerPlayer p, int amount) {
        for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack st = p.getItemBySlot(s);
            if (!st.isEmpty() && st.isDamaged()) st.setDamageValue(Math.max(0, st.getDamageValue() - amount));
        }
    }
    static void armorDamage(net.minecraft.world.entity.LivingEntity t, ServerLevel l, int amount) {
        for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack st = t.getItemBySlot(s);
            if (!st.isEmpty() && st.isDamageableItem()) st.hurtAndBreak(amount, l, null, i -> {});
        }
    }
    static ServerPlayer byId(ServerLevel l, UUID id) { return l.getServer().getPlayerList().getPlayer(id); }

    // ================================================================ BLACKHOLE
    static boolean nullify(ServerPlayer p) {                       // disable enemy gems in 10 blocks for 6s
        ServerLevel l = p.level(); Vec3 c = p.position().add(0, 1, 0);
        for (ServerPlayer t : enemiesNear(p, 10)) { Cooldowns.disableGems(t, 6); msg(t, "Your gem was nullified!"); }
        Scheduler.repeat(2, 120, i -> { sphere(l, c, 10, ParticleTypes.SQUID_INK, 40); Fx.ring(l, p.position(), ParticleTypes.SMOKE, 20, 2.5, 7, 0.2, 2.5);
            for (ServerPlayer t : enemies(p, p.position().add(0, 1, 0), 10)) if (!Cooldowns.gemsDisabled(t)) Cooldowns.disableGems(t, 6 - i / 10); }, null);
        return true;
    }
    static boolean blackholeBeam(ServerPlayer p) {                  // "Blackhole Continuity"
        ServerLevel l = p.level(); Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        for (double d = 1; d <= 30; d += 0.5) {
            Vec3 pt = eye.add(look.scale(d));
            Fx.p(l, ParticleTypes.SQUID_INK, pt.x, pt.y, pt.z, 3, .1, .1, .1, 0);
            Fx.p(l, Fx.dust(0x2A0A4A, 1.6f), pt.x, pt.y, pt.z, 2, .15, .15, .15, 0);
            var hit = enemies(p, pt, 1.3);
            if (!hit.isEmpty()) {
                ServerPlayer t = hit.get(0);
                hurt(p, t, 3f);
                t.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0));
                t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 3));
                break;
            }
        }
        return true;
    }
    /** Domain Expansion: 10 block dome enemies can't leave, a black hole hanging in the middle that hurts them
     *  (0.5 heart/s, 1 heart/s when close to it) and slows them. Lasts 15s. */
    static boolean domain(ServerPlayer p) {
        ServerLevel l = p.level(); Vec3 c = p.position().add(0, 1, 0);
        Vec3 hole = c.add(0, 3.5, 0);                                       // black hole centre (above your head, out of your face)
        Set<UUID> trapped = new HashSet<>();
        for (ServerPlayer t : enemies(p, c, 10)) trapped.add(t.getUUID());
        Scheduler.repeat(1, 300, i -> {
            if (i % 2 == 0) {
                sphere(l, c, 10, ParticleTypes.PORTAL, 120); sphere(l, c, 10, ParticleTypes.END_ROD, 10);          // the barrier
                Fx.p(l, Fx.dust(0x050505, 1.8f), hole.x, hole.y, hole.z, 30, .35, .35, .35, 0);                      // dark core
                for (int k = 0; k < 8; k++) {                                                                       // spinning purple disc
                    double ang = i * 0.35 + k * 0.785, r = 1.8 + (k % 3) * 0.7;
                    Fx.p(l, Fx.dust(0x8A2BE2, 0.8f), hole.x + Math.cos(ang) * r, hole.y + 0.1, hole.z + Math.sin(ang) * r, 1, 0, 0, 0, 0);
                    Fx.p(l, ParticleTypes.PORTAL, hole.x + Math.cos(ang) * r, hole.y, hole.z + Math.sin(ang) * r, 1, 0, 0, 0, 0.2);
                }
            }
            if (i % 10 == 0) for (ServerPlayer t : enemies(p, c, 10)) t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 1));   // Slowness II
            if (i % 20 == 0) for (ServerPlayer t : enemies(p, c, 10)) {
                boolean close = t.position().add(0, 1, 0).distanceTo(hole) <= 4.5;                                  // near the middle
                hurt(p, t, close ? 1f : 0.5f);
            }
            for (UUID u : trapped) {                                                                                // nobody leaves
                ServerPlayer t = byId(l, u); if (t == null) continue;
                Vec3 d = t.position().add(0, 1, 0).subtract(c); double dist = d.length();
                if (dist > 9.2) { Vec3 in = c.add(d.scale(8.8 / dist)).subtract(0, 1, 0); t.teleportTo(in.x, in.y, in.z); t.setDeltaMovement(Vec3.ZERO); sync(t); }
            }
        }, null);
        return true;
    }

    // ================================================================ SOLAR
    static boolean campfire(ServerPlayer p) {                       // "Cozy Campfire": removes water in 5 blocks for 3s
        ServerLevel l = p.level(); BlockPos o = p.blockPosition();
        Scheduler.repeat(2, 60, i -> {
            Vec3 c = p.position();
            Fx.ring(l, c, ParticleTypes.FLAME, 25, 1.8, 5, 0.1, 0.8);
            Fx.ring(l, c, ParticleTypes.CAMPFIRE_COSY_SMOKE, 6, 1.8, 5, 0.3, 1.5);
            BlockPos b = p.blockPosition();
            for (int x = -5; x <= 5; x++) for (int y = -5; y <= 5; y++) for (int z = -5; z <= 5; z++) {
                BlockPos q = b.offset(x, y, z);
                if (q.distSqr(b) <= 25 && l.getFluidState(q).is(FluidTags.WATER)) l.setBlock(q, Blocks.AIR.defaultBlockState(), 3);
            }
        }, null);
        return true;
    }
    static boolean byeBye(ServerPlayer p) {                         // strip an enemy's fire resistance once
        ServerPlayer t = lookTarget(p, 20); if (t == null) return false;
        t.removeEffect(MobEffects.FIRE_RESISTANCE);
        Fx.p(p.level(), ParticleTypes.LARGE_SMOKE, t.getX(), t.getY() + 1, t.getZ(), 25, .3, .6, .3, .02);
        return true;
    }
    static boolean solarflare(ServerPlayer p) {                     // fire ball, 5 hearts
        ServerLevel l = p.level(); Vec3 dir = p.getLookAngle().normalize();
        Vec3[] pos = {p.getEyePosition().add(dir.scale(3.5))}; boolean[] done = {false};
        Scheduler.repeat(1, 50, i -> {
            if (done[0]) return;
            pos[0] = pos[0].add(dir.scale(0.9));
            Vec3 c = pos[0];
            Fx.p(l, Fx.dust(0xFF5A00, 1.6f), c.x, c.y, c.z, 25, .5, .5, .5, 0);
            Fx.p(l, Fx.dust(0xFFC800, 1.1f), c.x, c.y, c.z, 15, .35, .35, .35, 0);
            Fx.p(l, ParticleTypes.FLAME, c.x, c.y, c.z, 8, .4, .4, .4, .02);
            var hit = enemies(p, c, 1.8);
            if (!hit.isEmpty() || !l.getBlockState(BlockPos.containing(c)).isAir()) {
                for (ServerPlayer t : enemies(p, c, 2.5)) hurt(p, t, 5f);
                Fx.p(l, ParticleTypes.EXPLOSION, c.x, c.y, c.z, 3, .5, .5, .5, 0);
                done[0] = true;
            }
        }, null);
        return true;
    }

    // ================================================================ CRYO
    static boolean cryoFreeze(ServerPlayer p) {                     // Freezing + Slowness II for 3s
        ServerPlayer t = lookTarget(p, 8); if (t == null) return false;
        t.setTicksFrozen(t.getTicksRequiredToFreeze() + 60);
        t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1));
        Fx.p(p.level(), ParticleTypes.SNOWFLAKE, t.getX(), t.getY() + 1, t.getZ(), 30, .4, .6, .4, .05);
        return true;
    }
    static boolean iceTouch(ServerPlayer p) {                       // 15s: right-click packed ice to raise freeze chance
        Flags.set(p, "icetouch", 300); Flags.reset(p, "ice_clicks");
        p.sendSystemMessage(Gem.CRYO.text("Ice Touch (15s): right-click with packed ice in hand, or click packed ice blocks. 5 = 10%, 10+ = 40%"), true);
        return true;
    }
    static boolean absoluteZero(ServerPlayer p) {                   // Absolute 0: frozen in place 6s, can still be hit, can still eat gapples
        ServerPlayer t = lookTarget(p, 20); if (t == null) return false;
        ServerLevel l = p.level(); Vec3 at = t.position(); UUID id = t.getUUID();
        Flags.set(t, "frozen", 120);
        BlockParticleOption ice = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState());
        Scheduler.repeat(1, 120, i -> {
            ServerPlayer x = byId(l, id); if (x == null) return;
            if (x.position().distanceToSqr(at) > 0.01) x.teleportTo(at.x, at.y, at.z);
            x.setDeltaMovement(Vec3.ZERO); sync(x);
            x.setTicksFrozen(x.getTicksRequiredToFreeze() + 5);
            for (double y = 0; y < 2.4; y += .3) Fx.p(l, ice, at.x, at.y + y, at.z, 4, .45, 0, .45, 0);
            Fx.p(l, ParticleTypes.SNOWFLAKE, at.x, at.y + 1, at.z, 3, .5, 1, .5, 0);
        }, () -> Flags.clear(t, "frozen"));
        return true;
    }

    // ================================================================ AQUAMARINE
    static boolean waterBubble(ServerPlayer p) {                    // invincible until crit 6 times (20s safety cap)
        ServerLevel l = p.level();
        Flags.set(p, "bubble", 400); Flags.reset(p, "bubble_crits");
        Scheduler.repeat(3, 400, i -> {
            if (!Flags.active(p, "bubble")) return;
            sphere(l, p.position().add(0, 1, 0), 2.3, ParticleTypes.BUBBLE, 25);
            sphere(l, p.position().add(0, 1, 0), 2.3, ParticleTypes.SPLASH, 10);
        }, null);
        return true;
    }
    static boolean help(ServerPlayer p) {                           // "Help!": water cube, enemies sink, heal 2 hearts
        ServerLevel l = p.level(); BlockPos o = p.blockPosition();
        Map<BlockPos, BlockState> saved = new HashMap<>();
        for (int x = -5; x <= 5; x++) for (int y = -5; y <= 5; y++) for (int z = -5; z <= 5; z++) {
            BlockPos q = o.offset(x, y, z); BlockState s = l.getBlockState(q);
            if ((s.isAir() || s.canBeReplaced()) && !s.is(Blocks.WATER)) { saved.put(q, s); l.setBlock(q, Blocks.WATER.defaultBlockState(), 3); }
        }
        p.heal(4f);
        Vec3 c = Vec3.atCenterOf(o);
        Scheduler.repeat(2, 100, i -> {
            for (ServerPlayer t : enemies(p, c, 9)) {
                Vec3 m = t.getDeltaMovement(); t.setDeltaMovement(m.x * .5, -0.5, m.z * .5); sync(t);
            }
        }, () -> saved.forEach((q, s) -> { if (l.getBlockState(q).is(Blocks.WATER)) l.setBlock(q, s, 3); }));
        return true;
    }
    static boolean solvent(ServerPlayer p) {                        // Universal Solvent
        ServerLevel l = p.level();
        Scheduler.repeat(2, 200, i -> {
            Vec3 c = p.position().add(0, 1, 0);
            sphere(l, c, 10, ParticleTypes.BUBBLE, 60); sphere(l, c, 10, ParticleTypes.RAIN, 20);
            if (i % 20 == 0) for (ServerPlayer t : enemies(p, c, 10)) hurt(p, t, 0.5f);          // 0.5 hearts / 2s
        }, () -> {
            Vec3 c = p.position().add(0, 1, 0);
            sphere(l, c, 10, ParticleTypes.SPLASH, 200); Fx.ring(l, p.position(), ParticleTypes.EXPLOSION, 6, 3.5, 8, 0.3, 3);
            for (ServerPlayer t : enemies(p, c, 10)) hurt(p, t, 4f);                              // burst: 4 hearts
        });
        return true;
    }

    // ================================================================ WHIRLWIND
    static boolean flashStep(ServerPlayer p) {                      // dash 5-8 blocks, stops at first enemy, 1 heart
        Vec3 dir = p.getLookAngle().normalize(), start = p.position();
        double dist = 8; ServerPlayer hit = null;
        outer:
        for (double d = 1; d <= 8; d += 0.5) {
            Vec3 pt = start.add(dir.scale(d)).add(0, 1, 0);
            for (ServerPlayer t : enemies(p, pt, 2)) if (t.getBoundingBox().inflate(0.4).contains(pt)) { hit = t; dist = Math.max(1, d - 1); break outer; }
        }
        Vec3 dest = start.add(dir.scale(dist));
        Fx.p(p.level(), ParticleTypes.CLOUD, start.x, start.y + 1, start.z, 30, .3, .5, .3, .1);
        p.teleportTo(dest.x, dest.y, dest.z);
        if (hit != null) hurt(p, hit, 1f);
        return true;
    }
    static boolean windProtection(ServerPlayer p) {                 // knock away ~5 blocks, then launch ~10 up
        ServerLevel l = p.level(); Fx.ring(l, p.position(), ParticleTypes.CLOUD, 60, 1.8, 5.5, 0.2, 2.5);
        for (ServerPlayer t : enemiesNear(p, 6)) {
            Vec3 away = t.position().subtract(p.position()).multiply(1, 0, 1); away = away.lengthSqr() < 1e-4 ? p.getLookAngle().multiply(1, 0, 1) : away.normalize();
            t.setDeltaMovement(away.x * 1.6, 0.4, away.z * 1.6); sync(t);
            Vec3 fa = away; UUID id = t.getUUID();
            Scheduler.later(6, () -> { ServerPlayer x = byId(l, id); if (x != null) { x.setDeltaMovement(0, 1.9, 0); sync(x); } });
        }
        return true;
    }
    static boolean hurricane(ServerPlayer p) {                      // tornado: lifts enemies, 1 heart/s, 5 durability / rotation
        ServerLevel l = p.level(); Vec3 c = p.position();
        Scheduler.repeat(1, 300, i -> {
            for (double y = 0; y <= 10; y += 1.0) {
                double r = 3.5 + y * 0.45, a = i * 0.35 + y * 0.9;
                for (int k = 0; k < 3; k++) { double aa = a + k * 2.09;
                    Fx.p(l, ParticleTypes.CLOUD, c.x + Math.cos(aa) * r, c.y + y, c.z + Math.sin(aa) * r, 1, 0, 0, 0, 0); }
                if (i % 4 == 0) Fx.p(l, ParticleTypes.POOF, c.x + Math.cos(a) * r, c.y + y, c.z + Math.sin(a) * r, 1, .2, .2, .2, 0);
            }
            for (ServerPlayer t : enemies(p, c.add(0, 5, 0), 10.5)) {
                double ang = i * 0.3, tx = c.x + Math.cos(ang) * 3.2, tz = c.z + Math.sin(ang) * 3.2, ty = c.y + 6;
                t.setDeltaMovement((tx - t.getX()) * .25, (ty - t.getY()) * .25, (tz - t.getZ()) * .25);
                sync(t); t.fallDistance = 0;
                if (i % 20 == 0) hurt(p, t, 1f);
                if (i % 40 == 0) armorDamage(t, l, 5);
            }
        }, null);
        return true;
    }

    // ================================================================ BLOOD
    static final Identifier STEAL = Identifier.fromNamespaceAndPath(GemMod.ID, "heart_steal");
    static boolean heartStealer(ServerPlayer p) {                   // steal 2 hearts for 5s
        ServerPlayer t = lookTarget(p, 8); if (t == null) return false;
        AttributeInstance ta = t.getAttribute(Attributes.MAX_HEALTH), pa = p.getAttribute(Attributes.MAX_HEALTH);
        ta.addOrUpdateTransientModifier(new AttributeModifier(STEAL, -4.0, AttributeModifier.Operation.ADD_VALUE));
        pa.addOrUpdateTransientModifier(new AttributeModifier(STEAL, 4.0, AttributeModifier.Operation.ADD_VALUE));
        p.heal(4f);
        Fx.p(p.level(), Fx.dust(0xAA0000, 1.4f), t.getX(), t.getY() + 1, t.getZ(), 30, .4, .6, .4, 0);
        Scheduler.later(100, () -> { ta.removeModifier(STEAL); pa.removeModifier(STEAL); });
        return true;
    }
    static boolean bite(ServerPlayer p) {                           // 2 hearts + glowing 6s in 5 blocks, refresh Strength I
        for (ServerPlayer t : enemiesNear(p, 5)) { hurt(p, t, 2f); t.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120, 0)); }
        p.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 20 * 60, 0));
        Fx.ring(p.level(), p.position(), Fx.dust(0xAA0000, 1.0f), 40, 2.0, 5, 0.2, 2.2);
        return true;
    }
    static boolean bloodMoon(ServerPlayer p) {                      // 10s: +2 hearts, enemy Strength removed, explodes at the end
        ServerLevel l = p.level();
        Flags.set(p, "bloodmoon", 210);
        AttributeInstance pa = p.getAttribute(Attributes.MAX_HEALTH);
        Identifier id = Identifier.fromNamespaceAndPath(GemMod.ID, "bloodmoon");
        pa.addOrUpdateTransientModifier(new AttributeModifier(id, 4.0, AttributeModifier.Operation.ADD_VALUE)); p.heal(4f);
        Scheduler.repeat(2, 200, i -> {
            Vec3 m = p.position().add(0, 3.4, 0);
            for (int k = 0; k < 14; k++) { double a = k / 14.0 * Math.PI * 2;
                Fx.p(l, Fx.dust(0xB00010, 0.9f), m.x + Math.cos(a) * .6, m.y + Math.sin(a) * .6, m.z, 1, 0, 0, 0, 0); }
            for (ServerPlayer t : enemies(p, p.position().add(0, 1, 0), 40)) t.removeEffect(MobEffects.STRENGTH);
        }, () -> {
            Vec3 c = p.position().add(0, 1, 0);
            Fx.ring(l, p.position(), ParticleTypes.EXPLOSION, 5, 3, 6, 0.3, 3);
            sphere(l, c, 6, Fx.dust(0xB00010, 1.2f), 100);
            for (ServerPlayer t : enemies(p, c, 6)) { hurt(p, t, 3f); t.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0)); t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1)); }
            pa.removeModifier(id);
        });
        return true;
    }

    // ================================================================ NOVA
    static boolean starryNight(ServerPlayer p) {                    // instant: full saturation, enemies in 5 glow 6s
        ServerLevel l = p.level();
        p.getFoodData().setFoodLevel(20); p.getFoodData().setSaturation(20f);
        for (ServerPlayer t : enemiesNear(p, 5)) t.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120, 0));
        sphere(l, p.position().add(0, 1, 0), 5, ParticleTypes.END_ROD, 80);
        return true;
    }
    static boolean phase(ServerPlayer p) {                          // 10s: walk through cobwebs, 50% of hits miss
        ServerLevel l = p.level(); Flags.set(p, "phase", 200);
        Map<BlockPos, BlockState> hidden = new HashMap<>();
        Scheduler.repeat(1, 200, i -> {
            BlockPos b = p.blockPosition();
            for (int x = -2; x <= 2; x++) for (int y = -1; y <= 3; y++) for (int z = -2; z <= 2; z++) {
                BlockPos q = b.offset(x, y, z); BlockState s = l.getBlockState(q);
                if (s.is(Blocks.COBWEB)) { hidden.put(q, s); l.setBlock(q, Blocks.AIR.defaultBlockState(), 3); }
            }
            if (i % 4 == 0) Fx.ring(l, p.position(), ParticleTypes.PORTAL, 10, 1.6, 3, 0.1, 2.2);
        }, () -> hidden.forEach((q, s) -> { if (l.getBlockState(q).isAir()) l.setBlock(q, s, 3); }));
        return true;
    }
    static final Map<UUID, ServerBossEvent> NOVA_BARS = new HashMap<>();
    static boolean supernova(ServerPlayer p) {                      // blast 1 now, blast 2 after 5 crits
        ServerLevel l = p.level(); Vec3 c = p.position().add(0, 1, 0);
        for (ServerPlayer t : enemies(p, c, 5)) hurt(p, t, 3f);
        Fx.ring(l, p.position(), ParticleTypes.EXPLOSION, 6, 3, 5, 0.3, 2.5); sphere(l, c, 5, Fx.dust(0xB040FF, 1.2f), 100);
        Flags.set(p, "supernova", 600); Flags.reset(p, "nova_crits");
        ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Gem.NOVA.text("SuperNova - crits needed"), BossEvent.BossBarColor.PINK, BossEvent.BossBarOverlay.NOTCHED_6);
        bar.setProgress(0f); bar.addPlayer(p); NOVA_BARS.put(p.getUUID(), bar);
        Scheduler.repeat(2, 600, i -> {
            if (!Flags.active(p, "supernova")) return;
            int n = Flags.count(p, "nova_crits");
            Fx.ring(l, p.position(), Fx.dust(n >= 3 ? 0xE9B0FF : 0xB040FF, 0.7f + n * .12f), 4 + n * 4, 1.8, 2.8, 0.1, 2.2);
        }, () -> { Flags.clear(p, "supernova"); var b = NOVA_BARS.remove(p.getUUID()); if (b != null) b.removeAllPlayers(); });
        return true;
    }
    static void supernovaCrit(ServerPlayer p) {
        int n = Flags.inc(p, "nova_crits"); var bar = NOVA_BARS.get(p.getUUID());
        if (bar != null) bar.setProgress(Math.min(1f, n / 5f));
        if (n >= 5) {
            ServerLevel l = p.level(); Vec3 c = p.position().add(0, 1, 0);
            sphere(l, c, 5, Fx.dust(0xE9B0FF, 1.5f), 200); Fx.ring(l, p.position(), ParticleTypes.EXPLOSION, 6, 3, 5, 0.3, 2.5);
            for (ServerPlayer t : enemies(p, c, 5)) hurt(p, t, 5f);
            Flags.clear(p, "supernova"); if (bar != null) { bar.removeAllPlayers(); NOVA_BARS.remove(p.getUUID()); }
        }
    }

    // ================================================================ RELIC
    static boolean chipper(ServerPlayer p) { Flags.set(p, "chipper", 100); p.sendSystemMessage(Gem.RELIC.text("Chipper: +2 armor durability per hit for 5s"), true); return true; }
    static boolean relish(ServerPlayer p) {                         // 7s: golden-apple effects +5s, armor +15 durability once
        Flags.set(p, "relish", 140); Flags.reset(p, "relish_heal"); p.sendSystemMessage(Gem.RELIC.text("Relic Relish: eat a golden apple!"), true); return true;
    }
    static boolean relicEnchantment(ServerPlayer p) {               // 14s: enemy golden apples fail 45% of the time
        for (ServerPlayer t : enemiesNear(p, 32)) { Flags.set(t, "unfortune", 280); Fx.p(p.level(), ParticleTypes.HAPPY_VILLAGER, t.getX(), t.getY() + 2, t.getZ(), 15, .4, .3, .4, 0); }
        ServerLevel l = p.level();
        Scheduler.repeat(5, 280, i -> Fx.ring(l, p.position(), ParticleTypes.ENCHANT, 15, 1.8, 3.5, 0.5, 2.5), null);
        return true;
    }
}
