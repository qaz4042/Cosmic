package client.creator;

import client.inventory.InventoryType;
import constants.id.ItemId;

/**
 * Shared benefits granted when a level-one novice character is created.
 * Existing characters are intentionally not affected.
 */
public final class StarterBenefits {
    static final int STARTER_MESO = 500_000;
    static final int STARTER_POTION_QUANTITY = 100;
    static final int STARTER_RETURN_SCROLL_QUANTITY = 100;

    private StarterBenefits() {
    }

    public static void apply(CharacterFactoryRecipe recipe) {
        recipe.setMeso(STARTER_MESO);
        recipe.addStartingItem(ItemId.RED_POTION, STARTER_POTION_QUANTITY, InventoryType.USE);
        recipe.addStartingItem(ItemId.ORANGE_POTION, STARTER_POTION_QUANTITY, InventoryType.USE);
        recipe.addStartingItem(ItemId.MANA_ELIXIR, STARTER_POTION_QUANTITY, InventoryType.USE);
        recipe.addStartingItem(ItemId.NEAREST_TOWN_RETURN_SCROLL, STARTER_RETURN_SCROLL_QUANTITY, InventoryType.USE);
    }
}
