package gui.componentes;

import gui.estilos.TemaJarvis;
import java.awt.BorderLayout;
import java.awt.Dimension;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;

/**
 * Organiza las siete tarjetas de estado en una columna derecha.
 *
 * Respeta la altura de las tarjetas originales. Cuando no hay espacio
 * vertical suficiente, la columna tiene desplazamiento independiente.
 * No realiza operaciones del sistema de archivos.
 */
public final class PanelBarraEstado extends JPanel {

    private static final int ANCHO_COLUMNA = 245;
    private static final int ALTURA_SESION = 333;
    private static final int ALTURA_DISCO = 473;

    private final PanelEstado datosSesion = new PanelEstado(true);
    private final PanelEstado datosDisco = new PanelEstado(false);

    public PanelBarraEstado() {
        setOpaque(false);
        setLayout(new BorderLayout());
        setPreferredSize(new Dimension(ANCHO_COLUMNA, 500));

        // PanelEstado tiene originalmente una altura preferida de 200 px,
        // insuficiente para tres o cuatro tarjetas. Esto las comprimia
        // hasta superponer el texto y los bordes de unas con otras.
        configurarAltura(datosSesion, ALTURA_SESION);
        configurarAltura(datosDisco, ALTURA_DISCO);

        JPanel tarjetas = new JPanel();
        tarjetas.setOpaque(false);
        tarjetas.setLayout(new BoxLayout(tarjetas, BoxLayout.Y_AXIS));

        tarjetas.add(datosSesion);
        tarjetas.add(Box.createVerticalStrut(4));
        tarjetas.add(datosDisco);

        JScrollPane desplazamiento = new JScrollPane(
                tarjetas,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);

        desplazamiento.setBorder(null);
        desplazamiento.setOpaque(false);
        desplazamiento.getViewport().setOpaque(false);
        desplazamiento.getViewport().setBackground(TemaJarvis.FONDO);
        desplazamiento.getVerticalScrollBar().setUnitIncrement(20);

        JScrollBar barra = desplazamiento.getVerticalScrollBar();
        barra.setPreferredSize(new Dimension(9, 0));

        add(desplazamiento, BorderLayout.CENTER);
    }

    /**
     * Evita que BoxLayout reduzca un grupo de tarjetas por debajo
     * de la altura necesaria para presentar su contenido.
     */
    private void configurarAltura(PanelEstado panel, int altura) {
        Dimension dimension = new Dimension(ANCHO_COLUMNA, altura);

        panel.setPreferredSize(dimension);
        panel.setMinimumSize(dimension);
        panel.setMaximumSize(new Dimension(Integer.MAX_VALUE, altura));
    }

    public void actualizarSesion(
            String volumen,
            String usuario,
            String directorio) {

        datosSesion.disco(volumen);
        datosSesion.usuario(usuario);
        datosSesion.ruta(directorio);
    }

    public void actualizarDisco(
            String estrategia,
            long total,
            long ocupados,
            long libres) {

        datosDisco.estrategia(estrategia);
        datosDisco.bloques(total, ocupados, libres);
    }

    public void actualizarConexion(String descripcion) {
        datosDisco.estado(descripcion);
    }
}
