package com.gctn.anvilpatchnirvana.tests;

import java.util.function.Consumer;

import com.gctn.anvilpatchnirvana.AnvilConfig;
import com.gctn.anvilpatchnirvana.AnvilConfig.CostIncrease;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("anvilpatchnirvana")
@PrefixGameTestTemplate(false)
public final class AnvilGameTests {
    @GameTest(template = "empty")
    public static void priorWorkModes(GameTestHelper helper) {
        withSettings(helper, player -> {
            var enchantments = helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
            ItemStack book = book(enchantments.getHolderOrThrow(Enchantments.MENDING), 1);
            book.set(DataComponents.REPAIR_COST, 7);
            for (CostIncrease mode : CostIncrease.values()) {
                AnvilConfig.COST_INCREASE.set(mode);
                AnvilMenu repair = menu(player, sword(80, 63), new ItemStack(Items.IRON_INGOT, 4));
                boolean chargeRepair = mode == CostIncrease.KEEP || mode == CostIncrease.REMOVE_REPAIR_SCALING;
                checkResult(helper, repair, chargeRepair ? 65 : 2, mode == CostIncrease.KEEP ? 127 : 63);

                // 附魔书的加工惩罚比剑高，同时检查费用取两者之和、增长取两者最大值。
                AnvilMenu enchant = menu(player, sword(0, 3), book.copy());
                checkResult(helper, enchant, mode == CostIncrease.REMOVE ? 2 : 12, mode == CostIncrease.REMOVE ? 3 : 15);
            }
        });
    }

    @GameTest(template = "empty")
    public static void survivalPickupAndAnvilDamage(GameTestHelper helper) {
        withSettings(helper, player -> {
            helper.setBlock(BlockPos.ZERO, Blocks.ANVIL);
            var access = ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(BlockPos.ZERO));
            for (double chance : new double[] {0.0, 1.0}) {
                AnvilConfig.BREAK_CHANCE.set(chance);
                AnvilMenu menu = new AnvilMenu(1, player.getInventory(), access);
                menu.getSlot(AnvilMenu.INPUT_SLOT).set(sword(80, 63));
                menu.getSlot(AnvilMenu.ADDITIONAL_SLOT).set(new ItemStack(Items.IRON_INGOT, 4));
                player.experienceLevel = 64;
                menu.clicked(AnvilMenu.RESULT_SLOT, 0, ClickType.PICKUP, player);
                helper.assertTrue(menu.getCarried().isEmpty(), "Insufficient XP allowed pickup");
                player.experienceLevel = 65;
                menu.clicked(AnvilMenu.RESULT_SLOT, 0, ClickType.PICKUP, player);
                helper.assertTrue(menu.getCarried().is(Items.IRON_SWORD), "Missing repaired sword");
                helper.assertValueEqual(menu.getCarried().getDamageValue(), 0, "remaining damage");
                helper.assertValueEqual(player.experienceLevel, 0, "remaining XP levels");
                helper.assertFalse(menu.getSlot(AnvilMenu.INPUT_SLOT).hasItem(), "Sword was not consumed");
                helper.assertValueEqual(menu.getSlot(AnvilMenu.ADDITIONAL_SLOT).getItem().getCount(), 2, "remaining iron");
                helper.assertBlockPresent(chance == 0 ? Blocks.ANVIL : Blocks.CHIPPED_ANVIL, BlockPos.ZERO);
            }
        });
    }

    @GameTest(template = "empty")
    public static void enchantmentLimits(GameTestHelper helper) {
        withSettings(helper, player -> {
            var sharpness = helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                    .getHolderOrThrow(Enchantments.SHARPNESS);
            checkBooks(helper, player, sharpness, 8, 5);
            AnvilConfig.BREAK_ENCHANT_LEVEL_CAP.set(true);
            checkBooks(helper, player, sharpness, 4, 5);
            checkBooks(helper, player, sharpness, 5, 5);
            checkBooks(helper, player, sharpness, 8, 8);
        });
    }

    @GameTest(template = "empty")
    public static void conflictingEnchantments(GameTestHelper helper) {
        withSettings(helper, player -> {
            var registry = helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
            var sharpness = registry.getHolderOrThrow(Enchantments.SHARPNESS);
            var smite = registry.getHolderOrThrow(Enchantments.SMITE);
            var unbreaking = registry.getHolderOrThrow(Enchantments.UNBREAKING);
            ItemStack sword = sword(0, 0);
            sword.enchant(sharpness, 1);
            ItemStack book = book(smite, 1);
            AnvilMenu menu = menu(player, sword, book);
            helper.assertFalse(menu.getSlot(AnvilMenu.RESULT_SLOT).hasItem(), "Applied Smite over Sharpness");
            book.enchant(unbreaking, 3);
            menu.createResult();
            ItemStack result = checkResult(helper, menu, 4, 1);
            var enchantments = EnchantmentHelper.getEnchantmentsForCrafting(result);
            helper.assertValueEqual(enchantments.getLevel(smite), 0, "Smite");
            helper.assertValueEqual(enchantments.getLevel(sharpness), 1, "Sharpness");
            helper.assertValueEqual(enchantments.getLevel(unbreaking), 3, "Unbreaking");
        });
    }

    @GameTest(template = "empty")
    public static void capRenameAndOverflow(GameTestHelper helper) {
        withSettings(helper, player -> {
            AnvilConfig.LEVEL_CAP.set(65);
            AnvilMenu menu = menu(player, sword(80, 63), new ItemStack(Items.IRON_INGOT, 2));
            helper.assertFalse(menu.getSlot(AnvilMenu.RESULT_SLOT).hasItem(), "Cost equal to the cap was accepted");
            AnvilConfig.LEVEL_CAP.set(66);
            menu.createResult();
            checkResult(helper, menu, 65, 63);

            // 仅改名时保留原版 39 级封顶，且不会增长加工惩罚。
            AnvilMenu rename = menu(player, sword(0, 63), ItemStack.EMPTY);
            rename.setItemName("Nirvana");
            ItemStack named = checkResult(helper, rename, 39, 63);
            helper.assertValueEqual(named.getHoverName().getString(), "Nirvana", "custom name");

            AnvilConfig.LEVEL_CAP.set(-1);
            AnvilConfig.COST_INCREASE.set(CostIncrease.KEEP);
            AnvilMenu costly = menu(player, sword(200, Integer.MAX_VALUE), sword(200, 1));
            ItemStack combined = checkResult(helper, costly, Integer.MAX_VALUE, Integer.MAX_VALUE);
            helper.assertValueEqual(combined.getDamageValue(), 120, "sacrifice repair damage");
        });
    }

    @GameTest(template = "empty")
    public static void stackedBookAndRename(GameTestHelper helper) {
        withSettings(helper, player -> {
            var sharpness = helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                    .getHolderOrThrow(Enchantments.SHARPNESS);
            ItemStack books = book(sharpness, 3);
            books.set(DataComponents.MAX_STACK_SIZE, 16);
            books.setCount(3);
            AnvilMenu menu = menu(player, sword(0, 0), books);
            menu.setItemName("Nirvana");
            ItemStack result = checkResult(helper, menu, 4, 1);
            helper.assertValueEqual(result.getHoverName().getString(), "Nirvana", "renamed enchanted sword");
            helper.assertValueEqual(EnchantmentHelper.getEnchantmentsForCrafting(result).getLevel(sharpness), 3, "Sharpness");
            player.experienceLevel = 4;
            menu.clicked(AnvilMenu.RESULT_SLOT, 0, ClickType.PICKUP, player);
            helper.assertValueEqual(menu.getSlot(AnvilMenu.ADDITIONAL_SLOT).getItem().getCount(), 2, "remaining books");
            helper.assertValueEqual(player.experienceLevel, 0, "XP after enchanting and renaming");
        });
    }

    private static void checkBooks(GameTestHelper helper, Player player, Holder<Enchantment> enchantment,
            int inputLevel, int expectedLevel) {
        AnvilMenu menu = menu(player, book(enchantment, inputLevel), book(enchantment, inputLevel));
        ItemStack result = checkResult(helper, menu, expectedLevel, 1);
        helper.assertValueEqual(EnchantmentHelper.getEnchantmentsForCrafting(result).getLevel(enchantment),
                expectedLevel, "stored enchantment after merging level " + inputLevel);
    }

    private static ItemStack checkResult(GameTestHelper helper, AnvilMenu menu, int cost, int penalty) {
        ItemStack result = menu.getSlot(AnvilMenu.RESULT_SLOT).getItem();
        String mode = AnvilConfig.COST_INCREASE.get().name();
        helper.assertFalse(result.isEmpty(), mode + " missing output");
        helper.assertValueEqual(menu.getCost(), cost, mode + " level cost");
        helper.assertValueEqual(result.getOrDefault(DataComponents.REPAIR_COST, 0), penalty, mode + " repair cost");
        return result;
    }

    private static ItemStack sword(int damage, int penalty) {
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.setDamageValue(damage);
        sword.set(DataComponents.REPAIR_COST, penalty);
        return sword;
    }

    private static ItemStack book(Holder<Enchantment> enchantment, int level) {
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        book.enchant(enchantment, level);
        return book;
    }

    private static AnvilMenu menu(Player player, ItemStack left, ItemStack right) {
        AnvilMenu menu = new AnvilMenu(1, player.getInventory());
        menu.getSlot(AnvilMenu.INPUT_SLOT).set(left);
        menu.getSlot(AnvilMenu.ADDITIONAL_SLOT).set(right);
        return menu;
    }

    private static void withSettings(GameTestHelper helper, Consumer<Player> test) {
        // 配置由整个服务器共享，所有断言在同一 tick 完成，失败时也必须恢复现场。
        int cap = AnvilConfig.LEVEL_CAP.get();
        CostIncrease mode = AnvilConfig.COST_INCREASE.get();
        boolean preserve = AnvilConfig.BREAK_ENCHANT_LEVEL_CAP.get();
        double chance = AnvilConfig.BREAK_CHANCE.get();
        try {
            AnvilConfig.LEVEL_CAP.set(-1);
            AnvilConfig.COST_INCREASE.set(CostIncrease.REMOVE_REPAIR_SCALING);
            AnvilConfig.BREAK_ENCHANT_LEVEL_CAP.set(false);
            test.accept(helper.makeMockPlayer(GameType.SURVIVAL));
        } finally {
            AnvilConfig.LEVEL_CAP.set(cap);
            AnvilConfig.COST_INCREASE.set(mode);
            AnvilConfig.BREAK_ENCHANT_LEVEL_CAP.set(preserve);
            AnvilConfig.BREAK_CHANCE.set(chance);
        }
        helper.succeed();
    }
}
