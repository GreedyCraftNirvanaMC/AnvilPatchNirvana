package com.gctn.anvilpatchnirvana.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.client.gui.screens.inventory.ItemCombinerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AnvilMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AnvilScreen.class)
abstract class AnvilScreenMixin extends ItemCombinerScreen<AnvilMenu> {
    protected AnvilScreenMixin(AnvilMenu menu, Inventory inventory, Component title, ResourceLocation texture) {
        super(menu, inventory, title, texture);
    }

    // 原版在绘制文字时单独检查 40 级。有产物时始终走实际价格分支，
    // 由结果槽的 mayPickup 保留经验不足时的红字，不改变玩家能力和服务端取物条件。
    @ModifyExpressionValue(method = "renderLabels", at = @At(value = "FIELD",
            target = "Lnet/minecraft/world/entity/player/Abilities;instabuild:Z"))
    private boolean anvilpatchnirvana$showResultCost(boolean creative) {
        return creative || menu.getSlot(AnvilMenu.RESULT_SLOT).hasItem();
    }

    // 费用与物品栏标题共用一行。按当前字体和译文测量，只有重叠时才换用短标签。
    @ModifyExpressionValue(method = "renderLabels", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/chat/Component;translatable(Ljava/lang/String;[Ljava/lang/Object;)Lnet/minecraft/network/chat/MutableComponent;"))
    private MutableComponent anvilpatchnirvana$fitCostLabel(MutableComponent label) {
        int titleEnd = inventoryLabelX + font.width(playerInventoryTitle);
        int available = imageWidth - 10 - titleEnd - 4;
        if (font.width(label) <= available) {
            return label;
        }
        return Component.translatable("anvilpatchnirvana.cost.short", menu.getCost());
    }
}
