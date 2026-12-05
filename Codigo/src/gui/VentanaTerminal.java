package gui;

import gui.componentes.PanelBarraEstado;
import gui.componentes.PanelComandos;
import gui.componentes.PanelHolografico;
import gui.componentes.PanelTerminal;
import gui.controladores.AnalizadorSalida;
import gui.controladores.ControladorTerminal;
import gui.estilos.TemaJarvis;
import gui.modelo.EstadoDisco;
import gui.visor.VentanaVisorDisco;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import javax.swing.JOptionPane;
import java.util.Locale;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;

/**
 * Ventana principal del sistema de archivos virtual.
 *
 * La terminal ocupa todo el espacio izquierdo disponible, mientras que
 * las siete tarjetas conservan su tamano y se agrupan a la derecha. La ejecucion de comandos permanece en el controlador existente.
 * Compatible con app.Main; no crea otro punto de entrada.
 */
public final class VentanaTerminal extends JFrame {

    private final String discoInicial;

    private final PanelTerminal terminal = new PanelTerminal();
    private final PanelComandos comandos = new PanelComandos();
    private final PanelBarraEstado barraEstado = new PanelBarraEstado();

    private final AnalizadorSalida analizador = new AnalizadorSalida();
    private final ControladorTerminal motor = new ControladorTerminal(
            this::recibir,
            this::finalizado);

    private final JLabel conexion = TemaJarvis.etiqueta(
            "MOTOR INICIANDO",
            12,
            Font.BOLD,
            TemaJarvis.ORO);

    private final StringBuilder pendiente = new StringBuilder();

    private int inicioLinea;
    private boolean procesandoContrasena;

    /** Secuencia de escape ANSI en curso (ej. ESC[2J que envia clear). */
    private final StringBuilder secuenciaEscape = new StringBuilder();
    private boolean leyendoEscape;

    /** Protocolo note del proceso hijo; se analiza antes de colorear texto. */
    private final StringBuilder protocoloNote = new StringBuilder();
    private String contenidoGuardadoNote;
    private String contenidoEnviadoNote;
    private boolean guardadoPendiente;
    private boolean salirTrasGuardar;


    public VentanaTerminal(String discoInicial) {
        super("myFileSystem - Sistema de Archivos Virtual");

        this.discoInicial = discoInicial;

        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(1390, 810);
        setMinimumSize(new Dimension(960, 600));
        setLocationRelativeTo(null);

        getContentPane().setBackground(TemaJarvis.FONDO);

        crearInterfaz();
        comandos.onEnviar(this::enviar);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent evento) {
                motor.close();
            }
        });
    }

    private void crearInterfaz() {
        setLayout(new BorderLayout());
        add(crearCabecera(), BorderLayout.NORTH);

        JPanel contenido = new JPanel(new BorderLayout(14, 0));
        contenido.setBackground(TemaJarvis.FONDO);
        contenido.setBorder(new EmptyBorder(15, 16, 15, 16));

        // Sin columna lateral izquierda: la terminal aprovecha ese espacio.
        // El panel derecho conserva el ancho original de las tarjetas.
        contenido.add(crearAreaTerminal(), BorderLayout.CENTER);
        contenido.add(barraEstado, BorderLayout.EAST);

        add(contenido, BorderLayout.CENTER);
    }

    private JPanel crearCabecera() {
        JPanel cabecera = new PanelHolografico(new BorderLayout());
        cabecera.setBorder(new EmptyBorder(18, 22, 18, 22));

        JPanel titulo = new JPanel();
        titulo.setOpaque(false);
        titulo.setLayout(new BoxLayout(titulo, BoxLayout.Y_AXIS));

        titulo.add(TemaJarvis.etiqueta(
                "SISTEMA DE ARCHIVOS VIRTUAL",
                11,
                Font.BOLD,
                TemaJarvis.CYAN));

        titulo.add(Box.createVerticalStrut(4));

        titulo.add(TemaJarvis.etiqueta(
                "myFileSystem",
                28,
                Font.BOLD,
                TemaJarvis.TEXTO));

        cabecera.add(titulo, BorderLayout.WEST);
        cabecera.add(conexion, BorderLayout.EAST);

        return cabecera;
    }

    private JPanel crearAreaTerminal() {
        JPanel area = new JPanel(new BorderLayout(0, 10));
        area.setOpaque(false);

        area.add(crearBarraAcciones(), BorderLayout.NORTH);
        area.add(terminal, BorderLayout.CENTER);
        area.add(crearPieTerminal(), BorderLayout.SOUTH);

        return area;
    }

    private JPanel crearBarraAcciones() {
        JPanel acciones = new JPanel(new BorderLayout());
        acciones.setOpaque(false);

        acciones.add(TemaJarvis.etiqueta(
                "TERMINAL // myFileSystem",
                12,
                Font.BOLD,
                TemaJarvis.HIELO), BorderLayout.WEST);

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        botones.setOpaque(false);

        JButton ayuda = TemaJarvis.boton("HELP");
        JButton info = TemaJarvis.boton("INFO");
        JButton verDisco = TemaJarvis.boton("VER DISCO");
        JButton limpiar = TemaJarvis.boton("LIMPIAR");

        ayuda.addActionListener(evento -> comandos.comandoRapido("help"));
        info.addActionListener(evento -> comandos.comandoRapido("infoFS"));
        verDisco.addActionListener(evento -> abrirVisorDisco());
        limpiar.addActionListener(evento -> limpiarTerminal());

        botones.add(ayuda);
        botones.add(info);
        botones.add(verDisco);
        botones.add(limpiar);

        acciones.add(botones, BorderLayout.EAST);
        return acciones;
    }

    private JPanel crearPieTerminal() {
        JPanel pie = new JPanel(new BorderLayout(0, 6));
        pie.setOpaque(false);

        pie.add(comandos, BorderLayout.NORTH);
        pie.add(TemaJarvis.etiqueta(
                "ENTER: EJECUTAR    ARRIBA/ABAJO: HISTORIAL    VER DISCO: LECTURA BINARIA",
                10,
                Font.PLAIN,
                TemaJarvis.SUAVE), BorderLayout.SOUTH);

        return pie;
    }

    private void limpiarTerminal() {
        if (terminal.estaEditando()) return;
        terminal.limpiar();
        inicioLinea = 0;
        pendiente.setLength(0);
        comandos.enfocar();
    }

    private void abrirVisorDisco() {
        VentanaVisorDisco visor = new VentanaVisorDisco(this, analizador.estado());
        visor.setVisible(true);
    }

    /** Inicia el motor de consola de la JVM hija. */
    public void iniciarMotor() {
        try {
            motor.iniciar(discoInicial);

            conexion.setText("MOTOR ACTIVO");
            conexion.setForeground(TemaJarvis.VERDE);

            terminal.agregar(
                    "CONSOLA VIRTUAL INICIADA\n",
                    TemaJarvis.CYAN);

            terminal.agregar(
                    "Comandos: help. Estadisticas: INFO. Inspeccion: VER DISCO.\n\n",
                    TemaJarvis.SUAVE);

            inicioLinea = terminal.longitud();
            comandos.enfocar();
        } catch (IOException | RuntimeException ex) {
            terminal.agregar(
                    "ERROR al iniciar motor: " + ex.getMessage() + "\n",
                    TemaJarvis.ROJO);
        }
    }

    private void finalizado() {
        conexion.setText("MOTOR DESCONECTADO");
        conexion.setForeground(TemaJarvis.SUAVE);

        terminal.terminarEditor();
        comandos.deshabilitar();

        terminal.agregar(
                "\n[Proceso de consola finalizado]\n",
                TemaJarvis.SUAVE);
    }

    private void enviar(String texto, Boolean clave) {
        if (terminal.estaEditando() || !motor.activo()) {
            return;
        }

        try {
            motor.enviar(texto);

            if (clave) {
                terminal.agregar("\n", TemaJarvis.TEXTO);
                comandos.modoClave(false);
                procesandoContrasena = false;
            } else {
                terminal.agregar(texto + "\n", TemaJarvis.CYAN);
            }

            pendiente.setLength(0);
            inicioLinea = terminal.longitud();
        } catch (IOException ex) {
            terminal.agregar(
                    "\nERROR enviando comando: " + ex.getMessage() + "\n",
                    TemaJarvis.ROJO);
        }
    }

    /** Intercepta las lineas privadas de note sin ocultar los prompts normales. */
    private void recibir(String fragmento) {
        for (int i = 0; i < fragmento.length(); i++) {
            char c = fragmento.charAt(i);
            if (protocoloNote.length() > 0 || c == '@') {
                protocoloNote.append(c);
                String acumulado = protocoloNote.toString();
                if (acumulado.startsWith("@@NOTE:")) {
                    if (c == '\n') {
                        manejarProtocoloNote(acumulado.trim());
                        protocoloNote.setLength(0);
                    }
                } else if (!"@@NOTE:".startsWith(acumulado)) {
                    protocoloNote.setLength(0);
                    if (!terminal.estaEditando()) recibirNormal(acumulado);
                }
            } else if (!terminal.estaEditando()) {
                recibirNormal(String.valueOf(c));
            }
        }
    }

    private static String decodificarNote(String valor) {
        return new String(Base64.getDecoder().decode(valor), StandardCharsets.UTF_8);
    }

    private void manejarProtocoloNote(String mensaje) {
        if (mensaje.startsWith("@@NOTE:OPEN:")) {
            String[] partes = mensaje.split(":", 4);
            if (partes.length != 4) return;
            try {
                String ruta = decodificarNote(partes[2]);
                String contenido = decodificarNote(partes[3]);
                contenidoGuardadoNote = contenido;
                guardadoPendiente = false;
                salirTrasGuardar = false;
                comandos.modoEditor(true);
                terminal.iniciarEditor(ruta, contenido,
                        () -> guardarNote(false), this::salirNote);
            } catch (IllegalArgumentException | IllegalStateException e) {
                System.err.println("No se pudo iniciar note: " + e.getMessage());
                terminarNote();
            }
        } else if (mensaje.equals("@@NOTE:OK")) {
            guardadoPendiente = false;
            contenidoGuardadoNote = contenidoEnviadoNote;
            if (salirTrasGuardar) {
                enviarControlNote("@@NOTE:CLOSE");
                salirTrasGuardar = false;
            }
        } else if (mensaje.startsWith("@@NOTE:ERROR:")) {
            guardadoPendiente = false;
            salirTrasGuardar = false;
            try {
                JOptionPane.showMessageDialog(this,
                        decodificarNote(mensaje.substring("@@NOTE:ERROR:".length())),
                        "Error guardando note", JOptionPane.ERROR_MESSAGE);
            } catch (IllegalArgumentException ex) {
                JOptionPane.showMessageDialog(this, "No se pudo guardar el archivo.");
            }
        } else if (mensaje.equals("@@NOTE:CLOSED")) {
            terminarNote();
        }
    }

    private void guardarNote(boolean salirDespues) {
        if (!terminal.estaEditando() || guardadoPendiente) return;
        guardadoPendiente = true;
        salirTrasGuardar = salirDespues;
        String texto = terminal.contenidoEditor();
        contenidoEnviadoNote = texto;
        String encoded = Base64.getEncoder().encodeToString(texto.getBytes(StandardCharsets.UTF_8));
        enviarControlNote("@@NOTE:SAVE:" + encoded);
    }

    private void salirNote() {
        if (!terminal.estaEditando() || guardadoPendiente) return;
        if (terminal.contenidoEditor().equals(contenidoGuardadoNote)) {
            enviarControlNote("@@NOTE:CLOSE");
            return;
        }
        int respuesta = JOptionPane.showConfirmDialog(this,
                "Hay cambios sin guardar. ¿Desea guardarlos antes de salir?",
                "Salir de note", JOptionPane.YES_NO_CANCEL_OPTION);
        if (respuesta == JOptionPane.YES_OPTION) guardarNote(true);
        else if (respuesta == JOptionPane.NO_OPTION) enviarControlNote("@@NOTE:CLOSE");
    }

    private void enviarControlNote(String mensaje) {
        try {
            motor.enviar(mensaje);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this,
                    "No se pudo comunicar con el sistema: " + e.getMessage(),
                    "note", JOptionPane.ERROR_MESSAGE);
            guardadoPendiente = false;
            salirTrasGuardar = false;
        }
    }

    private void terminarNote() {
        terminal.terminarEditor();
        contenidoGuardadoNote = null;
        contenidoEnviadoNote = null;
        guardadoPendiente = false;
        salirTrasGuardar = false;
        comandos.modoEditor(false);
    }

    /** Colorea las lineas completas y reconoce el prompt dinamico. */
    private void recibirNormal(String fragmento) {
        for (int i = 0; i < fragmento.length(); i++) {
            char caracter = fragmento.charAt(i);

            // Secuencias ANSI: no se muestran. ESC[2J (clear) limpia el panel.
            // Se acumulan por si llegan partidas entre dos fragmentos.
            if (caracter == '\u001b') {
                leyendoEscape = true;
                secuenciaEscape.setLength(0);
                continue;
            }
            if (leyendoEscape) {
                secuenciaEscape.append(caracter);
                if (Character.isLetter(caracter)) {
                    leyendoEscape = false;
                    if (caracter == 'J') {
                        limpiarTerminal();
                    }
                }
                continue;
            }

            if (caracter == '\r') {
                continue;
            }

            if (caracter == '\n') {
                String linea = pendiente.toString();

                terminal.recolorear(inicioLinea, color(linea));
                terminal.agregar("\n", TemaJarvis.TEXTO);

                analizador.linea(linea.trim());
                actualizarEstado();

                pendiente.setLength(0);
                inicioLinea = terminal.longitud();
                continue;
            }

            pendiente.append(caracter);
            terminal.agregar(Character.toString(caracter), TemaJarvis.TEXTO);

            if (caracter == ' ' && esPrompt(pendiente.toString())) {
                String prompt = pendiente.toString();

                terminal.recolorear(inicioLinea, TemaJarvis.CYAN);
                analizador.prompt(prompt);
                actualizarEstado();

                pendiente.setLength(0);
                inicioLinea = terminal.longitud();
            }
        }

        String texto = pendiente.toString().toLowerCase(Locale.ROOT).trim();
        boolean solicitaClave = texto.endsWith(":")
                && (texto.contains("contrasena")
                || texto.contains("contraseña")
                || texto.contains("password"));

        if (solicitaClave && !procesandoContrasena) {
            procesandoContrasena = true;
            comandos.modoClave(true);
        } else if (!comandos.esperandoClave()) {
            procesandoContrasena = false;
        }
    }

    private static boolean esPrompt(String texto) {
        return texto.matches("[^@\\s]+@[^: \\s]+:/[^#\\$\\r\\n]*[#$] ")
                || texto.matches("[^\\s>]+> ");
    }

    private static Color color(String linea) {
        String texto = linea.trim().toLowerCase(Locale.ROOT);

        if (texto.startsWith("error:")
                || texto.startsWith("no se pudo")
                || texto.contains("permiso denegado")
                || texto.startsWith("comando desconocido")) {
            return TemaJarvis.ROJO;
        }

        if (texto.startsWith("aviso:") || texto.startsWith("uso:")) {
            return TemaJarvis.ORO;
        }

        if (texto.startsWith("disco montado:")
                || texto.startsWith("usuario activo:")
                || texto.startsWith("sesion autenticada:")
                || texto.contains("correctamente")
                || texto.contains("actualizad")) {
            return TemaJarvis.VERDE;
        }

        return TemaJarvis.TEXTO;
    }

    private void actualizarEstado() {
        EstadoDisco estado = analizador.estado();

        String volumen = estado.ruta() == null
                ? "SIN DISCO"
                : estado.ruta().getFileName().toString();

        barraEstado.actualizarSesion(
                volumen,
                estado.usuario(),
                estado.directorio());

        barraEstado.actualizarDisco(
                estado.estrategia(),
                estado.total(),
                estado.usados(),
                estado.libres());

        barraEstado.actualizarConexion(
                motor.activo() ? "VFS EN LINEA" : "DESCONECTADO");
    }
}