package client.creator;

import client.Job;
import client.inventory.InventoryType;
import client.inventory.Item;
import constants.id.ItemId;
import org.junit.jupiter.api.Test;
import tools.Pair;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StarterBenefitsTest {
    @Test
    void noviceRecipesReceiveMesoAndFullStacksOfStarterConsumables() {
        CharacterFactoryRecipe recipe = new CharacterFactoryRecipe(Job.BEGINNER, 1, 100000000, 0, 0, 0, 0);
        StarterBenefits.apply(recipe);

        assertEquals(StarterBenefits.STARTER_MESO, recipe.getMeso());

        List<Pair<Item, InventoryType>> items = recipe.getStartingItems();
        assertEquals(4, items.size());
        assertItem(items.get(0), ItemId.RED_POTION, StarterBenefits.STARTER_POTION_QUANTITY);
        assertItem(items.get(1), ItemId.ORANGE_POTION, StarterBenefits.STARTER_POTION_QUANTITY);
        assertItem(items.get(2), ItemId.MANA_ELIXIR, StarterBenefits.STARTER_POTION_QUANTITY);
        assertItem(items.get(3), ItemId.NEAREST_TOWN_RETURN_SCROLL, StarterBenefits.STARTER_RETURN_SCROLL_QUANTITY);
        for (Pair<Item, InventoryType> item : items) {
            assertEquals(InventoryType.USE, item.getRight());
        }
    }

    private static void assertItem(Pair<Item, InventoryType> item, int expectedId, int expectedQuantity) {
        assertEquals(expectedId, item.getLeft().getItemId());
        assertEquals(expectedQuantity, item.getLeft().getQuantity());
    }
}
