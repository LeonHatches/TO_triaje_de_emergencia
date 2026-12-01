package servicio;

import excepciones.OperacionInvalidaException;
import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Function;
import objetos.Motivo;
import objetos.Paciente;
import objetos.PacienteTriaje;
import objetos.Reevaluacion;
import objetos.SituacionPaciente;
import objetos.Validacion;
import repositorio.PacienteRepository;
import repositorio.TriajeRepository;

public final class ServicioTriaje {
    public record Monitoreo(int enEspera, int enAtencion, int atendidosHoy, double promedioEsperaMinutos,
                            List<Integer> distribucion, int puestosDisponibles, int puestosTotales) {}

    private final PacienteRepository pacientes;
    private final TriajeRepository repositorio;
    private final Function<LocalDateTime, ColaAtencion> colaPorInstante;
    private final EventosTriaje eventos;
    private final Clock reloj;

    public ServicioTriaje(PacienteRepository pacientes, TriajeRepository repositorio,
                          Function<LocalDateTime, ColaAtencion> colaPorInstante, EventosTriaje eventos, Clock reloj) {
        this.pacientes = pacientes;
        this.repositorio = repositorio;
        this.colaPorInstante = colaPorInstante;
        this.eventos = eventos;
        this.reloj = reloj;
    }

    public List<Motivo> motivos() {
        return repositorio.motivos();
    }

    public void registrar(String nombre, String apellidos, String edad, String domicilio, String dni, Integer motivo) {
        ingresar(new Paciente(nombre, apellidos, Validacion.edad(edad), domicilio, dni), true, motivo);
    }

    public void encolar(String dni, Integer motivo) {
        Paciente paciente = pacientes.buscar(Validacion.dni(dni)).orElseThrow(() ->
                new OperacionInvalidaException("El paciente debe estar registrado para ingresar a la cola."));
        ingresar(paciente, false, motivo);
    }

    private void ingresar(Paciente paciente, boolean nuevo, Integer codigo) {
        int codigoMotivo = Validacion.requerido(codigo, "Selecciona un motivo de atención.");
        Motivo motivo = motivos().stream().filter(item -> item.codigo() == codigoMotivo).findFirst()
                .orElseThrow(() -> new OperacionInvalidaException("El motivo de atención no existe."));
        repositorio.ingresar(paciente, nuevo, motivo, LocalDateTime.now(reloj));
        if (nuevo) {
            eventos.publicar(EventosTriaje.Tipo.PACIENTE_REGISTRADO, paciente.getDni());
        }
        eventos.publicar(EventosTriaje.Tipo.EPISODIO_ENCOLADO, paciente.getDni());
    }

    public LocalDateTime ahora() {
        return LocalDateTime.now(reloj);
    }

    public void reevaluar(long id, int nivel, int prioridad, String razon) {
        Reevaluacion.validarClasificacion(nivel, prioridad);
        String dni = repositorio.reevaluar(id, nivel, prioridad, Validacion.texto(razon, "Motivo de reevaluación"), ahora());
        eventos.publicar(EventosTriaje.Tipo.EPISODIO_REEVALUADO, dni);
    }

    public List<Reevaluacion> reevaluaciones(String dni) {
        return repositorio.reevaluaciones(Validacion.dni(dni));
    }

    public List<Integer> intervalos() {
        return repositorio.intervalos();
    }

    public void guardarIntervalos(List<Integer> minutos) {
        if (minutos == null || minutos.size() != 5 || minutos.stream().anyMatch(n -> n == null || n < 0 || n > 1440)) {
            throw new OperacionInvalidaException("Indica entre 0 y 1440 minutos para cada nivel de triaje.");
        }
        repositorio.guardarIntervalos(List.copyOf(minutos));
        eventos.publicar(EventosTriaje.Tipo.INTERVALOS_ACTUALIZADOS, null);
    }

    public Monitoreo monitoreo() {
        var ahora = ahora();
        var pendientes = repositorio.pendientes();
        int[] niveles = new int[5];
        double espera = 0;
        for (var episodio : pendientes) {
            niveles[episodio.triaje() - 1]++;
            espera += Math.max(0, Duration.between(episodio.llegada(), ahora).toSeconds()) / 60.0;
        }
        var desde = ahora.toLocalDate().atStartOfDay();
        var conteo = repositorio.conteo(desde, desde.plusDays(1));
        return new Monitoreo(pendientes.size(), conteo.enAtencion(), conteo.atendidosHoy(),
                pendientes.isEmpty() ? 0 : espera / pendientes.size(), Arrays.stream(niveles).boxed().toList(),
                conteo.puestos() - conteo.enAtencion(), conteo.puestos());
    }

    public List<PacienteTriaje> pendientes() {
        return pendientes(ahora());
    }

    public List<PacienteTriaje> pendientes(LocalDateTime referencia) {
        return colaPorInstante.apply(referencia).ordenar(repositorio.pendientes());
    }

    /** Posición de la visita pendiente en la misma cola que se muestra en pantalla. */
    public int posicionPendiente(String dni) {
        String documento = Validacion.dni(dni);
        int posicion = 1;
        for (PacienteTriaje visita : pendientes()) {
            if (visita.paciente().getDni().equals(documento)) return posicion;
            posicion++;
        }
        return 0;
    }

    public SituacionPaciente situacion(String dni) {
        int posicion = posicionPendiente(dni);
        return new SituacionPaciente(posicion, posicion == 0 && repositorio.enAtencion(Validacion.dni(dni)));
    }

    public PacienteTriaje seleccionarSiguiente(long id) {
        List<PacienteTriaje> pendientes = pendientes();
        if (pendientes.isEmpty() || pendientes.getFirst().id() != id) {
            throw new OperacionInvalidaException("La cola cambió. Selecciona el episodio que ahora figura primero.");
        }
        return pendientes.getFirst();
    }
}
