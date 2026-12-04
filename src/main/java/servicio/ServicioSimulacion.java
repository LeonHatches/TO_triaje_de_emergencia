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
    private static final EstrategiaOrdenAtencion CLINICA = new PrioridadClinica();
    private static final EstrategiaOrdenAtencion FIFO = new FifoExperimental();

    public enum ModoComparacion {
        CAPACIDAD("Comparar capacidad"), ESTRATEGIAS("Comparar estrategias");

        private final String etiqueta;

        ModoComparacion(String etiqueta) { this.etiqueta = etiqueta; }

        @Override public String toString() { return etiqueta; }
    }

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
                                int duracionMinima, int duracionMaxima, int horizonte, long semilla, Escenario escenario,
                                ModoComparacion modo, EstrategiaOrdenAtencion estrategia) {
        /** Conserva la comparación de capacidad con prioridad clínica de la versión anterior. */
        public Configuracion(int pacientes, int puestosA, int puestosB, int intervalo,
                             int duracionMinima, int duracionMaxima, int horizonte, long semilla, Escenario escenario) {
            this(pacientes, puestosA, puestosB, intervalo, duracionMinima, duracionMaxima, horizonte,
                    semilla, escenario, ModoComparacion.CAPACIDAD, CLINICA);
        }

        public Configuracion {
            Validacion.requerido(escenario, "Selecciona un escenario de demanda.");
            Validacion.requerido(modo, "Selecciona un modo de comparación.");
            if (modo == ModoComparacion.CAPACIDAD) {
                Validacion.requerido(estrategia, "Selecciona la estrategia común para comparar capacidad.");
            } else {
                if (puestosA != puestosB) {
                    throw new OperacionInvalidaException("La comparación de estrategias requiere la misma cantidad de puestos en A y B.");
                }
                if (estrategia != null) {
                    throw new OperacionInvalidaException("La comparación de estrategias utiliza prioridad clínica frente a FIFO; no elijas una estrategia común.");
                }
            }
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

        public static Builder builder() { return new Builder(); }

        /** Los parámetros no tienen valores implícitos; el record valida el resultado completo. */
        public static final class Builder {
            private Integer pacientes;
            private Integer puestosA;
            private Integer puestosB;
            private Integer intervalo;
            private Integer duracionMinima;
            private Integer duracionMaxima;
            private Integer horizonte;
            private Long semilla;
            private Escenario escenario;
            private ModoComparacion modo;
            private EstrategiaOrdenAtencion estrategia;

            private Builder() {}

            public Builder pacientes(int valor) { pacientes = valor; return this; }
            public Builder puestosA(int valor) { puestosA = valor; return this; }
            public Builder puestosB(int valor) { puestosB = valor; return this; }
            public Builder puestosComunes(int valor) { puestosA = valor; puestosB = valor; return this; }
            public Builder intervalo(int minutos) { intervalo = minutos; return this; }
            public Builder duracionMinima(int minutos) { duracionMinima = minutos; return this; }
            public Builder duracionMaxima(int minutos) { duracionMaxima = minutos; return this; }
            public Builder horizonte(int minutos) { horizonte = minutos; return this; }
            public Builder semilla(long valor) { semilla = valor; return this; }
            public Builder escenario(Escenario valor) { escenario = valor; return this; }
            public Builder modo(ModoComparacion valor) { modo = valor; return this; }
            public Builder estrategia(EstrategiaOrdenAtencion valor) { estrategia = valor; return this; }

            public Configuracion build() {
                return new Configuracion(obligatorio(pacientes, "Pacientes"), obligatorio(puestosA, "Puestos A o comunes"),
                        obligatorio(puestosB, "Puestos B o comunes"), obligatorio(intervalo, "Intervalo de llegada"),
                        obligatorio(duracionMinima, "Duración mínima"), obligatorio(duracionMaxima, "Duración máxima"),
                        obligatorio(horizonte, "Horizonte"), obligatorio(semilla, "Semilla"), escenario, modo, estrategia);
            }

            private static <T> T obligatorio(T valor, String campo) {
                return Validacion.requerido(valor, "Falta configurar: " + campo + ".");
            }
        }
    }

    public record Punto(int minuto, int enCola) {}

    public record MediaNivel(int iniciadas, double minutos) {}

    /** Traza verificable: duración y episodio originales, junto al minuto de inicio. */
    public record InicioAtencion(PacienteTriaje episodio, int minuto, int duracion) {}

    public record Resultado(int puestos, int generados, int atendidos, int enAtencion, int pendientes,
                            double esperaMedia, int esperaMaxima, List<MediaNivel> esperaPorNivel, List<Punto> cola,
                            String estrategia, List<InicioAtencion> inicios) {
        public Resultado {
            esperaPorNivel = List.copyOf(esperaPorNivel);
            cola = List.copyOf(cola);
            inicios = List.copyOf(inicios);
        }
    }

    public record Comparacion(ModoComparacion modo, Resultado a, Resultado b) {}

    private record Llegada(PacienteTriaje episodio, int minuto, int duracion) {}

    private static final LocalDateTime INICIO_VIRTUAL = LocalDateTime.of(2000, 1, 1, 0, 0);
    private final List<Motivo> catalogo;

    public ServicioSimulacion(List<Motivo> catalogo) {
        this.catalogo = List.copyOf(catalogo);
        if (this.catalogo.isEmpty()) throw new IllegalArgumentException("El catálogo de simulación está vacío.");
    }

    public Comparacion comparar(Configuracion configuracion) {
        var llegadas = generar(configuracion);
        var estrategiaA = configuracion.modo() == ModoComparacion.CAPACIDAD ? configuracion.estrategia() : CLINICA;
        var estrategiaB = configuracion.modo() == ModoComparacion.CAPACIDAD ? configuracion.estrategia() : FIFO;
        return new Comparacion(configuracion.modo(),
                simular(llegadas, configuracion.horizonte(), configuracion.puestosA(), estrategiaA),
                simular(llegadas, configuracion.horizonte(), configuracion.puestosB(), estrategiaB));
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
        return List.copyOf(llegadas);
    }

    private Resultado simular(List<Llegada> llegadas, int horizonte, int puestos, EstrategiaOrdenAtencion estrategia) {
        var pendientes = new LinkedHashMap<Long, Llegada>();
        var finales = new PriorityQueue<Integer>();
        var puntos = new ArrayList<Punto>();
        var inicios = new ArrayList<InicioAtencion>();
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
                var criterio = estrategia.comparador(referencia);
                var cola = new Treap<>(Comparator.comparing(Llegada::episodio, criterio));
                pendientes.values().forEach(cola::insertar);
                while (finales.size() < puestos && !pendientes.isEmpty()) {
                    Llegada proximo = cola.obtenerProximo();
                    cola.eliminar(proximo);
                    pendientes.remove(proximo.episodio().id());
                    finales.add(minuto + proximo.duracion());
                    inicios.add(new InicioAtencion(proximo.episodio(), minuto, proximo.duracion()));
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
                maxima, porNivel, puntos, estrategia.nombre(), inicios);
    }
}
