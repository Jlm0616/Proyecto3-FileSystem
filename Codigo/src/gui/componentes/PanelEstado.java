package gui.componentes;

import gui.estilos.TemaJarvis;
import java.awt.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Tarjetas de estado derivadas de la salida real del motor. */
public final class PanelEstado extends JPanel {
    private JLabel disco = valor("SIN DISCO"), usuario = valor("SIN SESION"), ruta = valor("—"), estrategia = valor("—"), ocupados = valor("Ocupados: —"), libres = valor("Libres: —"), porcentaje = valor("Pulsa INFO"), estado = valor("SISTEMA LISTO");
    private final JProgressBar progreso = new JProgressBar(0, 100);

    public PanelEstado(boolean izquierda) {
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setPreferredSize(new Dimension(245, 200));
        if (izquierda) {
            agregar("●  VOLUMEN", disco);
            agregar("●  USUARIO", usuario);
            agregar("●  RUTA ACTUAL", ruta);
        } else {
            agregar("●  ESTRATEGIA", estrategia);
            JPanel b = new PanelHolografico(new GridLayout(3, 1, 0, 5));
            b.setBorder(new EmptyBorder(12, 13, 12, 13));
            b.add(TemaJarvis.etiqueta("●  BLOQUES", 11, Font.BOLD, TemaJarvis.SUAVE));
            b.add(ocupados);
            b.add(libres);
            b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 114));
            add(b);
            add(Box.createVerticalStrut(11));
            JPanel p = new PanelHolografico(new BorderLayout(0, 9));
            p.setBorder(new EmptyBorder(13, 13, 13, 13));
            p.add(TemaJarvis.etiqueta("●  OCUPACION", 11, Font.BOLD, TemaJarvis.SUAVE), BorderLayout.NORTH);
            p.add(porcentaje, BorderLayout.CENTER);
            progreso.setForeground(TemaJarvis.CYAN);
            progreso.setBackground(TemaJarvis.PANEL);
            progreso.setBorderPainted(false);
            progreso.setPreferredSize(new Dimension(100, 8));
            p.add(progreso, BorderLayout.SOUTH);
            p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 115));
            add(p);
            add(Box.createVerticalStrut(11));
            agregar("●  SESION", estado);
        }
    }

    private static JLabel valor(String v) {
        JLabel l = TemaJarvis.etiqueta(v, 13, Font.BOLD, TemaJarvis.HIELO);
        l.setToolTipText(v);
        return l;
    }

    private void agregar(String nombre, JLabel l) {
        JPanel p = new PanelHolografico(new BorderLayout(0, 10));
        p.setBorder(new EmptyBorder(16, 14, 16, 14));
        p.add(TemaJarvis.etiqueta(nombre, 11, Font.BOLD, TemaJarvis.SUAVE), BorderLayout.NORTH);
        p.add(l, BorderLayout.CENTER);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 100));
        add(p);
        add(Box.createVerticalStrut(11));
    }

    private static void asignar(JLabel l, String v) {
        l.setText(v);
        l.setToolTipText(v);
    }

    public void disco(String s) {
        asignar(disco, s);
    }

    public void usuario(String s) {
        asignar(usuario, s);
    }

    public void ruta(String s) {
        asignar(ruta, s);
    }

    public void estrategia(String s) {
        asignar(estrategia, s);
    }

    public void bloques(long total, long usado, long libre) {
        asignar(ocupados, "Ocupados: " +(usado<0 ? "—": usado));
        asignar(libres, "Libres: " +(libre<0 ? "—": libre));
        if (total>0 && usado >= 0) {
            int pct =(int) Math.min(100, usado * 100L / total);
            progreso.setValue(pct);
            asignar(porcentaje, String.format(java.util.Locale.ROOT, "%.2f%%", usado * 100.0 / total));
        }
    }

    public void estado(String s) {
        asignar(estado, s);
    }

    public void reset() {
        estrategia("—");
        bloques(-1, -1, -1);
        asignar(porcentaje, "Pulsa INFO");
        progreso.setValue(0);
    }
}
