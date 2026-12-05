package gui.componentes;

import gui.estilos.TemaJarvis;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.function.BiConsumer;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Entrada, modo contrasena e historial. No ejecuta comandos. */
public final class PanelComandos extends JPanel {
    private final JTextField texto = new JTextField();
    private final JPasswordField password = new JPasswordField();
    private final CardLayout cartas = new CardLayout();
    private final JPanel inputs = new JPanel(cartas);
    private final JLabel modo = TemaJarvis.etiqueta("COMANDO", 10, Font.BOLD, TemaJarvis.CYAN);
    private final java.util.List<String>historial = new ArrayList<>();
    private int posicion = 0;
    private boolean clave = false;
    private boolean editorActivo = false;

    private BiConsumer<String, Boolean>receptor =(s, p) -> {
    };

    public PanelComandos() {
        super(new BorderLayout());
        setOpaque(false);
        JPanel fila = new PanelHolografico(new BorderLayout(13, 0));
        fila.setBorder(new EmptyBorder(12, 14, 12, 14));
        fila.add(TemaJarvis.etiqueta(">_", 20, Font.BOLD, TemaJarvis.CYAN), BorderLayout.WEST);
        for (JTextField f: new JTextField[] {
            texto, password
        }) {
            f.setBorder(null);
            f.setFont(TemaJarvis.MONO);
            f.setBackground(TemaJarvis.PANEL);
            f.setForeground(TemaJarvis.TEXTO);
            f.setCaretColor(TemaJarvis.CYAN);
        }
        password.setEchoChar('●');
        inputs.setOpaque(false);
        inputs.add(texto, "normal");
        inputs.add(password, "clave");
        fila.add(inputs, BorderLayout.CENTER);
        fila.add(modo, BorderLayout.EAST);
        add(fila, BorderLayout.CENTER);
        texto.addActionListener(e -> enviarNormal());
        password.addActionListener(e -> enviarClave());
        texto.addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_UP) {
                    if (posicion>0) posicion--; mostrarHistorial(); e.consume();
                }
                if (e.getKeyCode() == KeyEvent.VK_DOWN) {
                    if (posicion<historial.size()) posicion++; mostrarHistorial(); e.consume();
                }
            }
        });
    }

    public void onEnviar(BiConsumer<String, Boolean>f) {
        receptor = f;
    }

    public void modoClave(boolean valor) {
        clave = valor;
        cartas.show(inputs, valor ? "clave": "normal");
        modo.setText(valor ? "CONTRASEÑA": "COMANDO");
        modo.setForeground(valor ? TemaJarvis.ORO: TemaJarvis.CYAN);
        enfocar();
    }

    /** Desactiva la entrada de comandos mientras note ocupa la terminal. */
    public void modoEditor(boolean activo) {
        editorActivo = activo;
        texto.setEnabled(!activo);
        password.setEnabled(!activo);
        modo.setText(activo ? "EDITANDO" : (clave ? "CONTRASEÑA" : "COMANDO"));
        if (!activo) enfocar();
    }

    public boolean esperandoClave() {
        return clave;
    }

    public void comandoRapido(String cmd) {
        if (!clave && !editorActivo) {
            texto.setText(cmd);
            enviarNormal();
        }
    }

    public void enfocar() {
        if (editorActivo) return;
        SwingUtilities.invokeLater(() -> {
            if (editorActivo) return;
            if (clave) password.requestFocusInWindow(); else texto.requestFocusInWindow();
        });
    }

    public void deshabilitar() {
        texto.setEnabled(false);
        password.setEnabled(false);
    }

    private void enviarNormal() {
        if (editorActivo) return;
        String s = texto.getText();
        texto.setText("");
        if (!s.isBlank()) {
            historial.add(s);
            posicion = historial.size();
        }
        receptor.accept(s, false);
    }

    private void enviarClave() {
        if (editorActivo) return;
        char[] secret = password.getPassword();
        password.setText("");
        try {
            receptor.accept(new String(secret), true);
        } finally {
            Arrays.fill(secret, '\0');
        }
    }

    private void mostrarHistorial() {
        texto.setText(posicion == historial.size() ? "": historial.get(posicion));
    }
}
