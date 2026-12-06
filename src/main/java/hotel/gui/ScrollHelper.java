package hotel.gui;

import javafx.animation.AnimationTimer;
import javafx.scene.Node;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TreeView;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;

import java.util.Objects;

/**
 * Shared mouse-wheel scrolling helpers for JavaFX views.
 *
 * <p>JavaFX scroll panes jump by a fixed pixel amount for every wheel notch.
 * This helper eases the viewport towards a target position so page scrolling
 * feels continuous without changing any layout or scrollbar behaviour.</p>
 */
public final class ScrollHelper {

    private static final double PIXELS_PER_DELTA_UNIT = 1.4;
    private static final double EASING = 0.28;
    private static final double SNAP_DISTANCE = 0.0005;

    private ScrollHelper() {
        // Utility class.
    }

    /**
     * Installs smooth vertical wheel scrolling on a scroll pane.
     *
     * <p>Wheel events over nested tables, lists, trees, text areas, or scroll
     * panes are left to those controls so inner scrolling keeps working.</p>
     *
     * @param scrollPane scroll pane to enhance
     */
    public static void installSmoothScrolling(ScrollPane scrollPane) {
        Objects.requireNonNull(scrollPane, "ScrollPane is required.");

        double[] target = {scrollPane.getVvalue()};
        boolean[] animating = {false};
        AnimationTimer animation = new AnimationTimer() {
            @Override
            public void handle(long now) {
                double current = scrollPane.getVvalue();
                double remaining = target[0] - current;
                if (Math.abs(remaining) < SNAP_DISTANCE) {
                    animating[0] = false;
                    stop();
                    scrollPane.setVvalue(target[0]);
                    return;
                }
                scrollPane.setVvalue(current + remaining * EASING);
            }
        };

        scrollPane.addEventFilter(ScrollEvent.SCROLL, event -> {
            if (event.isControlDown() || event.isShiftDown() || event.getDeltaY() == 0) {
                return;
            }
            if (isInsideNestedScrollableControl(event.getTarget(), scrollPane)) {
                return;
            }

            double contentHeight = scrollPane.getContent() == null
                    ? 0.0
                    : scrollPane.getContent().getBoundsInLocal().getHeight();
            double viewportHeight = scrollPane.getViewportBounds().getHeight();
            double scrollableHeight = contentHeight - viewportHeight;
            if (scrollableHeight <= 0.0) {
                return;
            }

            event.consume();
            if (!animating[0]) {
                target[0] = scrollPane.getVvalue();
            }
            double delta = -event.getDeltaY() * PIXELS_PER_DELTA_UNIT / scrollableHeight;
            target[0] = clamp(target[0] + delta, scrollPane.getVmin(), scrollPane.getVmax());
            animating[0] = true;
            animation.start();
        });

        scrollPane.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
            if (animating[0]) {
                animating[0] = false;
                animation.stop();
                target[0] = scrollPane.getVvalue();
            }
        });

        scrollPane.vvalueProperty().addListener((obs, oldValue, newValue) -> {
            if (!animating[0]) {
                target[0] = newValue.doubleValue();
            }
        });
    }

    private static boolean isInsideNestedScrollableControl(Object target, ScrollPane root) {
        if (!(target instanceof Node node)) {
            return false;
        }
        Node current = node;
        while (current != null && current != root) {
            if (current instanceof TableView<?>
                    || current instanceof TreeView<?>
                    || current instanceof ListView<?>
                    || current instanceof TextArea
                    || current instanceof ScrollPane) {
                return true;
            }
            current = current.getParent();
        }
        return false;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
