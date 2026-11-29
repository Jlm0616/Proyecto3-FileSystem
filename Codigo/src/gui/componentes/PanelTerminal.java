package gui.componentes;

import gui.estilos.TemaJarvis;
import java.awt.*;
import javax.swing.*;
import javax.swing.text.*;

/** Salida coloreada; registra texto y permite recolorear lineas completas. */
public final class PanelTerminal extends JPanel {
    private final JTextPane area = new JTextPane();

    public PanelTerminal() {
        super(new BorderLayout());
        setOpaque(false);
        area.setEditable(false);
        area.setBackground(new Color(2, 13, 25));
        area.setForeground(TemaJarvis.TEXTO);
        area.setFont(TemaJarvis.MONO);
        area.setCaretColor(TemaJarvis.CYAN);
        area.setMargin(new Insets(15, 18, 15, 18));
        JScrollPane sp = new JScrollPane(area);
        sp.setBorder(BorderFactory.createLineBorder(TemaJarvis.BORDE));
        sp.getVerticalScrollBar().setUnitIncrement(20);
        add(sp, BorderLayout.CENTER);
    }

    public void agregar(String text, Color c) {
        StyledDocument d = area.getStyledDocument();
        SimpleAttributeSet a = new SimpleAttributeSet();
        StyleConstants.setForeground(a, c);
        StyleConstants.setFontFamily(a, "Consolas");
        StyleConstants.setFontSize(a, 14);
        try {
            d.insertString(d.getLength(), text, a);
            area.setCaretPosition(d.getLength());
        } catch (BadLocationException ignored) {
        }
    }

    /** Recolorea desde el inicio de la linea recibida hasta la posicion final. */

    public void recolorear(int inicio, Color color) {
        StyledDocument d = area.getStyledDocument();
        int n = d.getLength() -inicio;
        if (inicio<0 || n <= 0) return;
        SimpleAttributeSet a = new SimpleAttributeSet();
        StyleConstants.setForeground(a, color);
        d.setCharacterAttributes(inicio, n, a, false);
    }

    public int longitud() {
        return area.getDocument().getLength();
    }

    public void limpiar() {
        area.setText("");
    }
}
