package gui.visor;

import gui.estilos.TemaJarvis;
import java.awt.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Presenta el estado de la integracion del arbol real de FCB. */
public final class PanelExploradorArchivos extends JPanel {

    public PanelExploradorArchivos() {
        super(new BorderLayout());
        setBackground(TemaJarvis.FONDO);
        JTextArea txt = new JTextArea("EXPLORADOR DE ARCHIVOS\n\n" + "La navegacion real de archivos se realiza actualmente\n" + "en la consola mediante ls, ls -R, cd y pwd.\n\n" + "Este panel no inventa archivos ni evade permisos.\n" + "Para mostrar el arbol aqui hay que exponer un servicio\n" + "de consulta de FCB con las reglas de autorizacion.\n\n" + "Proximamente: arbol de FCB (solo lectura y con permisos).");
        txt.setEditable(false);
        txt.setFont(new Font("Consolas", Font.PLAIN, 15));
        txt.setBackground(TemaJarvis.FONDO);
        txt.setForeground(TemaJarvis.HIELO);
        txt.setBorder(new EmptyBorder(24, 22, 24, 22));
        add(txt, BorderLayout.CENTER);
    }
}
