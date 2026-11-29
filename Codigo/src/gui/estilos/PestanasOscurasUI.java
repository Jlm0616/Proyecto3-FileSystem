package gui.estilos;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import javax.swing.plaf.basic.BasicTabbedPaneUI;
import javax.swing.text.View;

/**
 * Dibuja las pestanas del visor con su forma angular original.
 *
 * Cada pestana tiene un solo fondo. La seleccionada conserva
 * el celeste casi blanco y letras oscuras.
 *
 * Esta clase controla solamente la apariencia.
 */
public final class PestanasOscurasUI extends BasicTabbedPaneUI {

    private static final Color FONDO_SELECCIONADO =
            new Color(184, 239, 255);

    private static final Color TEXTO_SELECCIONADO =
            new Color(4, 24, 38);

    private static final Color FONDO_NORMAL =
            TemaJarvis.PANEL;

    private static final Color TEXTO_NORMAL =
            TemaJarvis.HIELO;

    private static final Color BORDE_NORMAL =
            TemaJarvis.BORDE;

    private static final int RECORTE_SUPERIOR = 10;
    private static final int RECORTE_INFERIOR = 6;

    @Override
    protected void installDefaults() {
        super.installDefaults();

        // Recupera el ancho y la altura de las pestanas anteriores.
        tabAreaInsets = new Insets(5, 8, 0, 8);
        tabInsets = new Insets(9, 15, 9, 15);

        // Evita que la pestana activa se desplace o cambie de tamano.
        selectedTabPadInsets = new Insets(0, 0, 0, 0);
        contentBorderInsets = new Insets(1, 0, 0, 0);

        tabPane.setFont(new Font("Segoe UI", Font.BOLD, 12));
        tabPane.setBackground(TemaJarvis.FONDO);
    }

    /**
     * Forma original: esquina superior izquierda inclinada
     * y esquina inferior derecha recortada.
     */
    private Polygon crearContorno(
            int x,
            int y,
            int ancho,
            int alto) {

        int derecha = x + ancho - 1;
        int abajo = y + alto - 1;

        int corteSuperior = Math.min(
                RECORTE_SUPERIOR,
                Math.max(2, alto / 3));

        int corteInferior = Math.min(
                RECORTE_INFERIOR,
                Math.max(2, alto / 5));

        Polygon contorno = new Polygon();

        contorno.addPoint(x + corteSuperior, y);
        contorno.addPoint(derecha, y);
        contorno.addPoint(derecha, abajo - corteInferior);
        contorno.addPoint(derecha - corteInferior, abajo);
        contorno.addPoint(x, abajo);
        contorno.addPoint(x, y + corteSuperior);

        return contorno;
    }

    @Override
    protected void paintTabBackground(
            Graphics g,
            int tabPlacement,
            int tabIndex,
            int x,
            int y,
            int width,
            int height,
            boolean isSelected) {

        Graphics2D dibujo = (Graphics2D) g.create();

        dibujo.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);

        // Borra todo el rectangulo antes de dibujar la forma.
        dibujo.setColor(TemaJarvis.FONDO);
        dibujo.fillRect(x, y, width, height);

        // Un unico relleno: sin rectangulos celestes interiores.
        dibujo.setColor(
                isSelected ? FONDO_SELECCIONADO : FONDO_NORMAL);

        dibujo.fillPolygon(
                crearContorno(x, y, width, height));

        dibujo.dispose();
    }

    @Override
    protected void paintTabBorder(
            Graphics g,
            int tabPlacement,
            int tabIndex,
            int x,
            int y,
            int width,
            int height,
            boolean isSelected) {

        Graphics2D dibujo = (Graphics2D) g.create();

        dibujo.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);

        dibujo.setStroke(new BasicStroke(1.2f));

        dibujo.setColor(
                isSelected ? FONDO_SELECCIONADO : BORDE_NORMAL);

        dibujo.drawPolygon(
                crearContorno(x, y, width, height));

        dibujo.dispose();
    }

    @Override
    protected void paintText(
            Graphics g,
            int tabPlacement,
            Font font,
            FontMetrics metrics,
            int tabIndex,
            String title,
            Rectangle textRect,
            boolean isSelected) {

        g.setFont(font);

        g.setColor(
                isSelected ? TEXTO_SELECCIONADO : TEXTO_NORMAL);

        View vista = getTextViewForTab(tabIndex);

        if (vista != null) {
            vista.paint(g, textRect);
        } else {
            g.drawString(
                    title,
                    textRect.x,
                    textRect.y + metrics.getAscent());
        }
    }

    @Override
    protected void paintFocusIndicator(
            Graphics g,
            int tabPlacement,
            Rectangle[] rects,
            int tabIndex,
            Rectangle iconRect,
            Rectangle textRect,
            boolean isSelected) {

        // El foco no debe dibujar un segundo rectangulo.
    }

    @Override
    protected void paintContentBorder(
            Graphics g,
            int tabPlacement,
            int selectedIndex) {

        if (tabPane.getTabCount() == 0) {
            return;
        }

        Rectangle primera = tabPane.getBoundsAt(0);

        if (primera == null) {
            return;
        }

        int y = primera.y + primera.height;

        g.setColor(BORDE_NORMAL);

        g.drawLine(
                0,
                y,
                tabPane.getWidth() - 1,
                y);
    }
}
