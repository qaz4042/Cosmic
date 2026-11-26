package server;

import client.Character;
import client.inventory.Inventory;
import client.inventory.InventoryType;
import client.inventory.Item;
import client.inventory.Pet;
import client.inventory.PetDataFactory;
import client.inventory.manipulator.InventoryManipulator;
import config.YamlConfig;
import constants.id.ItemId;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.mockito.Mockito.*;

class PetAutoFeedTest {
    @Test
    void feedsOnlyHungryPetAndFallsBackToRecallWhenFoodRunsOut() {
        Character character = mock(Character.class);
        Inventory useInventory = mock(Inventory.class);
        Inventory cashInventory = mock(Inventory.class);
        Pet fedPet = mock(Pet.class);
        Pet hungryPet = mock(Pet.class);
        Item food = mock(Item.class);
        when(character.getInventory(InventoryType.USE)).thenReturn(useInventory);
        when(character.getInventory(InventoryType.CASH)).thenReturn(cashInventory);
        when(character.getPet(0)).thenReturn(fedPet);
        when(character.getPet(1)).thenReturn(hungryPet);
        when(fedPet.getFullness()).thenReturn(36);
        when(hungryPet.getFullness()).thenReturn(35, 10);
        when(food.getQuantity()).thenReturn((short) 1);
        when(food.getPosition()).thenReturn((short) 2);
        when(food.getExpiration()).thenReturn(-1L);
        when(useInventory.listById(ItemId.PET_FOOD)).thenReturn(List.of(food), List.of());
        doCallRealMethod().when(character).runFullnessSchedule(anyInt());

        try (var hunger = mockStatic(PetDataFactory.class);
             var inventory = mockStatic(InventoryManipulator.class)) {
            hunger.when(() -> PetDataFactory.getHunger(0)).thenReturn(5);
            boolean previous = YamlConfig.config.server.PET_AUTO_FEED;
            YamlConfig.config.server.PET_AUTO_FEED = true;
            try {
                character.runFullnessSchedule(0);
                verify(fedPet).setFullness(31);
                inventory.verifyNoInteractions();

                character.runFullnessSchedule(1);
                verify(hungryPet).setFullness(30);
                verify(hungryPet).gainTamenessFullness(character, 1, 30, 1);
                inventory.verify(() -> InventoryManipulator.removeFromSlot(
                        null, InventoryType.USE, (short) 2, (short) 1, false));

                character.runFullnessSchedule(1);
                verify(hungryPet).setFullness(15);
                verify(character).unequipPet(hungryPet, true);
                inventory.verifyNoMoreInteractions();
            } finally {
                YamlConfig.config.server.PET_AUTO_FEED = previous;
            }
        }
    }
}
