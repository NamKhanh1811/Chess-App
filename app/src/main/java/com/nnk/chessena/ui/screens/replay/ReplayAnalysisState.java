package com.nnk.chessena.ui.screens.replay;

import com.nnk.chessena.engine.GameAnalysis;

import java.util.Collections;
import java.util.List;

public class ReplayAnalysisState {
    public boolean running = false;
    public boolean finished = false;
    public int done = 0;
    public int total = 0;
    public List<GameAnalysis.MoveNote> notes = Collections.emptyList();
}
