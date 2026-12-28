package com.nnk.chessena.ui.navigation;

import android.content.Context;
import android.content.Intent;

import com.nnk.chessena.ChessenaApp;
import com.nnk.chessena.data.remote.MatchItem;
import com.nnk.chessena.ui.screens.auth.LoginActivity;
import com.nnk.chessena.ui.screens.online.OnlineGameActivity;
import com.nnk.chessena.ui.screens.play.GameActivity;
import com.nnk.chessena.ui.screens.play.GameConfig;
import com.nnk.chessena.ui.screens.play.GameMode;
import com.nnk.chessena.ui.screens.play.PlaySetupActivity;
import com.nnk.chessena.ui.screens.puzzle.PuzzleActivity;
import com.nnk.chessena.ui.screens.replay.ReplayActivity;
import com.nnk.chessena.ui.screens.settings.SettingsActivity;

public final class Navigator {

    private Navigator() {
    }

    public static void openLogin(Context context) {
        openLogin(context, null);
    }

    public static void openLogin(Context context, String info) {
        Intent i = new Intent(context, LoginActivity.class);
        if (info != null) i.putExtra(LoginActivity.EXTRA_INFO, info);
        context.startActivity(i);
    }

    public static void openPlayOnline(Context context) {
        if (ChessenaApp.from(context).getSession().load().isLoggedIn()) {
            Intent i = new Intent(context, PlaySetupActivity.class);
            i.putExtra(PlaySetupActivity.EXTRA_MODE, PlaySetupActivity.MODE_ONLINE);
            context.startActivity(i);
        } else {
            openLogin(context);
        }
    }

    public static void openSetup(Context context, GameMode mode) {
        Intent i = new Intent(context, PlaySetupActivity.class);
        i.putExtra(PlaySetupActivity.EXTRA_MODE, mode.name());
        context.startActivity(i);
    }

    public static void openGame(Context context, GameConfig config) {
        Intent i = new Intent(context, GameActivity.class);
        config.writeTo(i);
        context.startActivity(i);
    }

    public static void openSavedGame(Context context) {
        Intent i = new Intent(context, GameActivity.class);
        i.putExtra(GameConfig.EXTRA_RESUME, true);
        context.startActivity(i);
    }

    public static void openPuzzle(Context context, int index) {
        Intent i = new Intent(context, PuzzleActivity.class);
        i.putExtra(PuzzleActivity.EXTRA_INDEX, index);
        context.startActivity(i);
    }

    public static void openReplay(Context context, MatchItem m, String me) {
        Intent i = new Intent(context, ReplayActivity.class);
        i.putExtra(ReplayActivity.EXTRA_MOVES, m.moves);
        i.putExtra(ReplayActivity.EXTRA_WHITE, m.playerWhiteUsername);
        i.putExtra(ReplayActivity.EXTRA_BLACK, m.playerBlackUsername);
        i.putExtra(ReplayActivity.EXTRA_RESULT, m.result);
        i.putExtra(ReplayActivity.EXTRA_REASON, m.reason);
        boolean iAmBlack = me != null && me.equalsIgnoreCase(m.playerBlackUsername);
        i.putExtra(ReplayActivity.EXTRA_MY_COLOR, iAmBlack ? 'b' : 'w');
        context.startActivity(i);
    }

    public static void openOnlineGame(Context context, int minutes, String friend) {
        Intent i = new Intent(context, OnlineGameActivity.class);
        i.putExtra(OnlineGameActivity.EXTRA_MINUTES, minutes);
        i.putExtra(OnlineGameActivity.EXTRA_FRIEND, friend);
        context.startActivity(i);
    }

    public static void openAnalysis(Context context, String uciMoves, String white, String black,
                                    String resultText, char myColor) {
        Intent i = new Intent(context, ReplayActivity.class);
        i.putExtra(ReplayActivity.EXTRA_MOVES, uciMoves);
        i.putExtra(ReplayActivity.EXTRA_WHITE, white);
        i.putExtra(ReplayActivity.EXTRA_BLACK, black);
        i.putExtra(ReplayActivity.EXTRA_RESULT_TEXT, resultText);
        i.putExtra(ReplayActivity.EXTRA_MY_COLOR, myColor);
        i.putExtra(ReplayActivity.EXTRA_AUTO_ANALYSE, true);
        context.startActivity(i);
    }

    public static void openSettings(Context context) {
        context.startActivity(new Intent(context, SettingsActivity.class));
    }
}
