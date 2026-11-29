package gui.visor;

import gui.estilos.TemaJarvis;
import gui.modelo.EstadoDisco;
import java.awt.*;
import java.io.IOException;
import java.nio.file.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Visor de disco NO intrusivo. Accede al archivo en modo lectura. */
public final class VentanaVisorDisco extends JDialog {
    private final EstadoDisco estado;
    private final LectorDiscoSoloLectura lector = new LectorDiscoSoloLectura();
    private final PanelMapaBloques mapa = new PanelMapaBloques();
    private final PanelEstructuraDisco estructura = new PanelEstructuraDisco();
    private final JTextArea hex = new JTextArea();
    private final JSpinner offset = new JSpinner(new SpinnerNumberModel(0L, 0L, Long.MAX_VALUE, 1L));
    private final JLabel rango = TemaJarvis.etiqueta("", 11, Font.PLAIN, TemaJarvis.SUAVE);

    public VentanaVisorDisco(Frame propietario, EstadoDisco estado) {
        super(propietario, "VISOR DE DISCO - SOLO LECTURA", false);
        this.estado = estado;
        setSize(960, 670);
        setMinimumSize(new Dimension(780, 520));
        setLocationRelativeTo(propietario);
        getContentPane().setBackground(TemaJarvis.FONDO);
        setLayout(new BorderLayout());
        JLabel encabezado = TemaJarvis.etiqueta("  DISCO VIRTUAL / INSPECCION BINARIA", 20, Font.BOLD, TemaJarvis.CYAN);
        encabezado.setBorder(new EmptyBorder(15, 15, 15, 15));
        add(encabezado, BorderLayout.NORTH);
        JTabbedPane tabs = new JTabbedPane();
        // Se conserva el dibujo nativo de las pestanas: bordes y letras suaves.
        // No usar PestanasOscurasUI, que repintaba sus bordes.
        tabs.setOpaque(false);
        tabs.setBackground(TemaJarvis.PANEL);
        tabs.setForeground(TemaJarvis.HIELO);
        tabs.addTab("Bloques", mapa);
        tabs.addTab("Estructura", estructura);
        tabs.addTab("Hexadecimal", crearHex());
        tabs.addTab("Archivos", new PanelExploradorArchivos());
        // Etiquetas transparentes: no ocultan el fondo de la pestana activa.
        for (int i = 0; i < tabs.getTabCount(); i++) {
            JLabel etiqueta = new JLabel(
                    tabs.getTitleAt(i),
                    SwingConstants.CENTER);

            etiqueta.setOpaque(false);
            etiqueta.setFont(new Font("Segoe UI", Font.BOLD, 12));
            etiqueta.setBorder(new EmptyBorder(7, 14, 7, 14));

            tabs.setTabComponentAt(i, etiqueta);
        }

        tabs.addChangeListener(e -> actualizarColoresPestanas(tabs));
        actualizarColoresPestanas(tabs);

        add(tabs, BorderLayout.CENTER);
        JButton actualizar = TemaJarvis.boton("ACTUALIZAR LECTURA");
        actualizar.addActionListener(e -> actualizar());
        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        pie.setBackground(TemaJarvis.FONDO);
        pie.add(TemaJarvis.etiqueta("El visor no escribe en el archivo .fs", 11, Font.PLAIN, TemaJarvis.SUAVE));
        pie.add(actualizar);
        add(pie, BorderLayout.SOUTH);
        actualizar();
    }

    /**
     * Deja visible el fondo original de cada pestana y cambia solo el texto.
     * No se dibujan rectangulos adicionales ni bordes sobre la seleccion.
     */
    private void actualizarColoresPestanas(JTabbedPane tabs) {
        int seleccion = tabs.getSelectedIndex();

        for (int i = 0; i < tabs.getTabCount(); i++) {
            JLabel etiqueta = (JLabel) tabs.getTabComponentAt(i);
            boolean activa = i == seleccion;

            etiqueta.setForeground(
                    activa ? TemaJarvis.FONDO : TemaJarvis.HIELO);
        }
    }

    private JPanel crearHex() {
        JPanel p = new JPanel(new BorderLayout(0, 9));
        p.setBackground(TemaJarvis.FONDO);
        JPanel barra = new JPanel(new FlowLayout(FlowLayout.LEFT));
        barra.setBackground(TemaJarvis.FONDO);
        barra.add(TemaJarvis.etiqueta("OFFSET (bytes):", 12, Font.BOLD, TemaJarvis.HIELO));
        offset.setPreferredSize(new Dimension(190, 30));
        barra.add(offset);
        JButton ir = TemaJarvis.boton("LEER 256 BYTES");
        ir.addActionListener(e -> leerHex());
        barra.add(ir);
        barra.add(rango);
        p.add(barra, BorderLayout.NORTH);
        hex.setEditable(false);
        hex.setFont(new Font("Consolas", Font.PLAIN, 14));
        hex.setBackground(new Color(2, 13, 25));
        hex.setForeground(TemaJarvis.HIELO);
        hex.setBorder(new EmptyBorder(12, 14, 12, 14));
        p.add(new JScrollPane(hex), BorderLayout.CENTER);
        JLabel nota = TemaJarvis.etiqueta("  Estos son bytes reales del archivo; no se identifica su estructura sin el parser del superbloque.", 11, Font.PLAIN, TemaJarvis.SUAVE);
        p.add(nota, BorderLayout.SOUTH);
        return p;
    }

    private void actualizar() {
        mapa.actualizar(estado);
        estructura.actualizar(estado);
        leerHex();
    }

    private void leerHex() {
        Path p = estado.ruta();
        if (p == null) {
            hex.setText("No hay ningun disco montado en la consola.");
            rango.setText("");
            return;
        }
        try {
            long pos = ((Number) offset.getValue()).longValue();
            long size = lector.tamano(p);
            byte[] data = lector.leer(p, pos, 256);
            hex.setText(LectorDiscoSoloLectura.hex(data, pos));
            if (data.length == 0) hex.setText("El offset se encuentra fuera del archivo.");
            rango.setText("Tamano: " + size + " bytes");
        } catch (IOException | RuntimeException ex) {
            hex.setText("No fue posible leer el disco: " + ex.getMessage());
        }
    }
}
