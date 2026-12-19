package com.gems.mod.mixin;

import com.gems.mod.Rituals;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Taking a gem out of the crafting result slot starts the ritual instead of handing over the gem. */
@Mixin(ResultSlot.class)
public abstract class ResultSlotMixin {
    @Inject(method = "onTake", at = @At("HEAD"))
    private void gemmod$craft(Player player, ItemStack stack, CallbackInfo ci) {
        if (player instanceof ServerPlayer sp) Rituals.onCrafted(sp, stack);
    }
}
