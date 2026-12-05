/**
 * Punto de entrada principal del Sistema de Archivos Virtual.
 *
 * Sin argumentos: abre la interfaz grafica sin montar un disco.
 * Con archivo .fs: abre la interfaz grafica y monta ese disco.
 * Con --test: ejecuta las pruebas automatizadas existentes.
 *
 * Esta clase no pertenece a ningun paquete para permitir
 * ejecutar: java myFileSystem [archivo.fs]
 */
public final class myFileSystem {

    private myFileSystem() {
        // Clase de utilidad: solo contiene el punto de entrada.
    }

    public static void main(String[] args) {
        app.Main.main(args);
    }
}
