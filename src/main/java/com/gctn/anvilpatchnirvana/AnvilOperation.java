package com.gctn.anvilpatchnirvana;

import javax.annotation.Nullable;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringUtil;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.neoforge.event.AnvilUpdateEvent;

final class AnvilOperation {
    private final ItemStack left;
    private final ItemStack right;
    private final ItemStack output;
    private long workCost;
    private int materials;
    private boolean enchanting;

    private AnvilOperation(ItemStack left, ItemStack right) {
        this.left = left;
        this.right = right;
        this.output = left.copy();
    }

    static void onUpdate(AnvilUpdateEvent event) {
        // 尊重其他模组提供的配方。与原模组一致，右槽为空时交给原版处理单独改名。
        if (!event.getOutput().isEmpty() || event.getRight().isEmpty()
                || !EnchantmentHelper.canStoreEnchantments(event.getLeft())) {
            return;
        }
        new AnvilOperation(event.getLeft(), event.getRight()).apply(event);
    }

    private void apply(AnvilUpdateEvent event) {
        if (left.isDamageableItem() && left.getItem().isValidRepairItem(left, right)) {
            if (!repairWithMaterials()) {
                return;
            }
        } else {
            boolean book = right.has(DataComponents.STORED_ENCHANTMENTS);
            if (!book) {
                if (!left.is(right.getItem()) || !left.isDamageableItem()) {
                    return;
                }
                combineDurability();
            }
            // 右槽消耗量为零会使原版清空整格。可堆叠的附魔书每次只应消耗一本。
            materials = 1;
            if (!mergeEnchantments(book, event.getPlayer().getAbilities().instabuild)) {
                return;
            }
        }

        boolean renameOnly = workCost == 0;
        if (rename(event.getName())) {
            workCost++;
        }
        if (workCost == 0) {
            return;
        }

        AnvilConfig.CostIncrease mode = AnvilConfig.COST_INCREASE.get();
        int leftPenalty = left.getOrDefault(DataComponents.REPAIR_COST, 0);
        int rightPenalty = right.getOrDefault(DataComponents.REPAIR_COST, 0);
        // 在 21.1.268 中，事件在原版相加两侧的 REPAIR_COST 之前触发，默认费用仍为零。
        // 先按 long 合计，避免高惩罚物品溢出后绕过等级限制。
        long priorWork = event.getCost() != 0 ? event.getCost() : (long) leftPenalty + rightPenalty;
        long cost = workCost + (mode.chargePriorWork(enchanting) ? priorWork : 0);
        int cap = AnvilConfig.levelCap();
        if (renameOnly && cap >= 0) {
            cost = Math.min(cost, cap - 1L);
        }
        if (cost <= 0 || (cap >= 0 && cost >= cap)) {
            // 只返回空产物会让原版重新计算，导致低于 40 的自定义上限失效。
            event.setCanceled(true);
            return;
        }

        // 忽略历史费用并不清除物品上的数据，切换配置后仍能按原有惩罚计费。
        if (mode.increasePriorWork(enchanting)) {
            int penalty = Math.max(leftPenalty, rightPenalty);
            output.set(DataComponents.REPAIR_COST, renameOnly ? penalty : AnvilMenu.calculateIncreasedRepairCost(penalty));
        }
        event.setMaterialCost(materials);
        event.setCost(cost);
        event.setOutput(output);
    }

    private boolean repairWithMaterials() {
        int perItem = output.getMaxDamage() / 4;
        if (perItem <= 0) {
            return false;
        }
        while (output.getDamageValue() > 0 && materials < right.getCount()) {
            output.setDamageValue(Math.max(0, output.getDamageValue() - perItem));
            materials++;
        }
        workCost = materials;
        return materials > 0;
    }

    private void combineDurability() {
        long recovered = right.getMaxDamage() - right.getDamageValue() + left.getMaxDamage() * 12L / 100;
        if (left.getDamageValue() > 0 && recovered > 0) {
            output.setDamageValue((int) Math.max(0, left.getDamageValue() - recovered));
            workCost += 2;
        }
    }

    private boolean mergeEnchantments(boolean book, boolean creative) {
        ItemEnchantments incoming = EnchantmentHelper.getEnchantmentsForCrafting(right);
        if (incoming.isEmpty()) {
            return !book;
        }
        // 原版对整叠物品附魔有单独的限制，移除等级上限时不能绕过它。
        if (left.getCount() > 1) {
            return false;
        }

        var merged = new ItemEnchantments.Mutable(EnchantmentHelper.getEnchantmentsForCrafting(left));
        for (var entry : incoming.entrySet()) {
            var key = entry.getKey();
            boolean applicable = creative || left.supportsEnchantment(key);
            for (var existing : merged.keySet()) {
                if (!key.equals(existing) && !Enchantment.areCompatible(key, existing)) {
                    applicable = false;
                    workCost++;
                }
            }
            if (!applicable) {
                continue;
            }

            enchanting = true;
            Enchantment enchantment = key.value();
            int level = mergedLevel(merged.getLevel(key), entry.getIntValue(), enchantment.getMaxLevel());
            merged.set(key, level);
            int unitCost = enchantment.getAnvilCost();
            workCost += (long) level * (book ? Math.max(1, unitCost / 2) : unitCost);
        }

        // 全部冲突时即使可以修复耐久也不能吞掉右侧物品。
        if (!enchanting || (book && !output.isBookEnchantable(right))) {
            return false;
        }
        EnchantmentHelper.setEnchantments(output, merged.toImmutable());
        return true;
    }

    private static int mergedLevel(int current, int incoming, int maximum) {
        // 开关只允许保留已有的超限等级，例如 VIII + VIII 仍为 VIII。
        if (current == incoming && current < maximum) {
            return current + 1;
        }
        int level = Math.max(current, incoming);
        return AnvilConfig.BREAK_ENCHANT_LEVEL_CAP.get() ? level : Math.min(level, maximum);
    }

    private boolean rename(@Nullable String name) {
        // null 表示尚未收到改名包，空字符串才是明确清除名称。
        if (name == null) {
            return false;
        }
        if (StringUtil.isBlank(name)) {
            return output.remove(DataComponents.CUSTOM_NAME) != null;
        }
        if (name.equals(left.getHoverName().getString())) {
            return false;
        }
        output.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return true;
    }
}
