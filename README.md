# Triaje de Emergencias

Proyecto del curso de Tecnología de Objetos. La aplicación registra pacientes, organiza la cola de emergencias y permite atender desde varios puestos. También se puede consultar el historial, exportar el expediente en PDF y comparar escenarios de demanda con el simulador.

## Ejecutar la aplicación

Usa **Java 22 o posterior** y el JAR actualizado que se genera en `target` al compilar. Incluye las dependencias y sirve en Windows, macOS y Linux de escritorio.

```sh
java -jar target/sistema-triaje-3.0.1-app.jar
```

## Compilar desde el código

Usa **JDK 22 o posterior** y **Maven 3.9 o posterior**. Desde la raíz del repositorio, ejecuta este comando.

```sh
mvn clean verify
```

El archivo que puedes distribuir es `target/sistema-triaje-3.0.1-app.jar`. Incluye las dependencias de la aplicación.

El JAR conservado en la raíz corresponde a la distribución anterior. Para utilizar Strategy, Builder y
diagnósticos múltiples, compila el código y ejecuta el archivo de `target`.

## Simulador: capacidad y estrategias

En **Comparar capacidad**, selecciona una estrategia común (prioridad clínica con Aging o FIFO experimental)
y configura los puestos A y B. En **Comparar estrategias**, configura una sola cantidad de puestos:
A utiliza prioridad clínica con Aging y B utiliza FIFO experimental. Los controles muestran únicamente
los parámetros correspondientes al modo seleccionado.

Cada comparación genera una sola carga a partir de la semilla y comparte los mismos pacientes, motivos,
llegadas y duraciones entre A y B. La tabla y el gráfico identifican la estrategia y la capacidad de cada
escenario. Las esperas corresponden a quienes iniciaron atención dentro del horizonte.

FIFO es una alternativa experimental exclusiva del simulador. La cola operativa y la asignación a puestos
conservan la prioridad clínica. Aging mejora la prioridad P cada 20 minutos completos dentro del mismo
nivel T, sin cambiar la clasificación registrada.

El motor recibe una `EstrategiaOrdenAtencion`; `PrioridadClinica` y `FifoExperimental` proporcionan
comparadores intercambiables con una referencia temporal fija. El Treap continúa siendo genérico.
`Configuracion.builder()` permite indicar los parámetros por nombre y detecta los obligatorios ausentes;
el constructor del record conserva las validaciones finales. En comparación de estrategias se utiliza
`puestosComunes(...)` y no se indica una estrategia común. El constructor anterior sigue representando
una comparación de capacidad con prioridad clínica.

## Cola y datos de prueba

La cola compara primero el nivel de triaje. Dentro de un mismo nivel, cada 20 minutos completos de espera mejoran en un punto la prioridad efectiva, hasta P1. La clasificación registrada se conserva. Los 20 minutos son un parámetro de la demostración académica.

La aplicación guarda los datos en SQLite, en `~/.sistema-triaje/triaje.sqlite`. Para hacer una demostración con datos ficticios, puedes usar una base aparte.

```sh
java "-Dtriaje.db=triaje-demo.sqlite" -jar target/sistema-triaje-3.0.1-app.jar
```

## Admisión y reevaluación

En Admisión y Pacientes puedes identificar a una persona por DNI, carné de extranjería o pasaporte. La edad se calcula con la fecha de nacimiento. Si la base anterior solo guardaba una edad, la ficha indica que la fecha está pendiente y ofrece completarla.

Para reevaluar una visita, selecciona un motivo del mismo catálogo que usa Admisión y escribe la justificación. El historial registra el criterio y el cambio de clasificación. La visita conserva su motivo de ingreso.

## Atención con varios diagnósticos

En la atención puedes agregar, seleccionar y editar o eliminar diagnósticos antes de guardar. Debe quedar
al menos uno; se rechazan descripciones vacías y duplicados equivalentes por mayúsculas, espacios o
representación Unicode. La receta continúa siendo general para la atención. Los diagnósticos no cambian
los antecedentes del paciente ni su motivo de ingreso.

Cada atención conserva una lista ordenada e inmutable de diagnósticos. El historial muestra una sola
atención con todos sus diagnósticos, también incluidos en el expediente y la constancia PDF.

El esquema SQLite v5 utiliza `diagnosticos_atencion(episodio_id, orden, descripcion)`, relacionado con
`atenciones` mediante el identificador de episodio. La finalización, los diagnósticos y la liberación
del puesto se confirman en una sola transacción; un fallo conserva la asignación activa.

Antes de migrar una base existente anterior a v5 se crea un respaldo `*.antes-v5-*.bak` junto a ella.
La migración copia la antigua afección completa como un único diagnóstico de orden 1 y elimina
`atenciones.enfermedad`, sin dividir textos ni mantener dos fuentes de verdad. Conserva identificadores,
fechas y recetas; al reabrir una base v5 no repite la migración. Los ejecutables anteriores, que solo
admiten v4, requieren restaurar el respaldo para volver a utilizarlos.
