package net.server.channel.handlers;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SummonDamageHandlerTest {
    @Test
    void birdDamageUsesDexterityStrengthAndSkillAttack() {
        assertEquals(1762, SummonDamageHandler.rollBirdDamage(999, 14, 100, 0, 1));
        assertEquals(2511, SummonDamageHandler.rollBirdDamage(999, 14, 100, 1, 1));
        assertEquals(6167, SummonDamageHandler.rollBirdDamage(999, 14, 350, 0, 1));
        assertEquals(8790, SummonDamageHandler.rollBirdDamage(999, 14, 350, 1, 1));
    }

    @Test
    void phoenixDamageScalesWithFireEffectiveness() {
        assertEquals(4395, SummonDamageHandler.rollBirdDamage(999, 14, 350, 1, 0.5));
        assertEquals(13185, SummonDamageHandler.rollBirdDamage(999, 14, 350, 1, 1.5));
        assertEquals(0, SummonDamageHandler.rollBirdDamage(999, 14, 350, 1, 0));
    }
}
