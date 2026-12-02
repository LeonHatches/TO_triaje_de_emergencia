# Triaje de Emergencias

Proyecto del curso de Tecnología de Objetos. La aplicación registra pacientes, organiza la cola de emergencias y permite atender desde varios puestos. También se puede consultar el historial, exportar el expediente en PDF y comparar escenarios de demanda con el simulador.

## Ejecutar la aplicación

Descarga el [JAR ejecutable](https://github.com/LeonHatches/TO_triaje_de_emergencias/raw/refs/heads/main/sistema-triaje-1.0.0-app.jar). Necesitas **Java 22 o posterior**. En Windows puedes abrirlo con doble clic si los `.jar` están asociados a Java. Para abrirlo desde la terminal, ejecuta este comando en la carpeta de descarga.

```sh
java -jar sistema-triaje-1.0.0-app.jar
```

## Compilar desde el código

Usa **JDK 22 o posterior** y **Maven 3.9 o posterior**. Desde la raíz del repositorio, ejecuta estos comandos.

```sh
mvn verify
java -jar target/sistema-triaje-1.0.0-app.jar
```

## Cola y datos de prueba

La cola compara primero el nivel de triaje. Dentro de un mismo nivel, cada 20 minutos completos de espera mejoran en un punto la prioridad efectiva, hasta P1. La clasificación registrada se conserva. Los 20 minutos son un parámetro de la demostración académica.

La aplicación guarda los datos en SQLite, en `~/.sistema-triaje/triaje.sqlite`. Para hacer una demostración con datos ficticios, puedes usar una base aparte.

```sh
java "-Dtriaje.db=triaje-demo.sqlite" -jar sistema-triaje-1.0.0-app.jar
```

## Material para la exposición

- [Guía de estudio del equipo](GUIA_ESTUDIO_EQUIPO.md)
- [Informe de la Parte 2](INFORME_PARTE_2.md)
- [Informe de Aging](INFORME_AGING.md)
