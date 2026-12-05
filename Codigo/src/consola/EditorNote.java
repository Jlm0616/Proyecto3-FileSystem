package consola;

import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.GraphicsEnvironment;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.lang.reflect.InvocationTargetException;
import java.util.Scanner;
import javax.swing.AbstractAction;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

/** Editor de texto para archivos del disco virtual. No accede al disco fisico. */
public final class EditorNote {

    @FunctionalInterface
    public interface Guardador {
        void guardar(String texto) throws IOException;
    }

    private EditorNote() { }

    /** La escritura se delega al llamador para que aplique permisos y candado. */
    public static void editar(String ruta, String contenidoInicial,
            Scanner entrada, Guardador guardador) throws IOException {
        if (Boolean.getBoolean("myfilesystem.embeddedNote")) {
            editarIntegrado(ruta, contenidoInicial, entrada, guardador);
            return;
        }
        if (GraphicsEnvironment.isHeadless()) {
            editarEnConsola(ruta, contenidoInicial, entrada, guardador);
            return;
        }
        try {
            if (SwingUtilities.isEventDispatchThread()) {
                // Nunca abrir un editor modal que bloquee el hilo de la GUI principal.
                throw new IOException("note debe ejecutarse desde el hilo de la terminal, no desde EDT.");
            }
            SwingUtilities.invokeAndWait(() -> mostrarVentana(ruta, contenidoInicial, guardador));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Se interrumpio el editor note.", e);
        } catch (InvocationTargetException e) {
            Throwable causa = e.getCause();
            if (causa instanceof IOException) {
                throw (IOException) causa;
            }
            throw new IOException("No se pudo abrir el editor: " + causa.getMessage(), causa);
        } catch (java.awt.HeadlessException e) {
            editarEnConsola(ruta, contenidoInicial, entrada, guardador);
        }
    }

    /** Protocolo privado con la ventana JARVIS (motor JVM hijo). */
    private static void editarIntegrado(String ruta, String original,
            Scanner entrada, Guardador guardador) throws IOException {
        System.out.println("@@NOTE:OPEN:" + codificar(ruta) + ":" + codificar(original));
        System.out.flush();
        while (true) {
            if (!entrada.hasNextLine()) {
                throw new IOException("Se cerro la terminal durante la edicion de note.");
            }
            String mensaje = entrada.nextLine();
            if (mensaje.equals("@@NOTE:CLOSE")) {
                System.out.println("@@NOTE:CLOSED");
                System.out.flush();
                return;
            }
            if (mensaje.startsWith("@@NOTE:SAVE:")) {
                try {
                    byte[] bytes = Base64.getDecoder().decode(
                            mensaje.substring("@@NOTE:SAVE:".length()));
                    guardador.guardar(new String(bytes, StandardCharsets.UTF_8));
                    System.out.println("@@NOTE:OK");
                } catch (IOException | IllegalArgumentException ex) {
                    System.out.println("@@NOTE:ERROR:" + codificar(ex.getMessage() == null
                            ? "No se pudo guardar" : ex.getMessage()));
                }
                System.out.flush();
            } else {
                System.out.println("@@NOTE:ERROR:" + codificar("Respuesta del editor invalida"));
                System.out.flush();
            }
        }
    }

    private static String codificar(String texto) {
        return Base64.getEncoder().encodeToString(texto.getBytes(StandardCharsets.UTF_8));
    }

    private static void mostrarVentana(String ruta, String original, Guardador guardador) {
        JDialog dialogo = new JDialog((Frame) null, "note - " + ruta, true);
        dialogo.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);
        JTextArea area = new JTextArea(original, 22, 72);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 14));
        area.setTabSize(4);
        area.setLineWrap(false);

        Runnable salir = () -> {
            String nuevo = area.getText();
            if (nuevo.equals(original)) {
                dialogo.dispose();
                return;
            }
            int respuesta = JOptionPane.showConfirmDialog(dialogo,
                    "Hay cambios sin guardar. ¿Desea guardarlos antes de salir?",
                    "Salir de note", JOptionPane.YES_NO_CANCEL_OPTION,
                    JOptionPane.QUESTION_MESSAGE);
            if (respuesta == JOptionPane.CANCEL_OPTION
                    || respuesta == JOptionPane.CLOSED_OPTION) {
                return;
            }
            if (respuesta == JOptionPane.NO_OPTION) {
                dialogo.dispose();
                return;
            }
            guardarSinCerrarSiFalla(dialogo, nuevo, guardador);
        };

        area.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_X,
                java.awt.event.InputEvent.CTRL_DOWN_MASK), "salir-note");
        area.getActionMap().put("salir-note", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent evento) {
                salir.run();
            }
        });
        dialogo.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent evento) {
                salir.run();
            }
        });
        JPanel controles = new JPanel(new BorderLayout(8, 0));
        controles.add(new JLabel(" Ctrl+X: salir  |  Se pedira confirmacion si hay cambios"),
                BorderLayout.CENTER);
        JButton botonSalir = new JButton("Salir (Ctrl+X)");
        botonSalir.addActionListener(evento -> salir.run());
        controles.add(botonSalir, BorderLayout.EAST);
        dialogo.add(new JScrollPane(area), BorderLayout.CENTER);
        dialogo.add(controles, BorderLayout.SOUTH);
        dialogo.pack();
        dialogo.setLocationRelativeTo(null);
        dialogo.setVisible(true);
    }

    private static void guardarSinCerrarSiFalla(JDialog dialogo,
            String nuevo, Guardador guardador) {
        try {
            guardador.guardar(nuevo);
            dialogo.dispose();
        } catch (IOException | RuntimeException e) {
            JOptionPane.showMessageDialog(dialogo,
                    "No se pudo guardar: " + e.getMessage()
                    + "\nEl editor seguira abierto para conservar el texto.",
                    "Error de guardado", JOptionPane.ERROR_MESSAGE);
        }
    }

    /** Alternativa para terminales sin entorno grafico; utiliza el Scanner existente. */
    private static void editarEnConsola(String ruta, String original,
            Scanner entrada, Guardador guardador) throws IOException {
        System.out.println("--- note " + ruta + " (modo consola) ---");
        System.out.println("Contenido actual:\n" + original);
        System.out.println("Escriba el nuevo contenido completo, linea por linea.");
        System.out.println("Finalice con :wq para guardar o :q para descartar.");
        StringBuilder nuevo = new StringBuilder();
        boolean primeraLinea = true;
        while (true) {
            if (!entrada.hasNextLine()) {
                throw new IOException("Entrada finalizada; no se guardaron cambios.");
            }
            String linea = entrada.nextLine();
            if (":q".equals(linea)) {
                System.out.println("note: cambios descartados.");
                return;
            }
            if (":wq".equals(linea)) {
                guardador.guardar(nuevo.toString());
                return;
            }
            if (!primeraLinea) {
                nuevo.append('\n');
            }
            nuevo.append(linea);
            primeraLinea = false;
        }
    }
}
