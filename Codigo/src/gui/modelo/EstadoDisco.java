package gui.modelo;

import java.nio.file.Path;

/** Snapshot de estadisticas obtenidas de la consola real. */
public final class EstadoDisco {
    private Path ruta;
    private String fs = "—", estrategia = "—", usuario = "—", directorio = "/";
    private long total =-1, usados =-1, libres =-1, tamanoBytes =-1, tamanoBloque =-1;

    public Path ruta() {
        return ruta;
    }

    public void ruta(Path r) {
        ruta = r;
    }

    public String fs() {
        return fs;
    }

    public void fs(String x) {
        fs = x;
    }

    public String estrategia() {
        return estrategia;
    }

    public void estrategia(String x) {
        estrategia = x;
    }

    public String usuario() {
        return usuario;
    }

    public void usuario(String x) {
        usuario = x;
    }

    public String directorio() {
        return directorio;
    }

    public void directorio(String x) {
        directorio = x;
    }

    public long total() {
        return total;
    }

    public void total(long x) {
        total = x;
    }

    public long usados() {
        return usados;
    }

    public void usados(long x) {
        usados = x;
    }

    public long libres() {
        return libres;
    }

    public void libres(long x) {
        libres = x;
    }

    public long tamanoBytes() {
        return tamanoBytes;
    }

    public void tamanoBytes(long x) {
        tamanoBytes = x;
    }

    public long tamanoBloque() {
        return tamanoBloque;
    }

    public void tamanoBloque(long x) {
        tamanoBloque = x;
    }

    public void resetContadores() {
        total = usados = libres = tamanoBytes = tamanoBloque =-1;
        estrategia = "—";
    }
}
