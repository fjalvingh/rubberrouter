package to.etc.rr.app;

import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.util.List;
import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.SwingUtilities;

/** Scratch: App.main with these arguments; presses the first button of the "Bring the routing back" question. */
public class Drive {
  public static void main(String[] args) throws Exception {
    Thread t = new Thread(() -> System.exit(App.main(List.of(args))));
    t.start();
    for (int i = 0; i < 600; i++) {
      Thread.sleep(1000);
      SwingUtilities.invokeAndWait(() -> {
        for (Window w : Window.getWindows()) {
          if (w instanceof JDialog d && d.isVisible() && d.getTitle() != null && d.getTitle().startsWith("Bring the routing back")) {
            AbstractButton b = first(d);
            System.err.println("drive: pressing " + (b == null ? null : b.getText()));
            if (b != null) b.doClick();
          }
        }
      });
    }
    System.err.println("drive: gave up");
    System.exit(9);
  }

  static AbstractButton first(Container c) {
    for (Component k : c.getComponents()) {
      if (k instanceof AbstractButton b && b.getText() != null && !b.getText().isEmpty()) return b;
      if (k instanceof Container cc) { AbstractButton b = first(cc); if (b != null) return b; }
    }
    return null;
  }
}
