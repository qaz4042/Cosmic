package scripting.npc;

import client.Character;
import client.Client;
import org.junit.jupiter.api.Test;
import scripting.AbstractPlayerInteraction;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NPCScriptManagerTest {
    @Test
    void missingNamedEntryShowsAnErrorWithoutStartingTheDefaultNpc() {
        assertTrue(Files.isRegularFile(Path.of("scripts/npc/9209000.js")));
        Client client = mock(Client.class);
        Character player = mock(Character.class);
        when(client.getPlayer()).thenReturn(player);
        when(client.canClickNPC()).thenReturn(true);

        new AbstractPlayerInteraction(client).openNpc(9209000, "missing_item_guide_for_test", "1002430");

        assertNull(NPCScriptManager.getInstance().getCM(client));
        verify(client, never()).setClickedNPC();
        verify(player).dropMessage(5, "此功能暂不可用，请稍后再试。");
    }
}
