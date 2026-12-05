package com.wps.imgbed;

public class WpsException extends RuntimeException {
    private final int status;

    public WpsException(String msg) { this(msg, 502); }

    public WpsException(String msg, int status) {
        super(msg);
        this.status = status;
    }

    public int getStatus() { return status; }
}