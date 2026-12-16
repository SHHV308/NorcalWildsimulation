package wildfire;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.MultipleGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.GlyphVector;
import javax.swing.JComponent;
import javax.swing.Timer;

/** Centered bold heading with a slowly drifting fire-colored gradient. */
public class FlameTitle extends JComponent {

    private static final Color[] FLAME = {
            new Color(0xB71C1C), new Color(0xFF5722), new Color(0xFFC107),
            new Color(0xFF5722), new Color(0xB71C1C)};
    private static final float[] STOPS = {0f, 0.25f, 0.5f, 0.75f, 1f};

    private final String text;
    private long frame;

    public FlameTitle(String text, float size) {
        this.text = text;
        setFont(new Font(Font.SANS_SERIF, Font.BOLD, Math.round(size)));
        new Timer(33, e -> {
            frame++;
            repaint();
        }).start();
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(getFont());
        return new Dimension(fm.stringWidth(text) + 40, fm.getHeight() + 16);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            FontMetrics fm = g2.getFontMetrics(getFont());
            int textWidth = fm.stringWidth(text);
            int x = (getWidth() - textWidth) / 2;
            int y = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();

            GlyphVector glyphs = getFont().createGlyphVector(g2.getFontRenderContext(), text);
            Shape outline = glyphs.getOutline(x, y);

            // one slow sweep of color across the text every ~8 seconds
            float start = x - (frame * 0.004f % 1f) * textWidth;
            g2.setPaint(new LinearGradientPaint(start, 0, start + textWidth, 0, STOPS, FLAME,
                    MultipleGradientPaint.CycleMethod.REPEAT));
            g2.fill(outline);
        } finally {
            g2.dispose();
        }
    }
}
