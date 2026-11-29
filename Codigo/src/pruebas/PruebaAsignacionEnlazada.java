package pruebas;

import almacenamiento.GestorEspacioLibre;
import almacenamiento.MontadorDisco;
import almacenamiento.asignacion.AsignadorEnlazado;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

/**
 * Prueba de asignacion ENLAZADA.
 *
 * Se ejecuta con Run File desde NetBeans.
 * Utilizar exclusivamente un disco de pruebas.
 */
public final class PruebaAsignacionEnlazada {

    private static final int CANTIDAD_BLOQUES = 3;

    private PruebaAsignacionEnlazada() {
    }

    public static void main(String[] args) throws IOException {

        Path ruta = Path.of(
                args.length > 0
                        ? args[0]
                        : "prueba_enlazada.fs"
        );

        long inicio;
        long ocupadosAntes;
        byte[] contenido;

        System.out.println(
                "Disco: " + ruta.toAbsolutePath()
        );

        // Primera apertura: reservar y escribir.
        try (MontadorDisco montaje = MontadorDisco.montar(ruta)) {

            GestorEspacioLibre bitmap =
                    montaje.getGestorEspacioLibre();

            AsignadorEnlazado asignador =
                    new AsignadorEnlazado(
                            montaje.getDisco(),
                            bitmap
                    );

            int capacidad =
                    asignador.getCapacidadDatosPorBloque();

            contenido = crearContenido(capacidad * 2 + 50);

            ocupadosAntes = bitmap.contarBloquesOcupados();

            inicio = asignador.reservar(CANTIDAD_BLOQUES);

            try {

                List<Long> cadena = asignador.recorrer(inicio);

                if (cadena.size() != CANTIDAD_BLOQUES) {
                    throw new IOException(
                            "La cadena no contiene tres bloques."
                    );
                }

                System.out.println(
                        "Bloque inicial: " + inicio
                );

                System.out.println(
                        "Cadena reservada: " + cadena
                );

                System.out.println(
                        "Capacidad de datos por bloque: "
                        + capacidad
                );

                asignador.escribir(inicio, contenido);

                byte[] lectura = asignador.leer(
                        inicio,
                        contenido.length
                );

                validarContenido(contenido, lectura);

                System.out.println(
                        "Escritura y lectura: CORRECTAS"
                );

                if (bitmap.contarBloquesOcupados()
                        != ocupadosAntes + CANTIDAD_BLOQUES) {

                    throw new IOException(
                            "El bitmap no refleja la reserva."
                    );
                }

            } catch (IOException | RuntimeException error) {

                try {
                    asignador.liberar(inicio);
                } catch (IOException rollback) {
                    error.addSuppressed(rollback);
                }

                throw error;
            }
        }

        // Segunda apertura: comprobar persistencia.
        try (MontadorDisco montaje = MontadorDisco.montar(ruta)) {

            GestorEspacioLibre bitmap =
                    montaje.getGestorEspacioLibre();

            AsignadorEnlazado asignador =
                    new AsignadorEnlazado(
                            montaje.getDisco(),
                            bitmap
                    );

            try {

                List<Long> cadena = asignador.recorrer(inicio);

                if (cadena.size() != CANTIDAD_BLOQUES) {
                    throw new IOException(
                            "La cadena se perdio tras remontar."
                    );
                }

                byte[] lectura = asignador.leer(
                        inicio,
                        contenido.length
                );

                validarContenido(contenido, lectura);

                System.out.println(
                        "Persistencia de la cadena: CORRECTA"
                );

            } finally {

                asignador.liberar(inicio);
            }

            if (bitmap.contarBloquesOcupados() != ocupadosAntes) {
                throw new IOException(
                        "El bitmap no regreso a su estado original."
                );
            }

            System.out.println(
                    "Liberacion de la cadena: CORRECTA"
            );

            System.out.println(
                    "Bitmap restaurado: CORRECTO"
            );
        }

        System.out.println(
                "FASE 3 / PASO 3: PRUEBA SUPERADA"
        );
    }

    private static byte[] crearContenido(int longitud) {

        byte[] patron = (
                "SISTEMA DE ARCHIVOS - ASIGNACION ENLAZADA - "
        ).getBytes(StandardCharsets.UTF_8);

        byte[] resultado = new byte[longitud];

        for (int i = 0; i < resultado.length; i++) {
            resultado[i] = patron[i % patron.length];
        }

        return resultado;
    }

    private static void validarContenido(
            byte[] esperado,
            byte[] obtenido) throws IOException {

        if (!Arrays.equals(esperado, obtenido)) {
            throw new IOException(
                    "Los datos leidos son diferentes."
            );
        }
    }
}