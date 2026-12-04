# Triaje de Emergencias

Proyecto del curso de Tecnología de Objetos. La aplicación registra pacientes, organiza la cola de emergencias y permite atender desde varios puestos. También se puede consultar el historial, exportar el expediente en PDF y comparar escenarios de demanda con el simulador.

## Ejecutar la aplicación

Abre `sistema-triaje-3.0.1-app.jar` con **Java 22 o posterior**. El mismo archivo sirve en Windows, macOS y Linux de escritorio. Puedes abrirlo con doble clic si tu sistema tiene los archivos `.jar` asociados con Java.

También puedes ejecutarlo desde la carpeta que contiene el archivo.

```sh
java -jar sistema-triaje-3.0.1-app.jar
```

## Compilar desde el código

Usa **JDK 22 o posterior** y **Maven 3.9 o posterior**. Desde la raíz del repositorio, ejecuta este comando.

```sh
mvn clean verify
```

El archivo que puedes distribuir es `target/sistema-triaje-3.0.1-app.jar`. Incluye las dependencias de la aplicación.

## Cola y datos de prueba

La cola compara primero el nivel de triaje. Dentro de un mismo nivel, cada 20 minutos completos de espera mejoran en un punto la prioridad efectiva, hasta P1. La clasificación registrada se conserva. Los 20 minutos son un parámetro de la demostración académica.

La aplicación guarda los datos en SQLite, en `~/.sistema-triaje/triaje.sqlite`. Para hacer una demostración con datos ficticios, puedes usar una base aparte.

```sh
java "-Dtriaje.db=triaje-demo.sqlite" -jar target/sistema-triaje-3.0.1-app.jar
```

## Admisión y reevaluación

En Admisión y Pacientes puedes identificar a una persona por DNI, carné de extranjería o pasaporte. La edad se calcula con la fecha de nacimiento. Si la base anterior solo guardaba una edad, la ficha indica que la fecha está pendiente y ofrece completarla. Antes de migrar una base existente al esquema v4, se guarda una copia `.bak` junto a la base.

Para reevaluar una visita, selecciona un motivo del mismo catálogo que usa Admisión y escribe la justificación. El historial registra el criterio y el cambio de clasificación. La visita conserva su motivo de ingreso.
