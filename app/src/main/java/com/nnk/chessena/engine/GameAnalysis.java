package com.nnk.chessena.engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class GameAnalysis {

    private GameAnalysis() {
    }

    public static final int DEFAULT_DEPTH = 3;

    public enum Quality {
        BEST("", "Nước tốt nhất"),
        GOOD("", "Nước tốt"),
        INACCURACY("?!", "Không chính xác"),
        MISTAKE("?", "Sai lầm"),
        BLUNDER("??", "Sai lầm nghiêm trọng");

        public final String symbol;
        public final String label;

        Quality(String symbol, String label) {
            this.symbol = symbol;
            this.label = label;
        }
    }

    public static final class MoveNote {
        public final int ply;
        public final char color;
        public final String played;
        public final Quality quality;
        public final int loss;
        public final String bestNotation;

        MoveNote(int ply, char color, String played, Quality quality, int loss, String bestNotation) {
            this.ply = ply;
            this.color = color;
            this.played = played;
            this.quality = quality;
            this.loss = loss;
            this.bestNotation = bestNotation;
        }
    }

    public interface Listener {
        void onProgress(int done, int total);

        boolean isCancelled();
    }

    public static Quality classify(int loss, boolean sameAsBest) {
        if (sameAsBest || loss <= 0) return Quality.BEST;
        if (loss < 50) return Quality.GOOD;
        if (loss < 120) return Quality.INACCURACY;
        if (loss < 300) return Quality.MISTAKE;
        return Quality.BLUNDER;
    }

    public static List<MoveNote> analyse(String uciMoves, int depth, Listener listener) {
        if (uciMoves == null || uciMoves.trim().isEmpty()) return Collections.emptyList();
        String[] moves = uciMoves.trim().split("\\s+");
        List<MoveNote> notes = new ArrayList<>(moves.length);
        ChessEngine engine = new ChessEngine();
        for (int i = 0; i < moves.length; i++) {
            if (listener != null && listener.isCancelled()) break;
            String uci = moves[i];
            if (uci.length() < 4 || engine.getGameOver() != null) break;
            Move played = new Move(square(uci.charAt(0), uci.charAt(1)), square(uci.charAt(2), uci.charAt(3)));
            char promo = uci.length() > 4 ? uci.charAt(4) : 0;
            char mover = engine.getTurn();
            if (!engine.legalMovesFrom(played.from.r, played.from.c).contains(played.to)) break;

            ChessAI.MoveScore score = ChessAI.scoreMove(engine, played, promo, depth);
            boolean same = score.best.from.equals(played.from) && score.best.to.equals(played.to);
            int loss = Math.max(0, score.bestScore - score.playedScore);
            if (ChessAI.isMateScore(score.bestScore) && score.bestScore < 0) loss = 0;
            String bestNotation = same ? null : notation(engine, score.best);

            MoveResult r = engine.movePiece(played.from.r, played.from.c, played.to.r, played.to.c);
            if (!r.valid) break;
            if (r.promotionPos != null) engine.promote(promo != 0 ? promo : 'q');
            List<MoveRecord> history = engine.getMoveHistory();
            String playedNotation = history.isEmpty() ? uci : history.get(history.size() - 1).notation;

            notes.add(new MoveNote(i + 1, mover, playedNotation, classify(loss, same), loss, bestNotation));
            if (listener != null) listener.onProgress(i + 1, moves.length);
        }
        return notes;
    }

    public static int count(List<MoveNote> notes, char color, Quality quality) {
        int n = 0;
        for (MoveNote m : notes) if (m.color == color && m.quality == quality) n++;
        return n;
    }

    private static String notation(ChessEngine position, Move move) {
        ChessEngine copy = position.copyForSearch();
        MoveResult r = copy.movePiece(move.from.r, move.from.c, move.to.r, move.to.c);
        if (r.valid && r.promotionPos != null) copy.promote('q');
        List<MoveRecord> history = copy.getMoveHistory();
        return history.isEmpty() ? (r.notation != null ? r.notation : move.toString())
                : history.get(history.size() - 1).notation;
    }

    private static Square square(char file, char rank) {
        return new Square(8 - (rank - '0'), file - 'a');
    }
}
