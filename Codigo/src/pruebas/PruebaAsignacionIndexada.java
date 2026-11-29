package pruebas;

import almacenamiento.GestorEspacioLibre;
import almacenamiento.MontadorDisco;
import almacenamiento.asignacion.AsignadorIndexado;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

/**
 * Prueba de asignacion INDEXADA.
 *
 * Ejecutar desde NetBeans con Run File.
 * Usar una copia del disco virtual.
 */
public final class PruebaAsignacionIndexada {

    private static final int CANTIDAD_DATOS = 3;

    private PruebaAsignacionIndexada() {
    }

    public static void main(String[] args) throws IOException {

        Path ruta = Path.of(
                args.length > 0
                        ? args[0]
                        : "prueba_indexada.fs"
        );

        long bloqueIndice;
        long ocupadosAntes;
        byte[] contenido;

        System.out.println(
                "Disco: " + ruta.toAbsolutePath()
        );

        // PRIMER MONTAJE.
        try (MontadorDisco montaje = MontadorDisco.montar(ruta)) {

            GestorEspacioLibre bitmap =
                    montaje.getGestorEspacioLibre();

            AsignadorIndexado asignador =
                    new AsignadorIndexado(
                            montaje.getDisco(),
                            bitmap
                    );

            ocupadosAntes = bitmap.contarBloquesOcupados();

            int tamano = asignador.getTamanoBloque();

            contenido = crearContenido(tamano * 2 + 50);

            bloqueIndice =
                    asignador.reservar(CANTIDAD_DATOS);

            try {

                List<Long> datos =
                        asignador.obtenerBloques(bloqueIndice);

                if (datos.size() != CANTIDAD_DATOS) {
                    throw new IOException(
                            "Cantidad incorrecta de bloques."
                    );
                }

                System.out.println(
                        "Bloque indice: " + bloqueIndice
                );

                System.out.println(
                        "Bloques de datos: " + datos
                );

                System.out.println(
                        "Maximo de bloques por indice: "
                        + asignador.getMaximoBloquesDatos()
                );

                asignador.escribir(bloqueIndice, contenido);

                byte[] lectura = asignador.leer(
                        bloqueIndice,
                        contenido.length
                );

                validarContenido(contenido, lectura);

                if (bitmap.contarBloquesOcupados()
                        != ocupadosAntes + CANTIDAD_DATOS + 1) {

                    throw new IOException(
                            "El bitmap no refleja la reserva."
                    );
                }

                System.out.println(
                        "Escritura y lectura: CORRECTAS"
                );

                System.out.println(
                        "Bitmap de 4 bloques: CORRECTO"
                );

            } catch (IOException | RuntimeException error) {

                try {
                    asignador.liberar(bloqueIndice);
                } catch (IOException rollback) {
                    error.addSuppressed(rollback);
                }

                throw error;
            }
        }

        // SEGUNDO MONTAJE: COMPROBAR PERSISTENCIA.
        try (MontadorDisco montaje = MontadorDisco.montar(ruta)) {

            GestorEspacioLibre bitmap =
                    montaje.getGestorEspacioLibre();

            AsignadorIndexado asignador =
                    new AsignadorIndexado(
                            montaje.getDisco(),
                            bitmap
                    );

            try {

                List<Long> datos =
                        asignador.obtenerBloques(bloqueIndice);

                if (datos.size() != CANTIDAD_DATOS) {
                    throw new IOException(
                            "Se perdieron las referencias."
                    );
                }

                validarContenido(
                        contenido,
                        asignador.leer(
                                bloqueIndice,
                                contenido.length
                        )
                );

                System.out.println(
                        "Persistencia de indice y datos: CORRECTA"
                );

            } finally {

                asignador.liberar(bloqueIndice);
            }

            if (bitmap.contarBloquesOcupados() != ocupadosAntes) {
                throw new IOException(
                        "No se restauraron los bloques libres."
                );
            }

            System.out.println(
                    "Liberacion de 4 bloques: CORRECTA"
            );

            System.out.println(
                    "Bitmap restaurado: CORRECTO"
            );
        }

        System.out.println(
                "FASE 3 / PASO 4: PRUEBA SUPERADA"
        );
    }

    private static byte[] crearContenido(int longitud) {

        byte[] patron = (
                "SISTEMA DE ARCHIVOS - ASIGNACION INDEXADA - "
        ).getBytes(StandardCharsets.UTF_8);

        byte[] resultado = new byte[longitud];

        for (int i = 0; i < longitud; i++) {
            resultado[i] = patron[i % patron.length];
        }

        return resultado;
    }

    private static void validarContenido(
            byte[] esperado,
            byte[] obtenido) throws IOException {

        if (!Arrays.equals(esperado, obtenido)) {
            throw new IOException(
                    "El contenido leido no coincide con el escrito."
            );
        }
    }
}