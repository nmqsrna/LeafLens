package com.leaflens.app.detection;

/**
 * Address of the Flask staff management API.
 * Change BASE_URL whenever the laptop's Wi-Fi address changes
 * (shown as "Running on http://..." when you start app.py).
 */
public final class ServerConfig {

    public static final String BASE_URL = "http://172.20.10.9:5000";

    private ServerConfig() { }
}