package gui.visor;

import gui.estilos.TemaJarvis;
import gui.modelo.EstadoDisco;
import java.awt.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Regiones conceptuales, sin inventar desplazamientos del superbloque. */
public final class PanelEstructuraDisco extends JPanel {
    private final JTextArea datos = new JTextArea();

    public PanelEstructuraDisco() {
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
        datos.setText("ESTRUCTURA VIRTUAL  //  SECCIONES LOGICAS\n\n" + "[ MBR ]\n      Registro de arranque / particion\n\n" + "[ SUPERBLOQUE ]\n      Configuracion del file system\n\n" + "[ BITMAP ]\n      Control de bloques libres y ocupados\n\n" + "[ METADATOS / FCB ]\n      Entradas, usuarios, grupos y directorios\n\n" + "[ AREA DE DATOS ]\n      Bloques del contenido de archivos\n\n" + "Archivo: " +(e.ruta() == null ? "SIN DISCO": e.ruta().getFileName()) + "\n" + "Tamano reportado: " +(e.tamanoBytes()<0 ? "SIN DATO": e.tamanoBytes() + " bytes") + "\n\n" + "NOTA: Este diagrama no representa offsets ni tamanos\n" + "fisicos de cada region. La integracion del superbloque\n" + "sera necesaria para obtenerlos fielmente.");
    }
}
