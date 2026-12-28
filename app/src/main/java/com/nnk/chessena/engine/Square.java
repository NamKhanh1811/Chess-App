package com.nnk.chessena.engine;

import androidx.annotation.NonNull;

public final class Square {
    public final int r;
    public final int c;

    public Square(int r, int c) {
        this.r = r;
        this.c = c;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Square)) return false;
        Square s = (Square) o;
        return r == s.r && c == s.c;
    }

    @Override
    public int hashCode() {
        return r * 8 + c;
    }

    @NonNull
    @Override
    public String toString() {
        return "Square(" + r + ", " + c + ")";
    }
}
