package com.nnk.chessena.data;

import com.nnk.chessena.R;
import com.nnk.chessena.ChessenaApp;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

public final class NetworkStatus {
    public static String offlineMessage() {
        return com.nnk.chessena.ChessenaApp.text(com.nnk.chessena.R.string.error_offline);
    }

    private NetworkStatus() {
    }

    public static boolean isOnline(Context context) {
        ConnectivityManager cm = (ConnectivityManager) context.getApplicationContext()
                .getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return true;
        Network network = cm.getActiveNetwork();
        if (network == null) return false;
        NetworkCapabilities caps = cm.getNetworkCapabilities(network);
        return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }
}
