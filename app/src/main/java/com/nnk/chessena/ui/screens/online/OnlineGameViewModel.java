package com.nnk.chessena.ui.screens.online;

import com.nnk.chessena.R;
import android.app.Application;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.nnk.chessena.ChessenaApp;
import com.nnk.chessena.data.NetworkStatus;
import com.nnk.chessena.data.local.Session;
import com.nnk.chessena.data.local.SessionStore;
import com.nnk.chessena.data.socket.OnlineEvent;
import com.nnk.chessena.data.socket.OnlineGameClient;
import com.nnk.chessena.engine.ChessEngine;
import com.nnk.chessena.engine.MovedFlags;
import com.nnk.chessena.engine.Move;
import com.nnk.chessena.engine.MoveRecord;
import com.nnk.chessena.engine.Square;
import com.nnk.chessena.ui.components.Event;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class OnlineGameViewModel extends AndroidViewModel {

    private final OnlineGameClient client;
    private final SessionStore session;

    private final MutableLiveData<OnlineUiState> state = new MutableLiveData<>(new OnlineUiState());
    private final MutableLiveData<Event<Boolean>> sound = new MutableLiveData<>();

    private static final long REJOIN_TIMEOUT_MS = 40_000;

    private boolean joined = false;
    private int minutes = 10;
    private String friend;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable rejoinTimeout = this::onRejoinTimeout;
    public boolean resultDismissed = false;

    private MovedFlags movedSeen = new MovedFlags();
    private int pendingValidMoves = 0;
    private OnlineUiState beforeOptimistic;
    private Move optimisticMove;

    public OnlineGameViewModel(@NonNull Application application) {
        super(application);
        ChessenaApp app = (ChessenaApp) application;
        client = app.newOnlineClient();
        session = app.getSession();
        client.setListener(this::onEvent);
        start();
    }

    public void configure(int minutes, String friend) {
        this.minutes = minutes;
        this.friend = friend;
    }

    public int getMinutes() {
        return minutes;
    }

    public String getFriend() {
        return friend;
    }

    public LiveData<OnlineUiState> getState() {
        return state;
    }

    public LiveData<Event<Boolean>> getSound() {
        return sound;
    }

    private OnlineUiState current() {
        OnlineUiState s = state.getValue();
        return s != null ? s : new OnlineUiState();
    }

    public void start() {
        Session s = session.load();
        if (!s.isLoggedIn()) {
            OnlineUiState err = new OnlineUiState();
            err.status = OnlineStatus.ERROR;
            err.message = ChessenaApp.text(R.string.online_need_login);
            err.needLogin = true;
            state.setValue(err);
            return;
        }
        if (!NetworkStatus.isOnline(getApplication())) {
            OnlineUiState err = new OnlineUiState();
            err.status = OnlineStatus.ERROR;
            err.message = NetworkStatus.offlineMessage();
            state.setValue(err);
            return;
        }
        joined = false;
        OnlineUiState connecting = new OnlineUiState();
        connecting.status = OnlineStatus.CONNECTING;
        connecting.myName = s.username != null ? s.username : ChessenaApp.text(R.string.you);
        state.setValue(connecting);
        client.connect(s.token);
    }

    private void onEvent(OnlineEvent e) {
        OnlineUiState s = current().copy();

        if (e instanceof OnlineEvent.Connected) {
            if (!joined) {
                joined = true;
                client.joinGame(minutes, friend);
            } else if (s.reconnecting) {
                client.rejoinGame();
            }
            return;
        } else if (e instanceof OnlineEvent.ConnectError) {
            if (s.status == OnlineStatus.PLAYING || s.status == OnlineStatus.ENDED) return;
            s.status = OnlineStatus.ERROR;
            s.message = ((OnlineEvent.ConnectError) e).message;
        } else if (e instanceof OnlineEvent.Disconnected) {
            if (s.status == OnlineStatus.PLAYING) {
                s.reconnecting = true;
                s.selected = null;
                s.hints = Collections.emptyList();
                s.drawOffered = false;
                s.drawPending = false;
                s.message = ChessenaApp.text(R.string.online_reconnecting);
                handler.removeCallbacks(rejoinTimeout);
                handler.postDelayed(rejoinTimeout, REJOIN_TIMEOUT_MS);
            } else if (s.status == OnlineStatus.ENDED) {
                s.opponentGone = true;
                s.rematchOffered = false;
                s.rematchPending = false;
            } else {
                return;
            }
        } else if (e instanceof OnlineEvent.PlayerColor) {
            s.myColor = ((OnlineEvent.PlayerColor) e).color;
        } else if (e instanceof OnlineEvent.StartGame) {
            OnlineEvent.StartGame ev = (OnlineEvent.StartGame) e;
            resetGame(s);
            s.board = ev.board;
            s.turn = ev.turn;
            trackMoved(s.board);
        } else if (e instanceof OnlineEvent.WaitingForOpponent) {
            s.status = OnlineStatus.WAITING;
        } else if (e instanceof OnlineEvent.BothPlayersJoined) {
            OnlineEvent.BothPlayersJoined ev = (OnlineEvent.BothPlayersJoined) e;
            s.status = OnlineStatus.PLAYING;
            s.message = null;
            String opp = (s.myColor != null && s.myColor == 'w') ? ev.blackUsername : ev.whiteUsername;
            if (opp != null) s.opponentName = opp;
            setClock(s, ev.clock);
        } else if (e instanceof OnlineEvent.ValidMoves) {
            pendingValidMoves = Math.max(0, pendingValidMoves - 1);
            if (s.selected == null || pendingValidMoves > 0) return;
            s.hints = ((OnlineEvent.ValidMoves) e).moves;
        } else if (e instanceof OnlineEvent.MoveBroadcast) {
            onMoveBroadcast(s, (OnlineEvent.MoveBroadcast) e);
        } else if (e instanceof OnlineEvent.PromotionRequired) {
            s.promotion = ((OnlineEvent.PromotionRequired) e).pos;
            s.selected = null;
            s.hints = Collections.emptyList();
        } else if (e instanceof OnlineEvent.PromotionDone) {
            OnlineEvent.PromotionDone ev = (OnlineEvent.PromotionDone) e;
            s.board = ev.board;
            s.turn = ev.turn;
            s.promotion = null;
            setClock(s, ev.clock);
            trackMoved(s.board);
        } else if (e instanceof OnlineEvent.InvalidMove) {
            if (beforeOptimistic != null) {
                s.board = beforeOptimistic.board;
                s.turn = beforeOptimistic.turn;
                s.lastMove = beforeOptimistic.lastMove;
                s.clockWhiteMs = beforeOptimistic.clockWhiteMs;
                s.clockBlackMs = beforeOptimistic.clockBlackMs;
                s.clockAt = beforeOptimistic.clockAt;
                clearOptimistic();
            }
            s.selected = null;
            s.hints = Collections.emptyList();
            s.message = ((OnlineEvent.InvalidMove) e).reason;
        } else if (e instanceof OnlineEvent.DrawOffered) {
            if (s.status != OnlineStatus.PLAYING) return;
            s.drawOffered = true;
        } else if (e instanceof OnlineEvent.DrawDeclined) {
            s.drawPending = false;
            s.message = ChessenaApp.text(R.string.online_draw_declined);
        } else if (e instanceof OnlineEvent.RematchOffered) {
            if (s.status != OnlineStatus.ENDED || s.opponentGone) return;
            s.rematchOffered = true;
        } else if (e instanceof OnlineEvent.RematchDeclined) {
            s.rematchPending = false;
            s.message = ChessenaApp.text(R.string.online_rematch_declined);
        } else if (e instanceof OnlineEvent.RematchUnavailable) {
            s.rematchPending = false;
            s.opponentGone = true;
            s.message = ChessenaApp.text(R.string.online_opponent_left_find_new);
        } else if (e instanceof OnlineEvent.OpponentDisconnected) {
            if (s.status != OnlineStatus.PLAYING) return;
            s.opponentAway = true;
            s.drawOffered = false;
            s.drawPending = false;
            s.message = ChessenaApp.text(R.string.online_opponent_away, (int) (((OnlineEvent.OpponentDisconnected) e).graceMs / 1000));
        } else if (e instanceof OnlineEvent.OpponentReconnected) {
            s.opponentAway = false;
            s.message = ChessenaApp.text(R.string.online_opponent_back);
        } else if (e instanceof OnlineEvent.ResumeGame) {
            onResumeGame(s, (OnlineEvent.ResumeGame) e);
        } else if (e instanceof OnlineEvent.JoinError) {
            s.status = OnlineStatus.ERROR;
            s.message = ((OnlineEvent.JoinError) e).message;
        } else if (e instanceof OnlineEvent.RejoinFailed) {
            handler.removeCallbacks(rejoinTimeout);
            s.reconnecting = false;
            s.status = OnlineStatus.ENDED;
            s.opponentGone = true;
            s.message = null;
            s.resultTitle = ChessenaApp.text(R.string.online_lost_connection_title);
            s.resultMessage = ChessenaApp.text(R.string.online_lost_during_game);
        } else if (e instanceof OnlineEvent.GameOverEvent) {
            onGameOver(s, (OnlineEvent.GameOverEvent) e);
        } else if (e instanceof OnlineEvent.MatchResult) {
            onMatchResult(s, (OnlineEvent.MatchResult) e);
            return;
        } else if (e instanceof OnlineEvent.OpponentLeft) {
            if (s.status == OnlineStatus.ENDED) {
                s.opponentGone = true;
                s.rematchOffered = false;
                if (s.rematchPending) {
                    s.rematchPending = false;
                    s.message = ChessenaApp.text(R.string.online_opponent_left_find_new);
                }
                state.setValue(s);
                return;
            }
            if (s.status != OnlineStatus.PLAYING) return;
            s.status = OnlineStatus.ENDED;
            s.resultTitle = ChessenaApp.text(R.string.online_opponent_left_title);
            s.resultMessage = ChessenaApp.text(R.string.online_opponent_quit);
        }
        state.setValue(s);
    }

    private void onMoveBroadcast(OnlineUiState s, OnlineEvent.MoveBroadcast e) {
        String target = e.board[e.to.r][e.to.c];
        char mover = !target.isEmpty() ? target.charAt(0) : (e.turn == 'w' ? 'b' : 'w');
        String cap = (e.captured != null && !e.captured.equals(ChessEngine.EMPTY)) ? e.captured : null;
        boolean alreadyShown = optimisticMove != null
                && optimisticMove.from.equals(e.from) && optimisticMove.to.equals(e.to);
        clearOptimistic();
        if (!alreadyShown) sound.setValue(new Event<>(cap != null));
        trackMoved(e.board);

        s.board = e.board;
        s.turn = e.turn;
        s.selected = null;
        s.hints = Collections.emptyList();
        s.lastMove = new Move(e.from, e.to);
        setClock(s, e.clock);
        s.drawOffered = false;
        s.drawPending = false;
        List<MoveRecord> moves = new ArrayList<>(s.moves);
        moves.add(new MoveRecord(e.notation != null ? e.notation : "?", mover));
        s.moves = moves;
        if (cap != null && cap.charAt(0) == 'w') {
            List<String> lost = new ArrayList<>(s.whiteLost);
            lost.add(cap);
            s.whiteLost = lost;
        }
        if (cap != null && cap.charAt(0) == 'b') {
            List<String> lost = new ArrayList<>(s.blackLost);
            lost.add(cap);
            s.blackLost = lost;
        }
        s.message = null;
    }

    private void onGameOver(OnlineUiState s, OnlineEvent.GameOverEvent e) {
        Character my = s.myColor;
        String winner = e.winner.toLowerCase(Locale.ROOT);
        Character winnerColor = winner.equals("white") ? Character.valueOf('w')
                : winner.equals("black") ? Character.valueOf('b') : null;
        boolean iWon = winnerColor != null && winnerColor.equals(my);
        handler.removeCallbacks(rejoinTimeout);
        if (beforeOptimistic != null) {
            s.board = beforeOptimistic.board;
            s.turn = beforeOptimistic.turn;
            s.lastMove = beforeOptimistic.lastMove;
            clearOptimistic();
        }
        freezeClock(s);
        s.reconnecting = false;
        s.opponentAway = false;
        s.status = OnlineStatus.ENDED;
        s.drawOffered = false;
        s.drawPending = false;
        s.message = null;
        if (winnerColor == null) s.resultTitle = ChessenaApp.text(R.string.result_draw);
        else if (iWon) s.resultTitle = ChessenaApp.text(R.string.result_you_won);
        else s.resultTitle = ChessenaApp.text(R.string.result_you_lost);

        String reason = e.reason != null ? e.reason : "checkmate";
        switch (reason) {
            case "resign":
                s.resultMessage = iWon ? ChessenaApp.text(R.string.online_opp_resigned) : ChessenaApp.text(R.string.online_you_resigned);
                break;
            case "timeout":
                s.resultMessage = iWon ? ChessenaApp.text(R.string.online_opp_timeout) : ChessenaApp.text(R.string.online_you_timeout);
                break;
            case "abandon":
                s.resultMessage = ChessenaApp.text(R.string.online_opponent_left_title);
                s.opponentGone = true;
                break;
            case "draw":
                s.resultMessage = ChessenaApp.text(R.string.over_agreed);
                break;
            case "stalemate":
                s.resultMessage = ChessenaApp.text(R.string.over_stalemate);
                break;
            case "insufficient":
                s.resultMessage = ChessenaApp.text(R.string.over_insufficient);
                break;
            case "fifty":
                s.resultMessage = ChessenaApp.text(R.string.over_fifty);
                break;
            case "repetition":
                s.resultMessage = ChessenaApp.text(R.string.over_repetition);
                break;
            default:
                s.resultMessage = ChessenaApp.text(R.string.online_checkmate);
        }
    }

    private void resetGame(OnlineUiState s) {
        movedSeen = new MovedFlags();
        pendingValidMoves = 0;
        clearOptimistic();
        s.moves = Collections.emptyList();
        s.whiteLost = Collections.emptyList();
        s.blackLost = Collections.emptyList();
        s.lastMove = null;
        s.selected = null;
        s.hints = Collections.emptyList();
        s.promotion = null;
        s.resultTitle = null;
        s.resultMessage = null;
        s.message = null;
        s.drawOffered = false;
        s.drawPending = false;
        s.rematchOffered = false;
        s.rematchPending = false;
        s.opponentGone = false;
        s.reconnecting = false;
        s.opponentAway = false;
        s.clockWhiteMs = null;
        s.clockBlackMs = null;
        resultDismissed = false;
    }

    private void onResumeGame(OnlineUiState s, OnlineEvent.ResumeGame e) {
        handler.removeCallbacks(rejoinTimeout);
        boolean wasReconnecting = s.reconnecting;
        resetGame(s);
        s.status = OnlineStatus.PLAYING;
        s.myColor = e.color;
        s.board = e.board;
        s.turn = e.turn;
        s.moves = e.moves;
        s.whiteLost = e.whiteLost;
        s.blackLost = e.blackLost;
        s.lastMove = e.lastMove;
        trackMoved(s.board);
        String opp = e.color == 'w' ? e.blackUsername : e.whiteUsername;
        if (opp != null) s.opponentName = opp;
        setClock(s, e.clock);
        s.message = wasReconnecting ? ChessenaApp.text(R.string.online_reconnected) : ChessenaApp.text(R.string.online_resumed);
    }

    private void onRejoinTimeout() {
        OnlineUiState s = current().copy();
        if (!s.reconnecting) return;
        client.disconnect();
        freezeClock(s);
        s.reconnecting = false;
        s.status = OnlineStatus.ENDED;
        s.opponentGone = true;
        s.message = null;
        s.resultTitle = ChessenaApp.text(R.string.online_lost_connection_title);
        s.resultMessage = ChessenaApp.text(R.string.online_rejoin_failed);
        state.setValue(s);
    }

    private static void setClock(OnlineUiState s, OnlineEvent.Clock clock) {
        if (clock == null) return;
        s.clockWhiteMs = clock.whiteMs;
        s.clockBlackMs = clock.blackMs;
        s.clockAt = SystemClock.elapsedRealtime();
    }

    private static void freezeClock(OnlineUiState s) {
        if (s.status != OnlineStatus.PLAYING) return;
        long now = SystemClock.elapsedRealtime();
        if (s.turn == 'w' && s.clockWhiteMs != null) s.clockWhiteMs = Math.max(0, s.clockWhiteMs - (now - s.clockAt));
        if (s.turn == 'b' && s.clockBlackMs != null) s.clockBlackMs = Math.max(0, s.clockBlackMs - (now - s.clockAt));
        s.clockAt = now;
    }

    private void onMatchResult(OnlineUiState s, OnlineEvent.MatchResult e) {
        Character my = s.myColor;
        String opp = (my != null && my == 'w') ? e.blackUsername : e.whiteUsername;
        if (opp != null) s.opponentName = opp;
        state.setValue(s);
        if (!e.saved) {
            appendResultMessage("\n" + ChessenaApp.text(R.string.online_not_saved));
            return;
        }
        double[] elo = my == null ? null : (my == 'w' ? e.whiteElo : e.blackElo);
        if (elo != null) {
            long delta = Math.round(elo[1]) - Math.round(elo[0]);
            appendResultMessage("\n" + ChessenaApp.text(R.string.online_saved_elo, (delta >= 0 ? "+" : "") + delta));
        } else {
            appendResultMessage("\n" + ChessenaApp.text(R.string.online_saved));
        }
    }

    private static Square enPassantTarget(String[][] board, char turn, Move last) {
        if (last == null || last.from.c != last.to.c || Math.abs(last.from.r - last.to.r) != 2) return null;
        String p = board[last.to.r][last.to.c];
        if (p.length() < 2 || p.charAt(1) != 'p' || p.charAt(0) == turn) return null;
        return new Square((last.from.r + last.to.r) / 2, last.from.c);
    }

    private List<Square> localMoves(OnlineUiState s, Square sq) {
        try {
            ChessEngine engine = new ChessEngine();
            engine.loadPosition(s.board, s.turn, movedSeen.copy(), enPassantTarget(s.board, s.turn, s.lastMove));
            return engine.legalMovesFrom(sq.r, sq.c);
        } catch (RuntimeException ex) {
            return Collections.emptyList();
        }
    }

    private void showMoveNow(OnlineUiState before, OnlineUiState next, Square from, Square to) {
        String piece = before.board[from.r][from.c];
        if (piece.endsWith("p") && (to.r == 0 || to.r == 7)) return;
        ChessEngine engine = new ChessEngine();
        engine.loadPosition(before.board, before.turn, movedSeen.copy(), enPassantTarget(before.board, before.turn, before.lastMove));
        String captured = before.board[to.r][to.c];
        try {
            if (!engine.movePiece(from.r, from.c, to.r, to.c).valid) return;
        } catch (RuntimeException ex) {
            return;
        }
        beforeOptimistic = before;
        optimisticMove = new Move(from, to);
        freezeClock(next);
        next.board = ChessEngine.deepCopy(engine.getBoard());
        next.turn = before.turn == 'w' ? 'b' : 'w';
        next.lastMove = optimisticMove;
        sound.setValue(new Event<>(!captured.equals(ChessEngine.EMPTY)));
    }

    private void clearOptimistic() {
        beforeOptimistic = null;
        optimisticMove = null;
    }

    private void trackMoved(String[][] b) {
        if (b == null) return;
        if (!"wk".equals(b[7][4])) movedSeen.wk = true;
        if (!"wr".equals(b[7][0])) movedSeen.wr1 = true;
        if (!"wr".equals(b[7][7])) movedSeen.wr2 = true;
        if (!"bk".equals(b[0][4])) movedSeen.bk = true;
        if (!"br".equals(b[0][0])) movedSeen.br1 = true;
        if (!"br".equals(b[0][7])) movedSeen.br2 = true;
    }

    private void appendResultMessage(String text) {
        OnlineUiState s = current().copy();
        s.resultMessage = (s.resultMessage != null ? s.resultMessage : "") + text;
        state.setValue(s);
    }

    public void onSquareClick(Square sq) {
        OnlineUiState s = current();
        Character my = s.myColor;
        if (my == null) return;
        if (s.status != OnlineStatus.PLAYING || s.turn != my || s.promotion != null) return;
        if (s.reconnecting || beforeOptimistic != null) return;
        String piece = s.board[sq.r][sq.c];
        OnlineUiState next = s.copy();
        if (s.selected != null && s.hints.contains(sq)) {
            client.requestMove(s.selected, sq);
            next.selected = null;
            next.hints = Collections.emptyList();
            showMoveNow(s, next, s.selected, sq);
        } else if (piece.length() == 2 && piece.charAt(0) == my) {
            next.selected = sq;
            next.hints = localMoves(s, sq);
            state.setValue(next);
            pendingValidMoves++;
            client.requestValidMoves(sq);
            return;
        } else {
            next.selected = null;
            next.hints = Collections.emptyList();
        }
        state.setValue(next);
    }

    public void onPromote(char piece) {
        Square pos = current().promotion;
        if (pos == null) return;
        client.promote(piece, pos);
        OnlineUiState s = current().copy();
        s.promotion = null;
        state.setValue(s);
    }

    public void resign() {
        if (current().status == OnlineStatus.PLAYING) client.resign();
    }

    public void offerDraw() {
        OnlineUiState s = current();
        if (s.status != OnlineStatus.PLAYING || s.drawPending) return;
        client.offerDraw();
        OnlineUiState next = s.copy();
        next.drawPending = true;
        next.message = ChessenaApp.text(R.string.online_draw_sent);
        state.setValue(next);
    }

    public void respondDraw(boolean accept) {
        OnlineUiState s = current();
        if (!s.drawOffered) return;
        client.respondDraw(accept);
        OnlineUiState next = s.copy();
        next.drawOffered = false;
        state.setValue(next);
    }

    public void offerRematch() {
        OnlineUiState s = current();
        if (s.status != OnlineStatus.ENDED || s.rematchPending) return;
        OnlineUiState next = s.copy();
        if (s.opponentGone) {
            next.message = ChessenaApp.text(R.string.online_opponent_left_find_new);
        } else {
            client.offerRematch();
            next.rematchPending = true;
            next.message = ChessenaApp.text(R.string.online_rematch_sent);
        }
        state.setValue(next);
    }

    public void respondRematch(boolean accept) {
        OnlineUiState s = current();
        if (!s.rematchOffered) return;
        client.respondRematch(accept);
        OnlineUiState next = s.copy();
        next.rematchOffered = false;
        state.setValue(next);
    }

    public void playAgain() {
        handler.removeCallbacks(rejoinTimeout);
        client.disconnect();
        start();
    }

    public void leave() {
        client.disconnect();
    }

    @Override
    protected void onCleared() {
        handler.removeCallbacks(rejoinTimeout);
        client.setListener(null);
        client.disconnect();
    }
}
