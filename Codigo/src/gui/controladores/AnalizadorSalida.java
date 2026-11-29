package gui.controladores;

import gui.modelo.EstadoDisco;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/** Reconoce datos REALES de la salida y del prompt; no modifica el disco. */
public final class AnalizadorSalida {
    private final EstadoDisco estado = new EstadoDisco();
    private static final Pattern PROMPT = Pattern.compile("^([^@\\s]+)@([^:\\s]+):(/[^#$\\r\\n]*)([#$]) $");

    public EstadoDisco estado() {
        return estado;
    }

    public void prompt(String s) {
        Matcher m = PROMPT.matcher(s);
        if (m.matches()) {
            estado.usuario(m.group(1));
            estado.fs(m.group(2));
            estado.directorio(m.group(3));
        }
    }

    public void linea(String s) {
        String lower = s.toLowerCase(Locale.ROOT);
        try {
            if (lower.startsWith("disco montado:")) {
                String p = s.substring(s.indexOf(':') + 1).trim();
                estado.ruta(Path.of(p).toAbsolutePath().normalize());
                estado.directorio("/");
                estado.resetContadores();
            } else if (lower.startsWith("file system:")) estado.fs(valor(s));
            else if (lower.startsWith("usuario activo:") || lower.startsWith("sesion autenticada:")) estado.usuario(valor(s));
            else if (lower.startsWith("estrategia:")) estado.estrategia(valor(s));
            else if (lower.startsWith("bloques de datos:")) estado.total(numero(s));
            else if (lower.startsWith("bloques ocupados:")) estado.usados(numero(s));
            else if (lower.startsWith("bloques libres:")) estado.libres(numero(s));
            else if (lower.startsWith("tamano del disco:")) estado.tamanoBytes(numeroConUnidad(s));
            else if (lower.startsWith("tamano del bloque:")) estado.tamanoBloque(numeroConUnidad(s));
        } catch (RuntimeException ignore) {
        }
    }

    private static String valor(String s) {
        return s.substring(s.indexOf(':') + 1).trim();
    }

    private static long numero(String s) {
        return Long.parseLong(valor(s));
    }

    private static long numeroConUnidad(String s) {
        return Long.parseLong(valor(s).split("\\s+")[0]);
    }
}
