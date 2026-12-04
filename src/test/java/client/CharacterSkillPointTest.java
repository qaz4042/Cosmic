package client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CharacterSkillPointTest {
    @Test
    void firstJobLevelsGrantFourSpAndLaterJobsKeepThree() {
        assertEquals(4, Character.getLevelUpSpGain(Job.WARRIOR));
        assertEquals(4, Character.getLevelUpSpGain(Job.MAGICIAN));
        assertEquals(4, Character.getLevelUpSpGain(Job.BOWMAN));
        assertEquals(4, Character.getLevelUpSpGain(Job.THIEF));
        assertEquals(4, Character.getLevelUpSpGain(Job.PIRATE));
        assertEquals(4, Character.getLevelUpSpGain(Job.DAWNWARRIOR1));
        assertEquals(4, Character.getLevelUpSpGain(Job.ARAN1));

        assertEquals(3, Character.getLevelUpSpGain(Job.FIGHTER));
        assertEquals(3, Character.getLevelUpSpGain(Job.CRUSADER));
        assertEquals(3, Character.getLevelUpSpGain(Job.HERO));
        assertEquals(3, Character.getLevelUpSpGain(Job.DAWNWARRIOR2));
        assertEquals(3, Character.getLevelUpSpGain(Job.ARAN2));
        assertEquals(3, Character.getLevelUpSpGain(Job.EVAN2));
    }
}
