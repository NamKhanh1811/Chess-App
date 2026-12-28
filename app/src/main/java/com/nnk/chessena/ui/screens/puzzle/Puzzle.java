package com.nnk.chessena.ui.screens.puzzle;

import androidx.annotation.StringRes;

import java.util.List;

public final class Puzzle {
    public final int id;
    @StringRes
    public final int title;
    @StringRes
    public final int description;
    public final boolean mate;
    public final String fen;
    public final char sideToMove;
    public final List<String> solution;
    public final int rating;

    public Puzzle(int id, @StringRes int title, @StringRes int description, boolean mate, String fen, char sideToMove,
                  List<String> solution, int rating) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.mate = mate;
        this.fen = fen;
        this.sideToMove = sideToMove;
        this.solution = solution;
        this.rating = rating;
    }
}
