package gui.estilos;

import java.awt.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Paleta y componentes de estilo JARVIS, sin logica de negocio. */
public final class TemaJarvis {
    public static final Color FONDO = new Color(3, 12, 24), PANEL = new Color(7, 24, 39), BORDE = new Color(25, 122, 159), CYAN = new Color(55, 222, 250), HIELO = new Color(169, 241, 255), TEXTO = new Color(224, 244, 251), SUAVE = new Color(115, 154, 178), VERDE = new Color(94, 239, 162), ROJO = new Color(255, 117, 132), ORO = new Color(252, 205, 115);
    public static final Font MONO = new Font("Consolas", Font.PLAIN, 14);

    private TemaJarvis() {
    }

    public static JLabel etiqueta(String s, int tam, int estilo, Color c) {
        JLabel l = new JLabel(s);
        l.setFont(new Font("Segoe UI", estilo, tam));
        l.setForeground(c);
        return l;
    }

    public static JButton boton(String texto) {
        JButton b = new JButton(texto);
        b.setFont(new Font("Segoe UI", Font.BOLD, 11));
        b.setBackground(PANEL);
        b.setForeground(HIELO);
        b.setFocusPainted(false);
        b.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDE), new EmptyBorder(8, 12, 8, 12)));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }
}
