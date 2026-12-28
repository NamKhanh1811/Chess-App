package com.nnk.chessena.engine;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ChessEngine {

    public static final String EMPTY = "__";

    public static final String[][] INITIAL_BOARD = {
            {"br", "bn", "bb", "bq", "bk", "bb", "bn", "br"},
            {"bp", "bp", "bp", "bp", "bp", "bp", "bp", "bp"},
            {EMPTY, EMPTY, EMPTY, EMPTY, EMPTY, EMPTY, EMPTY, EMPTY},
            {EMPTY, EMPTY, EMPTY, EMPTY, EMPTY, EMPTY, EMPTY, EMPTY},
            {EMPTY, EMPTY, EMPTY, EMPTY, EMPTY, EMPTY, EMPTY, EMPTY},
            {EMPTY, EMPTY, EMPTY, EMPTY, EMPTY, EMPTY, EMPTY, EMPTY},
            {"wp", "wp", "wp", "wp", "wp", "wp", "wp", "wp"},
            {"wr", "wn", "wb", "wq", "wk", "wb", "wn", "wr"},
    };

    public static final int[][] ROOK_DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    public static final int[][] BISHOP_DIRS = {{1, 1}, {-1, -1}, {1, -1}, {-1, 1}};
    public static final int[][] QUEEN_DIRS = {
            {1, 0}, {-1, 0}, {0, 1}, {0, -1},
            {1, 1}, {-1, -1}, {1, -1}, {-1, 1},
    };
    public static final int[][] KNIGHT_JUMPS = {
            {2, 1}, {2, -1}, {-2, 1}, {-2, -1},
            {1, 2}, {1, -2}, {-1, 2}, {-1, -2},
    };
    private static final String FILES = "abcdefgh";
    private static final String RANKS = "87654321";

    private static final int FIFTY_MOVE_HALFMOVES = 100;

    public static String[][] initialBoard() {
        return deepCopy(INITIAL_BOARD);
    }

    public static String[][] deepCopy(String[][] board) {
        String[][] copy = new String[board.length][];
        for (int r = 0; r < board.length; r++) copy[r] = board[r].clone();
        return copy;
    }

    private String[][] board = initialBoard();
    private char turn = 'w';
    private MovedFlags moved = new MovedFlags();
    private final List<MoveRecord> moveHistory = new ArrayList<>();
    private final List<String> whiteLost = new ArrayList<>();
    private final List<String> blackLost = new ArrayList<>();

    private Square pendingPromotion = null;
    private GameOver gameOver = null;

    private Square enPassant = null;
    private int halfmoveClock = 0;
    private final Map<String, Integer> positionCounts = new HashMap<>();

    public ChessEngine() {
        recordPosition();
    }

    public String[][] getBoard() { return board; }
    public char getTurn() { return turn; }
    public MovedFlags getMoved() { return moved; }
    public List<MoveRecord> getMoveHistory() { return moveHistory; }
    public List<String> getWhiteLost() { return whiteLost; }
    public List<String> getBlackLost() { return blackLost; }
    public Square getPendingPromotion() { return pendingPromotion; }
    public GameOver getGameOver() { return gameOver; }
    public Square getEnPassantTarget() { return enPassant; }
    public int getHalfmoveClock() { return halfmoveClock; }

    private void clearState() {
        turn = 'w';
        moved = new MovedFlags();
        moveHistory.clear();
        whiteLost.clear();
        blackLost.clear();
        pendingPromotion = null;
        gameOver = null;
        enPassant = null;
        halfmoveClock = 0;
        positionCounts.clear();
        snapshotStack.clear();
    }

    public void reset() {
        clearState();
        board = initialBoard();
        recordPosition();
    }

    public void loadPosition(String[][] rows, char sideToMove) {
        loadPosition(rows, sideToMove, new MovedFlags(true, true, true, true, true, true));
    }

    public void loadPosition(String[][] rows, char sideToMove, MovedFlags movedFlags) {
        loadPosition(rows, sideToMove, movedFlags, null);
    }

    public void loadPosition(String[][] rows, char sideToMove, MovedFlags movedFlags, Square enPassantTarget) {
        clearState();
        board = deepCopy(rows);
        turn = sideToMove;
        moved = movedFlags;
        enPassant = enPassantTarget;
        recordPosition();
    }

    public boolean inBounds(int r, int c) {
        return r >= 0 && r <= 7 && c >= 0 && c <= 7;
    }

    private boolean isEmptySquare(int r, int c) {
        return inBounds(r, c) && board[r][c].charAt(0) == '_';
    }

    private boolean isEnemy(int r, int c, char color) {
        if (!inBounds(r, c)) return false;
        char owner = board[r][c].charAt(0);
        return owner != '_' && owner != color;
    }

    private boolean isPiece(int r, int c, char color, char type) {
        if (!inBounds(r, c)) return false;
        String p = board[r][c];
        return p.charAt(0) == color && p.charAt(1) == type;
    }

    private static char opposite(char color) {
        return color == 'w' ? 'b' : 'w';
    }

    public boolean isSquareAttacked(int r, int c, char by) {
        int pawnRow = by == 'w' ? r + 1 : r - 1;
        if (isPiece(pawnRow, c - 1, by, 'p') || isPiece(pawnRow, c + 1, by, 'p')) return true;
        for (int[] j : KNIGHT_JUMPS) {
            if (isPiece(r + j[0], c + j[1], by, 'n')) return true;
        }
        for (int[] d : QUEEN_DIRS) {
            if (isPiece(r + d[0], c + d[1], by, 'k')) return true;
        }
        for (int[] d : ROOK_DIRS) {
            if (rayHits(r, c, d[0], d[1], by, 'r')) return true;
        }
        for (int[] d : BISHOP_DIRS) {
            if (rayHits(r, c, d[0], d[1], by, 'b')) return true;
        }
        return false;
    }

    private boolean rayHits(int r, int c, int dr, int dc, char by, char slider) {
        int row = r + dr;
        int col = c + dc;
        while (inBounds(row, col)) {
            String p = board[row][col];
            if (!p.equals(EMPTY)) {
                return p.charAt(0) == by && (p.charAt(1) == slider || p.charAt(1) == 'q');
            }
            row += dr;
            col += dc;
        }
        return false;
    }

    public boolean isKingUnderAttack(char color) {
        Square king = kingSquare(color);
        return king != null && isSquareAttacked(king.r, king.c, opposite(color));
    }

    public Square kingSquare(char color) {
        String king = color + "k";
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                if (board[r][c].equals(king)) return new Square(r, c);
            }
        }
        return null;
    }

    private void addRay(List<Square> moves, int r, int c, int dr, int dc, boolean repeat, char color) {
        int row = r + dr;
        int col = c + dc;
        while (inBounds(row, col)) {
            if (isEmptySquare(row, col)) {
                moves.add(new Square(row, col));
            } else {
                if (isEnemy(row, col, color)) moves.add(new Square(row, col));
                break;
            }
            if (!repeat) break;
            row += dr;
            col += dc;
        }
    }

    private List<Square> pseudoMoves(String piece, int r, int c) {
        List<Square> moves = new ArrayList<>(28);
        if (piece == null || piece.length() < 2 || piece.equals(EMPTY) || !inBounds(r, c)) return moves;

        char type = piece.charAt(1);
        char color = piece.charAt(0);

        switch (type) {
            case 'p': {
                int dir = color == 'w' ? -1 : 1;
                int startRow = color == 'w' ? 6 : 1;
                int one = r + dir;
                if (inBounds(one, c) && isEmptySquare(one, c)) {
                    moves.add(new Square(one, c));
                    int two = r + 2 * dir;
                    if (r == startRow && inBounds(two, c) && isEmptySquare(two, c)) moves.add(new Square(two, c));
                }
                for (int dc : new int[]{-1, 1}) {
                    int nr = r + dir;
                    int nc = c + dc;
                    if (!inBounds(nr, nc)) continue;
                    if (isEnemy(nr, nc, color)) {
                        moves.add(new Square(nr, nc));
                    } else if (enPassant != null && color == turn && enPassant.r == nr && enPassant.c == nc) {
                        moves.add(new Square(nr, nc));
                    }
                }
                break;
            }
            case 'r':
                for (int[] d : ROOK_DIRS) addRay(moves, r, c, d[0], d[1], true, color);
                break;
            case 'b':
                for (int[] d : BISHOP_DIRS) addRay(moves, r, c, d[0], d[1], true, color);
                break;
            case 'q':
                for (int[] d : QUEEN_DIRS) addRay(moves, r, c, d[0], d[1], true, color);
                break;
            case 'k':
                for (int[] d : QUEEN_DIRS) addRay(moves, r, c, d[0], d[1], false, color);
                break;
            case 'n':
                for (int[] j : KNIGHT_JUMPS) {
                    int nr = r + j[0];
                    int nc = c + j[1];
                    if (inBounds(nr, nc) && (isEmptySquare(nr, nc) || isEnemy(nr, nc, color))) {
                        moves.add(new Square(nr, nc));
                    }
                }
                break;
            default:
                break;
        }
        return moves;
    }

    int pseudoMobility(String piece, int r, int c) {
        if (piece == null || piece.length() < 2 || piece.equals(EMPTY) || !inBounds(r, c)) return 0;
        char color = piece.charAt(0);
        switch (piece.charAt(1)) {
            case 'p': {
                int dir = color == 'w' ? -1 : 1;
                int one = r + dir;
                int n = 0;
                if (isEmptySquare(one, c)) {
                    n++;
                    int startRow = color == 'w' ? 6 : 1;
                    if (r == startRow && isEmptySquare(r + 2 * dir, c)) n++;
                }
                for (int dc = -1; dc <= 1; dc += 2) {
                    int nc = c + dc;
                    if (!inBounds(one, nc)) continue;
                    if (isEnemy(one, nc, color)) n++;
                    else if (enPassant != null && color == turn && enPassant.r == one && enPassant.c == nc) n++;
                }
                return n;
            }
            case 'r': return countRays(r, c, ROOK_DIRS, true, color);
            case 'b': return countRays(r, c, BISHOP_DIRS, true, color);
            case 'q': return countRays(r, c, QUEEN_DIRS, true, color);
            case 'k': return countRays(r, c, QUEEN_DIRS, false, color);
            case 'n': {
                int n = 0;
                for (int[] j : KNIGHT_JUMPS) {
                    int nr = r + j[0];
                    int nc = c + j[1];
                    if (inBounds(nr, nc) && (isEmptySquare(nr, nc) || isEnemy(nr, nc, color))) n++;
                }
                return n;
            }
            default:
                return 0;
        }
    }

    private int countRays(int r, int c, int[][] dirs, boolean repeat, char color) {
        int n = 0;
        for (int[] d : dirs) {
            int row = r + d[0];
            int col = c + d[1];
            while (inBounds(row, col)) {
                String p = board[row][col];
                if (p.equals(EMPTY)) {
                    n++;
                } else {
                    if (p.charAt(0) != color) n++;
                    break;
                }
                if (!repeat) break;
                row += d[0];
                col += d[1];
            }
        }
        return n;
    }

    private boolean leavesKingInCheck(int fr, int fc, int tr, int tc, char color, Square kingSq) {
        return leavesKingInCheckAt(fr, fc, tr, tc, color, kingSq == null ? -1 : kingSq.r, kingSq == null ? -1 : kingSq.c);
    }

    private boolean leavesKingInCheckAt(int fr, int fc, int tr, int tc, char color, int kingRow, int kingCol) {
        String piece = board[fr][fc];
        String target = board[tr][tc];
        int kr;
        int kc;
        if (piece.charAt(1) == 'k') {
            kr = tr;
            kc = tc;
        } else if (kingRow >= 0) {
            kr = kingRow;
            kc = kingCol;
        } else {
            return false;
        }

        boolean enPassantCapture = piece.charAt(1) == 'p' && fc != tc && target.equals(EMPTY);
        String epPawn = null;
        if (enPassantCapture) {
            epPawn = board[fr][tc];
            board[fr][tc] = EMPTY;
        }
        board[tr][tc] = piece;
        board[fr][fc] = EMPTY;

        boolean attacked = isSquareAttacked(kr, kc, opposite(color));

        board[fr][fc] = piece;
        board[tr][tc] = target;
        if (enPassantCapture) board[fr][tc] = epPawn;
        return attacked;
    }

    public boolean canCastle(int row, CastleSide side) {
        char color;
        if (row == 7) color = 'w';
        else if (row == 0) color = 'b';
        else return false;

        boolean kingMoved = color == 'w' ? moved.wk : moved.bk;
        boolean rookMoved;
        if (side == CastleSide.KINGSIDE) rookMoved = color == 'w' ? moved.wr2 : moved.br2;
        else rookMoved = color == 'w' ? moved.wr1 : moved.br1;
        if (kingMoved || rookMoved) return false;

        String[] b = board[row];
        String king = color + "k";
        String rook = color + "r";
        if (!b[4].equals(king)) return false;
        char enemy = opposite(color);

        if (side == CastleSide.KINGSIDE) {
            if (!b[7].equals(rook) || !b[5].equals(EMPTY) || !b[6].equals(EMPTY)) return false;
            return !isSquareAttacked(row, 4, enemy) && !isSquareAttacked(row, 5, enemy)
                    && !isSquareAttacked(row, 6, enemy);
        } else {
            if (!b[0].equals(rook) || !b[1].equals(EMPTY) || !b[2].equals(EMPTY) || !b[3].equals(EMPTY)) return false;
            return !isSquareAttacked(row, 4, enemy) && !isSquareAttacked(row, 3, enemy)
                    && !isSquareAttacked(row, 2, enemy);
        }
    }

    private List<Square> legalMoves(String piece, int r, int c, Square kingSq) {
        List<Square> pseudo = pseudoMoves(piece, r, c);
        List<Square> moves = new ArrayList<>(pseudo.size() + 2);
        char color = piece.charAt(0);
        for (Square to : pseudo) {
            String target = board[to.r][to.c];
            if (!target.equals(EMPTY) && target.charAt(1) == 'k') continue;
            if (!leavesKingInCheck(r, c, to.r, to.c, color, kingSq)) moves.add(to);
        }
        if (piece.charAt(1) == 'k' && c == 4) {
            if (canCastle(r, CastleSide.KINGSIDE)) moves.add(new Square(r, 6));
            if (canCastle(r, CastleSide.QUEENSIDE)) moves.add(new Square(r, 2));
        }
        return moves;
    }

    public List<Square> getMoves(String piece, int r, int c) {
        if (piece == null || piece.length() < 2 || piece.equals(EMPTY) || !inBounds(r, c)) return new ArrayList<>();
        return legalMoves(piece, r, c, kingSquare(piece.charAt(0)));
    }

    public List<Square> legalMovesFrom(int r, int c) {
        if (!inBounds(r, c) || gameOver != null || pendingPromotion != null) return new ArrayList<>();
        String piece = board[r][c];
        if (piece.equals(EMPTY) || piece.charAt(0) != turn) return new ArrayList<>();
        return getMoves(piece, r, c);
    }

    public List<Move> allMovesFor(char color) {
        List<Move> res = new ArrayList<>(40);
        Square king = kingSquare(color);
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                String p = board[r][c];
                if (!p.equals(EMPTY) && p.charAt(0) == color) {
                    for (Square m : legalMoves(p, r, c, king)) res.add(new Move(new Square(r, c), m));
                }
            }
        }
        return res;
    }

    public boolean hasLegalMove(char color) {
        Square king = kingSquare(color);
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                String p = board[r][c];
                if (p.equals(EMPTY) || p.charAt(0) != color) continue;
                for (Square to : pseudoMoves(p, r, c)) {
                    String target = board[to.r][to.c];
                    if (!target.equals(EMPTY) && target.charAt(1) == 'k') continue;
                    if (!leavesKingInCheck(r, c, to.r, to.c, color, king)) return true;
                }
            }
        }
        return false;
    }

    private String applyMoveCore(int fr, int fc, int tr, int tc) {
        String piece = board[fr][fc];
        String captured = board[tr][tc];
        char color = piece.charAt(0);
        char type = piece.charAt(1);

        if (type == 'p' && fc != tc && captured.equals(EMPTY)) {
            captured = board[fr][tc];
            board[fr][tc] = EMPTY;
        }
        if (type == 'k' && Math.abs(tc - fc) == 2) {
            if (tc == 6) {
                board[tr][5] = board[tr][7];
                board[tr][7] = EMPTY;
            } else {
                board[tr][3] = board[tr][0];
                board[tr][0] = EMPTY;
            }
        }
        board[tr][tc] = piece;
        board[fr][fc] = EMPTY;

        if (type == 'k') {
            if (color == 'w') moved.wk = true;
            else moved.bk = true;
        }
        if (fr == 7 && fc == 0 || tr == 7 && tc == 0) moved.wr1 = true;
        if (fr == 7 && fc == 7 || tr == 7 && tc == 7) moved.wr2 = true;
        if (fr == 0 && fc == 0 || tr == 0 && tc == 0) moved.br1 = true;
        if (fr == 0 && fc == 7 || tr == 0 && tc == 7) moved.br2 = true;

        enPassant = (type == 'p' && Math.abs(tr - fr) == 2) ? new Square((fr + tr) / 2, fc) : null;
        return captured;
    }

    private static boolean isPromotionMove(String piece, int toRow) {
        return (piece.equals("wp") && toRow == 0) || (piece.equals("bp") && toRow == 7);
    }

    public MoveResult movePiece(int fromRow, int fromCol, int toRow, int toCol) {
        if (gameOver != null || pendingPromotion != null) return MoveResult.INVALID;
        if (!inBounds(fromRow, fromCol) || !inBounds(toRow, toCol)) return MoveResult.INVALID;

        String piece = board[fromRow][fromCol];
        if (piece.equals(EMPTY) || piece.charAt(0) != turn) return MoveResult.INVALID;

        boolean isValid = getMoves(piece, fromRow, fromCol).contains(new Square(toRow, toCol));
        if (!isValid) return MoveResult.INVALID;

        char mover = turn;
        String notation = notationFor(fromRow, fromCol, toRow, toCol, piece);
        CastleSide castle = null;
        if (piece.charAt(1) == 'k' && Math.abs(toCol - fromCol) == 2) {
            castle = toCol == 6 ? CastleSide.KINGSIDE : CastleSide.QUEENSIDE;
        }

        String captured = applyMoveCore(fromRow, fromCol, toRow, toCol);
        moveHistory.add(new MoveRecord(notation, mover));
        if (!captured.equals(EMPTY)) {
            if (captured.charAt(0) == 'w') whiteLost.add(captured);
            else blackLost.add(captured);
        }
        halfmoveClock = (piece.charAt(1) == 'p' || !captured.equals(EMPTY)) ? 0 : halfmoveClock + 1;
        turn = opposite(mover);

        if (isPromotionMove(piece, toRow)) {
            pendingPromotion = new Square(toRow, toCol);
            return new MoveResult(true, captured, notation, castle, pendingPromotion, null);
        }

        finishMove(mover);
        return new MoveResult(true, captured, lastNotation(), castle, null, gameOver);
    }

    public boolean promote(char newPiece) {
        Square pos = pendingPromotion;
        if (pos == null) return false;
        if ("qrbn".indexOf(newPiece) < 0) return false;
        char color = board[pos.r][pos.c].charAt(0);
        board[pos.r][pos.c] = "" + color + newPiece;
        pendingPromotion = null;
        if (!moveHistory.isEmpty()) {
            MoveRecord last = moveHistory.remove(moveHistory.size() - 1);
            moveHistory.add(new MoveRecord(last.notation + "=" + Character.toUpperCase(newPiece), last.color));
        }
        finishMove(color);
        return true;
    }

    private String lastNotation() {
        return moveHistory.get(moveHistory.size() - 1).notation;
    }

    private void finishMove(char mover) {
        int occurrences = recordPosition();
        boolean inCheck = isKingUnderAttack(turn);
        String suffix = "";

        if (!hasLegalMove(turn)) {
            if (inCheck) {
                suffix = "#";
                gameOver = new GameOver(mover, GameOver.Reason.CHECKMATE);
            } else {
                gameOver = GameOver.draw(GameOver.Reason.STALEMATE);
            }
        } else {
            if (inCheck) suffix = "+";
            if (insufficientMaterial()) {
                gameOver = GameOver.draw(GameOver.Reason.INSUFFICIENT_MATERIAL);
            } else if (halfmoveClock >= FIFTY_MOVE_HALFMOVES) {
                gameOver = GameOver.draw(GameOver.Reason.FIFTY_MOVES);
            } else if (occurrences >= 3) {
                gameOver = GameOver.draw(GameOver.Reason.REPETITION);
            }
        }

        if (!suffix.isEmpty() && !moveHistory.isEmpty()) {
            MoveRecord last = moveHistory.remove(moveHistory.size() - 1);
            moveHistory.add(new MoveRecord(last.notation + suffix, last.color));
        }
    }

    public void endGame(char winner, GameOver.Reason reason) {
        gameOver = new GameOver(winner, reason);
    }

    private boolean insufficientMaterial() {
        int minors = 0;
        boolean onlyBishops = true;
        int bishopSquareColor = -1;
        boolean sameBishopColor = true;
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                String p = board[r][c];
                if (p.equals(EMPTY)) continue;
                char t = p.charAt(1);
                if (t == 'k') continue;
                if (t == 'p' || t == 'r' || t == 'q') return false;
                minors++;
                if (t == 'n') {
                    onlyBishops = false;
                } else {
                    int squareColor = (r + c) % 2;
                    if (bishopSquareColor == -1) bishopSquareColor = squareColor;
                    else if (bishopSquareColor != squareColor) sameBishopColor = false;
                }
            }
        }
        if (minors <= 1) return true;
        return onlyBishops && sameBishopColor;
    }

    private String positionKey() {
        StringBuilder sb = new StringBuilder(96);
        for (String[] row : board) {
            for (String cell : row) sb.append(cell);
        }
        sb.append(turn);
        sb.append(castleRightFlag(7, 'w', moved.wk, moved.wr2, 7)).append(castleRightFlag(7, 'w', moved.wk, moved.wr1, 0));
        sb.append(castleRightFlag(0, 'b', moved.bk, moved.br2, 7)).append(castleRightFlag(0, 'b', moved.bk, moved.br1, 0));
        if (enPassant != null && canCaptureEnPassant()) sb.append(enPassant.r).append(enPassant.c);
        return sb.toString();
    }

    private char castleRightFlag(int row, char color, boolean kingMoved, boolean rookMoved, int rookCol) {
        boolean ok = !kingMoved && !rookMoved && board[row][4].equals(color + "k")
                && board[row][rookCol].equals(color + "r");
        return ok ? '1' : '0';
    }

    private boolean canCaptureEnPassant() {
        int pawnRow = turn == 'w' ? enPassant.r + 1 : enPassant.r - 1;
        Square king = kingSquare(turn);
        for (int dc : new int[]{-1, 1}) {
            int pc = enPassant.c + dc;
            if (isPiece(pawnRow, pc, turn, 'p')
                    && !leavesKingInCheck(pawnRow, pc, enPassant.r, enPassant.c, turn, king)) {
                return true;
            }
        }
        return false;
    }

    private int recordPosition() {
        String key = positionKey();
        Integer old = positionCounts.get(key);
        int n = old == null ? 1 : old + 1;
        positionCounts.put(key, n);
        return n;
    }

    private static final class Snapshot {
        final String[][] board;
        final MovedFlags moved;
        final char turn;
        final Square enPassant;

        Snapshot(String[][] board, MovedFlags moved, char turn, Square enPassant) {
            this.board = board;
            this.moved = moved;
            this.turn = turn;
            this.enPassant = enPassant;
        }
    }

    private final ArrayList<Snapshot> snapshotStack = new ArrayList<>();

    void pushSnapshot() {
        snapshotStack.add(new Snapshot(deepCopy(board), moved.copy(), turn, enPassant));
    }

    void popSnapshot() {
        if (snapshotStack.isEmpty()) return;
        Snapshot s = snapshotStack.remove(snapshotStack.size() - 1);
        board = s.board;
        moved = s.moved;
        turn = s.turn;
        enPassant = s.enPassant;
    }

    void applyMoveSilent(int fromRow, int fromCol, int toRow, int toCol) {
        applyMoveSilent(fromRow, fromCol, toRow, toCol, 'q');
    }

    void applyMoveSilent(int fromRow, int fromCol, int toRow, int toCol, char promoteTo) {
        String piece = board[fromRow][fromCol];
        applyMoveCore(fromRow, fromCol, toRow, toCol);
        if (isPromotionMove(piece, toRow)) board[toRow][toCol] = "" + piece.charAt(0) + promoteTo;
        turn = opposite(turn);
    }

    private final int[] oneMove = new int[256];
    private int[][] moveBuffers = new int[8][];

    private int[] killers = new int[16];

    int killer(int ply, int slot) {
        int i = ply * 2 + slot;
        return i < killers.length ? killers[i] : -1;
    }

    void storeKiller(int ply, int code) {
        int need = ply * 2 + 2;
        if (need > killers.length) killers = java.util.Arrays.copyOf(killers, need + 8);
        if (killers[ply * 2] == code) return;
        killers[ply * 2 + 1] = killers[ply * 2];
        killers[ply * 2] = code;
    }

    int[] moveBuffer(int ply) {
        if (ply >= moveBuffers.length) moveBuffers = java.util.Arrays.copyOf(moveBuffers, ply + 4);
        int[] b = moveBuffers[ply];
        if (b == null) {
            b = new int[256];
            moveBuffers[ply] = b;
        }
        return b;
    }

    boolean hasLegalMoveFast() {
        return genLegal(oneMove, true) > 0;
    }

    private int emitLegal(int[] buf, int n, int fr, int fc, int tr, int tc, char color, int kr, int kc) {
        if (board[tr][tc].charAt(1) == 'k') return n;
        if (leavesKingInCheckAt(fr, fc, tr, tc, color, kr, kc)) return n;
        buf[n] = (fr << 9) | (fc << 6) | (tr << 3) | tc;
        return n + 1;
    }

    private int emitRays(int[] buf, int n, int r, int c, int[][] dirs, boolean repeat, char color, int kr, int kc) {
        for (int[] d : dirs) {
            int row = r + d[0];
            int col = c + d[1];
            while (inBounds(row, col)) {
                String t = board[row][col];
                if (t.charAt(0) == '_') {
                    n = emitLegal(buf, n, r, c, row, col, color, kr, kc);
                } else {
                    if (t.charAt(0) != color) n = emitLegal(buf, n, r, c, row, col, color, kr, kc);
                    break;
                }
                if (!repeat) break;
                row += d[0];
                col += d[1];
            }
        }
        return n;
    }

    int genLegal(int[] buf, boolean firstOnly) {
        final char color = turn;
        int kr = -1;
        int kc = -1;
        search:
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                String p = board[r][c];
                if (p.charAt(0) == color && p.charAt(1) == 'k') {
                    kr = r;
                    kc = c;
                    break search;
                }
            }
        }
        int n = 0;
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                String p = board[r][c];
                if (p.charAt(0) != color) continue;
                switch (p.charAt(1)) {
                    case 'p': {
                        int dir = color == 'w' ? -1 : 1;
                        int one = r + dir;
                        if (inBounds(one, c) && board[one][c].charAt(0) == '_') {
                            n = emitLegal(buf, n, r, c, one, c, color, kr, kc);
                            int two = r + 2 * dir;
                            if (r == (color == 'w' ? 6 : 1) && inBounds(two, c) && board[two][c].charAt(0) == '_') {
                                n = emitLegal(buf, n, r, c, two, c, color, kr, kc);
                            }
                        }
                        for (int dc = -1; dc <= 1; dc += 2) {
                            int nc = c + dc;
                            if (!inBounds(one, nc)) continue;
                            char tc0 = board[one][nc].charAt(0);
                            if (tc0 != '_' && tc0 != color) {
                                n = emitLegal(buf, n, r, c, one, nc, color, kr, kc);
                            } else if (enPassant != null && enPassant.r == one && enPassant.c == nc) {
                                n = emitLegal(buf, n, r, c, one, nc, color, kr, kc);
                            }
                        }
                        break;
                    }
                    case 'n':
                        for (int[] j : KNIGHT_JUMPS) {
                            int nr = r + j[0];
                            int nc = c + j[1];
                            if (inBounds(nr, nc) && board[nr][nc].charAt(0) != color) {
                                n = emitLegal(buf, n, r, c, nr, nc, color, kr, kc);
                            }
                        }
                        break;
                    case 'b':
                        n = emitRays(buf, n, r, c, BISHOP_DIRS, true, color, kr, kc);
                        break;
                    case 'r':
                        n = emitRays(buf, n, r, c, ROOK_DIRS, true, color, kr, kc);
                        break;
                    case 'q':
                        n = emitRays(buf, n, r, c, QUEEN_DIRS, true, color, kr, kc);
                        break;
                    case 'k':
                        n = emitRays(buf, n, r, c, QUEEN_DIRS, false, color, kr, kc);
                        if (c == 4 && !firstOnly) {
                            if (canCastle(r, CastleSide.KINGSIDE)) buf[n++] = (r << 9) | (4 << 6) | (r << 3) | 6;
                            if (canCastle(r, CastleSide.QUEENSIDE)) buf[n++] = (r << 9) | (4 << 6) | (r << 3) | 2;
                        }
                        break;
                    default:
                        break;
                }
                if (firstOnly && n > 0) return n;
            }
        }
        return n;
    }

    private String[] undoPiece = new String[64];
    private String[] undoTarget = new String[64];
    private String[] undoEpPawn = new String[64];
    private Square[] undoEnPassant = new Square[64];
    private int[] undoInfo = new int[64];
    private int undoTop = 0;

    private static int packFlags(MovedFlags m) {
        return (m.wk ? 1 : 0) | (m.bk ? 2 : 0) | (m.wr1 ? 4 : 0) | (m.wr2 ? 8 : 0) | (m.br1 ? 16 : 0) | (m.br2 ? 32 : 0);
    }

    private void unpackFlags(int f) {
        moved.wk = (f & 1) != 0;
        moved.bk = (f & 2) != 0;
        moved.wr1 = (f & 4) != 0;
        moved.wr2 = (f & 8) != 0;
        moved.br1 = (f & 16) != 0;
        moved.br2 = (f & 32) != 0;
    }

    void makeMove(int fr, int fc, int tr, int tc) {
        if (undoTop == undoPiece.length) {
            int n = undoTop * 2;
            undoPiece = java.util.Arrays.copyOf(undoPiece, n);
            undoTarget = java.util.Arrays.copyOf(undoTarget, n);
            undoEpPawn = java.util.Arrays.copyOf(undoEpPawn, n);
            undoEnPassant = java.util.Arrays.copyOf(undoEnPassant, n);
            undoInfo = java.util.Arrays.copyOf(undoInfo, n);
        }
        String piece = board[fr][fc];
        int i = undoTop++;
        undoPiece[i] = piece;
        undoTarget[i] = board[tr][tc];
        undoEpPawn[i] = (piece.charAt(1) == 'p' && fc != tc && board[tr][tc].equals(EMPTY)) ? board[fr][tc] : null;
        undoEnPassant[i] = enPassant;
        undoInfo[i] = packFlags(moved) | (fr << 6) | (fc << 9) | (tr << 12) | (tc << 15);
        applyMoveCore(fr, fc, tr, tc);
        if (isPromotionMove(piece, tr)) board[tr][tc] = piece.charAt(0) + "q";
        turn = opposite(turn);
    }

    void unmakeMove() {
        int i = --undoTop;
        int info = undoInfo[i];
        int fr = (info >> 6) & 7;
        int fc = (info >> 9) & 7;
        int tr = (info >> 12) & 7;
        int tc = (info >> 15) & 7;
        String piece = undoPiece[i];
        if (piece.charAt(1) == 'k' && Math.abs(tc - fc) == 2) {
            if (tc == 6) {
                board[tr][7] = board[tr][5];
                board[tr][5] = EMPTY;
            } else {
                board[tr][0] = board[tr][3];
                board[tr][3] = EMPTY;
            }
        }
        board[fr][fc] = piece;
        board[tr][tc] = undoTarget[i];
        if (undoEpPawn[i] != null) board[fr][tc] = undoEpPawn[i];
        enPassant = undoEnPassant[i];
        unpackFlags(info);
        turn = opposite(turn);
        undoEpPawn[i] = null;
    }

    public ChessEngine copyForSearch() {
        ChessEngine e = new ChessEngine();
        e.board = deepCopy(board);
        e.turn = turn;
        e.moved = moved.copy();
        e.enPassant = enPassant;
        return e;
    }

    private String notationFor(int fromRow, int fromCol, int toRow, int toCol, String piece) {
        char type = piece.charAt(1);
        if (type == 'k' && Math.abs(toCol - fromCol) == 2) return toCol == 6 ? "O-O" : "O-O-O";

        boolean capture = !board[toRow][toCol].equals(EMPTY)
                || (type == 'p' && fromCol != toCol);
        StringBuilder sb = new StringBuilder();
        if (type == 'p') {
            if (capture) sb.append(FILES.charAt(fromCol));
        } else {
            sb.append(Character.toUpperCase(type));
            if (type != 'k') {
                boolean ambiguous = false;
                boolean sameFile = false;
                boolean sameRank = false;
                Square target = new Square(toRow, toCol);
                for (int r = 0; r < 8; r++) {
                    for (int c = 0; c < 8; c++) {
                        if ((r == fromRow && c == fromCol) || !board[r][c].equals(piece)) continue;
                        if (getMoves(piece, r, c).contains(target)) {
                            ambiguous = true;
                            if (c == fromCol) sameFile = true;
                            if (r == fromRow) sameRank = true;
                        }
                    }
                }
                if (ambiguous) {
                    if (!sameFile) sb.append(FILES.charAt(fromCol));
                    else if (!sameRank) sb.append(RANKS.charAt(fromRow));
                    else sb.append(FILES.charAt(fromCol)).append(RANKS.charAt(fromRow));
                }
            }
        }
        if (capture) sb.append('x');
        sb.append(squareName(toRow, toCol));
        return sb.toString();
    }

    public static String toChessNotation(int fromRow, int fromCol, int toRow, int toCol, String piece, String captured) {
        if (piece.charAt(1) == 'k' && Math.abs(toCol - fromCol) == 2) return toCol == 6 ? "O-O" : "O-O-O";
        String to = squareName(toRow, toCol);
        boolean isPawn = piece.charAt(1) == 'p';
        String pieceChar = isPawn ? "" : String.valueOf(Character.toUpperCase(piece.charAt(1)));
        String capture = "";
        if (!captured.equals(EMPTY)) capture = isPawn ? FILES.charAt(fromCol) + "x" : "x";
        return pieceChar + capture + to;
    }

    public static String squareName(int r, int c) {
        return "" + FILES.charAt(c) + RANKS.charAt(r);
    }
}
