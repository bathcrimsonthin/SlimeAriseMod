package com.bathcrimsonthin.slimearisemod.advancement;

import com.bathcrimsonthin.slimearisemod.SlimeAriseMod;
import com.mojang.serialization.Codec;
import net.minecraft.advancements.Criterion;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

    public class ModCriteria {

        public static final EndCrystalSlimeHealTrigger HEALED_BY_END_CRYSTAL_SLIME = Registry.register(
                BuiltInRegistries.TRIGGER_TYPES,
                ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "healed_by_end_crystal_slime"),
                new EndCrystalSlimeHealTrigger()
        );

        /** 進捗「天使のわけまえ」：耕地スライムに育ったポテトをつまみ食い＆植え直しさせる */
        public static final SimpleTrigger FARMLAND_SLIME_NIBBLE_REPLANT =
                register("farmland_slime_nibble_replant");

        /** 進捗「毒抜きの胃袋」：青白い毒ジャガイモを食べさせて浄化する */
        public static final SimpleTrigger FARMLAND_SLIME_PURIFY_POISON_POTATO =
                register("farmland_slime_purify_poison_potato");

        /** 進捗「畑の守護者」：耕地スライムの保護効果により踏み荒らしが防がれる */
        public static final SimpleTrigger FARMLAND_PROTECTED_BY_SLIME =
                register("farmland_protected_by_slime");

        private static SimpleTrigger register(String name) {
            return Registry.register(
                    BuiltInRegistries.TRIGGER_TYPES,
                    ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, name),
                    new SimpleTrigger()
            );
        }

        public static void registerModCriteria() {
            SlimeAriseMod.LOGGER.info("Registering Mod Criteria for " + SlimeAriseMod.MOD_ID);
        }

        /**
         * 条件なしで発火可能な汎用 SimpleCriterionTrigger 実装
         */
        public static class SimpleTrigger extends SimpleCriterionTrigger<SimpleTrigger.TriggerInstance> {

            @Override
            public Codec<TriggerInstance> codec() {
                return TriggerInstance.CODEC;
            }

            public void trigger(ServerPlayer player) {
                this.trigger(player, instance -> true);
            }

            public record TriggerInstance(Optional<ContextAwarePredicate> player)
                    implements SimpleCriterionTrigger.SimpleInstance {

                public static final Codec<TriggerInstance> CODEC = EntityPredicate.ADVANCEMENT_CODEC
                        .optionalFieldOf("player")
                        .xmap(TriggerInstance::new, TriggerInstance::player)
                        .codec();

                public static Criterion<TriggerInstance> instance() {
                    return new Criterion<>(new SimpleTrigger(), new TriggerInstance(Optional.empty()));
                }
            }
        }
    }