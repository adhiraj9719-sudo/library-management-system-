package com.library.ui;

import javax.swing.Timer;

/** Runs an action only after the user has stopped typing for a moment, so each keystroke is not a query. */
public final class Debouncer {

    private final Timer timer;

    public Debouncer(int delayMillis, Runnable action) {
        this.timer = new Timer(delayMillis, e -> action.run());
        this.timer.setRepeats(false);
    }

    public void trigger() {
        timer.restart();
    }
}
