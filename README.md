# myFileSystem — Sistema de Archivos Virtual

**Proyecto #3 · Principios de Sistemas Operativos**  
**Institución:** Tecnológico de Costa Rica (TEC)  
**Tecnología:** Java y Java Swing

## Descripción

`myFileSystem` es un simulador académico de un sistema de archivos. Representa una unidad de almacenamiento mediante un archivo binario con extensión `.fs` y permite administrarla mediante comandos similares a los de Linux.

El simulador almacena **estructuras persistentes dentro del disco virtual**, en lugar de mantener exclusivamente los datos en memoria o representarlos como un archivo JSON. Incluye una interfaz gráfica con terminal integrada, información del volumen y herramientas para inspeccionar el almacenamiento.

## Funcionalidades

- Creación de discos virtuales con `format`, seleccionando nombre, capacidad, nombre del sistema de archivos, tamaño de bloque, estrategia de asignación y contraseña inicial de `root`.
- Montaje de volúmenes existentes y recuperación de sus datos.
- **Tres estrategias de asignación:** contigua, enlazada e indexada.
- Gestión de archivos y directorios, incluidas operaciones recursivas y patrones como `*` y `*.txt`.
- Usuarios, grupos, autenticación y permisos.
- Enlaces simbólicos, búsqueda de archivos y consulta de atributos FCB.
- Editor de texto integrado `note`.
- Tabla persistente de archivos abiertos, con coordinación entre procesos que acceden al mismo volumen.
- Inspección de MBR, superbloque, bitmap, metadatos y bloques de datos mediante la terminal y el visor gráfico.

## Estructura del almacenamiento

El archivo `.fs` se organiza conceptualmente de la siguiente manera:

```text
+------------------------+  Offset 0
| MBR                    |  512 bytes
+------------------------+
| Superbloque            |  512 bytes
+------------------------+
| Bitmap de bloques      |  1 bit por bloque de datos
+------------------------+
| Región de metadatos    |  FCB, usuarios, grupos y demás tablas
+------------------------+
| Región de datos        |  Bloques del sistema de archivos
+------------------------+
```

El tamaño de las regiones y la cantidad de bloques se calculan al formatear el volumen. Los **bloques son configurables**, con un mínimo de diseño de **64 bytes**, y el método de asignación seleccionado permanece asociado al disco después del formateo.

### Métodos de asignación

| Estrategia | Funcionamiento |
| --- | --- |
| **Contigua** | El archivo utiliza una secuencia de bloques consecutivos. |
| **Enlazada** | Cada bloque almacena una referencia al siguiente; los primeros 8 bytes se reservan para ese enlace. |
| **Indexada** | Un bloque índice contiene referencias a los bloques de datos del archivo. La implementación utiliza un bloque índice por archivo. |

## Requisitos

- **Java JDK** instalado y disponible desde la terminal (`java` y `javac`).
- **Apache NetBeans** para abrir y compilar cómodamente el proyecto, o las clases compiladas en `Codigo/build/classes` para ejecutarlo desde PowerShell.
- Windows con PowerShell para reproducir los comandos mostrados en esta guía. El código de la aplicación está desarrollado en Java.

## Ejecución

### Opción A: desde NetBeans (recomendada para la presentación)

1. Abrir el proyecto en NetBeans.
2. En **Properties → Run**, elegir la clase principal **`myFileSystem`**.
3. Dejar **Arguments** vacío para iniciar sin disco.
4. Compilar con **Clean and Build Project** y ejecutar con **F6**.

Para abrir un volumen existente desde el inicio, indicar su nombre o ruta en **Arguments**, por ejemplo `miDiscoDuro.fs`. La ruta debe corresponder al directorio de trabajo de la aplicación o escribirse como ruta absoluta.

### Opción B: desde PowerShell

Situarse en la carpeta `Codigo`, después de compilar el proyecto en NetBeans:

```powershell
# Abrir la interfaz gráfica sin un volumen montado
java -cp "build\classes" myFileSystem

# Abrir la interfaz gráfica indicando un disco existente
java -cp "build\classes" myFileSystem miDiscoDuro.fs
```

En ambos casos se inicia **la misma interfaz gráfica**. Sin argumento, el sistema comienza sin disco montado; con un archivo `.fs` existente, solicita la contraseña para montarlo.

> El argumento `-cp "build\classes"` señala la carpeta de clases compiladas cuando se ejecuta desde `Codigo`. Las formas de inicio solicitadas por el enunciado corresponden a la clase `myFileSystem`, con o sin un archivo `.fs` como argumento.

## Primer uso

1. Abrir la aplicación sin disco.
2. Escribir `format` en la terminal integrada.
3. Introducir los parámetros solicitados: nombre del archivo `.fs`, nombre del volumen, capacidad, tamaño de bloque, estrategia y contraseña de `root`.
4. Comprobar el resultado con `infoFS`.
5. Crear directorios y archivos y explorar sus datos mediante `ls`, `viewFCB` y el visor de disco.

Para recuperar un disco previamente creado, iniciar con su archivo `.fs` como argumento o ejecutar `mount nombre.fs` desde la terminal integrada.

> **Importante:** el tamaño del bloque y la estrategia de asignación se fijan al formatear el disco. No se modifican posteriormente sobre un volumen que ya contiene datos.

## Comandos implementados

| Comando | Función |
| --- | --- |
| `help` | Muestra la ayuda de la consola. |
| `format` | Crea y configura un disco virtual. |
| `mount archivo.fs` | Monta un disco virtual existente. |
| `exit` | Cierra la sesión o aplicación de consola. |
| `useradd usuario` | Crea un usuario. |
| `groupadd grupo` | Crea un grupo. |
| `passwd usuario` | Cambia la contraseña de un usuario. |
| `su [usuario]` | Cambia de usuario; sin argumento, solicita acceso a `root`. |
| `whoami` | Muestra el usuario actual. |
| `pwd` | Muestra el directorio actual. |
| `mkdir nombre [otros_nombres]` | Crea uno o varios directorios. |
| `rm archivo` / `rm -R directorio` | Elimina entradas; admite patrones y borrado recursivo. |
| `mv origen destino` | Mueve o cambia el nombre de archivos y directorios. |
| `ls` / `ls -R` | Lista archivos y directorios; admite recorrido recursivo. |
| `clear` | Limpia la terminal. |
| `cd ruta` | Cambia el directorio actual. |
| `whereis nombre` | Busca archivos por nombre. |
| `ln ...` | Crea un enlace simbólico (consultar `help` para la sintaxis). |
| `touch archivo` | Crea un archivo vacío. |
| `cat archivo` | Muestra el contenido y cierra el archivo al terminar. |
| `less archivo` | Permite leer el contenido; se sale con `q`. |
| `chown [-R] usuario ruta` | Cambia el propietario, opcionalmente de manera recursiva. |
| `chgrp [-R] grupo ruta` | Cambia el grupo, opcionalmente de manera recursiva. |
| `chmod permisos ruta` | Modifica permisos. |
| `viewFilesOpen` | Consulta la estructura de archivos abiertos. |
| `viewFCB archivo` | Muestra los atributos y la ubicación del archivo. |
| `infoFS` | Muestra tamaño, espacio utilizado/libre y estadísticas del volumen. |
| `note archivo` | Abre el editor de texto integrado. |

### Editor `note`

Dentro del editor integrado, utilizar **Ctrl + O** para guardar y **Ctrl + X** para salir. Si existen modificaciones sin guardar, el editor ofrece la opción de conservarlas o descartarlas.

## Arquitectura del código

El código fuente se encuentra en `Codigo/src` y se organiza por responsabilidades:

```text
Codigo/src/
├── app/                   # Aplicación gráfica y pruebas de regresión
├── launcher/              # Motor de consola
├── myFileSystem.java      # Punto de entrada compatible con el enunciado
├── config/                # Configuración y validación de discos
├── consola/               # Comandos y editor note
├── almacenamiento/        # Disco, bitmap, FCB, bloques y metadatos
│   ├── asignacion/        # Contigua, enlazada e indexada
│   └── serializacion/     # Formatos binarios persistentes
├── modelo/                # Estructuras de archivos, disco y seguridad
├── servicios/             # Operaciones y permisos
├── gui/                   # Ventana, componentes, controladores y visor
└── pruebas/               # Pruebas de almacenamiento y contenido
```

La interfaz gráfica y la consola interactúan con los mismos componentes del sistema de archivos. La lógica de almacenamiento se encuentra separada de la presentación.

## Inspección y demostración

Para la revisión académica, se recomienda demostrar:

1. **Formateo:** selección del tamaño del volumen, tamaño de bloque y estrategia.
2. **Estructuras internas:** visualización del MBR, superbloque, bitmap, FCB y tablas de metadatos.
3. **Asignación:** escritura de un archivo de varios bloques y comprobación de índices y offsets físicos mediante `viewFCB` y el visor.
4. **Persistencia:** cierre y montaje posterior del mismo archivo `.fs`.
5. **Seguridad:** autenticación de usuarios, permisos y operaciones restringidas.
6. **Concurrencia:** apertura de varias terminales sobre un mismo disco y consulta con `viewFilesOpen`.
7. **Editor:** edición con `note`, guardado y lectura posterior con `cat`.

## Pruebas de regresión

La clase `app.Main` conserva pruebas de regresión que se pueden ejecutar, una vez compilado el proyecto, desde `Codigo`:

```powershell
java -cp "build\classes" app.Main --test
```

Las pruebas abarcan componentes de configuración, serialización, persistencia de metadatos, FCB, formateo, montaje y mapas de bloques para las distintas estrategias. También se realizaron pruebas manuales de comandos, editor y acceso desde varias terminales.

## Alcance

Se trata de una **simulación académica**: el disco virtual es un archivo `.fs`, no una partición real del equipo, y sus comandos reproducen el comportamiento requerido para el curso, sin pretender implementar todas las opciones disponibles en un sistema Linux.

## Repositorio

Código fuente y control de versiones: [Proyecto3-FileSystem](https://github.com/Jlm0616/Proyecto3-FileSystem).
