package com.gctn.anvilpatchnirvana;

import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.AnvilRepairEvent;

@Mod(AnvilPatchNirvana.MODID)
public final class AnvilPatchNirvana {
    public static final String MODID = "anvilpatchnirvana";

    public AnvilPatchNirvana(ModContainer container) {
        // 服务端配置由 NeoForge 在登录时同步、离开服务器时卸载，避免不同存档之间沿用旧规则。
        container.registerConfig(ModConfig.Type.SERVER, AnvilConfig.SPEC);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, AnvilOperation::onUpdate);
        NeoForge.EVENT_BUS.addListener(AnvilPatchNirvana::onRepair);
    }

    private static void onRepair(AnvilRepairEvent event) {
        event.setBreakChance(AnvilConfig.BREAK_CHANCE.get().floatValue());
    }
}
