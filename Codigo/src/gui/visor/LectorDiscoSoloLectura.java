package gui.visor;

import java.io.*;
import java.nio.file.*;

/** Lectura binaria REAl de archivos .fs, sin escrituras ni interpretacion inventada. */
public final class LectorDiscoSoloLectura {

    public long tamano(Path p) throws IOException {
        return Files.size(p);
    }

    public byte[] leer(Path ruta, long offset, int bytes) throws IOException {
        if (offset<0 || bytes<0 || bytes>4096) throw new IOException("Rango de lectura invalido");
        try (RandomAccessFile f = new RandomAccessFile(ruta.toFile(), "r")) {
            if (offset >= f.length()) return new byte[0];
            int n =(int) Math.min(bytes, f.length() -offset);
            byte[] b = new byte[n];
            f.seek(offset);
            f.readFully(b);
            return b;
        }
    }

    public static String hex(byte[] datos, long offset) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < datos.length; i += 16) {
            sb.append(String.format("%08X  ", offset + i));
            for (int j = 0; j < 16; j++) sb.append(i + j < datos.length ? String.format("%02X ", datos[i + j] & 255): "   ");
            sb.append(" | ");
            for (int j = 0; j < 16 && i + j < datos.length; j++) {
                int c = datos[i + j] & 255;
                sb.append(c >= 32 && c <= 126 ?(char) c: '.');
            }
            sb.append('\n');
        }
        return sb.toString();
    }
}
