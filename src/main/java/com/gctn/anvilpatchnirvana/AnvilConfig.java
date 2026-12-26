package com.gctn.anvilpatchnirvana;

import java.util.Locale;

import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.TranslatableEnum;

public final class AnvilConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue LEVEL_CAP;
    public static final ModConfigSpec.EnumValue<CostIncrease> COST_INCREASE;
    public static final ModConfigSpec.BooleanValue BREAK_ENCHANT_LEVEL_CAP;
    public static final ModConfigSpec.DoubleValue BREAK_CHANCE;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        LEVEL_CAP = builder.comment("达到此费用时禁止修理或合并。-1 表示不限制。安装 Apotheosis 时忽略此项。")
                .defineInRange("levelCap", -1, -1, Integer.MAX_VALUE);
        COST_INCREASE = builder.comment(
                "KEEP 按原版收取并增加累积费用。",
                "REMOVE_REPAIR_SCALING 修理时收取已有累积费用，只有附魔时才增加。",
                "ENCHANTMENT_ONLY 仅在附魔时收取并增加累积费用。",
                "REMOVE 忽略累积费用且不再增加。")
                .defineEnum("costIncreaseSetting", CostIncrease.REMOVE_REPAIR_SCALING);
        BREAK_ENCHANT_LEVEL_CAP = builder.comment("允许保留已有的超限附魔。合并两个满级附魔仍不会突破上限。")
                .define("breakEnchantLevelCap", false);
        BREAK_CHANCE = builder.comment("每次使用后铁砧损坏一个阶段的概率，原版为 0.12。")
                .defineInRange("breakChance", 0.12, 0.0, 1.0);
        SPEC = builder.build();
    }

    private AnvilConfig() {}

    static int levelCap() {
        return ModList.get().isLoaded("apotheosis") ? -1 : LEVEL_CAP.get();
    }

    public enum CostIncrease implements TranslatableEnum {
        KEEP,
        REMOVE_REPAIR_SCALING,
        ENCHANTMENT_ONLY,
        REMOVE;

        boolean chargePriorWork(boolean enchanting) {
            return this != REMOVE && (enchanting || this != ENCHANTMENT_ONLY);
        }

        boolean increasePriorWork(boolean enchanting) {
            return this == KEEP || (enchanting && this != REMOVE);
        }

        @Override
        public Component getTranslatedName() {
            return Component.translatable(AnvilPatchNirvana.MODID + ".configuration.mode." + name().toLowerCase(Locale.ROOT));
        }
    }
}
