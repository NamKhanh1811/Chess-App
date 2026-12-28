package com.nnk.chessena.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import com.nnk.chessena.engine.ChessEngine;
import com.nnk.chessena.ui.screens.replay.ReplayUiState;
import com.nnk.chessena.ui.screens.replay.ReplayViewModel;

import org.junit.Test;

import java.util.List;

public class ReplayTest {

    @Test
    public void foolsMateReplay() {
        List<ReplayUiState> p = ReplayViewModel.buildPositions("f2f3 e7e5 g2g4 d8h4");
        assertEquals(5, p.size());
        assertEquals(4, p.get(0).total);
        assertNull(p.get(0).lastMove);
        assertEquals("wp", p.get(0).board[6][5]);
        assertEquals("bq", p.get(4).board[4][7]);
        assertNotNull(p.get(4).checkSquare);
        assertEquals("Qh4#", p.get(4).moves.get(3).notation);
    }

    @Test
    public void promotionPieceIsKept() {
        String moves = "a2a4 b7b5 a4b5 a7a6 b5a6 c8b7 a6b7 h7h6 b7a8n";
        List<ReplayUiState> p = ReplayViewModel.buildPositions(moves);
        assertEquals(10, p.size());
        assertEquals("wn", p.get(9).board[0][0]);
    }

    @Test
    public void emptyOrBrokenDataStopsSafely() {
        assertEquals(1, ReplayViewModel.buildPositions(null).size());
        assertEquals(1, ReplayViewModel.buildPositions("").size());
        List<ReplayUiState> p = ReplayViewModel.buildPositions("e2e4 e2e5 g1f3");
        assertEquals(2, p.size());
        assertEquals(ChessEngine.EMPTY, p.get(1).board[6][4]);
    }
}
