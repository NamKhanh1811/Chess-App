package com.nnk.chessena.ui.screens.play;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class DrawOfferTest {

    @Test
    public void tooEarly() {
        assertEquals(GameViewModel.DrawAnswer.TOO_EARLY, GameViewModel.aiDrawAnswer(-500, 3));
    }

    @Test
    public void acceptsWhenEqualOrWorse() {
        assertEquals(GameViewModel.DrawAnswer.ACCEPTED, GameViewModel.aiDrawAnswer(0, 20));
        assertEquals(GameViewModel.DrawAnswer.ACCEPTED, GameViewModel.aiDrawAnswer(-300, 20));
        assertEquals(GameViewModel.DrawAnswer.ACCEPTED, GameViewModel.aiDrawAnswer(50, 10));
    }

    @Test
    public void declinesWhenAhead() {
        assertEquals(GameViewModel.DrawAnswer.DECLINED, GameViewModel.aiDrawAnswer(51, 20));
        assertEquals(GameViewModel.DrawAnswer.DECLINED, GameViewModel.aiDrawAnswer(900, 40));
    }
}
