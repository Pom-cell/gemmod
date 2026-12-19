package com.gems.mod;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import java.util.*;

/** Passives + every hook into vanilla events (damage, item use, block use). */
public class Events {
    static final Random RNG = new Random();
    static final Identifier BLOOD_HEARTS = Identifier.fromNamespaceAndPath(GemMod.ID, "blood_hearts");

    public static Gem held(ServerPlayer p) {
        if (Cooldowns.gemsDisabled(p)) return null;
        return GemItems.gemOf(p.getOffhandItem());
    }

    public static boolean isCrit(ServerPlayer a) {
        return a.fallDistance > 0 && !a.onGround() && !a.onClimbable() && !a.isInWater() && !a.hasEffect(MobEffects.BLINDNESS) && !a.isPassenger();
    }


    /** Ice Touch: one "ice click" (optionally consuming the packed ice the player is holding) */
    static void iceClick(ServerPlayer p, ItemStack consume) {
        if (consume != null && !p.isCreative()) consume.shrink(1);
        int n = Math.min(20, Flags.inc(p, "ice_clicks"));
        p.sendSystemMessage(Gem.CRYO.text("Ice Touch: " + n + "/20 (" + (n >= 10 ? 40 : n >= 5 ? 10 : 0) + "% freeze chance)"), true);
    }

    private static void passive(ServerPlayer p, Holder<MobEffect> e, int amp) {
        p.addEffect(new MobEffectInstance(e, 40, amp, true, false, true));
    }

    // ---------------------------------------------------------------- registration
    public static void register() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayer v0 && source.getEntity() instanceof ServerPlayer a0 && !source.is(DamageTypes.SONIC_BOOM)
                    && Flags.active(v0, "nohit:" + a0.getUUID())) return false;                         // Body Poison: weapon hits are blocked
            if (!(entity instanceof ServerPlayer v)) return true;
            Gem g = held(v);
            if (g == Gem.WHIRLWIND && source.is(DamageTypeTags.IS_FALL)) return false;                 // no fall damage
            if (g == Gem.NOVA && source.is(DamageTypeTags.IS_EXPLOSION)) return false;                 // explosion immunity
            if (Flags.active(v, "phase") && source.getEntity() != null && RNG.nextBoolean()) {         // Phase: 50% miss
                Fx.p(v.level(), ParticleTypes.POOF, v.getX(), v.getY() + 1, v.getZ(), 6, .3, .5, .3, .02);
                return false;
            }
            if (Flags.active(v, "bubble")) {                                                            // Water Bubble
                if (source.getEntity() instanceof ServerPlayer a && isCrit(a)) {
                    if (Flags.inc(v, "bubble_crits") >= 6) {
                        Flags.clear(v, "bubble");
                        ServerLevel l = v.level();
                        a.hurtServer(l, l.damageSources().playerAttack(v), 4f);                         // 2 hearts to the last crit dealer
                        Fx.ring(l, v.position(), ParticleTypes.BUBBLE_POP, 50, 1.8, 3.5, 0.2, 2.2);
                    }
                }
                return false;
            }
            return true;
        });

        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
            if (!(source.getEntity() instanceof ServerPlayer a)) return;
            Gem g = held(a);
            if (g == Gem.BLACKHOLE && RNG.nextInt(100) < 5) victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 0));
            if (Flags.active(a, "icetouch")) {
                int n = Flags.count(a, "ice_clicks");
                int chance = n >= 10 ? 40 : n >= 5 ? 10 : 0;
                if (RNG.nextInt(100) < chance) { victim.setTicksFrozen(victim.getTicksRequiredToFreeze() + 80); Fx.p(a.level(), ParticleTypes.SNOWFLAKE, victim.getX(), victim.getY() + 1, victim.getZ(), 20, .3, .5, .3, .05); }
            }
            ItemStack main = a.getMainHandItem();
            if (main.is(GemItems.SCYTHE) && RNG.nextInt(100) < 5) victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0));
            if (main.is(GemItems.POISON_SWORD) && RNG.nextInt(100) < 30) victim.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 0));
            if (Flags.active(a, "dualwield") && RNG.nextInt(100) < 10) {                               // web on the enemy's feet
                var pos = victim.blockPosition(); ServerLevel l = a.level();
                if (l.getBlockState(pos).isAir()) { l.setBlock(pos, Blocks.COBWEB.defaultBlockState(), 3);
                    Scheduler.later(100, () -> { if (l.getBlockState(pos).is(Blocks.COBWEB)) l.setBlock(pos, Blocks.AIR.defaultBlockState(), 3); }); }
            }
            if (Flags.active(a, "chipper")) for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                ItemStack st = victim.getItemBySlot(s);
                if (!st.isEmpty() && st.isDamageableItem()) st.hurtAndBreak(2, a.level(), null, item -> {});
            }
            if (Flags.active(a, "supernova") && victim instanceof ServerPlayer && isCrit(a)) Abilities.supernovaCrit(a);
        });

        // Dual Wield: every swing is a critical hit while the ability lasts (vanilla crit rules need a falling,
        // non-sprinting attacker, so we fake that for the single swing and restore it at the end of the tick)
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (player instanceof ServerPlayer p0 && entity instanceof ServerPlayer v0 && Flags.active(v0, "nohit:" + p0.getUUID())) {
                Abilities.msg(p0, "You can't swing at them right now!");
                return InteractionResult.FAIL;                                                          // Body Poison: no swinging at the user
            }
            if (player instanceof ServerPlayer p && Flags.active(p, "dualwield") && entity instanceof LivingEntity) {
                boolean sprinting = p.isSprinting();
                var oldFall = p.fallDistance;
                p.setSprinting(false);
                p.setOnGround(false);
                if (!(oldFall > 0)) p.fallDistance = 1;
                Scheduler.later(0, () -> { if (sprinting) p.setSprinting(true); p.fallDistance = oldFall; });
            }
            return InteractionResult.PASS;
        });

        UseItemCallback.EVENT.register((player, level, hand) -> {
            if (!(player instanceof ServerPlayer p)) return InteractionResult.PASS;
            ItemStack s = player.getItemInHand(hand);
            if (hand == InteractionHand.MAIN_HAND && s.is(Items.PACKED_ICE) && Flags.active(p, "icetouch")) { iceClick(p, s); return InteractionResult.FAIL; }
            boolean apple = s.is(Items.GOLDEN_APPLE) || s.is(Items.ENCHANTED_GOLDEN_APPLE);
            if (Flags.active(p, "frozen") && !apple) return InteractionResult.FAIL;                    // Absolute 0: can only eat golden apples
            if (apple && Flags.active(p, "unfortune") && RNG.nextInt(100) < 45) {                       // Relic Enchantment
                p.sendSystemMessage(Component.literal("unfortune strikes").withStyle(net.minecraft.ChatFormatting.GREEN), true);
                level.playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.ENDERMAN_TELEPORT, net.minecraft.sounds.SoundSource.PLAYERS, .5f, .5f);
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });

        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (!(player instanceof ServerPlayer p)) return InteractionResult.PASS;
            if (Flags.active(p, "frozen") && p.getItemInHand(hand).getItem() instanceof BlockItem) return InteractionResult.FAIL;  // can't place
            if (hand == InteractionHand.MAIN_HAND && Flags.active(p, "icetouch")) {
                ItemStack heldItem = p.getItemInHand(hand);
                if (heldItem.is(Items.PACKED_ICE)) { iceClick(p, heldItem); return InteractionResult.FAIL; }           // uses up the ice, no placing
                if (level.getBlockState(hit.getBlockPos()).is(Blocks.PACKED_ICE)) iceClick(p, null);                    // clicking a placed packed ice block
            }
            if (hand == InteractionHand.MAIN_HAND && p.isShiftKeyDown() && Mythics.isAltarBlock(hit.getBlockPos())) return Mythics.tryForge(p, hit.getBlockPos());
            return InteractionResult.PASS;
        });
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (player instanceof ServerPlayer p && p.isShiftKeyDown() && hand == InteractionHand.MAIN_HAND && Mythics.isAltarBlock(entity.blockPosition()))
                return Mythics.tryForge(p, entity.blockPosition());
            return InteractionResult.PASS;
        });
    }

    // ---------------------------------------------------------------- per-tick work
    private static final Map<UUID, Map<Holder<MobEffect>, Integer>> LAST = new HashMap<>();

    public static void tick(MinecraftServer server) {
        long t = server.getTickCount();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Gem g = held(p);
            if (t % 10 == 0) {
                if (g == Gem.SOLAR) passive(p, MobEffects.FIRE_RESISTANCE, 0);
                if (g == Gem.CRYO) passive(p, MobEffects.SPEED, 0);
                if (g == Gem.AQUAMARINE) { passive(p, MobEffects.WATER_BREATHING, 0); passive(p, MobEffects.DOLPHINS_GRACE, 0); }
                if (g == Gem.RELIC) passive(p, MobEffects.HERO_OF_THE_VILLAGE, 9);
                AttributeInstance hp = p.getAttribute(Attributes.MAX_HEALTH);
                if (hp != null) {
                    if (g == Gem.BLOOD && !hp.hasModifier(BLOOD_HEARTS)) hp.addTransientModifier(new AttributeModifier(BLOOD_HEARTS, 4.0, AttributeModifier.Operation.ADD_VALUE));
                    if (g != Gem.BLOOD && hp.hasModifier(BLOOD_HEARTS) && !Flags.active(p, "bloodmoon")) hp.removeModifier(BLOOD_HEARTS);
                }
            }
            // golden-apple effect extensions (Nova +2s, Relic Relish +5s)
            int bonus = (g == Gem.NOVA ? 40 : 0) + (Flags.active(p, "relish") ? 100 : 0);
            var last = LAST.computeIfAbsent(p.getUUID(), k -> new HashMap<>());
            for (Holder<MobEffect> e : List.of(MobEffects.REGENERATION, MobEffects.ABSORPTION, MobEffects.RESISTANCE, MobEffects.FIRE_RESISTANCE)) {
                MobEffectInstance inst = p.getEffect(e);
                if (inst == null || inst.isAmbient()) { last.remove(e); continue; }
                int cur = inst.getDuration(), prev = last.getOrDefault(e, 0);
                if (cur > prev + 5 && bonus > 0) {
                    p.addEffect(new MobEffectInstance(e, cur + bonus, inst.getAmplifier(), false, inst.isVisible(), inst.showIcon()));
                    cur += bonus;
                    if (Flags.active(p, "relish") && Flags.count(p, "relish_heal") == 0) { Flags.inc(p, "relish_heal"); Abilities.healArmor(p, 15); }
                }
                last.put(e, cur);
            }
        }
    }
}
