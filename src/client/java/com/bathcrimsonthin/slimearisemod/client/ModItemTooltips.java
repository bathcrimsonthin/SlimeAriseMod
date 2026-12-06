package com.bathcrimsonthin.slimearisemod.client;

import com.bathcrimsonthin.slimearisemod.SlimeAriseMod;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public final class ModItemTooltips {

    private ModItemTooltips() {
    }

    public static void register() {
        ItemTooltipCallback.EVENT.register((stack, tooltipContext, tooltipType, lines) -> {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (!id.getNamespace().equals(SlimeAriseMod.MOD_ID)) {
                return;
            }

            String baseKey = "tooltip." + SlimeAriseMod.MOD_ID + "." + id.getPath();

            // 1. 常時表示する1行の簡潔な説明
            if (I18n.exists(baseKey)) {
                lines.add(Component.translatable(baseKey).withStyle(ChatFormatting.GRAY));
            }

            // 2. .detail1 が定義されているアイテムのみ、Shiftキー押下時に詳細を展開
            String firstDetailKey = baseKey + ".detail1";
            if (I18n.exists(firstDetailKey)) {
                if (Screen.hasShiftDown()) {
                    for (int i = 1; i <= 5; i++) {
                        String detailKey = baseKey + ".detail" + i;
                        if (I18n.exists(detailKey)) {
                            lines.add(Component.translatable(detailKey).withStyle(ChatFormatting.AQUA));
                        } else {
                            break;
                        }
                    }
                } else {
                    lines.add(Component.translatable("tooltip." + SlimeAriseMod.MOD_ID + ".hold_shift")
                            .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
                }
            }
        });
    }
}