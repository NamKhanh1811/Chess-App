package com.nnk.chessena.data.remote;

public class UpdateProfileRequest {
    public final String email;
    public final String nationality;
    public final Integer birthYear;

    public UpdateProfileRequest(String email, String nationality, Integer birthYear) {
        this.email = email;
        this.nationality = nationality;
        this.birthYear = birthYear;
    }
}
