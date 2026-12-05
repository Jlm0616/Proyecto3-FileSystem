package gui.componentes;

import gui.estilos.TemaJarvis;
import java.awt.*;
import java.awt.event.*;
import javax.swing.*;
import javax.swing.text.*;

/** Salida coloreada; registra texto y permite recolorear lineas completas. */
public final class PanelTerminal extends JPanel {
    private final JTextPane area = new JTextPane();
    private StyledDocument documentoTerminal;
    private JPanel barraEditor;
    private boolean editando;
    private static final String ACCION_GUARDAR = "note-guardar";
    private static final String ACCION_SALIR = "note-salir";
    private static final KeyStroke TECLA_GUARDAR =
            KeyStroke.getKeyStroke(KeyEvent.VK_O, InputEvent.CTRL_DOWN_MASK);
    private static final KeyStroke TECLA_SALIR =
            KeyStroke.getKeyStroke(KeyEvent.VK_X, InputEvent.CTRL_DOWN_MASK);


    public PanelTerminal() {
        super(new BorderLayout());
        setOpaque(false);
        area.setEditable(false);
        area.setBackground(new Color(2, 13, 25));
        area.setForeground(TemaJarvis.TEXTO);
        area.setFont(TemaJarvis.MONO);
        area.setCaretColor(TemaJarvis.CYAN);
        area.setMargin(new Insets(15, 18, 15, 18));
        JScrollPane sp = new JScrollPane(area);
        sp.setBorder(BorderFactory.createLineBorder(TemaJarvis.BORDE));
        sp.getVerticalScrollBar().setUnitIncrement(20);
        add(sp, BorderLayout.CENTER);
    }

    /** Presenta note en el mismo panel, conservando el documento de consola. */
    public void iniciarEditor(String ruta, String contenido, Runnable guardar, Runnable salir) {
        if (editando) throw new IllegalStateException("Ya hay un editor abierto");
        documentoTerminal = area.getStyledDocument();
        area.setDocument(new DefaultStyledDocument());
        area.setText(contenido);
        area.setEditable(true);
        editando = true;
        barraEditor = new JPanel(new BorderLayout());
        barraEditor.setBackground(new Color(8, 32, 50));
        JLabel titulo = new JLabel("  note - " + ruta);
        titulo.setForeground(TemaJarvis.CYAN);
        titulo.setFont(TemaJarvis.MONO);
        barraEditor.add(titulo, BorderLayout.NORTH);
        // Barra informativa de atajos, sin botones: estilo editor nano.
        JLabel atajos = new JLabel("  (CTRL + O) Guardar  (CTRL + X) Salir");
        atajos.setForeground(TemaJarvis.TEXTO);
        atajos.setFont(TemaJarvis.MONO);
        atajos.setBorder(BorderFactory.createEmptyBorder(6, 0, 6, 0));
        barraEditor.add(atajos, BorderLayout.SOUTH);
        add(barraEditor, BorderLayout.SOUTH);
        // Capturar los atajos tanto en el editor como en cualquier otra zona
        // de la ventana mientras note este activo.
        configurarAtajos(guardar, salir);
        revalidate();
        repaint();
        SwingUtilities.invokeLater(() -> area.requestFocusInWindow());
    }

    private void configurarAtajos(Runnable guardar, Runnable salir) {
        Action guardarAccion = new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) {
                if (editando) guardar.run();
            }
        };
        Action salirAccion = new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) {
                if (editando) salir.run();
            }
        };

        // Tiene prioridad sobre los atajos predeterminados del JTextPane,
        // por ejemplo, Ctrl+X (Cortar).
        InputMap mapaEditor = area.getInputMap(JComponent.WHEN_FOCUSED);
        mapaEditor.put(TECLA_GUARDAR, ACCION_GUARDAR);
        mapaEditor.put(TECLA_SALIR, ACCION_SALIR);
        area.getActionMap().put(ACCION_GUARDAR, guardarAccion);
        area.getActionMap().put(ACCION_SALIR, salirAccion);

        // El root pane recibe la combinación aunque el foco esté en un
        // botón, la barra inferior o un componente distinto al editor.
        JRootPane raiz = SwingUtilities.getRootPane(this);
        if (raiz != null) {
            InputMap mapaVentana = raiz.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
            mapaVentana.put(TECLA_GUARDAR, ACCION_GUARDAR);
            mapaVentana.put(TECLA_SALIR, ACCION_SALIR);
            raiz.getActionMap().put(ACCION_GUARDAR, guardarAccion);
            raiz.getActionMap().put(ACCION_SALIR, salirAccion);
        }
    }

    public String contenidoEditor() {
        return area.getText();
    }

    public boolean estaEditando() {
        return editando;
    }

    /** Restaura tambien el documento con colores e historial anteriores. */
    public void terminarEditor() {
        if (!editando) return;
        area.setEditable(false);
        // Quitar la captura global para no interferir con otros comandos.
        JRootPane raiz = SwingUtilities.getRootPane(this);
        if (raiz != null) {
            InputMap mapaVentana = raiz.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
            mapaVentana.remove(TECLA_GUARDAR);
            mapaVentana.remove(TECLA_SALIR);
            raiz.getActionMap().remove(ACCION_GUARDAR);
            raiz.getActionMap().remove(ACCION_SALIR);
        }
        area.getInputMap(JComponent.WHEN_FOCUSED).remove(TECLA_GUARDAR);
        area.getInputMap(JComponent.WHEN_FOCUSED).remove(TECLA_SALIR);
        area.getActionMap().remove(ACCION_GUARDAR);
        area.getActionMap().remove(ACCION_SALIR);
        area.setDocument(documentoTerminal);
        documentoTerminal = null;
        editando = false;
        if (barraEditor != null) remove(barraEditor);
        barraEditor = null;
        revalidate();
        repaint();
    }

    public void agregar(String text, Color c) {
        StyledDocument d = area.getStyledDocument();
        SimpleAttributeSet a = new SimpleAttributeSet();
        StyleConstants.setForeground(a, c);
        StyleConstants.setFontFamily(a, "Consolas");
        StyleConstants.setFontSize(a, 14);
        try {
            d.insertString(d.getLength(), text, a);
            area.setCaretPosition(d.getLength());
        } catch (BadLocationException ignored) {
        }
    }

    /** Recolorea desde el inicio de la linea recibida hasta la posicion final. */

    public void recolorear(int inicio, Color color) {
        StyledDocument d = area.getStyledDocument();
        int n = d.getLength() -inicio;
        if (inicio<0 || n <= 0) return;
        SimpleAttributeSet a = new SimpleAttributeSet();
        StyleConstants.setForeground(a, color);
        d.setCharacterAttributes(inicio, n, a, false);
    }

    public int longitud() {
        return area.getDocument().getLength();
    }

    public void limpiar() {
        area.setText("");
    }
}
