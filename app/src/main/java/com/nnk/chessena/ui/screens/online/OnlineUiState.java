package com.nnk.chessena.ui.screens.online;

import com.nnk.chessena.R;
import com.nnk.chessena.ChessenaApp;
import com.nnk.chessena.engine.ChessEngine;
import com.nnk.chessena.engine.Move;
import com.nnk.chessena.engine.MoveRecord;
import com.nnk.chessena.engine.Square;

import java.util.Collections;
import java.util.List;

public class OnlineUiState {
    public OnlineStatus status = OnlineStatus.CONNECTING;
    public String[][] board = ChessEngine.initialBoard();
    public char turn = 'w';
    public Character myColor = null;
    public String myName = ChessenaApp.text(R.string.you);
    public String opponentName = ChessenaApp.text(R.string.opponent);
    public boolean needLogin = false;
    public Square selected = null;
    public List<Square> hints = Collections.emptyList();
    public Move lastMove = null;
    public List<MoveRecord> moves = Collections.emptyList();
    public List<String> whiteLost = Collections.emptyList();
    public List<String> blackLost = Collections.emptyList();
    public Square promotion = null;
    public String resultTitle = null;
    public String resultMessage = null;
    public String message = null;
    public Long clockWhiteMs = null;
    public Long clockBlackMs = null;
    public long clockAt = 0;
    public boolean drawOffered = false;
    public boolean drawPending = false;
    public boolean rematchOffered = false;
    public boolean rematchPending = false;
    public boolean opponentGone = false;
    public boolean reconnecting = false;
    public boolean opponentAway = false;

    public Integer secondsLeft(char color, long now) {
        Long base = color == 'w' ? clockWhiteMs : clockBlackMs;
        if (base == null) return null;
        long ms = base;
        if (status == OnlineStatus.PLAYING && turn == color) ms -= now - clockAt;
        return (int) Math.max(0, (ms + 999) / 1000);
    }

    public OnlineUiState copy() {
        OnlineUiState s = new OnlineUiState();
        s.status = status;
        s.board = board;
        s.turn = turn;
        s.myColor = myColor;
        s.myName = myName;
        s.opponentName = opponentName;
        s.selected = selected;
        s.hints = hints;
        s.lastMove = lastMove;
        s.moves = moves;
        s.whiteLost = whiteLost;
        s.blackLost = blackLost;
        s.promotion = promotion;
        s.resultTitle = resultTitle;
        s.resultMessage = resultMessage;
        s.message = message;
        s.clockWhiteMs = clockWhiteMs;
        s.clockBlackMs = clockBlackMs;
        s.clockAt = clockAt;
        s.drawOffered = drawOffered;
        s.drawPending = drawPending;
        s.rematchOffered = rematchOffered;
        s.rematchPending = rematchPending;
        s.opponentGone = opponentGone;
        s.reconnecting = reconnecting;
        s.opponentAway = opponentAway;
        return s;
    }
}
