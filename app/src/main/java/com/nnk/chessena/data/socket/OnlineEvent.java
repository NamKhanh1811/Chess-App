package com.nnk.chessena.data.socket;

import com.nnk.chessena.engine.Move;
import com.nnk.chessena.engine.MoveRecord;
import com.nnk.chessena.engine.Square;

import java.util.List;

public abstract class OnlineEvent {

    private OnlineEvent() {
    }

    public static final class Connected extends OnlineEvent {
    }

    public static final class ConnectError extends OnlineEvent {
        public final String message;

        public ConnectError(String message) {
            this.message = message;
        }
    }

    public static final class Disconnected extends OnlineEvent {
    }

    public static final class PlayerColor extends OnlineEvent {
        public final char color;

        public PlayerColor(char color) {
            this.color = color;
        }
    }

    public static final class StartGame extends OnlineEvent {
        public final String[][] board;
        public final char turn;

        public StartGame(String[][] board, char turn) {
            this.board = board;
            this.turn = turn;
        }
    }

    public static final class WaitingForOpponent extends OnlineEvent {
    }

    public static final class BothPlayersJoined extends OnlineEvent {
        public final String whiteUsername;
        public final String blackUsername;
        public final Clock clock;

        public BothPlayersJoined(String whiteUsername, String blackUsername, Clock clock) {
            this.whiteUsername = whiteUsername;
            this.blackUsername = blackUsername;
            this.clock = clock;
        }
    }

    public static final class Clock {
        public final long whiteMs;
        public final long blackMs;

        public Clock(long whiteMs, long blackMs) {
            this.whiteMs = whiteMs;
            this.blackMs = blackMs;
        }
    }

    public static final class ValidMoves extends OnlineEvent {
        public final List<Square> moves;

        public ValidMoves(List<Square> moves) {
            this.moves = moves;
        }
    }

    public static final class MoveBroadcast extends OnlineEvent {
        public final Square from;
        public final Square to;
        public final String captured;
        public final String notation;
        public final String[][] board;
        public final char turn;
        public final Clock clock;

        public MoveBroadcast(Square from, Square to, String captured, String notation, String[][] board, char turn,
                             Clock clock) {
            this.from = from;
            this.to = to;
            this.captured = captured;
            this.notation = notation;
            this.board = board;
            this.turn = turn;
            this.clock = clock;
        }
    }

    public static final class PromotionRequired extends OnlineEvent {
        public final Square pos;

        public PromotionRequired(Square pos) {
            this.pos = pos;
        }
    }

    public static final class PromotionDone extends OnlineEvent {
        public final String[][] board;
        public final char turn;
        public final Clock clock;

        public PromotionDone(String[][] board, char turn, Clock clock) {
            this.board = board;
            this.turn = turn;
            this.clock = clock;
        }
    }

    public static final class InvalidMove extends OnlineEvent {
        public final String reason;

        public InvalidMove(String reason) {
            this.reason = reason;
        }
    }

    public static final class GameOverEvent extends OnlineEvent {
        public final String winner;
        public final String reason;

        public GameOverEvent(String winner, String reason) {
            this.winner = winner;
            this.reason = reason;
        }
    }

    public static final class MatchResult extends OnlineEvent {
        public final String winnerCode;
        public final String whiteUsername;
        public final String blackUsername;
        public final String reason;
        public final boolean saved;
        public final double[] whiteElo;
        public final double[] blackElo;

        public MatchResult(String winnerCode, String whiteUsername, String blackUsername, String reason,
                           boolean saved, double[] whiteElo, double[] blackElo) {
            this.winnerCode = winnerCode;
            this.whiteUsername = whiteUsername;
            this.blackUsername = blackUsername;
            this.reason = reason;
            this.saved = saved;
            this.whiteElo = whiteElo;
            this.blackElo = blackElo;
        }
    }

    public static final class OpponentLeft extends OnlineEvent {
    }

    public static final class DrawOffered extends OnlineEvent {
    }

    public static final class DrawDeclined extends OnlineEvent {
    }

    public static final class RematchOffered extends OnlineEvent {
    }

    public static final class RematchDeclined extends OnlineEvent {
    }

    public static final class RematchUnavailable extends OnlineEvent {
    }

    public static final class OpponentDisconnected extends OnlineEvent {
        public final long graceMs;

        public OpponentDisconnected(long graceMs) {
            this.graceMs = graceMs;
        }
    }

    public static final class OpponentReconnected extends OnlineEvent {
    }

    public static final class JoinError extends OnlineEvent {
        public final String message;

        public JoinError(String message) {
            this.message = message;
        }
    }

    public static final class RejoinFailed extends OnlineEvent {
    }

    public static final class ResumeGame extends OnlineEvent {
        public final char color;
        public final String[][] board;
        public final char turn;
        public final Clock clock;
        public final String whiteUsername;
        public final String blackUsername;
        public final List<MoveRecord> moves;
        public final List<String> whiteLost;
        public final List<String> blackLost;
        public final Move lastMove;

        public ResumeGame(char color, String[][] board, char turn, Clock clock, String whiteUsername,
                          String blackUsername, List<MoveRecord> moves, List<String> whiteLost,
                          List<String> blackLost, Move lastMove) {
            this.color = color;
            this.board = board;
            this.turn = turn;
            this.clock = clock;
            this.whiteUsername = whiteUsername;
            this.blackUsername = blackUsername;
            this.moves = moves;
            this.whiteLost = whiteLost;
            this.blackLost = blackLost;
            this.lastMove = lastMove;
        }
    }
}
