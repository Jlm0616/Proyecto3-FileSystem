package pruebas;

import almacenamiento.GestorBloquesDatos;
import almacenamiento.GestorEspacioLibre;
import almacenamiento.MontadorDisco;
import almacenamiento.asignacion.AsignadorContiguo;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Arrays;

/**
 * Prueba independiente de asignacion CONTIGUA.
 *
 * Ejecutar con Run File en NetBeans.
 * Utilizar una copia del disco de pruebas.
 */
public final class PruebaAsignacionContigua {

    private static final int CANTIDAD = 3;

    private PruebaAsignacionContigua() {
    }

    public static void main(String[] args) throws IOException {

        Path ruta = Path.of(
                args.length > 0
                        ? args[0]
                        : "prueba_contigua.fs"
        );

        long inicio;
        long ocupadosAntes;

        System.out.println("Disco: " + ruta.toAbsolutePath());

        // PRIMER MONTAJE: RESERVAR Y ESCRIBIR.
        try (MontadorDisco montaje = MontadorDisco.montar(ruta)) {

            GestorEspacioLibre bitmap =
                    montaje.getGestorEspacioLibre();

            AsignadorContiguo asignador = new AsignadorContiguo(
                    montaje.getDisco(), bitmap
            );

            GestorBloquesDatos bloques = new GestorBloquesDatos(
                    montaje.getDisco(), bitmap
            );

            ocupadosAntes = bitmap.contarBloquesOcupados();

            inicio = asignador.reservar(CANTIDAD);

            if (inicio == -1) {
                throw new IOException(
                        "No existe espacio contiguo para 3 bloques."
                );
            }

            boolean escrituraCompleta = false;

            try {

                System.out.println(
                        "Inicio de reserva: " + inicio
                );

                for (int i = 0; i < CANTIDAD; i++) {

                    long indice = inicio + i;

                    if (!bitmap.estaOcupado(indice)) {
                        throw new IOException(
                                "El bloque no fue reservado: " + indice
                        );
                    }

                    byte[] contenido = crearContenido(i);

                    bloques.escribirBloque(indice, contenido);

                    validarContenido(
                            contenido,
                            bloques.leerBloque(indice)
                    );

                    System.out.println(
                            "Bloque " + indice
                            + ": escritura y lectura CORRECTAS"
                    );
                }

                long ocupados = bitmap.contarBloquesOcupados();

                if (ocupados != ocupadosAntes + CANTIDAD) {
                    throw new IOException(
                            "El bitmap no refleja los tres bloques."
                    );
                }

                escrituraCompleta = true;

            } finally {

                if (!escrituraCompleta) {
                    limpiarYLiberar(asignador, bloques, inicio);
                }
            }
        }

        // SEGUNDO MONTAJE: VERIFICAR PERSISTENCIA.
        try (MontadorDisco montaje = MontadorDisco.montar(ruta)) {

            GestorEspacioLibre bitmap =
                    montaje.getGestorEspacioLibre();

            AsignadorContiguo asignador = new AsignadorContiguo(
                    montaje.getDisco(), bitmap
            );

            GestorBloquesDatos bloques = new GestorBloquesDatos(
                    montaje.getDisco(), bitmap
            );

            try {

                for (int i = 0; i < CANTIDAD; i++) {

                    long indice = inicio + i;

                    if (!bitmap.estaOcupado(indice)) {
                        throw new IOException(
                                "El bitmap no conservo el bloque "
                                + indice
                        );
                    }

                    validarContenido(
                            crearContenido(i),
                            bloques.leerBloque(indice)
                    );
                }

                System.out.println(
                        "Persistencia de 3 bloques: CORRECTA"
                );

            } finally {

                // Limpiar los bloques de esta prueba
                // y liberar su reserva.
                limpiarYLiberar(asignador, bloques, inicio);
            }

            if (bitmap.contarBloquesOcupados() != ocupadosAntes) {
                throw new IOException(
                        "El bitmap no recupero su estado inicial."
                );
            }

            System.out.println(
                    "Liberacion de 3 bloques: CORRECTA"
            );

            System.out.println(
                    "Bitmap restaurado: CORRECTO"
            );
        }

        System.out.println(
                "FASE 3 / PASO 2: PRUEBA SUPERADA"
        );
    }

    private static byte[] crearContenido(int numero) {

        String texto = "CONTIGUA - BLOQUE " + numero;

        return texto.getBytes(StandardCharsets.UTF_8);
    }

    private static void validarContenido(
            byte[] esperado,
            byte[] obtenido) throws IOException {

        if (obtenido.length < esperado.length
                || !Arrays.equals(
                        esperado,
                        Arrays.copyOf(obtenido, esperado.length)
                )) {

            throw new IOException(
                    "El contenido del bloque no coincide."
            );
        }

        for (int i = esperado.length; i < obtenido.length; i++) {

            if (obtenido[i] != 0) {
                throw new IOException(
                        "El relleno del bloque no es correcto."
                );
            }
        }
    }

    private static void limpiarYLiberar(
            AsignadorContiguo asignador,
            GestorBloquesDatos bloques,
            long inicio) throws IOException {

        // Limpiar solo los bloques que pertenecen
        // al tramo reservado por esta prueba.
        for (int i = 0; i < CANTIDAD; i++) {
            bloques.escribirBloque(
                    inicio + i,
                    new byte[0]
            );
        }

        asignador.liberar(inicio, CANTIDAD);
    }
}