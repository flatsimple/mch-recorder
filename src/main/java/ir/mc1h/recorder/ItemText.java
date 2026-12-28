package ir.mc1h.recorder;

import java.util.stream.Collectors;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

final class ItemText {
    private static final int MAX_DATA = 600;

    private ItemText() {
    }

    static String describe(ItemStack stack) {
        if (stack.isEmpty()) {
            return "empty";
        }
        StringBuilder text = new StringBuilder()
                .append(BuiltInRegistries.ITEM.getKey(stack.getItem()))
                .append(" x").append(stack.getCount())
                .append(" name=\"").append(stack.getHoverName().getString()).append('"');

        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore != null && !lore.lines().isEmpty()) {
            text.append(" lore=[")
                    .append(lore.lines().stream().map(Component::getString).collect(Collectors.joining(" | ")))
                    .append(']');
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data != null) {
            text.append(" custom=").append(clip(data.copyTag().toString()));
        }
        if (!stack.getComponentsPatch().isEmpty()) {
            text.append(" components=").append(clip(stack.getComponentsPatch().toString()));
        }
        return text.toString();
    }

    static String clip(String text) {
        return text.length() <= MAX_DATA ? text : text.substring(0, MAX_DATA) + "...(cut)";
    }
}
