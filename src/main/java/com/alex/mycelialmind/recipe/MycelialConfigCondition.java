package com.alex.mycelialmind.recipe;

import com.alex.mycelialmind.config.MycelialConfig;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.neoforged.neoforge.common.conditions.ICondition;

/**
 * Custom NeoForge {@link ICondition} allowing recipes, loot modifiers, and datapack entries
 * to be gated dynamically by boolean {@link MycelialConfig} flags.
 */
public record MycelialConfigCondition(String flag) implements ICondition {
    public static final MapCodec<MycelialConfigCondition> CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(Codec.STRING.fieldOf("flag").forGetter(MycelialConfigCondition::flag))
                    .apply(instance, MycelialConfigCondition::new));

    @Override
    public boolean test(IContext context) {
        return MycelialConfig.evaluateConfigFlag(this.flag);
    }

    @Override
    public MapCodec<? extends ICondition> codec() {
        return CODEC;
    }
}
