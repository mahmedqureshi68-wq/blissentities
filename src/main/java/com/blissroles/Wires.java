package com.blissroles;

import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

/** Wire fragments and gems. They are renamed vanilla items, so clients need no mod. */
public class Wires {
    private static final String KEY = "blissroles";

    private static ItemStack make(String id, String name, String model, int count) {
        // Poisonous potato has no crafting recipes, so fragments can't be used up by accident.
        ItemStack stack = new ItemStack(Items.POISONOUS_POTATO, count);
        stack.remove(DataComponents.FOOD);
        stack.remove(DataComponents.CONSUMABLE);
        stack.set(DataComponents.ITEM_NAME, Component.literal(name));
        stack.set(DataComponents.ITEM_MODEL, Identifier.withDefaultNamespace(model));
        CompoundTag tag = new CompoundTag();
        tag.putString(KEY, id);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    public static ItemStack fragment(boolean cursed, int count) {
        return cursed
                ? make("cursed_wire", "§5Cursed Wire Fragment", "amethyst_shard", count)
                : make("gold_wire", "§6Gold Wire Fragment", "gold_nugget", count);
    }

    static boolean is(ItemStack stack, String id) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getString(KEY).map(id::equals).orElse(false);
    }

    private static int count(Player player, String id) {
        int total = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (is(s, id)) total += s.getCount();
        }
        return total;
    }

    private static void take(Player player, String id, int amount) {
        for (int i = 0; i < player.getInventory().getContainerSize() && amount > 0; i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (!is(s, id)) continue;
            int n = Math.min(amount, s.getCount());
            s.shrink(n);
            amount -= n;
        }
    }

    public static void register() {
        UseItemCallback.EVENT.register((player, level, hand) -> {
            ItemStack held = player.getItemInHand(hand);
            boolean cursed = is(held, "cursed_wire");
            if (!cursed && !is(held, "gold_wire")) return InteractionResult.PASS;
            if (level.isClientSide()) return InteractionResult.PASS;

            String id = cursed ? "cursed_wire" : "gold_wire";
            int have = count(player, id);
            if (have < 9) {
                player.displayClientMessage(Component.literal(have + "/9 fragments"), true);
                return InteractionResult.FAIL;
            }
            take(player, id, 9);
            ItemStack gem = cursed
                    ? make("eclipsed_gem", "§5§lEclipsed Gem", "ender_eye", 1)
                    : make("gold_gem", "§6§lGold Gem", "raw_gold", 1);
            gem.set(DataComponents.MAX_STACK_SIZE, 1);
            if (!player.getInventory().add(gem)) player.drop(gem, false);
            return InteractionResult.SUCCESS;
        });
    }
}
