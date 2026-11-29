package gui.componentes;

import gui.estilos.TemaJarvis;
import java.awt.*;
import javax.swing.*;

/** Contenedor decorativo reusable, sin datos del motor. */
public class PanelHolografico extends JPanel {

    public PanelHolografico(LayoutManager layout) {
        super(layout);
        setOpaque(false);
    }

    @Override protected void paintComponent(Graphics g) {
        Graphics2D z =(Graphics2D) g.create();
        z.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int w = getWidth(), h = getHeight();
        z.setPaint(new GradientPaint(0, 0, new Color(10, 36, 56), w, h, TemaJarvis.PANEL));
        z.fillRoundRect(1, 1, w -2, h -2, 12, 12);
        z.setColor(TemaJarvis.BORDE);
        z.drawRoundRect(1, 1, w -3, h -3, 12, 12);
        z.setColor(TemaJarvis.CYAN);
        z.setStroke(new BasicStroke(2));
        z.drawLine(2, 20, 2, 3);
        z.drawLine(2, 2, 20, 2);
        z.drawLine(w -20, h -3, w -3, h -3);
        z.drawLine(w -3, h -20, w -3, h -3);
        z.dispose();
        super.paintComponent(g);
    }
}
