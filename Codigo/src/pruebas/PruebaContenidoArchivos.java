package pruebas;

import almacenamiento.MontadorDisco;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Arrays;
import modelo.archivos.FCB;
import servicios.archivos.ServicioContenidoArchivos;
import servicios.archivos.ServicioDirectorios;
import servicios.archivos.ServicioEntradas;
import servicios.archivos.ServicioRutas;

/**
 * Fase 3 - Paso 5A.
 *
 * Prueba de integracion entre:
 * - FCB persistentes
 * - ServicioEntradas
 * - ServicioContenidoArchivos
 * - Estrategia de asignacion del superbloque
 *
 * Ejecutar sobre una COPIA del disco.
 */
public final class PruebaContenidoArchivos {

    private static final String NOMBRE = "integracion_fase3.txt";
    private static final String RUTA = "/user/root/" + NOMBRE;

    private PruebaContenidoArchivos() {
    }

    public static void main(String[] args) throws IOException {

        Path discoPrueba = Path.of(
                args.length > 0
                        ? args[0]
                        : "prueba_contenido.fs"
        );

        int idArchivo;
        long ocupadosAntes;

        byte[] contenidoInicial = crearContenido(1450);

        byte[] contenidoNuevo = (
                "Contenido reemplazado correctamente."
        ).getBytes(StandardCharsets.UTF_8);

        System.out.println(
                "Disco: " + discoPrueba.toAbsolutePath()
        );

        // PRIMER MONTAJE: CREAR Y ESCRIBIR.
        try (MontadorDisco montaje =
                MontadorDisco.montar(discoPrueba)) {

            ServicioRutas rutas = new ServicioRutas(
                    montaje.getGestorFCB()
            );

            ServicioDirectorios directorios =
                    new ServicioDirectorios(
                            montaje.getGestorFCB()
                    );

            ServicioEntradas entradas =
                    new ServicioEntradas(
                            montaje.getGestorFCB(),
                            rutas,
                            directorios
                    );

            ServicioContenidoArchivos contenido =
                    new ServicioContenidoArchivos(
                            montaje.getDisco(),
                            montaje.getGestorFCB(),
                            montaje.getGestorEspacioLibre()
                    );

            ocupadosAntes = montaje
                    .getGestorEspacioLibre()
                    .contarBloquesOcupados();

            FCB archivo = entradas.crearArchivo(
                    NOMBRE,
                    2,
                    0,
                    0
            );

            idArchivo = archivo.getId();

            System.out.println(
                    "Estrategia: " + contenido.getEstrategia()
            );

            System.out.println(
                    "Archivo creado: " + RUTA
            );

            contenido.escribir(idArchivo, contenidoInicial);

            validar(
                    contenidoInicial,
                    contenido.leer(idArchivo)
            );

            FCB actualizado = montaje
                    .getGestorFCB()
                    .leerFCB(idArchivo);

            if (actualizado.getTamanoBytes()
                    != contenidoInicial.length) {

                throw new IOException(
                        "El FCB no almaceno el tamano correcto."
                );
            }

            if (actualizado.getCantidadBloques() <= 0) {

                throw new IOException(
                        "El FCB no referencia bloques de datos."
                );
            }

            System.out.println(
                    "Bytes escritos: " + actualizado.getTamanoBytes()
            );

            System.out.println(
                    "Bloque inicial: " + actualizado.getBloqueInicial()
            );

            System.out.println(
                    "Bloques asignados: " + actualizado.getCantidadBloques()
            );

            System.out.println(
                    "Escritura y lectura inicial: CORRECTAS"
            );
        }

        // SEGUNDO MONTAJE: PERSISTENCIA Y REEMPLAZO.
        try (MontadorDisco montaje =
                MontadorDisco.montar(discoPrueba)) {

            ServicioContenidoArchivos contenido =
                    new ServicioContenidoArchivos(
                            montaje.getDisco(),
                            montaje.getGestorFCB(),
                            montaje.getGestorEspacioLibre()
                    );

            FCB archivo = montaje
                    .getGestorFCB()
                    .leerFCB(idArchivo);

            if (archivo == null
                    || !NOMBRE.equals(archivo.getNombre())) {

                throw new IOException(
                        "El FCB no sobrevivio al remontaje."
                );
            }

            validar(
                    contenidoInicial,
                    contenido.leer(idArchivo)
            );

            System.out.println(
                    "Persistencia tras remontar: CORRECTA"
            );

            contenido.escribir(idArchivo, contenidoNuevo);

            validar(
                    contenidoNuevo,
                    contenido.leer(idArchivo)
            );

            System.out.println(
                    "Reemplazo de contenido: CORRECTO"
            );
        }

        // TERCER MONTAJE: COMPROBAR REEMPLAZO
        // Y RESTAURAR EL ESTADO ORIGINAL.
        try (MontadorDisco montaje =
                MontadorDisco.montar(discoPrueba)) {

            ServicioRutas rutas = new ServicioRutas(
                    montaje.getGestorFCB()
            );

            ServicioDirectorios directorios =
                    new ServicioDirectorios(
                            montaje.getGestorFCB()
                    );

            ServicioEntradas entradas =
                    new ServicioEntradas(
                            montaje.getGestorFCB(),
                            rutas,
                            directorios
                    );

            ServicioContenidoArchivos contenido =
                    new ServicioContenidoArchivos(
                            montaje.getDisco(),
                            montaje.getGestorFCB(),
                            montaje.getGestorEspacioLibre()
                    );

            validar(
                    contenidoNuevo,
                    contenido.leer(idArchivo)
            );

            System.out.println(
                    "Persistencia del reemplazo: CORRECTA"
            );

            contenido.vaciar(idArchivo);

            FCB vacio = montaje
                    .getGestorFCB()
                    .leerFCB(idArchivo);

            if (vacio.getTamanoBytes() != 0
                    || vacio.getCantidadBloques() != 0
                    || vacio.getBloqueInicial() != FCB.SIN_BLOQUE) {

                throw new IOException(
                        "El FCB no quedo vacio."
                );
            }

            if (contenido.leer(idArchivo).length != 0) {

                throw new IOException(
                        "El archivo todavia contiene bytes."
                );
            }

            System.out.println(
                    "Vaciado y liberacion de bloques: CORRECTOS"
            );

            entradas.eliminar(RUTA, 2, false, 2);

            if (montaje.getGestorFCB().leerFCB(idArchivo) != null) {

                throw new IOException(
                        "El FCB no fue eliminado."
                );
            }

            long ocupadosDespues = montaje
                    .getGestorEspacioLibre()
                    .contarBloquesOcupados();

            if (ocupadosDespues != ocupadosAntes) {

                throw new IOException(
                        "El bitmap no recupero su estado original. "
                        + "Antes: " + ocupadosAntes
                        + ", despues: " + ocupadosDespues
                );
            }

            System.out.println(
                    "Eliminacion del archivo: CORRECTA"
            );

            System.out.println(
                    "Bitmap restaurado: CORRECTO"
            );
        }

        System.out.println(
                "FASE 3 / PASO 5A: PRUEBA SUPERADA"
        );
    }

    private static byte[] crearContenido(int longitud) {

        byte[] patron = (
                "CONTENIDO PERSISTENTE DEL SISTEMA DE ARCHIVOS - "
        ).getBytes(StandardCharsets.UTF_8);

        byte[] resultado = new byte[longitud];

        for (int i = 0; i < longitud; i++) {
            resultado[i] = patron[i % patron.length];
        }

        return resultado;
    }

    private static void validar(
            byte[] esperado,
            byte[] obtenido) throws IOException {

        if (!Arrays.equals(esperado, obtenido)) {

            throw new IOException(
                    "El contenido recuperado no coincide "
                    + "con el contenido original."
            );
        }
    }
}