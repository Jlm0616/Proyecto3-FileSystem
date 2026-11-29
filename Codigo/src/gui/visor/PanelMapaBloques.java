package gui.visor;

import gui.estilos.TemaJarvis;
import gui.modelo.EstadoDisco;
import java.awt.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Resumen real de totales, sin fabricar ubicaciones individuales del bitmap. */
public final class PanelMapaBloques extends JPanel {
    private final JTextArea datos = new JTextArea();

    public PanelMapaBloques() {
        super(new BorderLayout());
        setBackground(TemaJarvis.FONDO);
        datos.setEditable(false);
        datos.setFont(new Font("Consolas", Font.PLAIN, 15));
        datos.setBackground(TemaJarvis.FONDO);
        datos.setForeground(TemaJarvis.HIELO);
        datos.setBorder(new EmptyBorder(24, 22, 24, 22));
        add(datos, BorderLayout.CENTER);
    }

    public void actualizar(EstadoDisco e) {
        datos.setText("MAPA DE BLOQUES  //  INFORMACION DEL MOTOR\n\n" + "Total de bloques de datos: " + valor(e.total()) + "\n" + "Bloques ocupados:        " + valor(e.usados()) + "\n" + "Bloques libres:          " + valor(e.libres()) + "\n" + "Tamano de bloque:        " + valor(e.tamanoBloque()) + " bytes\n" + "Estrategia de asignacion: " + e.estrategia() + "\n\n" + "Los totales provienen de la salida del comando info.\n" + "No se colorean bloques individuales porque el bitmap no\n" + "esta conectado aun al visor. No se inventan posiciones.\n\n" + "Usa INFO en la terminal antes de abrir/actualizar el visor.");
    }

    private static String valor(long n) {
        return n<0 ? "SIN DATO": Long.toString(n);
    }
}
