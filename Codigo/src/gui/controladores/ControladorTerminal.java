package gui.controladores;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.*;
import javax.swing.SwingUtilities;
import java.util.function.Consumer;

/** Administra unicamente la JVM hija; no contiene componentes Swing. */
public final class ControladorTerminal implements AutoCloseable {
    private Process proceso;
    private BufferedWriter escritor;
    private volatile boolean activo;
    private final Consumer<String>salida;
    private final Runnable fin;

    public ControladorTerminal(Consumer<String>salida, Runnable fin) {
        this.salida = salida;
        this.fin = fin;
    }

    public synchronized void iniciar(String discoInicial) throws IOException {
        if (proceso != null) return;
        String java = Path.of(System.getProperty("java.home"), "bin", System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win") ? "java.exe": "java").toString();
        List<String>a = new ArrayList<>();
        Collections.addAll(a, java, "-Dfile.encoding=UTF-8", "-Dmyfilesystem.embeddedNote=true", "-cp", System.getProperty("java.class.path"), "launcher.myFileSystem");
        if (discoInicial != null && !discoInicial.isBlank()) a.add(discoInicial);
        proceso = new ProcessBuilder(a).redirectErrorStream(true).start();
        escritor = new BufferedWriter(new OutputStreamWriter(proceso.getOutputStream(), StandardCharsets.UTF_8));
        activo = true;
        Thread t = new Thread(() -> {
            try (InputStreamReader r = new InputStreamReader(proceso.getInputStream(), StandardCharsets.UTF_8)) {
                char[] buf = new char[512]; int n; while ((n = r.read(buf)) != -1) {
                    String s = new String(buf, 0, n); SwingUtilities.invokeLater(() -> salida.accept(s));
                }
            } catch (IOException e) {
                if (activo) SwingUtilities.invokeLater(() -> salida.accept("\nERROR leyendo motor: " + e.getMessage() + "\n"));
            } finally {
                activo = false; SwingUtilities.invokeLater(fin);
            }
        }, "jarvis-motor-reader");
        t.setDaemon(true);
        t.start();
    }

    public synchronized void enviar(String texto) throws IOException {
        if (!activo || escritor == null) throw new IOException("Motor no disponible");
        escritor.write(texto);
        escritor.newLine();
        escritor.flush();
    }

    public boolean activo() {
        return activo;
    }

    @Override public synchronized void close() {
        activo = false;
        if (proceso != null) proceso.destroy();
    }
}
