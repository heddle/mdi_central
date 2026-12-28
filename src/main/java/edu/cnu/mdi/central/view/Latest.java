package edu.cnu.mdi.central.view;

import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;

import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * Works something out away from the window, for the latest wish only, and not at all while nobody can see it.
 *
 * @param <W> what is wished for. Two wishes that are equal have the same result.
 * @param <T> the result
 */
final class Latest<W, T> {

    private final ExecutorService worker;
    private final Function<W, T> maker;
    private final Consumer<T> done;
    private final BooleanSupplier seen;
    /** Looks now and then whether a view that was covered can be seen again. */
    private final Timer waiting = new Timer(200, e -> refresh());
    private W wish;
    private W started;
    private W finished;
    private boolean busy;

    Latest(String name, Function<W, T> maker, Consumer<T> done, BooleanSupplier seen) {
        this.maker = maker;
        this.done = done;
        this.seen = seen;
        worker = Executors.newSingleThreadExecutor(task -> {
            Thread thread = new Thread(task, name);
            thread.setDaemon(true);
            return thread;
        });
    }

    /** Asks for a result, or for none if the wish is null. */
    void want(W next) {
        wish = next;
        refresh();
    }

    private void refresh() {
        if (wish == null || wish.equals(finished)) {
            waiting.stop();
        } else if (!seen.getAsBoolean()) {
            waiting.start();
        } else {
            waiting.stop();
            if (!busy) {
                begin();
            }
        }
    }

    private void begin() {
        started = wish;
        busy = true;
        W mine = started;
        worker.execute(() -> {
            T made = null;
            try {
                made = maker.apply(mine);
            } finally {
                T result = made;
                SwingUtilities.invokeLater(() -> {
                    busy = false;
                    // Even one that failed is finished, or it would be tried again without end.
                    finished = mine;
                    if (result != null && wish != null) {
                        done.accept(result);
                    }
                    refresh();
                });
            }
        });
    }

    /** Whether the last result belongs to the last wish. */
    boolean settled() {
        return !busy && Objects.equals(wish, finished);
    }

    void shutDown() {
        waiting.stop();
        worker.shutdownNow();
    }
}
