package pruebas;

import almacenamiento.GestorBloquesDatos;
import almacenamiento.GestorEspacioLibre;
import almacenamiento.MontadorDisco;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Arrays;

/**
 * Prueba independiente de lectura, escritura
 * y persistencia fisica de bloques.
 *
 * Ejecutar en NetBeans usando Run File.
 * No modifica Main.java.
 *
 * IMPORTANTE: Utilizar un disco de pruebas.
 */
public final class PruebaBloquesDatos {

    private PruebaBloquesDatos() {
    }

    public static void main(String[] args) throws IOException {
        Path ruta = Path.of(
                args.length > 0 ? args[0] : "prueba1.fs"
        );

        byte[] contenido = "Prueba Fase 3: datos persistentes UTF-8"
                .getBytes(StandardCharsets.UTF_8);

        long indice;
        long ocupadosAntes;

        System.out.println(
                "Disco de prueba: " + ruta.toAbsolutePath()
        );

        // Primera apertura: reservar, escribir y leer.
        try (MontadorDisco montaje = MontadorDisco.montar(ruta)) {

            GestorEspacioLibre bitmap = montaje.getGestorEspacioLibre();

            GestorBloquesDatos bloques = new GestorBloquesDatos(
                    montaje.getDisco(),
                    bitmap
            );

            ocupadosAntes = bitmap.contarBloquesOcupados();

            indice = bitmap.reservarPrimerBloqueLibre();

            if (indice < 0) {
                throw new IOException(
                        "El disco de prueba no tiene bloques libres."
                );
            }

            try {
                bloques.escribirBloque(indice, contenido);

                byte[] lectura = bloques.leerBloque(indice);

                validarContenido(contenido, lectura);

                System.out.println("Bloque reservado: " + indice);

                System.out.println(
                        "Offset fisico: "
                        + bloques.obtenerOffsetBloque(indice)
                );

                System.out.println("Lectura inmediata: CORRECTA");

            } catch (IOException | RuntimeException error) {
                limpiarYLiberar(bitmap, bloques, indice);
                throw error;
            }
        }

        // Segunda apertura: verificar persistencia.
        try (MontadorDisco montaje = MontadorDisco.montar(ruta)) {

            GestorEspacioLibre bitmap = montaje.getGestorEspacioLibre();

            GestorBloquesDatos bloques = new GestorBloquesDatos(
                    montaje.getDisco(),
                    bitmap
            );

            try {
                validarContenido(
                        contenido,
                        bloques.leerBloque(indice)
                );

                System.out.println(
                        "Lectura tras remontar: CORRECTA"
                );

            } finally {
                limpiarYLiberar(bitmap, bloques, indice);
            }

            long ocupadosDespues = bitmap.contarBloquesOcupados();

            if (ocupadosDespues != ocupadosAntes) {
                throw new IOException(
                        "El bitmap no volvio a su estado original: antes="
                        + ocupadosAntes
                        + ", despues="
                        + ocupadosDespues
                );
            }

            System.out.println(
                    "Bloque temporal liberado: " + indice
            );

            System.out.println("Bitmap restaurado: CORRECTO");
        }

        System.out.println(
                "FASE 3 / PASO 1: PRUEBA SUPERADA"
        );
    }

    private static void validarContenido(
            byte[] esperado,
            byte[] bloque
    ) throws IOException {

        if (bloque.length < esperado.length
                || !Arrays.equals(
                        esperado,
                        Arrays.copyOf(bloque, esperado.length)
                )) {

            throw new IOException(
                    "Los datos leidos no coinciden con los escritos."
            );
        }

        for (int i = esperado.length; i < bloque.length; i++) {

            if (bloque[i] != 0) {
                throw new IOException(
                        "No se rellenaron con ceros los bytes restantes."
                );
            }
        }
    }

    private static void limpiarYLiberar(
            GestorEspacioLibre bitmap,
            GestorBloquesDatos bloques,
            long indice
    ) throws IOException {

        // Limpiar los datos antes de liberar el bloque.
        if (bitmap.estaOcupado(indice)) {

            bloques.escribirBloque(
                    indice,
                    new byte[0]
            );

            bitmap.liberarBloque(indice);
        }
    }
}
