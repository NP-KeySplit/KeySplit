import javax.swing.JPanel;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;

final class ThemePanel extends JPanel {
    private final boolean decorated;

    ThemePanel() {
        decorated = false;
    }

    ThemePanel(LayoutManager layout) {
        this(layout, false);
    }

    ThemePanel(LayoutManager layout, boolean decorated) {
        super(layout);
        this.decorated = decorated;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics art = decorated ? g.create() : g;
        art.setColor(UiTheme.WOOD);
        art.fillRect(0, 0, getWidth(), getHeight());
        art.setColor(UiTheme.GOLD);
        art.drawRect(5, 5, getWidth() - 11, getHeight() - 11);
        if (decorated) {
            ((Graphics2D) art).setPaint(new GradientPaint(0, 14, UiTheme.GRADIENT_TOP,
                    0, getHeight(), UiTheme.GRADIENT_BOTTOM));
        } else {
            art.setColor(UiTheme.CREAM);
        }
        art.fillRect(14, 14, getWidth() - 28, getHeight() - 28);
        if (decorated) {
            art.setColor(UiTheme.GOLD);
            art.drawRect(13, 13, getWidth() - 27, getHeight() - 27);
        }
        for (int x : new int[]{3, getWidth() - 23}) {
            for (int y : new int[]{3, getHeight() - 23}) {
                art.setColor(UiTheme.GOLD);
                art.fillRect(x, y, 20, 20);
                art.setColor(UiTheme.WOOD);
                art.fillRect(x + 5, y + 5, 10, 10);
                if (decorated) {
                    art.setColor(UiTheme.CORNER_HIGHLIGHT);
                    art.fillRect(x + 8, y + 8, 4, 4);
                }
            }
        }
        if (decorated) art.dispose();
    }
}
