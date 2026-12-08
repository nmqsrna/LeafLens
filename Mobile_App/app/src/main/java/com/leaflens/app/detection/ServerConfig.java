package com.leaflens.app.detection;

/**
 * Address of the Flask prediction server.
 * Change BASE_URL whenever the laptop's Wi-Fi address changes
 * (shown as "Running on http://..." when you start app.py).
 */
public final class ServerConfig {

    public static final String BASE_URL = "http://172.20.10.9:5000";

    public static final String PREDICT_URL = BASE_URL + "/predict";

    private ServerConfig() { }
}