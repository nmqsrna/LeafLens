package com.leaflens.app.detection;

/**
 * Address of the Flask staff management API (UC-005).
 * The server is hosted online on Render (HTTPS), so the app works
 * anywhere with internet and does not need the laptop.
 * updated 19_12_2026: laptop address replaced with the Render address
 */
public final class ServerConfig {

    public static final String BASE_URL = "https://leaflens-staff.onrender.com";

    private ServerConfig() { }
}