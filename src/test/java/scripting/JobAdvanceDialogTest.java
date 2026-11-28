package scripting;

import client.Character;
import client.Job;
import org.junit.jupiter.api.Test;
import scripting.npc.NPCConversationManager;
import server.AdventurerJobAdvancement;

import javax.script.Invocable;
import javax.script.ScriptEngine;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JobAdvanceDialogTest extends AbstractScriptManager {
    private record Dialog(Character player, NPCConversationManager cm, Invocable script) {
        void reply(int mode, int type, int selection) throws Exception {
            script.invokeFunction("action", mode, type, selection);
        }
    }

    private Dialog open(int job, int level) throws Exception {
        System.setProperty("polyglot.engine.WarnInterpreterOnly", "false");
        Character player = mock(Character.class, RETURNS_DEEP_STUBS);
        when(player.getJob()).thenReturn(Job.getById(job));
        when(player.getLevel()).thenReturn(level);
        when(player.isLoggedinWorld()).thenReturn(true);
        when(player.isAlive()).thenReturn(true);
        when(player.getMap().getEventInstance()).thenReturn(null);
        when(player.getEventInstance()).thenReturn(null);
        when(player.getTrade()).thenReturn(null);
        when(player.getShop()).thenReturn(null);
        when(player.getPlayerShop()).thenReturn(null);
        when(player.getMiniGame()).thenReturn(null);
        when(player.getHiredMerchant()).thenReturn(null);

        NPCConversationManager cm = mock(NPCConversationManager.class);
        when(cm.getJobId()).thenReturn(job);
        when(cm.getPlayer()).thenReturn(player);
        ScriptEngine engine = getInvocableScriptEngine("npc/job_advance.js");
        assertNotNull(engine);
        engine.put("cm", cm);
        Invocable script = (Invocable) engine;
        script.invokeFunction("start");
        return new Dialog(player, cm, script);
    }

    @Test void secondJobOffersOnlyMatchingBranchesAndRequiresConfirmation() throws Exception {
        var dialog = open(100, 30);
        verify(dialog.cm()).sendSimple(contains("#L130#枪战士"));
        dialog.reply(1, 4, 130);
        verify(dialog.cm()).sendYesNo(contains("枪战士"));
        verify(dialog.player(), never()).advanceAdventurerJob(anyInt(), anyInt());
        dialog.reply(1, 1, -1);
        dialog.reply(1, 1, -1);
        verify(dialog.player(), times(1)).advanceAdventurerJob(100, 130);
        verify(dialog.cm()).sendOk(contains("转职成功"));
    }

    @Test void foreignSelectionAndCancellationCannotAdvance() throws Exception {
        var forged = open(100, 30);
        forged.reply(1, 4, 220);
        forged.reply(1, 1, -1);
        verify(forged.player(), never()).advanceAdventurerJob(anyInt(), anyInt());

        var cancel = open(410, 70);
        verify(cancel.cm()).sendYesNo(contains("无影人"));
        cancel.reply(0, 1, -1);
        verify(cancel.player(), never()).advanceAdventurerJob(anyInt(), anyInt());
    }

    @Test void confirmationRechecksLevelBranchAndCurrentJob() throws Exception {
        var early = open(231, 119);
        verify(early.cm()).sendOk(contains("120"));
        verify(early.cm(), never()).sendYesNo(anyString());

        var ready = open(231, 120);
        verify(ready.cm()).sendYesNo(contains("主教"));
        assertNull(AdventurerJobAdvancement.rejection(ready.player(), 231, 232));
        assertNotNull(AdventurerJobAdvancement.rejection(ready.player(), 231, 222));
        when(ready.player().getJob()).thenReturn(Job.IL_MAGE);
        assertNotNull(AdventurerJobAdvancement.rejection(ready.player(), 231, 232));
        when(ready.player().getJob()).thenReturn(Job.PRIEST);
        assertNull(AdventurerJobAdvancement.rejection(ready.player(), 231, 232));
        when(ready.player().getMap().getEventInstance()).thenReturn(mock(scripting.event.EventInstanceManager.class));
        assertNotNull(AdventurerJobAdvancement.rejection(ready.player(), 231, 232));
    }
}
