package com.library.ui;

import java.awt.Component;
import java.awt.Cursor;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

/**
 * Runs slow work (database calls, hashing, starting the web server) off the Event Dispatch Thread so
 * the window never freezes. While the work runs the given components are disabled and the cursor shows
 * "busy"; results are delivered back on the EDT, where it is safe to touch Swing components.
 */
public final class Async {

    private Async() {
    }

    /** Failures are shown in an error dialog attached to {@code parent}. */
    public static <T> void run(Component parent, Callable<T> work, Consumer<T> onSuccess, Component... busy) {
        runWithErrors(parent, work, onSuccess, e -> Ui.showError(parent, e), busy);
    }

    public static <T> void runWithErrors(Component parent, Callable<T> work, Consumer<T> onSuccess,
                                         Consumer<Exception> onError, Component... busy) {
        java.awt.Window window = parent == null ? null : SwingUtilities.getWindowAncestor(parent);
        for (Component c : busy) {
            c.setEnabled(false);
        }
        if (window != null) {
            window.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        }
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return work.call();
            }

            @Override
            protected void done() {
                for (Component c : busy) {
                    c.setEnabled(true);
                }
                if (window != null) {
                    window.setCursor(Cursor.getDefaultCursor());
                }
                try {
                    onSuccess.accept(get());
                } catch (ExecutionException e) {
                    Throwable cause = e.getCause();
                    onError.accept(cause instanceof Exception ex ? ex : new Exception(cause));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }
}
