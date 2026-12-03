package servicio;

import objetos.Paciente.Documento;
import estructuras.treap.Treap;
import excepciones.OperacionInvalidaException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.PriorityQueue;
import java.util.Random;
import java.util.stream.IntStream;
import objetos.Motivo;
import objetos.Paciente;
import objetos.PacienteTriaje;
import objetos.Validacion;

public final class ServicioSimulacion {
    public enum Escenario {
        HABITUAL("Demanda habitual", 1), MASIVA("Llegada masiva", 5);

        private final String etiqueta;
        private final int grupo;

        Escenario(String etiqueta, int grupo) {
            this.etiqueta = etiqueta;
            this.grupo = grupo;
        }

        @Override public String toString() { return etiqueta; }
    }

    public record Configuracion(int pacientes, int puestosA, int puestosB, int intervalo,
                                int duracionMinima, int duracionMaxima, int horizonte, long semilla, Escenario escenario) {
        public Configuracion {
            Validacion.requerido(escenario, "Selecciona un escenario de demanda.");
            if (pacientes < 1 || pacientes > 5000 || puestosA < 1 || puestosA > ServicioAtencion.MAX_PUESTOS
                    || puestosB < 1 || puestosB > ServicioAtencion.MAX_PUESTOS || intervalo < 1 || intervalo > 1440
                    || duracionMinima < 1 || duracionMaxima > 1440 || duracionMinima > duracionMaxima
                    || horizonte < 1 || horizonte > 10080) {
                throw new OperacionInvalidaException("Revisa la cantidad de pacientes, puestos y minutos de simulación.");
            }
            if ((pacientes - 1) / escenario.grupo * intervalo > horizonte) {
                throw new OperacionInvalidaException("Amplía el horizonte para incluir todas las llegadas o reduce el intervalo o la cantidad.");
            }
        }
    }

    public record Punto(int minuto, int enCola) {}

    public record MediaNivel(int iniciadas, double minutos) {}

    public record Resultado(int puestos, int generados, int atendidos, int enAtencion, int pendientes,
                            double esperaMedia, int esperaMaxima, List<MediaNivel> esperaPorNivel, List<Punto> cola) {
        public Resultado {
            esperaPorNivel = List.copyOf(esperaPorNivel);
            cola = List.copyOf(cola);
        }
    }

    public record Comparacion(Resultado a, Resultado b) {}

    private record Llegada(PacienteTriaje episodio, int minuto, int duracion) {}

    private static final LocalDateTime INICIO_VIRTUAL = LocalDateTime.of(2000, 1, 1, 0, 0);
    private final List<Motivo> catalogo;

    public ServicioSimulacion(List<Motivo> catalogo) {
        this.catalogo = List.copyOf(catalogo);
        if (this.catalogo.isEmpty()) throw new IllegalArgumentException("El catálogo de simulación está vacío.");
    }

    public Comparacion comparar(Configuracion configuracion) {
        var llegadas = generar(configuracion);
        return new Comparacion(simular(llegadas, configuracion.horizonte(), configuracion.puestosA()),
                simular(llegadas, configuracion.horizonte(), configuracion.puestosB()));
    }

    private List<Llegada> generar(Configuracion configuracion) {
        var azar = new Random(configuracion.semilla());
        var llegadas = new ArrayList<Llegada>();
        for (int i = 0; i < configuracion.pacientes(); i++) {
            int id = i + 1;
            int minuto = i / configuracion.escenario().grupo * configuracion.intervalo();
            var motivo = catalogo.get(azar.nextInt(catalogo.size()));
            int duracion = azar.nextInt(configuracion.duracionMinima(), configuracion.duracionMaxima() + 1);
            var ficticio = new Paciente("Paciente " + id, "Simulado", INICIO_VIRTUAL.toLocalDate().minusYears(30),
                    "Domicilio ficticio",
                    Documento.dni(String.format(Locale.ROOT, "%08d", id)));
            var episodio = new PacienteTriaje(id, ficticio, motivo, motivo.triaje(), motivo.prioridad(),
                    INICIO_VIRTUAL.plusMinutes(minuto), PacienteTriaje.Estado.EN_ESPERA);
            llegadas.add(new Llegada(episodio, minuto, duracion));
        }
        return llegadas;
    }

    private Resultado simular(List<Llegada> llegadas, int horizonte, int puestos) {
        var pendientes = new LinkedHashMap<Long, Llegada>();
        var finales = new PriorityQueue<Integer>();
        var puntos = new ArrayList<Punto>();
        int[] iniciadas = new int[5];
        long[] minutos = new long[5];
        int recibidas = 0;
        int atendidas = 0;
        int maxima = 0;

        while (recibidas < llegadas.size() || !finales.isEmpty()) {
            int siguiente = recibidas < llegadas.size() ? llegadas.get(recibidas).minuto() : Integer.MAX_VALUE;
            int minuto = finales.isEmpty() ? siguiente : Math.min(siguiente, finales.peek());
            if (minuto > horizonte) break;

            while (!finales.isEmpty() && finales.peek() == minuto) {
                finales.remove();
                atendidas++;
            }
            while (recibidas < llegadas.size() && llegadas.get(recibidas).minuto() == minuto) {
                Llegada llegada = llegadas.get(recibidas++);
                pendientes.put(llegada.episodio().id(), llegada);
            }
            if (finales.size() < puestos && !pendientes.isEmpty()) {
                var referencia = INICIO_VIRTUAL.plusMinutes(minuto);
                var criterio = PrioridadTriaje.porUrgencia(referencia);
                var cola = new Treap<>(Comparator.comparing(Llegada::episodio, criterio));
                pendientes.values().forEach(cola::insertar);
                while (finales.size() < puestos && !pendientes.isEmpty()) {
                    Llegada proximo = cola.obtenerProximo();
                    cola.eliminar(proximo);
                    pendientes.remove(proximo.episodio().id());
                    finales.add(minuto + proximo.duracion());
                    int espera = minuto - proximo.minuto();
                    int nivel = proximo.episodio().triaje() - 1;
                    iniciadas[nivel]++;
                    minutos[nivel] += espera;
                    maxima = Math.max(maxima, espera);
                }
            }
            puntos.add(new Punto(minuto, pendientes.size()));
        }

        if (puntos.getLast().minuto() < horizonte) puntos.add(new Punto(horizonte, pendientes.size()));
        int totalIniciadas = atendidas + finales.size();
        var porNivel = IntStream.range(0, 5)
                .mapToObj(i -> new MediaNivel(iniciadas[i], iniciadas[i] == 0 ? 0 : (double) minutos[i] / iniciadas[i]))
                .toList();
        return new Resultado(puestos, llegadas.size(), atendidas, finales.size(), pendientes.size(),
                totalIniciadas == 0 ? 0 : (double) java.util.Arrays.stream(minutos).sum() / totalIniciadas,
                maxima, porNivel, puntos);
    }
}
