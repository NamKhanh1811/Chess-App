package com.nnk.chessena.engine;

public final class MoveRecord {
    public final String notation;
    public final char color;

    public MoveRecord(String notation, char color) {
        this.notation = notation;
        this.color = color;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof MoveRecord)) return false;
        MoveRecord m = (MoveRecord) o;
        return color == m.color && notation.equals(m.notation);
    }

    @Override
    public int hashCode() {
        return notation.hashCode() * 31 + color;
    }
}
