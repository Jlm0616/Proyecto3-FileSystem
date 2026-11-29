package servicios.seguridad;

import almacenamiento.DiscoVirtual;
import almacenamiento.GestorFCB;
import almacenamiento.GestorMetadatos;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import modelo.archivos.FCB;
import modelo.seguridad.Grupo;
import modelo.seguridad.SeguridadContrasenas;
import modelo.seguridad.Usuario;
import servicios.archivos.ServicioDirectorios;

/**
 * Crea usuarios y grupos persistentes en las tablas binarias del volumen.
 * La consola solo solicita parametros; este servicio valida y almacena.
 */
public final class ServicioUsuariosGrupos {

    private final DiscoVirtual disco;
    private final GestorMetadatos metadatos;
    private final GestorFCB fcb;
    private final ServicioDirectorios directorios;

    public ServicioUsuariosGrupos(DiscoVirtual disco,
            GestorMetadatos metadatos, GestorFCB fcb,
            ServicioDirectorios directorios) {
        if (disco == null || metadatos == null || fcb == null || directorios == null) {
            throw new IllegalArgumentException("Faltan dependencias de seguridad.");
        }
        this.disco = disco;
        this.metadatos = metadatos;
        this.fcb = fcb;
        this.directorios = directorios;
    }

    public Grupo crearGrupo(String nombre, Usuario actor) throws IOException {
        exigirAdministrador(actor);
        validarNombre(nombre);
        synchronized (disco) {
            long libre = -1;
            long total = metadatos.getDistribucion().getCantidadGrupos();
            for (long i = 0; i < total; i++) {
                Grupo existente = metadatos.leerGrupo(i);
                if (existente != null && existente.getNombre().equals(nombre)) {
                    throw new IOException("Ya existe el grupo: " + nombre);
                }
                if (existente == null && libre < 0 && i <= Integer.MAX_VALUE) {
                    libre = i;
                }
            }
            if (libre < 0) {
                throw new IOException("No quedan registros libres para grupos.");
            }
            Grupo grupo = new Grupo((int) libre, nombre);
            metadatos.guardarGrupo(libre, grupo);
            return grupo;
        }
    }

    public Usuario crearUsuario(String nombre, String nombreGrupo,
            char[] contrasena, Usuario actor) throws IOException {
        exigirAdministrador(actor);
        validarNombre(nombre);
        validarNombre(nombreGrupo);
        if (contrasena == null || contrasena.length == 0) {
            throw new IllegalArgumentException("La contrasena no puede estar vacia.");
        }
        synchronized (disco) {
            ValidacionNuevoUsuario validacion = validarNuevoUsuarioInterno(nombre, nombreGrupo);
            Grupo grupo = validacion.grupo;
            long libre = validacion.indiceLibre;

            byte[] sal = null;
            byte[] hash = null;
            try {
                sal = SeguridadContrasenas.generarSal();
                hash = SeguridadContrasenas.generarHash(contrasena, sal);
                Usuario nuevo = new Usuario((int) libre, nombre, nombre,
                        grupo.getId(), hash, sal, "/user/" + nombre, false);

                // El HOME se crea primero. Si guardarUsuario falla,
                // se intenta revertir el directorio creado.
                FCB home = directorios.crearDirectorio(1, nombre,
                        nuevo.getId(), grupo.getId(), 0700);
                try {
                    metadatos.guardarUsuario(libre, nuevo);
                } catch (IOException | RuntimeException error) {
                    try {
                        fcb.eliminarFCB(home.getId());
                    } catch (IOException | RuntimeException rollback) {
                        error.addSuppressed(rollback);
                    }
                    throw error;
                }
                return nuevo;
            } finally {
                if (hash != null) Arrays.fill(hash, (byte) 0);
                if (sal != null) Arrays.fill(sal, (byte) 0);
            }
        }
    }

    /**
     * Verifica ANTES de solicitar una contrasena si es posible crear el usuario.
     * No modifica el disco ni reserva definitivamente el identificador.
     */
    public void validarNuevoUsuario(String nombre, String nombreGrupo,
            Usuario actor) throws IOException {
        exigirAdministrador(actor);
        validarNombre(nombre);
        validarNombre(nombreGrupo);
        synchronized (disco) {
            validarNuevoUsuarioInterno(nombre, nombreGrupo);
        }
    }

    /**
     * Validacion compartida por la comprobacion previa y la creacion final.
     * Se vuelve a ejecutar bajo el bloqueo del disco al guardar, para impedir
     * que otra sesion cree un usuario duplicado durante la captura de la clave.
     */
    private ValidacionNuevoUsuario validarNuevoUsuarioInterno(
            String nombre, String nombreGrupo) throws IOException {
        // Priorizar el mensaje de usuario duplicado.
        long libre = -1;
        long total = metadatos.getDistribucion().getCantidadUsuarios();
        for (long i = 0; i < total; i++) {
            Usuario existente = metadatos.leerUsuario(i);
            if (existente != null && existente.getNombreUsuario().equals(nombre)) {
                throw new IOException("Ya existe el usuario: " + nombre);
            }
            if (existente == null && libre < 0 && i <= Integer.MAX_VALUE) {
                libre = i;
            }
        }
        if (libre < 0) {
            throw new IOException("No quedan registros libres para usuarios.");
        }

        Grupo grupo = buscarGrupo(nombreGrupo);
        if (grupo == null) {
            throw new IOException("No existe el grupo: " + nombreGrupo);
        }

        for (FCB hijo : directorios.listarHijos(1)) {
            if (hijo.getNombre().equals(nombre)) {
                throw new IOException("Ya existe /user/" + nombre);
            }
        }
        return new ValidacionNuevoUsuario(grupo, libre);
    }

    private static final class ValidacionNuevoUsuario {
        private final Grupo grupo;
        private final long indiceLibre;

        private ValidacionNuevoUsuario(Grupo grupo, long indiceLibre) {
            this.grupo = grupo;
            this.indiceLibre = indiceLibre;
        }
    }

    public Grupo buscarGrupo(String nombre) throws IOException {
        synchronized (disco) {
            for (long i = 0; i < metadatos.getDistribucion().getCantidadGrupos(); i++) {
                Grupo grupo = metadatos.leerGrupo(i);
                if (grupo != null && grupo.getNombre().equals(nombre)) return grupo;
            }
            return null;
        }
    }

    public Usuario buscarUsuario(String nombre) throws IOException {
        synchronized (disco) {
            for (long i = 0; i < metadatos.getDistribucion().getCantidadUsuarios(); i++) {
                Usuario usuario = metadatos.leerUsuario(i);
                if (usuario != null && usuario.getNombreUsuario().equals(nombre)) return usuario;
            }
            return null;
        }
    }

    private static void exigirAdministrador(Usuario actor) throws IOException {
        if (actor == null || !actor.esAdministrador()) {
            throw new IOException("Solo root puede administrar usuarios y grupos.");
        }
    }

    private static void validarNombre(String nombre) {
        if (nombre == null || !nombre.matches("[a-z_][a-z0-9_-]{0,30}")
                || nombre.getBytes(StandardCharsets.UTF_8).length > 31) {
            throw new IllegalArgumentException(
                    "Nombre invalido: use letras minusculas, numeros, _ o - (max. 31).");
        }
    }
}