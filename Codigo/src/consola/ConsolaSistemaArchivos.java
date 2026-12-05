package consola;

import almacenamiento.FormateadorDisco;
import almacenamiento.MontadorDisco;
import almacenamiento.TablaArchivosAbiertos;
import config.ConfiguracionDisco;
import java.io.Console;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.channels.FileLock;
import java.util.Arrays;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;
import java.util.concurrent.ThreadLocalRandom;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashSet;
import java.util.Set;
import modelo.archivos.BloqueAsignado;
import modelo.archivos.EntradaArchivoAbierto;
import modelo.archivos.FCB;
import modelo.disco.DistribucionMetadatos;
import servicios.archivos.ServicioRutas;
import servicios.archivos.ServicioDirectorios;
import servicios.archivos.ServicioEntradas;
import servicios.archivos.ServicioContenidoArchivos;
import servicios.seguridad.SesionSistemaArchivos;
import servicios.seguridad.ServicioUsuariosGrupos;
import servicios.seguridad.ServicioPermisos;
import servicios.seguridad.ServicioAtributosFCB;
import java.util.ArrayList;

/**
 * Interfaz de linea de comandos del sistema de archivos virtual.
 * Interpreta comandos y delega la logica a sus servicios.
 */
public final class ConsolaSistemaArchivos implements AutoCloseable {

    private final Scanner entrada;
    private final LectorConfiguracionDisco lectorConfiguracion;
    private MontadorDisco montaje;
    private ServicioRutas servicioRutas;
    private ServicioDirectorios servicioDirectorios;
    private ServicioEntradas servicioEntradas;
    private ServicioContenidoArchivos servicioContenido;
    private SesionSistemaArchivos sesion;
    private ServicioUsuariosGrupos servicioUsuariosGrupos;
    private ServicioPermisos servicioPermisos;
    private ServicioAtributosFCB servicioAtributos;
    private TablaArchivosAbiertos tablaAbiertos;

    /** Identifica a esta terminal dentro de la tabla de archivos abiertos. */
    private final int idSesion;

    /** Evita repetir el aviso de contrasena visible en cada solicitud. */
    private boolean avisoContrasenaVisibleMostrado;

    /** Lineas por pagina del comando less. */
    private static final int LINEAS_POR_PAGINA = 20;

    public ConsolaSistemaArchivos() {
        this.entrada = new Scanner(System.in);
        this.lectorConfiguracion = new LectorConfiguracionDisco(entrada);
        this.idSesion = ThreadLocalRandom.current().nextInt(1, Integer.MAX_VALUE);
    }

    /**
     * Inicia el interprete. Si se indica una ruta, intenta montar ese disco.
     */
    public void iniciar(Path rutaInicial) {
        System.out.println("======================================");
        System.out.println("       SISTEMA DE ARCHIVOS VIRTUAL    ");
        System.out.println("======================================");
        System.out.println("Escriba 'help' para ver los comandos.");

        if (rutaInicial != null) {
            montar(rutaInicial);
        }

        while (true) {
            System.out.print(construirPrompt());
            System.out.flush();

            if (!entrada.hasNextLine()) {
                System.out.println();
                return;
            }

            String linea = entrada.nextLine().trim();
            if (linea.isEmpty()) {
                continue;
            }

            int separador = linea.indexOf(' ');
            String comando = (separador < 0 ? linea : linea.substring(0, separador))
                    .toLowerCase(Locale.ROOT);
            String argumento = separador < 0 ? "" : linea.substring(separador + 1).trim();

            try {
                switch (comando) {
                    case "help":
                    case "ayuda":
                        mostrarAyuda();
                        break;
                    case "format":
                        if (!argumento.isEmpty()) {
                            System.out.println("Uso: format (los parametros se solicitan uno por uno).");
                        } else {
                            formatearInteractivo();
                        }
                        break;
                    case "mount":
                    case "abrir":
                        if (argumento.isEmpty()) {
                            System.out.println("Uso: mount nombre.fs");
                        } else {
                            montar(Path.of(argumento));
                        }
                        break;
                    case "infofs":
                    case "info":
                        mostrarInformacion();
                        break;
                    case "whoami":
                        mostrarUsuarioActual(argumento);
                        break;
                    case "groupadd":
                        ejecutarConCandado(() -> { crearGrupo(argumento); return null; });
                        break;
                    case "useradd":
                        crearUsuario(argumento);
                        break;
                    case "su":
                        cambiarUsuario(argumento);
                        break;
                    case "passwd":
                        cambiarContrasena(argumento);
                        break;
                    case "chmod":
                        ejecutarConCandado(() -> { cambiarPermisos(argumento); return null; });
                        break;
                    case "chown":
                        ejecutarConCandado(() -> { cambiarPropietario(argumento); return null; });
                        break;
                    case "chgrp":
                        ejecutarConCandado(() -> { cambiarGrupo(argumento); return null; });
                        break;
                    case "pwd":
                        if (!argumento.isEmpty()) {
                            System.out.println("Uso: pwd");
                        } else {
                            mostrarDirectorioActual();
                        }
                        break;
                    case "cd":
                        cambiarDirectorio(argumento);
                        break;
                    case "ls":
                        listarConOpciones(argumento);
                        break;
                    case "whereis":
                        buscarArchivo(argumento);
                        break;
                    case "mkdir":
                        ejecutarConCandado(() -> { crearDirectorio(argumento); return null; });
                        break;
                    case "touch":
                        ejecutarConCandado(() -> { crearArchivo(argumento); return null; });
                        break;
                    case "ln":
                        ejecutarConCandado(() -> { crearEnlace(argumento); return null; });
                        break;
                    case "rm":
                        ejecutarConCandado(() -> { eliminarEntrada(argumento); return null; });
                        break;
                    case "mv":
                        ejecutarConCandado(() -> { moverEntrada(argumento); return null; });
                        break;
                    case "cat":
                        mostrarContenido(argumento);
                        break;
                    case "less":
                        mostrarPaginado(argumento);
                        break;
                    case "viewfilesopen":
                    case "viewfileopen":
                        mostrarArchivosAbiertos(argumento);
                        break;
                    case "viewfcb":
                        mostrarFCB(argumento);
                        break;
                    case "write":
                        ejecutarConCandado(() -> { escribirContenido(argumento); return null; });
                        break;
                    case "note":
                        editarConNote(argumento);
                        break;
                    case "clear":
                    case "cls":
                        limpiarPantalla();
                        break;
                    case "exit":
                    case "salir":
                        System.out.println("Sistema cerrado.");
                        return;
                    default:
                        System.out.println("Comando desconocido: " + comando
                                + ". Escriba 'help'.");
                }
            } catch (IOException | IllegalArgumentException | IllegalStateException e) {
                System.out.println("ERROR: " + e.getMessage());
            }
        }
    }


    /**
     * Construye el prompt con el usuario y la ruta reales de la sesion.
     * Ejemplos: root@fsprueba:/user/root#  o  keyner@fsprueba:/user/keyner$
     */
    private String construirPrompt() {
        if (montaje == null || sesion == null || servicioRutas == null) {
            return "sin-disco> ";
        }

        String nombreFS = montaje.getDisco().getSuperbloque().getNombreFileSystem();
        String nombreUsuario = sesion.getUsuarioActual().getNombreUsuario();
        String simbolo = sesion.getUsuarioActual().esAdministrador() ? "#" : "$";

        try {
            String rutaActual = servicioRutas.obtenerRutaAbsoluta(
                    sesion.getDirectorioActual());
            return nombreUsuario + "@" + nombreFS + ":" + rutaActual + simbolo + " ";
        } catch (IOException e) {
            // Un error al consultar la ruta no debe bloquear la terminal.
            return nombreUsuario + "@" + nombreFS + ":<?>" + simbolo + " ";
        }
    }

    private void mostrarAyuda() {
        System.out.println("Comandos disponibles:");
        System.out.println(" Disco");
        System.out.println("  format                 Crear un disco virtual nuevo (interactivo)");
        System.out.println("  mount archivo.fs       Montar un disco existente");
        System.out.println("  infoFS                 Tamano, espacio utilizado/disponible y estructuras");
        System.out.println("  viewFilesOpen          Ver la tabla de archivos abiertos");
        System.out.println("  viewFCB [-x] ruta      Ver el FCB, si esta abierto y sus bloques");
        System.out.println("                         (-x: volcado hexadecimal con offsets del .fs)");
        System.out.println(" Usuarios y grupos");
        System.out.println("  useradd usuario [grupo] Crear usuario (pide nombre completo y contrasena)");
        System.out.println("  groupadd nombre        Crear un grupo (solo root)");
        System.out.println("  passwd [usuario]       Cambiar contrasena propia o de otro (root)");
        System.out.println("  su [usuario]           Cambiar de usuario (sin usuario: root)");
        System.out.println("  whoami                 Mostrar usuario y nombre completo");
        System.out.println(" Directorios");
        System.out.println("  pwd                    Mostrar directorio actual");
        System.out.println("  cd ruta                Cambiar de directorio (/, .., absolutas o relativas)");
        System.out.println("  ls [-R] [ruta]         Listar contenido (-R recursivo)");
        System.out.println("  mkdir ruta [ruta2 ...] Crear uno o varios directorios");
        System.out.println("  whereis nombre         Buscar archivos y directorios por nombre");
        System.out.println(" Archivos");
        System.out.println("  touch ruta             Crear un archivo vacio");
        System.out.println("  ln destino enlace      Crear enlace simbolico a un archivo");
        System.out.println("  cat ruta               Mostrar el contenido (abre y cierra el archivo)");
        System.out.println("  less ruta              Ver por paginas (q para salir y cerrar)");
        System.out.println("  write ruta texto       Reemplazar contenido directamente");
        System.out.println("  note ruta              Editor de texto (Ctrl+X; consola :wq / :q)");
        System.out.println("  mv origen destino      Mover o renombrar");
        System.out.println("  rm [-R] ruta           Borrar archivo o directorio (-R recursivo)");
        System.out.println("                         Comodines: rm *, rm *.txt, rm docs/nota?.md");
        System.out.println(" Permisos");
        System.out.println("  chmod modo ruta        Permisos: 75 (dueno, grupo) o 640 (con otros)");
        System.out.println("  chown [-R] usuario ruta Cambiar propietario (solo root)");
        System.out.println("  chgrp [-R] grupo ruta  Cambiar grupo (root o propietario)");
        System.out.println(" Terminal");
        System.out.println("  clear                  Limpiar la pantalla");
        System.out.println("  help                   Mostrar esta ayuda");
        System.out.println("  exit                   Salir y cerrar el disco");
    }

    private void formatearInteractivo() throws IOException {
        ConfiguracionDisco configuracion = lectorConfiguracion.solicitarConfiguracion();
        Path ruta = Path.of(configuracion.getNombreDisco());
        if (Files.exists(ruta)) {
            throw new IOException("El archivo ya existe. No se sobrescribira: " + ruta);
        }

        char[] clave = solicitarContrasena("Contrasena inicial de root: ");
        char[] confirmacion = null;
        try {
            confirmacion = solicitarContrasena("Repita la contrasena: ");
            if (clave.length == 0 || !Arrays.equals(clave, confirmacion)) {
                throw new IllegalArgumentException(
                        "Las contrasenas no coinciden o estan vacias.");
            }

            Path creado = FormateadorDisco.formatear(configuracion, clave);
            System.out.println("Disco formateado correctamente: "
                    + creado.toAbsolutePath());
            montar(creado);
        } finally {
            Arrays.fill(clave, '\0');
            if (confirmacion != null) {
                Arrays.fill(confirmacion, '\0');
            }
        }
    }

    private void montar(Path ruta) {
        MontadorDisco nuevo = null;
        try {
            nuevo = MontadorDisco.montar(ruta);
            ServicioRutas nuevasRutas = new ServicioRutas(nuevo.getGestorFCB());
            ServicioDirectorios nuevosDirectorios =
                    new ServicioDirectorios(nuevo.getGestorFCB());
            ServicioContenidoArchivos nuevoContenido = new ServicioContenidoArchivos(
                    nuevo.getDisco(), nuevo.getGestorFCB(), nuevo.getGestorEspacioLibre());
            ServicioEntradas nuevasEntradas = new ServicioEntradas(
                    nuevo.getGestorFCB(), nuevasRutas, nuevosDirectorios, nuevoContenido);
            ServicioUsuariosGrupos nuevosUsuarios = new ServicioUsuariosGrupos(
                    nuevo.getDisco(), nuevo.getGestorMetadatos(),
                    nuevo.getGestorFCB(), nuevosDirectorios);

            ServicioPermisos nuevosPermisos = new ServicioPermisos(
                    nuevo.getGestorFCB(), nuevosDirectorios);
            ServicioAtributosFCB nuevosAtributos = new ServicioAtributosFCB(
                    nuevo.getDisco(), nuevo.getGestorFCB(), nuevosUsuarios);

            // rm consulta la tabla de archivos abiertos antes de borrar.
            TablaArchivosAbiertos nuevaTabla = nuevo.getTablaArchivosAbiertos();
            nuevasEntradas.setVerificadorEnUso(idFCB -> {
                try {
                    return nuevaTabla.estaAbierto(idFCB);
                } catch (IOException e) {
                    throw new IllegalStateException(
                            "No se pudo consultar la tabla de archivos abiertos: "
                            + e.getMessage(), e);
                }
            });

            // Comprobar la raiz antes de sustituir el montaje anterior.
            FCB raiz = nuevasRutas.resolver("/", FCB.ID_RAIZ);
            if (!raiz.esDirectorio()) {
                throw new IOException("La raiz del volumen no es un directorio.");
            }

            // Autenticacion inicial: nunca iniciar automaticamente como root.
            // Se autentica antes de modificar el montaje anterior.
            char[] claveMontaje = solicitarContrasena("Contrasena de root para montar: ");
            modelo.seguridad.Usuario rootAutenticado;
            try {
                rootAutenticado = nuevosUsuarios.autenticar("root", claveMontaje);
            } finally {
                Arrays.fill(claveMontaje, '\0');
            }

            // Cerrar lo que esta terminal tuviera abierto en el disco anterior.
            cerrarArchivosDeSesion();

            MontadorDisco anterior = montaje;
            montaje = nuevo;
            tablaAbiertos = nuevaTabla;
            servicioRutas = nuevasRutas;
            servicioDirectorios = nuevosDirectorios;
            servicioEntradas = nuevasEntradas;
            servicioContenido = nuevoContenido;
            servicioUsuariosGrupos = nuevosUsuarios;
            servicioPermisos = nuevosPermisos;
            servicioAtributos = nuevosAtributos;
            sesion = new SesionSistemaArchivos(rootAutenticado);
            nuevo = null; // La consola pasa a ser propietaria del montaje.

            if (anterior != null) {
                try {
                    anterior.close();
                } catch (IOException ex) {
                    System.out.println("Aviso: error cerrando el disco anterior: "
                            + ex.getMessage());
                }
            }

            System.out.println("Disco montado: " + ruta.toAbsolutePath());
            System.out.println("File System: "
                    + montaje.getDisco().getSuperbloque().getNombreFileSystem());
            System.out.println("Sesion autenticada: "
                    + sesion.getUsuarioActual().getNombreUsuario());

            // Entradas de terminales que terminaron sin cerrar sus archivos.
            // Registrar el montaje (fecha y contador) en el encabezado de metadatos.
            try {
                montaje.getGestorMetadatos().registrarMontaje(
                        montaje.getDirectorioRaiz().getFechaCreacion());
            } catch (IOException | RuntimeException e) {
                System.out.println("Aviso: no se pudo registrar el montaje: "
                        + e.getMessage());
            }

            try {
                int huerfanas = tablaAbiertos.limpiarHuerfanas();
                if (huerfanas > 0) {
                    System.out.println("Tabla de archivos abiertos: se liberaron "
                            + huerfanas + " entradas de terminales cerradas.");
                }
            } catch (IOException e) {
                System.out.println("Aviso: no se pudo revisar la tabla de archivos abiertos: "
                        + e.getMessage());
            }
        } catch (IOException | RuntimeException ex) {
            System.out.println("No se pudo montar el disco: " + ex.getMessage());
        } finally {
            if (nuevo != null) {
                try {
                    nuevo.close();
                } catch (IOException e) {
                    System.out.println("Aviso: error cerrando montaje fallido: "
                            + e.getMessage());
                }
            }
        }
    }

    /** Muestra el usuario asociado a esta sesion de consola. */
    private void mostrarUsuarioActual(String argumento) {
        exigirDiscoMontado();
        if (!argumento.isEmpty()) {
            System.out.println("Uso: whoami");
            return;
        }
        var usuario = sesion.getUsuarioActual();
        System.out.println("username: " + usuario.getNombreUsuario());
        System.out.println("Full name: " + usuario.getNombreCompleto());
    }

    /** Crea un grupo y lo escribe en la tabla binaria del disco. */
    private void crearGrupo(String argumento) throws IOException {
        exigirDiscoMontado();
        String[] partes = argumento.trim().split("\\s+");
        if (argumento.isBlank() || partes.length != 1) {
            System.out.println("Uso: groupadd nombre");
            return;
        }
        var grupo = servicioUsuariosGrupos.crearGrupo(
                partes[0], sesion.getUsuarioActual());
        System.out.println("Grupo creado: " + grupo.getNombre()
                + " (GID=" + grupo.getId() + ")");
    }

    /**
     * useradd usuario [grupo]
     * Pide nombre completo, contrasena y confirmacion. Si no se indica grupo,
     * se usa (y si hace falta se crea) un grupo con el mismo nombre del usuario.
     */
    private void crearUsuario(String argumento) throws IOException {
        exigirDiscoMontado();
        String[] partes = argumento.trim().split("\\s+");
        if (argumento.isBlank() || partes.length > 2) {
            System.out.println("Uso: useradd usuario [grupo]");
            return;
        }
        if (!sesion.getUsuarioActual().esAdministrador()) {
            throw new IOException("Solo root puede crear usuarios.");
        }
        String nombre = partes[0];
        boolean grupoIndicado = partes.length == 2;
        String nombreGrupo = grupoIndicado ? partes[1] : nombre;
        boolean crearGrupoPropio = !grupoIndicado
                && servicioUsuariosGrupos.buscarGrupo(nombreGrupo) == null;

        // Verificar permisos, nombre, duplicados, grupo y HOME ANTES de pedir datos.
        // Si el grupo propio aun no existe, se valida el resto con el grupo root.
        servicioUsuariosGrupos.validarNuevoUsuario(nombre,
                crearGrupoPropio ? "root" : nombreGrupo, sesion.getUsuarioActual());

        String nombreCompleto = ServicioUsuariosGrupos.validarNombreCompleto(
                solicitarTexto("Nombre completo: "));

        char[] clave = solicitarContrasena("Contrasena: ");
        char[] repetir = null;
        try {
            repetir = solicitarContrasena("Confirme la contrasena: ");
            if (clave.length == 0 || !Arrays.equals(clave, repetir)) {
                throw new IllegalArgumentException(
                        "Las contrasenas no coinciden o estan vacias.");
            }
            if (crearGrupoPropio) {
                var grupo = ejecutarConCandado(() -> servicioUsuariosGrupos.crearGrupo(
                        nombreGrupo, sesion.getUsuarioActual()));
                System.out.println("Grupo creado: " + grupo.getNombre()
                        + " (GID=" + grupo.getId() + ")");
            }
            var usuario = ejecutarConCandado(() -> servicioUsuariosGrupos.crearUsuario(
                    nombre, nombreGrupo, nombreCompleto, clave, sesion.getUsuarioActual()));
            System.out.println("Usuario creado: " + usuario.getNombreUsuario()
                    + " - " + usuario.getNombreCompleto()
                    + " (UID=" + usuario.getId() + ", grupo=" + nombreGrupo
                    + ", HOME=" + usuario.getDirectorioHome() + ")");
        } finally {
            Arrays.fill(clave, '\0');
            if (repetir != null) Arrays.fill(repetir, '\0');
        }
    }

    /**
     * su [usuario]: autentica y cambia la sesion al HOME del usuario.
     * Sin argumento se cambia a root, como en Linux.
     */
    private void cambiarUsuario(String argumento) throws IOException {
        exigirDiscoMontado();
        String nombre = argumento.trim().isEmpty() ? "root" : argumento.trim();
        if (nombre.contains(" ")) {
            System.out.println("Uso: su [usuario]");
            return;
        }
        char[] clave = solicitarContrasena("Contrasena: ");
        try {
            var usuario = servicioUsuariosGrupos.autenticar(nombre, clave);
            FCB home = servicioRutas.resolver(usuario.getDirectorioHome(), FCB.ID_RAIZ);
            if (!home.esDirectorio()) {
                throw new IOException("El HOME del usuario no es un directorio.");
            }
            sesion.cambiarUsuario(usuario, home.getId());
            System.out.println("Usuario activo: " + usuario.getNombreUsuario());
        } finally {
            Arrays.fill(clave, '\0');
        }
    }

    /** Cambia la contrasena conservando UID, grupo y HOME. */
    private void cambiarContrasena(String argumento) throws IOException {
        exigirDiscoMontado();
        String nombre = argumento.isBlank()
                ? sesion.getUsuarioActual().getNombreUsuario()
                : argumento.trim();
        if (nombre.contains(" ")) {
            System.out.println("Uso: passwd [usuario]");
            return;
        }
        var destino = servicioUsuariosGrupos.validarCambioContrasena(
                nombre, sesion.getUsuarioActual());
        boolean restablecerOtro = sesion.getUsuarioActual().esAdministrador()
                && destino.getId() != sesion.getUsuarioActual().getId();
        char[] anterior = null;
        char[] nueva = null;
        char[] confirmar = null;
        try {
            if (!restablecerOtro) {
                anterior = solicitarContrasena("Contrasena actual: ");
                // Verificar antes de pedir dos contrasenas nuevas.
                servicioUsuariosGrupos.autenticar(nombre, anterior);
            }
            nueva = solicitarContrasena("Nueva contrasena: ");
            confirmar = solicitarContrasena("Repita la nueva contrasena: ");
            if (nueva.length == 0 || !Arrays.equals(nueva, confirmar)) {
                throw new IOException("Las contrasenas no coinciden o estan vacias.");
            }
            final char[] claveAnterior = anterior;
            final char[] claveNueva = nueva;
            var actualizado = ejecutarConCandado(() -> servicioUsuariosGrupos.cambiarContrasena(
                    nombre, sesion.getUsuarioActual(), claveAnterior, claveNueva));
            if (sesion.getUsuarioActual().getId() == actualizado.getId()) {
                sesion.cambiarUsuario(actualizado, sesion.getDirectorioActual());
            }
            System.out.println("Contrasena actualizada correctamente.");
        } finally {
            if (anterior != null) Arrays.fill(anterior, '\0');
            if (nueva != null) Arrays.fill(nueva, '\0');
            if (confirmar != null) Arrays.fill(confirmar, '\0');
        }
    }

    /** Muestra la ruta absoluta del directorio actual. */
    private void mostrarDirectorioActual() throws IOException {
        exigirDiscoMontado();
        System.out.println(servicioRutas.obtenerRutaAbsoluta(sesion.getDirectorioActual()));
    }

    /** Cambia el directorio solamente si la ruta existe y es un directorio. */
    private void cambiarDirectorio(String ruta) throws IOException {
        exigirDiscoMontado();
        if (ruta.isEmpty()) {
            System.out.println("Uso: cd ruta");
            return;
        }

        FCB destino = servicioRutas.resolver(ruta, sesion.getDirectorioActual());
        if (!destino.esDirectorio()) {
            throw new IOException("No es un directorio: " + ruta);
        }

        servicioPermisos.exigirRecorrido(destino, sesion.getUsuarioActual());
        servicioPermisos.exigir(destino, sesion.getUsuarioActual(),
                ServicioPermisos.EJECUTAR);
        // El directorio actual solo cambia despues de validar el destino.
        sesion.cambiarDirectorio(destino.getId());
    }

    /** Reconoce ls y ls -R sin confundir las opciones con las rutas. */
    private void listarConOpciones(String argumento) throws IOException {
        if (argumento.equals("-R") || argumento.startsWith("-R ")) {
            String ruta = argumento.length() == 2 ? "" : argumento.substring(2).trim();
            if (ruta.startsWith("-")) {
                System.out.println("Uso: ls -R [ruta]");
                return;
            }
            exigirDiscoMontado();
            FCB inicio = servicioRutas.resolver(
                    ruta.isEmpty() ? "." : ruta, sesion.getDirectorioActual());
            if (!inicio.esDirectorio()) {
                throw new IOException("No es un directorio: " + ruta);
            }
            servicioPermisos.exigirListadoRecursivo(inicio, sesion.getUsuarioActual());
            List<String> lineas = new ArrayList<>();
            servicioEntradas.listarRecursivo(inicio,
                    servicioRutas.obtenerRutaAbsoluta(inicio.getId()), lineas);
            for (String linea : lineas) {
                System.out.println(linea);
            }
        } else {
            listarDirectorio(argumento);
        }
    }

    /** Lista solo los hijos directos de un directorio existente. */
    private void listarDirectorio(String ruta) throws IOException {
        exigirDiscoMontado();
        FCB destino = ruta.isEmpty()
                ? servicioRutas.resolver(".", sesion.getDirectorioActual())
                : servicioRutas.resolver(ruta, sesion.getDirectorioActual());

        if (!destino.esDirectorio()) {
            throw new IOException("No es un directorio: " + destino.getNombre());
        }

        servicioPermisos.exigirListado(destino, sesion.getUsuarioActual());
        List<FCB> hijos = servicioDirectorios.listarHijos(destino.getId());
        for (FCB hijo : hijos) {
            System.out.println(hijo.getNombre() + (hijo.esDirectorio() ? "/"
                    : hijo.esEnlace() ? " -> " + obtenerDestinoEnlace(hijo) : ""));
        }
    }

    /**
     * Busca archivos y directorios por nombre en toda la tabla de FCB.
     * El listado es global: no filtra por permisos del usuario actual.
     * Admite comodines como *.txt y nota?.md.
     */
    private void buscarArchivo(String argumento) throws IOException {
        exigirDiscoMontado();

        String patron = argumento.trim();
        if (patron.isEmpty() || patron.contains(" ")) {
            System.out.println("Uso: whereis nombre");
            return;
        }

        long cantidadFCB = montaje.getGestorFCB().getDistribucion().getCantidadFCB();
        int encontrados = 0;

        for (long i = 0; i < cantidadFCB; i++) {
            FCB fcb = montaje.getGestorFCB().leerFCB(i);
            if (fcb == null) {
                continue;
            }
            if (ServicioEntradas.coincide(fcb.getNombre(), patron)) {
                System.out.println(servicioRutas.obtenerRutaAbsoluta(fcb.getId()));
                encontrados++;
            }
        }

        if (encontrados == 0) {
            System.out.println("No se encontro: " + patron);
        }
    }

    /**
     * mkdir ruta1 [ruta2 ...]: crea uno o varios directorios.
     * Un error en un nombre se informa y no detiene a los demas.
     */
    private void crearDirectorio(String argumento) throws IOException {
        exigirDiscoMontado();
        if (argumento.isBlank()) {
            System.out.println("Uso: mkdir ruta [ruta2 ruta3 ...]");
            return;
        }

        String[] rutas = argumento.trim().split("\\s+");
        if (rutas.length == 1) {
            crearUnDirectorio(rutas[0]);
            return;
        }

        int creados = 0;
        for (String ruta : rutas) {
            try {
                crearUnDirectorio(ruta);
                creados++;
            } catch (IOException | IllegalArgumentException | IllegalStateException e) {
                System.out.println("ERROR (" + ruta + "): " + e.getMessage());
            }
        }
        System.out.println("Directorios creados: " + creados + " de " + rutas.length);
    }

    /** Crea un directorio persistente a partir de una ruta absoluta o relativa. */
    private void crearUnDirectorio(String ruta) throws IOException {
        // Se admite una barra final, por ejemplo mkdir documentos/.
        String normalizada = ruta.trim();
        while (normalizada.endsWith("/") && normalizada.length() > 1) {
            normalizada = normalizada.substring(0, normalizada.length() - 1);
        }
        if (normalizada.equals("/")) {
            throw new IllegalArgumentException("No se puede crear el directorio raiz.");
        }

        int separador = normalizada.lastIndexOf('/');
        String nombre = normalizada.substring(separador + 1);
        String rutaPadre;
        if (separador < 0) {
            rutaPadre = ".";
        } else if (separador == 0) {
            rutaPadre = "/";
        } else {
            rutaPadre = normalizada.substring(0, separador);
        }

        FCB padre = servicioRutas.resolver(rutaPadre, sesion.getDirectorioActual());
        if (!padre.esDirectorio()) {
            throw new IOException("El padre no es un directorio: " + rutaPadre);
        }

        // Aplicar identidad de sesion y permisos al nuevo directorio.
        servicioPermisos.exigirModificarDirectorio(padre, sesion.getUsuarioActual());
        int propietario = sesion.getUsuarioActual().getId();
        int grupo = sesion.getUsuarioActual().getIdGrupoPrincipal();
        FCB creado = servicioDirectorios.crearDirectorio(
                padre.getId(), nombre, propietario, grupo, 0755);

        System.out.println("Directorio creado: "
                + servicioRutas.obtenerRutaAbsoluta(creado.getId()));
    }

    /** Crea un archivo vacio persistente. */
    private void crearArchivo(String ruta) throws IOException {
        exigirDiscoMontado();
        if (ruta.isBlank()) {
            System.out.println("Uso: touch ruta");
            return;
        }
        FCB padre = resolverPadreDeRuta(ruta);
        servicioPermisos.exigirModificarDirectorio(padre, sesion.getUsuarioActual());
        FCB creado = servicioEntradas.crearArchivo(ruta, sesion.getDirectorioActual(),
                sesion.getUsuarioActual().getId(), sesion.getUsuarioActual().getIdGrupoPrincipal());
        System.out.println("Archivo creado: "
                + servicioRutas.obtenerRutaAbsoluta(creado.getId()));
    }

    /** Crea un enlace simbolico cuya informacion es la ruta absoluta del destino. */
    private void crearEnlace(String argumento) throws IOException {
        exigirDiscoMontado();
        String[] partes = argumento.trim().split("\\s+");
        if (argumento.isBlank() || partes.length != 2) {
            System.out.println("Uso: ln destino nombreEnlace");
            return;
        }

        FCB destino = servicioRutas.resolver(partes[0], sesion.getDirectorioActual());
        // Se admiten enlaces a archivos y a otros enlaces que terminen en un archivo.
        servicioPermisos.exigirRecorrido(destino, sesion.getUsuarioActual());
        destino = seguirEnlace(destino);
        if (!destino.esArchivo()) {
            throw new IOException("El destino no es un archivo: " + partes[0]);
        }
        servicioPermisos.exigirRecorrido(destino, sesion.getUsuarioActual());
        servicioPermisos.exigir(destino, sesion.getUsuarioActual(), ServicioPermisos.LEER);

        FCB padre = resolverPadreDeRuta(partes[1]);
        servicioPermisos.exigirModificarDirectorio(padre, sesion.getUsuarioActual());
        String rutaAbsoluta = servicioRutas.obtenerRutaAbsoluta(destino.getId());

        FCB enlace = servicioEntradas.crearEnlace(partes[1], sesion.getDirectorioActual(),
                sesion.getUsuarioActual().getId(),
                sesion.getUsuarioActual().getIdGrupoPrincipal());
        try {
            servicioContenido.escribir(enlace.getId(),
                    rutaAbsoluta.getBytes(StandardCharsets.UTF_8));
        } catch (IOException | RuntimeException error) {
            // No dejar un enlace vacio si falla la escritura de su destino.
            try {
                servicioEntradas.eliminar(partes[1], sesion.getDirectorioActual(),
                        false, sesion.getDirectorioActual());
            } catch (IOException | RuntimeException limpieza) {
                error.addSuppressed(limpieza);
            }
            throw error;
        }
        System.out.println("Enlace creado: "
                + servicioRutas.obtenerRutaAbsoluta(enlace.getId())
                + " -> " + rutaAbsoluta);
    }

    /** Ruta guardada en el contenido del FCB del enlace. */
    private String obtenerDestinoEnlace(FCB enlace) throws IOException {
        return new String(servicioContenido.leer(enlace.getId()),
                StandardCharsets.UTF_8);
    }

    /** Sigue enlaces simbolicos; detecta enlaces rotos y ciclos. */
    private FCB seguirEnlace(FCB entrada) throws IOException {
        Set<Integer> visitados = new HashSet<>();
        FCB actual = entrada;
        while (actual.esEnlace()) {
            if (!visitados.add(actual.getId())) {
                throw new IOException("Ciclo de enlaces simbolicos.");
            }
            servicioPermisos.exigirRecorrido(actual, sesion.getUsuarioActual());
            String destino = obtenerDestinoEnlace(actual);
            if (!destino.startsWith("/")) {
                throw new IOException("Enlace roto: " + actual.getNombre());
            }
            try {
                actual = servicioRutas.resolver(destino, FCB.ID_RAIZ);
            } catch (IOException ex) {
                if (ex.getMessage() != null
                        && ex.getMessage().startsWith("No existe la ruta:")) {
                    throw new IOException("Enlace roto: " + actual.getNombre(), ex);
                }
                throw ex;
            }
        }
        return actual;
    }

    /** Borra una entrada; rm -R tambien borra arboles de archivos con datos. */
    private void eliminarEntrada(String argumento) throws IOException {
        exigirDiscoMontado();
        boolean recursivo = argumento.equals("-R") || argumento.startsWith("-R ");
        String ruta = recursivo ? argumento.substring(2).trim() : argumento;
        if (ruta.isBlank() || ruta.startsWith("-")) {
            System.out.println("Uso: rm [-R] ruta   (admite comodines: rm *, rm *.txt, rm docs/a?.md)");
            return;
        }
        if (ServicioEntradas.tieneComodin(ruta)) {
            eliminarConComodin(ruta, recursivo);
            return;
        }
        FCB objetivo = servicioRutas.resolver(ruta, sesion.getDirectorioActual());
        servicioPermisos.exigirBorradoRecursivo(objetivo, sesion.getUsuarioActual());
        int total = servicioEntradas.eliminar(
                ruta, sesion.getDirectorioActual(), recursivo, sesion.getDirectorioActual());
        System.out.println("Entradas eliminadas: " + total);
    }

    /**
     * rm con comodines en el ultimo nombre (*, *.ext, ?). Cada coincidencia
     * pasa por las mismas validaciones que un rm normal (permisos, archivos
     * abiertos, directorio actual). Sin -R los directorios se omiten, como
     * en UNIX. Un error en una entrada no detiene las demas.
     */
    private void eliminarConComodin(String patron, boolean recursivo) throws IOException {
        List<String> coincidencias = servicioEntradas.expandirComodin(
                patron, sesion.getDirectorioActual());
        if (coincidencias.isEmpty()) {
            System.out.println("No hay coincidencias para: " + patron);
            return;
        }
        int eliminadas = 0;
        int omitidas = 0;
        int errores = 0;
        for (String ruta : coincidencias) {
            try {
                FCB objetivo = servicioRutas.resolver(ruta, sesion.getDirectorioActual());
                if (objetivo.esDirectorio() && !recursivo) {
                    System.out.println("Omitido (es un directorio, use rm -R): " + ruta);
                    omitidas++;
                    continue;
                }
                servicioPermisos.exigirBorradoRecursivo(objetivo, sesion.getUsuarioActual());
                eliminadas += servicioEntradas.eliminar(ruta, sesion.getDirectorioActual(),
                        recursivo, sesion.getDirectorioActual());
                System.out.println("Eliminado: " + ruta);
            } catch (IOException | IllegalArgumentException | IllegalStateException e) {
                System.out.println("ERROR (" + ruta + "): " + e.getMessage());
                errores++;
            }
        }
        System.out.println("Entradas eliminadas: " + eliminadas + " (coincidencias: "
                + coincidencias.size() + ", omitidas: " + omitidas
                + ", con error: " + errores + ")");
    }

    /** Muestra los bytes de un archivo interpretados como texto UTF-8. */
    private void mostrarContenido(String ruta) throws IOException {
        exigirDiscoMontado();
        if (ruta.isBlank()) {
            System.out.println("Uso: cat ruta");
            return;
        }
        FCB fcb = seguirEnlace(servicioRutas.resolver(ruta, sesion.getDirectorioActual()));
        if (!fcb.esArchivo()) {
            throw new IOException("No es un archivo: " + ruta);
        }
        servicioPermisos.exigirRecorrido(fcb, sesion.getUsuarioActual());
        servicioPermisos.exigir(fcb, sesion.getUsuarioActual(), ServicioPermisos.LEER);
        // cat abre el archivo, lo lee y lo cierra (queda registrado en la tabla).
        EntradaArchivoAbierto abierto = abrirArchivo(fcb, EntradaArchivoAbierto.MODO_LECTURA);
        try {
            byte[] datos = servicioContenido.leer(fcb.getId());
            String texto = new String(datos, StandardCharsets.UTF_8);
            System.out.print(texto);
            if (!texto.endsWith("\n")) {
                System.out.println();
            }
        } finally {
            cerrarArchivo(abierto);
        }
    }

    /**
     * less: muestra el archivo por paginas. El archivo permanece
     * abierto en la tabla hasta que el usuario escribe q.
     */
    private void mostrarPaginado(String ruta) throws IOException {
        exigirDiscoMontado();
        if (ruta.isBlank()) {
            System.out.println("Uso: less ruta");
            return;
        }
        FCB fcb = seguirEnlace(servicioRutas.resolver(ruta, sesion.getDirectorioActual()));
        if (!fcb.esArchivo()) {
            throw new IOException("No es un archivo: " + ruta);
        }
        servicioPermisos.exigirRecorrido(fcb, sesion.getUsuarioActual());
        servicioPermisos.exigir(fcb, sesion.getUsuarioActual(), ServicioPermisos.LEER);

        EntradaArchivoAbierto abierto = abrirArchivo(fcb, EntradaArchivoAbierto.MODO_LECTURA);
        try {
            String texto = new String(servicioContenido.leer(fcb.getId()),
                    StandardCharsets.UTF_8);
            String[] lineas = texto.split("\r?\n", -1);
            int total = lineas.length;
            if (total > 0 && lineas[total - 1].isEmpty()) {
                total--; // Salto de linea final.
            }

            System.out.println("--- " + fcb.getNombre() + " (fd=" + abierto.getDescriptor()
                    + ", " + total + " lineas) ---");
            int posicion = 0;
            while (true) {
                int fin = Math.min(posicion + LINEAS_POR_PAGINA, total);
                for (int i = posicion; i < fin; i++) {
                    System.out.println(lineas[i]);
                }
                posicion = fin;

                System.out.print(posicion >= total
                        ? "(FIN) q para salir: "
                        : "-- Mas -- Enter: siguiente pagina, q: salir: ");
                System.out.flush();
                if (!entrada.hasNextLine()) {
                    System.out.println();
                    break;
                }
                if (entrada.nextLine().trim().equalsIgnoreCase("q")) {
                    break;
                }
            }
        } finally {
            cerrarArchivo(abierto);
        }
    }

    /** viewFilesOpen: total y detalle de la tabla de archivos abiertos. */
    private void mostrarArchivosAbiertos(String argumento) throws IOException {
        exigirDiscoMontado();
        if (!argumento.isEmpty()) {
            System.out.println("Uso: viewFilesOpen");
            return;
        }
        List<EntradaArchivoAbierto> abiertos = tablaAbiertos.listar();
        System.out.println("Total de archivos abiertos: " + abiertos.size()
                + " (capacidad de la tabla: " + tablaAbiertos.getCapacidad() + ")");
        if (abiertos.isEmpty()) {
            return;
        }

        SimpleDateFormat formato = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        System.out.println(String.format("%-4s %-5s %-12s %-22s %-20s %s",
                "FD", "MODO", "USUARIO", "TERMINAL", "ABIERTO DESDE", "ARCHIVO"));
        for (EntradaArchivoAbierto e : abiertos) {
            boolean propia = e.getIdSesion() == idSesion
                    && e.getPidProceso() == tablaAbiertos.getPidProceso();
            String terminal = "pid " + e.getPidProceso() + (propia ? " (esta)" : "");
            System.out.println(String.format("%-4d %-5s %-12s %-22s %-20s %s",
                    e.getDescriptor(),
                    e.esEscritura() ? "W" : "R",
                    nombreDeUsuario(e.getIdUsuario()),
                    terminal,
                    formato.format(new Date(e.getFechaApertura())),
                    rutaDeFCB(e.getIdFCB())));
        }
    }

    /**
     * viewFCB ruta: muestra el bloque de control del archivo o directorio
     * con los atributos de la Tabla 12.1 (Stallings): nombre, tipo,
     * ubicacion, propietario, grupo, permisos, tamano, fechas y enlaces,
     * ademas de la posicion real del registro FCB dentro del .fs.
     */
    private void mostrarFCB(String argumento) throws IOException {
        exigirDiscoMontado();
        String ruta = argumento.trim();
        boolean volcado = ruta.equals("-x") || ruta.startsWith("-x ");
        if (volcado) {
            ruta = ruta.substring(2).trim();
        }
        if (ruta.isEmpty() || ruta.startsWith("-")) {
            System.out.println("Uso: viewFCB [-x] ruta (-x: volcado hexadecimal de los bloques)");
            return;
        }
        FCB fcb = servicioRutas.resolver(ruta, sesion.getDirectorioActual());
        servicioPermisos.exigirRecorrido(fcb, sesion.getUsuarioActual());

        SimpleDateFormat formato = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        long offsetRegistro = montaje.getGestorFCB().getDistribucion()
                .obtenerOffsetFCB(fcb.getId());

        System.out.println("FCB #" + fcb.getId() + "  " + rutaDeFCB(fcb.getId()));
        imprimirAtributo("Nombre", fcb.getNombre());
        imprimirAtributo("Tipo", fcb.esDirectorio() ? "Directorio"
                : fcb.esEnlace() ? "Enlace" : "Archivo");
        if (fcb.esEnlace()) {
            imprimirAtributo("Apunta a", obtenerDestinoEnlace(fcb));
        }
        imprimirAtributo("Ubicacion", fcb.esRaiz() ? "(raiz)"
                : rutaDeFCB(fcb.getIdPadre()) + " (FCB padre #" + fcb.getIdPadre() + ")");
        imprimirAtributo("Propietario", nombreDeUsuario(fcb.getIdPropietario())
                + " (UID " + fcb.getIdPropietario() + ")");
        imprimirAtributo("Grupo", nombreDeGrupo(fcb.getIdGrupo())
                + " (GID " + fcb.getIdGrupo() + ")");
        imprimirAtributo("Permisos", cadenaPermisos(fcb)
                + " (" + fcb.getPermisosOctales() + ")");
        imprimirAtributo("Tamano", fcb.getTamanoBytes() + " bytes");
        imprimirAtributo("Creado", formato.format(new Date(fcb.getFechaCreacion())));
        imprimirAtributo("Modificado", formato.format(new Date(fcb.getFechaModificacion())));
        imprimirAtributo("Ultimo acceso", fcb.getFechaAcceso() > 0
                ? formato.format(new Date(fcb.getFechaAcceso())) : "-");
        imprimirAtributo("Enlaces", String.valueOf(fcb.getCantidadEnlaces()));
        imprimirAtributo("Registro FCB", "byte " + offsetRegistro
                + " (0x" + Long.toHexString(offsetRegistro).toUpperCase(Locale.ROOT)
                + ") del .fs, " + DistribucionMetadatos.TAMANO_REGISTRO_FCB + " bytes");
        mostrarEstadoApertura(fcb);
        if (fcb.esArchivo() || fcb.esEnlace()) {
            List<BloqueAsignado> mapa = mostrarMapaBloques(fcb);
            if (volcado) {
                // Leer el contenido exige permiso de lectura, igual que cat.
                servicioPermisos.exigir(fcb, sesion.getUsuarioActual(),
                        ServicioPermisos.LEER);
                volcarBloques(mapa);
            }
        } else if (volcado) {
            System.out.println("  (-x solo aplica a archivos: un directorio no tiene bloques)");
        }
    }

    /**
     * Volcado hexadecimal de cada bloque (estilo hexdump -C): offset
     * absoluto en el .fs, 16 bytes en hexadecimal y su texto ASCII.
     * Las filas en cero consecutivas se resumen con "*".
     */
    private void volcarBloques(List<BloqueAsignado> mapa) throws IOException {
        for (BloqueAsignado b : mapa) {
            byte[] datos = servicioContenido.leerBloqueCrudo(b.getIndice());
            System.out.println();
            System.out.println("  Bloque " + b.getIndice() + " (" + b.getRol()
                    + ") offset " + b.getOffset() + " - " + descripcionFormato(b));
            boolean resumido = false;
            for (int fila = 0; fila < datos.length; fila += 16) {
                int fin = Math.min(fila + 16, datos.length);
                if (fila > 0 && esFilaEnCero(datos, fila, fin)) {
                    if (!resumido) {
                        System.out.println("    *");
                        resumido = true;
                    }
                    continue;
                }
                resumido = false;
                StringBuilder hex = new StringBuilder();
                StringBuilder ascii = new StringBuilder();
                for (int i = fila; i < fila + 16; i++) {
                    if (i < fin) {
                        int valor = datos[i] & 0xFF;
                        hex.append(String.format("%02X ", valor));
                        ascii.append(valor >= 32 && valor < 127 ? (char) valor : '.');
                    } else {
                        hex.append("   ");
                    }
                    if (i == fila + 7) {
                        hex.append(' ');
                    }
                }
                System.out.println(String.format("    %08X  %s |%s|",
                        b.getOffset() + fila, hex, ascii));
            }
        }
    }

    private static boolean esFilaEnCero(byte[] datos, int desde, int hasta) {
        for (int i = desde; i < hasta; i++) {
            if (datos[i] != 0) {
                return false;
            }
        }
        return true;
    }

    /** Explica como leer los bytes del bloque segun su rol. */
    private static String descripcionFormato(BloqueAsignado b) {
        switch (b.getRol()) {
            case ENLAZADO:
                return "bytes 0-7: siguiente bloque, luego "
                        + b.getBytesArchivo() + " bytes del archivo";
            case INDICE:
                return "bytes 0-7: cantidad, luego un long por bloque de datos";
            default:
                return b.getBytesArchivo() + " bytes del archivo";
        }
    }

    /**
     * Bloques del archivo en orden de lectura, con su offset real en el .fs.
     * Se puede comprobar abriendo el .fs en un editor hexadecimal o con
     * viewFCB -x, que vuelca el contenido de cada bloque.
     */
    private List<BloqueAsignado> mostrarMapaBloques(FCB fcb) throws IOException {
        List<BloqueAsignado> mapa = servicioContenido.obtenerMapaBloques(fcb.getId());
        imprimirAtributo("Asignacion", servicioContenido.getEstrategia()
                + " (bloques de " + servicioContenido.getTamanoBloque() + " bytes)");
        if (mapa.isEmpty()) {
            imprimirAtributo("Bloques", "ninguno (archivo vacio)");
            return mapa;
        }
        imprimirAtributo("Bloques", String.valueOf(mapa.size()));
        System.out.println(String.format("    %-3s %-8s %-10s %-12s %-10s %s",
                "#", "BLOQUE", "ROL", "OFFSET", "HEX", "CONTENIDO"));
        int numero = 0;
        for (BloqueAsignado b : mapa) {
            String contenido;
            switch (b.getRol()) {
                case INDICE:
                    contenido = "lista de " + (mapa.size() - 1) + " bloques de datos";
                    break;
                case ENLAZADO:
                    contenido = b.getBytesArchivo() + " bytes, siguiente -> "
                            + (b.getSiguiente() < 0 ? "fin" : String.valueOf(b.getSiguiente()));
                    break;
                default:
                    contenido = b.getBytesArchivo() + " bytes";
            }
            System.out.println(String.format("    %-3d %-8d %-10s %-12d %-10s %s",
                    numero++, b.getIndice(), b.getRol(), b.getOffset(),
                    "0x" + Long.toHexString(b.getOffset()).toUpperCase(Locale.ROOT),
                    contenido));
        }
        return mapa;
    }

    /**
     * Estado "abierto/cerrado" del FCB segun la tabla de archivos abiertos
     * (uso actual, Tabla 12.1). Lista quien lo tiene abierto y en que modo,
     * incluidas otras terminales sobre el mismo disco.
     */
    private void mostrarEstadoApertura(FCB fcb) throws IOException {
        if (!fcb.esArchivo() && !fcb.esEnlace()) {
            imprimirAtributo("Estado", "- (los directorios no se abren)");
            return;
        }
        List<EntradaArchivoAbierto> aperturas = tablaAbiertos.buscarPorFCB(fcb.getId());
        if (aperturas.isEmpty()) {
            imprimirAtributo("Estado", "CERRADO");
            return;
        }
        imprimirAtributo("Estado", "ABIERTO (" + aperturas.size()
                + (aperturas.size() == 1 ? " apertura)" : " aperturas)"));
        for (EntradaArchivoAbierto e : aperturas) {
            boolean propia = e.getIdSesion() == idSesion
                    && e.getPidProceso() == tablaAbiertos.getPidProceso();
            System.out.println("                   fd=" + e.getDescriptor()
                    + " modo " + (e.esEscritura() ? "W" : "R")
                    + " por " + nombreDeUsuario(e.getIdUsuario())
                    + " (pid " + e.getPidProceso() + (propia ? ", esta terminal" : "") + ")");
        }
    }

    private static void imprimirAtributo(String nombre, String valor) {
        System.out.println(String.format("  %-16s %s", nombre + ":", valor));
    }

    /** Permisos al estilo ls -l: d/- seguido de rwx de dueno, grupo y otros. */
    private static String cadenaPermisos(FCB fcb) {
        StringBuilder texto = new StringBuilder(fcb.esDirectorio() ? "d"
                : fcb.esEnlace() ? "l" : "-");
        String letras = "rwx";
        for (int bit = 8; bit >= 0; bit--) {
            texto.append((fcb.getPermisos() & (1 << bit)) != 0
                    ? letras.charAt((8 - bit) % 3) : '-');
        }
        return texto.toString();
    }

    private String nombreDeGrupo(int gid) {
        try {
            var grupo = montaje.getGestorMetadatos().leerGrupo(gid);
            if (grupo != null) {
                return grupo.getNombre();
            }
        } catch (IOException | RuntimeException e) {
            // Se muestra el GID si no se puede leer el grupo.
        }
        return "gid=" + gid;
    }

    /** Registra la apertura de un archivo en la tabla compartida. */
    private EntradaArchivoAbierto abrirArchivo(FCB fcb, char modo) throws IOException {
        return tablaAbiertos.abrir(fcb.getId(),
                sesion.getUsuarioActual().getId(), modo, idSesion);
    }

    /** Libera el descriptor; un fallo al cerrar no debe ocultar otro error. */
    private void cerrarArchivo(EntradaArchivoAbierto abierto) {
        try {
            tablaAbiertos.cerrar(abierto.getDescriptor(), idSesion);
        } catch (IOException e) {
            System.out.println("Aviso: no se pudo cerrar fd=" + abierto.getDescriptor()
                    + ": " + e.getMessage());
        }
    }

    /** Cierra todo lo que esta terminal tenga abierto en el disco actual. */
    private void cerrarArchivosDeSesion() {
        if (tablaAbiertos == null) {
            return;
        }
        try {
            tablaAbiertos.cerrarSesion(idSesion);
        } catch (IOException e) {
            System.out.println("Aviso: no se pudieron cerrar los archivos abiertos: "
                    + e.getMessage());
        }
    }

    private String nombreDeUsuario(int uid) {
        try {
            var usuario = montaje.getGestorMetadatos().leerUsuario(uid);
            if (usuario != null) {
                return usuario.getNombreUsuario();
            }
        } catch (IOException | RuntimeException e) {
            // Se muestra el UID si no se puede leer el usuario.
        }
        return "uid=" + uid;
    }

    private String rutaDeFCB(int idFCB) {
        try {
            return servicioRutas.obtenerRutaAbsoluta(idFCB);
        } catch (IOException | RuntimeException e) {
            return "<FCB " + idFCB + ">";
        }
    }

    /** Escritura de texto UTF-8 para pruebas; note sera el editor definitivo. */
    private void escribirContenido(String argumento) throws IOException {
        exigirDiscoMontado();
        int separador = argumento.indexOf(' ');
        if (separador <= 0 || separador == argumento.length() - 1) {
            System.out.println("Uso: write ruta texto");
            return;
        }
        String ruta = argumento.substring(0, separador).trim();
        String texto = argumento.substring(separador + 1).trim();
        if (ruta.isEmpty() || texto.isEmpty()) {
            System.out.println("Uso: write ruta texto");
            return;
        }
        // Permitir comillas dobles opcionales en los extremos.
        if (texto.length() >= 2 && texto.startsWith("\"") && texto.endsWith("\"")) {
            texto = texto.substring(1, texto.length() - 1);
        }
        FCB fcb = seguirEnlace(servicioRutas.resolver(ruta, sesion.getDirectorioActual()));
        if (!fcb.esArchivo()) {
            throw new IOException("No es un archivo: " + ruta);
        }
        servicioPermisos.exigirRecorrido(fcb, sesion.getUsuarioActual());
        servicioPermisos.exigir(fcb, sesion.getUsuarioActual(), ServicioPermisos.ESCRIBIR);
        byte[] datos = texto.getBytes(StandardCharsets.UTF_8);
        // Escritura exclusiva: falla si otra terminal tiene el archivo abierto.
        EntradaArchivoAbierto abierto = abrirArchivo(fcb, EntradaArchivoAbierto.MODO_ESCRITURA);
        try {
            servicioContenido.escribir(fcb.getId(), datos);
        } finally {
            cerrarArchivo(abierto);
        }
        System.out.println("Contenido guardado: " + datos.length + " bytes.");
    }

    /**
     * note ruta: abre un archivo en modo escritura exclusivo y lo edita.
     * No retiene el candado global durante la interaccion del usuario.
     */
    private void editarConNote(String ruta) throws IOException {
        exigirDiscoMontado();
        ruta = ruta.trim();
        if (ruta.isEmpty() || ruta.contains(" ")) {
            System.out.println("Uso: note ruta");
            return;
        }
        FCB fcb = seguirEnlace(servicioRutas.resolver(ruta, sesion.getDirectorioActual()));
        if (!fcb.esArchivo()) {
            throw new IOException("No es un archivo: " + ruta);
        }
        servicioPermisos.exigirRecorrido(fcb, sesion.getUsuarioActual());
        servicioPermisos.exigir(fcb, sesion.getUsuarioActual(), ServicioPermisos.LEER);
        servicioPermisos.exigir(fcb, sesion.getUsuarioActual(), ServicioPermisos.ESCRIBIR);

        EntradaArchivoAbierto abierto = abrirArchivo(fcb, EntradaArchivoAbierto.MODO_ESCRITURA);
        try {
            String original = new String(servicioContenido.leer(fcb.getId()),
                    StandardCharsets.UTF_8);
            final int idFCB = fcb.getId();
            EditorNote.editar(ruta, original, entrada, texto -> {
                byte[] datos = texto.getBytes(StandardCharsets.UTF_8);
                ejecutarConCandado(() -> {
                    FCB actual = montaje.getGestorFCB().leerFCB(idFCB);
                    if (actual == null || !actual.esArchivo()) {
                        throw new IOException("El archivo dejo de existir durante la edicion.");
                    }
                    servicioPermisos.exigirRecorrido(actual, sesion.getUsuarioActual());
                    servicioPermisos.exigir(actual, sesion.getUsuarioActual(), ServicioPermisos.LEER);
                    servicioPermisos.exigir(actual, sesion.getUsuarioActual(), ServicioPermisos.ESCRIBIR);
                    servicioContenido.escribir(idFCB, datos);
                    return null;
                });
                System.out.println("note: contenido guardado (" + datos.length + " bytes).");
            });
        } finally {
            cerrarArchivo(abierto);
        }
    }

    /** Renombra o mueve conservando la identidad del FCB. */
    private void moverEntrada(String argumento) throws IOException {
        exigirDiscoMontado();
        String[] partes = argumento.trim().split("\\s+");
        if (partes.length != 2) {
            System.out.println("Uso: mv origen destino (sin espacios en las rutas)");
            return;
        }
        FCB fuente = servicioRutas.resolver(partes[0], sesion.getDirectorioActual());
        FCB padreFuente = montaje.getGestorFCB().leerFCB(fuente.getIdPadre());
        servicioPermisos.exigirModificarDirectorio(padreFuente, sesion.getUsuarioActual());
        FCB destinoExistente = null;
        try {
            destinoExistente = servicioRutas.resolver(partes[1], sesion.getDirectorioActual());
        } catch (IOException e) {
            if (e.getMessage() == null || !e.getMessage().startsWith("No existe la ruta:")) {
                throw e;
            }
        }
        FCB padreDestino = destinoExistente != null && destinoExistente.esDirectorio()
                ? destinoExistente : resolverPadreDeRuta(partes[1]);
        servicioPermisos.exigirModificarDirectorio(padreDestino, sesion.getUsuarioActual());
        FCB movido = servicioEntradas.mover(partes[0], partes[1], sesion.getDirectorioActual());
        System.out.println("Entrada ubicada en: "
                + servicioRutas.obtenerRutaAbsoluta(movido.getId()));
    }

    /** Sintaxis: chmod 75 ruta (dueno y grupo) o chmod 640 ruta (incluye otros). */
    private void cambiarPermisos(String argumento) throws IOException {
        exigirDiscoMontado();
        String[] partes = argumento.trim().split("\\s+", 2);
        if (partes.length != 2 || partes[1].isBlank()) {
            System.out.println("Uso: chmod modo ruta (ejemplo: chmod 75 archivo.txt o chmod 640 archivo.txt)");
            return;
        }
        FCB objetivo = servicioRutas.resolver(partes[1], sesion.getDirectorioActual());
        servicioPermisos.exigirRecorrido(objetivo, sesion.getUsuarioActual());
        FCB actualizado = servicioAtributos.chmod(objetivo.getId(),
                partes[0], sesion.getUsuarioActual());
        System.out.println("Permisos actualizados: " + actualizado.getNombre()
                + " (" + String.format("%03o", actualizado.getPermisos()) + ")");
    }

    /** Sintaxis: chown [-R] usuario ruta. Solo root. */
    private void cambiarPropietario(String argumento) throws IOException {
        exigirDiscoMontado();
        String texto = argumento.trim();
        boolean recursivo = texto.equals("-R") || texto.startsWith("-R ");
        if (recursivo) {
            texto = texto.substring(2).trim();
        }
        String[] partes = texto.split("\\s+", 2);
        if (partes.length != 2 || partes[1].isBlank() || partes[0].startsWith("-")) {
            System.out.println("Uso: chown [-R] usuario ruta");
            return;
        }
        FCB objetivo = servicioRutas.resolver(partes[1], sesion.getDirectorioActual());
        servicioPermisos.exigirRecorrido(objetivo, sesion.getUsuarioActual());
        if (recursivo) {
            int total = servicioAtributos.chownRecursivo(objetivo.getId(),
                    partes[0], sesion.getUsuarioActual());
            System.out.println("Propietario actualizado a " + partes[0] + " en "
                    + total + (total == 1 ? " entrada." : " entradas."));
            return;
        }
        FCB actualizado = servicioAtributos.chown(objetivo.getId(),
                partes[0], sesion.getUsuarioActual());
        System.out.println("Propietario actualizado: " + actualizado.getNombre()
                + " (UID=" + actualizado.getIdPropietario() + ")");
    }

    /** Sintaxis: chgrp [-R] grupo ruta. Root o propietario (su grupo principal). */
    private void cambiarGrupo(String argumento) throws IOException {
        exigirDiscoMontado();
        String texto = argumento.trim();
        boolean recursivo = texto.equals("-R") || texto.startsWith("-R ");
        if (recursivo) {
            texto = texto.substring(2).trim();
        }
        String[] partes = texto.split("\\s+", 2);
        if (partes.length != 2 || partes[1].isBlank() || partes[0].startsWith("-")) {
            System.out.println("Uso: chgrp [-R] grupo ruta");
            return;
        }
        FCB objetivo = servicioRutas.resolver(partes[1], sesion.getDirectorioActual());
        servicioPermisos.exigirRecorrido(objetivo, sesion.getUsuarioActual());
        if (recursivo) {
            int total = servicioAtributos.chgrpRecursivo(objetivo.getId(),
                    partes[0], sesion.getUsuarioActual());
            System.out.println("Grupo actualizado a " + partes[0] + " en "
                    + total + (total == 1 ? " entrada." : " entradas."));
            return;
        }
        FCB actualizado = servicioAtributos.chgrp(objetivo.getId(),
                partes[0], sesion.getUsuarioActual());
        System.out.println("Grupo actualizado: " + actualizado.getNombre()
                + " (GID=" + actualizado.getIdGrupo() + ")");
    }

    /** Resuelve el padre de una ruta que sera creada, renombrada o movida. */
    private FCB resolverPadreDeRuta(String ruta) throws IOException {
        if (ruta == null || ruta.isBlank()) {
            throw new IOException("La ruta esta vacia.");
        }
        String normalizada = ruta.trim();
        while (normalizada.length() > 1 && normalizada.endsWith("/")) {
            normalizada = normalizada.substring(0, normalizada.length() - 1);
        }
        int separador = normalizada.lastIndexOf('/');
        String rutaPadre = separador < 0 ? "."
                : separador == 0 ? "/" : normalizada.substring(0, separador);
        FCB padre = servicioRutas.resolver(rutaPadre, sesion.getDirectorioActual());
        if (!padre.esDirectorio()) throw new IOException("El padre no es un directorio.");
        return padre;
    }

    /**
     * clear: limpia la pantalla con la secuencia ANSI ESC[H ESC[2J.
     * Funciona en Windows Terminal, PowerShell, Linux y en la GUI del proyecto
     * (VentanaTerminal reconoce la secuencia). No requiere disco montado.
     */
    private void limpiarPantalla() {
        System.out.print("\u001b[H\u001b[2J");
        System.out.flush();
    }

    /**
     * Ejecuta una operacion completa de escritura bajo un candado compartido
     * por las terminales que montan el mismo archivo .fs.
     * Nunca mantenerlo mientras se solicita entrada interactiva al usuario.
     */
    @FunctionalInterface
    private interface OperacionDisco<T> {
        T ejecutar() throws IOException;
    }

    private <T> T ejecutarConCandado(OperacionDisco<T> operacion) throws IOException {
        exigirDiscoMontado();
        var disco = montaje.getDisco();
        synchronized (disco) {
            try (FileLock candado = disco.bloquearVolumen()) {
                return operacion.ejecutar();
            }
        }
    }

    private void exigirDiscoMontado() {
        if (montaje == null || servicioRutas == null || servicioDirectorios == null
                || servicioEntradas == null || servicioContenido == null
                || servicioUsuariosGrupos == null || servicioPermisos == null
                || servicioAtributos == null || tablaAbiertos == null
                || sesion == null) {
            throw new IllegalStateException("No hay ningun disco montado.");
        }
    }

    /**
     * infoFS (alias info): tamano, espacio utilizado y disponible, mas el
     * estado de cada estructura del volumen.
     *
     * Disponible = bloques libres x tamano de bloque.
     * Utilizado  = tamano del disco - disponible (incluye MBR, superbloque,
     *              bitmap, tablas de metadatos y bloques ocupados).
     *
     * Las lineas "Tamano del disco", "Bloques ocupados", etc. conservan su
     * formato porque la GUI las lee para su barra de estado.
     */
    private void mostrarInformacion() throws IOException {
        if (montaje == null) {
            System.out.println("No hay ningun disco montado.");
            return;
        }
        var superbloque = montaje.getDisco().getSuperbloque();
        var espacio = montaje.getGestorEspacioLibre();
        var metadatos = montaje.getGestorMetadatos();
        var distribucion = metadatos.getDistribucion();

        long tamanoDisco = superbloque.getTamanoDiscoBytes();
        int tamanoBloque = superbloque.getTamanoBloqueBytes();
        long ocupados = espacio.contarBloquesOcupados();
        long libres = espacio.contarBloquesLibres();
        long disponible = libres * tamanoBloque;
        long utilizado = tamanoDisco - disponible;
        long bytesMetadatos = superbloque.getInicioDatos();

        System.out.println("Nombre del FileSystem: " + superbloque.getNombreFileSystem());
        System.out.println("Archivo: " + montaje.getDisco().getRuta().toAbsolutePath());
        System.out.println("Tamano: " + formatoTamano(tamanoDisco));
        System.out.println(String.format(Locale.ROOT, "Espacio utilizado: %s - %.1f %%",
                formatoTamano(utilizado), utilizado * 100.0 / tamanoDisco));
        System.out.println("Disponible: " + formatoTamano(disponible));
        System.out.println();

        System.out.println("--- Volumen ---");
        System.out.println("Tamano del disco: " + tamanoDisco + " bytes");
        System.out.println("Tamano del bloque: " + tamanoBloque + " bytes");
        System.out.println("Estrategia: " + superbloque.getEstrategiaAsignacion());
        System.out.println("Bloques de datos: " + superbloque.getCantidadBloquesDatos());
        System.out.println("Bloques ocupados: " + ocupados);
        System.out.println("Bloques libres: " + libres);
        System.out.println("Metadatos (MBR, superbloque, bitmap, tablas): "
                + formatoTamano(bytesMetadatos));

        System.out.println("--- Estructuras ---");
        long capacidadFCB = distribucion.getCantidadFCB();
        long fcbUsados = 0;
        for (long i = 0; i < capacidadFCB; i++) {
            if (montaje.getGestorFCB().leerFCB(i) != null) {
                fcbUsados++;
            }
        }
        System.out.println("FCB (archivos y directorios): " + fcbUsados + " usados, "
                + (capacidadFCB - fcbUsados) + " libres de " + capacidadFCB);

        long capacidadUsuarios = distribucion.getCantidadUsuarios();
        long usuarios = 0;
        for (long i = 0; i < capacidadUsuarios; i++) {
            if (metadatos.leerUsuario(i) != null) {
                usuarios++;
            }
        }
        System.out.println("Usuarios: " + usuarios + " de " + capacidadUsuarios);

        long capacidadGrupos = distribucion.getCantidadGrupos();
        long grupos = 0;
        for (long i = 0; i < capacidadGrupos; i++) {
            if (metadatos.leerGrupo(i) != null) {
                grupos++;
            }
        }
        System.out.println("Grupos: " + grupos + " de " + capacidadGrupos);
        if (tablaAbiertos != null) {
            System.out.println("Archivos abiertos: " + tablaAbiertos.contar()
                    + " de " + tablaAbiertos.getCapacidad());
        }

        System.out.println("--- Uso ---");
        var encabezado = metadatos.leerEncabezado();
        SimpleDateFormat formato = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        if (encabezado == null) {
            System.out.println("Formateado: (desconocido)");
        } else {
            System.out.println("Formateado: "
                    + formato.format(new Date(encabezado.getFechaFormateo())));
            System.out.println("Ultimo montaje: "
                    + (encabezado.getFechaUltimoMontaje() == 0 ? "(nunca)"
                    : formato.format(new Date(encabezado.getFechaUltimoMontaje())))
                    + " (montajes: " + encabezado.getCantidadMontajes() + ")");
        }
        System.out.println("HOME root: " + montaje.getRoot().getDirectorioHome());
    }

    /** "1.25 MB (1310720 bytes)"; usa KB o B para tamanos pequenos. */
    private static String formatoTamano(long bytes) {
        String legible;
        if (bytes >= 1024L * 1024) {
            legible = String.format(Locale.ROOT, "%.2f MB", bytes / (1024.0 * 1024));
        } else if (bytes >= 1024) {
            legible = String.format(Locale.ROOT, "%.2f KB", bytes / 1024.0);
        } else {
            legible = bytes + " B";
        }
        return legible + " (" + bytes + " bytes)";
    }

    private String solicitarTexto(String mensaje) {
        System.out.print(mensaje);
        System.out.flush();
        if (!entrada.hasNextLine()) {
            throw new IllegalStateException("Entrada finalizada.");
        }
        return entrada.nextLine().trim();
    }

    private char[] solicitarContrasena(String mensaje) {
        Console consola = System.console();
        if (consola != null) {
            char[] clave = consola.readPassword("%s", mensaje);
            if (clave == null) {
                throw new IllegalStateException("Entrada finalizada.");
            }
            return clave;
        }
        // Sin consola real (NetBeans, GUI, entrada redirigida) no se puede
        // ocultar lo que se escribe. Se avisa una sola vez por sesion.
        if (!avisoContrasenaVisibleMostrado) {
            System.out.println("Aviso: esta terminal no puede ocultar las contrasenas.");
            avisoContrasenaVisibleMostrado = true;
        }
        return solicitarTexto(mensaje).toCharArray();
    }

    @Override
    public void close() throws IOException {
        if (montaje != null) {
            cerrarArchivosDeSesion();
            try {
                montaje.close();
            } finally {
                tablaAbiertos = null;
                montaje = null;
                servicioRutas = null;
                servicioDirectorios = null;
                servicioEntradas = null;
                servicioContenido = null;
                servicioUsuariosGrupos = null;
                servicioPermisos = null;
                servicioAtributos = null;
                sesion = null;
            }
        }
        // No se cierra System.in; pertenece al proceso principal.
    }
}