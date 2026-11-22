# Sistema de Triaje Clínico

Simulación académica de escritorio escrita en Java y Swing. Permite registrar pacientes, buscarlos por DNI, gestionar la cola por prioridad y consultar el historial de atenciones.

## Requisitos

- JDK 22 o superior.
- Maven 3.9 o superior.

## Compilación y ejecución

```sh
mvn clean verify
```

En Windows, después de compilar, abre [Ejecutar-Triaje.cmd](Ejecutar-Triaje.cmd) con doble clic. El lanzador selecciona Java 22 o posterior mediante `JAVA_HOME`, la instalación registrada en Windows o `PATH` y abre el JAR con las dependencias incluidas.

Desde la terminal, ejecuta el JAR con un Java compatible.

```sh
java -jar target/sistema-triaje-1.0.0-app.jar
```

La base SQLite se crea en `~/.sistema-triaje/triaje.sqlite`. En el primer arranque, el catálogo viene precargado y la lista de pacientes está vacía. Usa datos ficticios para las demostraciones.

El siguiente comando usa un archivo independiente durante una práctica.

```sh
java "-Dtriaje.db=triaje-demo.sqlite" -jar target/sistema-triaje-1.0.0-app.jar
```

En el IDE, abre el proyecto como Maven y ejecuta `app.Aplicacion`. Consulta el [informe de refactorización](INFORME_REFACTORIZACION.md) para conocer la arquitectura y las pruebas.
