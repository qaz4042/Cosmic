package scripting;

import client.Character;
import client.inventory.Inventory;
import client.inventory.InventoryType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import scripting.npc.NPCConversationManager;

import javax.script.Invocable;
import javax.script.ScriptEngine;

import static org.mockito.Mockito.*;

class MesoNotesScriptTest {
    private NPCConversationManager cm;
    private Character chr;
    private Invocable script;

    @BeforeEach
    void setup() throws Exception {
        System.setProperty("polyglot.engine.WarnInterpreterOnly", "false");
        cm = mock(NPCConversationManager.class);
        chr = mock(Character.class);
        when(cm.getPlayer()).thenReturn(chr);
        var inv = mock(Inventory.class);
        when(chr.getInventory(InventoryType.ETC)).thenReturn(inv);
        when(chr.getMeso()).thenReturn(2_000_000_000);
        when(inv.countById(4000999)).thenReturn(3);
        when(chr.getPendingMesoNotes()).thenReturn(2L);
        when(chr.exchangeMesoNotes(anyBoolean(), anyInt())).thenReturn("兑换完成");
        ScriptEngine engine = new AbstractScriptManager() {}.getInvocableScriptEngine("npc/meso_notes.js");
        engine.put("cm", cm);
        script = (Invocable) engine;
        script.invokeFunction("start");
    }

    private void action(int mode, int type, int selection) throws Exception {
        script.invokeFunction("action", mode, type, selection);
    }

    @Test
    void menuShowsCashNotesPendingAndBothDirections() {
        verify(cm).sendSimple(argThat(text -> text.contains("2000000000") && text.contains("3")
                && text.contains("2") && text.contains("金币兑换凭证") && text.contains("凭证兑回金币")));
    }

    @Test
    void mintRequiresNumberAndConfirmationAndCannotRepeat() throws Exception {
        action(1, 4, 0);
        verify(cm).sendGetNumber(anyString(), eq(1), eq(1), eq(20));
        action(1, 3, 2);
        verify(cm).sendYesNo(contains("2亿金币"));
        verify(chr, never()).exchangeMesoNotes(anyBoolean(), anyInt());
        action(1, 1, 0);
        action(1, 1, 0);
        verify(chr, times(1)).exchangeMesoNotes(true, 2);
        verify(cm).sendOk("兑换完成");
        verify(cm).dispose();
    }

    @Test
    void redeemUsesTheSameServerCheckedExchange() throws Exception {
        action(1, 4, 1);
        action(1, 3, 1);
        action(1, 1, 0);
        verify(chr).exchangeMesoNotes(false, 1);
    }

    @Test
    void cancellingConfirmationNeverChangesAssets() throws Exception {
        action(1, 4, 0);
        action(1, 3, 2);
        action(0, 1, 0);
        action(1, 1, 0);
        verify(chr, never()).exchangeMesoNotes(anyBoolean(), anyInt());
        verify(cm).dispose();
    }

    @Test
    void invalidQuantityCannotReachExchange() throws Exception {
        action(1, 4, 0);
        action(1, 3, 21);
        action(1, 1, 0);
        verify(chr, never()).exchangeMesoNotes(anyBoolean(), anyInt());
        verify(cm).dispose();
    }

    @Test
    void pendingClaimReportsRemainingWithoutMintingOrRedeeming() throws Exception {
        when(chr.deliverPendingMesoNotes()).thenReturn(1L);
        action(1, 4, 2);
        verify(cm).sendOk(argThat(text -> text.contains("本次领取 1 张") && text.contains("仍待领取 2 张")));
        verify(chr, never()).exchangeMesoNotes(anyBoolean(), anyInt());
    }
}
