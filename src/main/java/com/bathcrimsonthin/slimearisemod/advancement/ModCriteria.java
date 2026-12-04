package com.bathcrimsonthin.slimearisemod.advancement;

import com.bathcrimsonthin.slimearisemod.SlimeAriseMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

public class ModCriteria {

    public static final EndCrystalSlimeHealTrigger HEALED_BY_END_CRYSTAL_SLIME = Registry.register(
            BuiltInRegistries.TRIGGER_TYPES,
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "healed_by_end_crystal_slime"),
            new EndCrystalSlimeHealTrigger()
    );

    public static void registerModCriteria() {
        SlimeAriseMod.LOGGER.info("Registering Mod Criteria for " + SlimeAriseMod.MOD_ID);
    }
}