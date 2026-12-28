package com.nnk.chessena.ui.screens.play;

import android.content.Intent;

import com.nnk.chessena.data.local.SavedGameStore;
import com.nnk.chessena.engine.Difficulty;

public final class GameConfig {
    private static final String EXTRA_MODE = "game_mode";
    private static final String EXTRA_DIFFICULTY = "game_difficulty";
    private static final String EXTRA_COLOR = "game_color";
    private static final String EXTRA_MINUTES = "game_minutes";
    public static final String EXTRA_RESUME = "game_resume";

    public final GameMode mode;
    public final Difficulty difficulty;
    public final char playerColor;
    public final int minutes;

    public GameConfig(GameMode mode, Difficulty difficulty, char playerColor, int minutes) {
        this.mode = mode;
        this.difficulty = difficulty;
        this.playerColor = playerColor;
        this.minutes = minutes;
    }

    public void writeTo(Intent intent) {
        intent.putExtra(EXTRA_MODE, mode.name());
        intent.putExtra(EXTRA_DIFFICULTY, difficulty.name());
        intent.putExtra(EXTRA_COLOR, playerColor);
        intent.putExtra(EXTRA_MINUTES, minutes);
    }

    public static GameConfig fromSaved(SavedGameStore.SavedGame g) {
        try {
            return new GameConfig(GameMode.valueOf(g.mode), Difficulty.valueOf(g.difficulty), g.playerColor, g.minutes);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static GameConfig fromIntent(Intent intent) {
        String mode = intent.getStringExtra(EXTRA_MODE);
        String difficulty = intent.getStringExtra(EXTRA_DIFFICULTY);
        return new GameConfig(
                mode != null ? GameMode.valueOf(mode) : GameMode.AI,
                difficulty != null ? Difficulty.valueOf(difficulty) : Difficulty.MEDIUM,
                intent.getCharExtra(EXTRA_COLOR, 'w'),
                intent.getIntExtra(EXTRA_MINUTES, 10)
        );
    }
}
