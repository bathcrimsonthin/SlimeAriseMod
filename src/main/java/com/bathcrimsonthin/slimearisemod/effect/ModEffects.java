package com.bathcrimsonthin.slimearisemod.effect;

import com.bathcrimsonthin.slimearisemod.SlimeAriseMod;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

public final class ModEffects {

    /** 耕地を踏み荒らさなくなるバフ効果（アイコン: assets/slimearisemod/textures/mob_effect/soil_protection.png） */
    public static final Holder<MobEffect> SOIL_PROTECTION = Registry.registerForHolder(
            BuiltInRegistries.MOB_EFFECT,
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "soil_protection"),
            new SoilProtectionEffect(MobEffectCategory.BENEFICIAL, 0x5E8C31)
    );

    private ModEffects() {
    }

    public static void registerModEffects() {
        SlimeAriseMod.LOGGER.info("Registering Mod Effects for " + SlimeAriseMod.MOD_ID);
    }

    public static class SoilProtectionEffect extends MobEffect {
        public SoilProtectionEffect(MobEffectCategory category, int color) {
            super(category, color);
        }
    }
}