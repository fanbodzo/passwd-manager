package com.fanbo.launcher;

// komunikat z tego wyjatku trafia prosto do okna, wiec jest po polsku
public class LauncherException extends Exception {
    public LauncherException(String message) {
        super(message);
    }
}
