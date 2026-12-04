package servicio;

import objetos.Paciente.Documento;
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

    public void registrar(String nombre, String apellidos, String nacimiento, String domicilio, Documento documento, Integer motivo) {
        ingresar(new Paciente(nombre, apellidos, Validacion.nacimiento(nacimiento, ahora().toLocalDate()), domicilio, documento), true, motivo);
    }

    public void completarNacimiento(Documento documento, String nacimiento) {
        pacientes.completarNacimiento(documento, Validacion.nacimiento(nacimiento, ahora().toLocalDate()));
        eventos.publicar(EventosTriaje.Tipo.PACIENTE_ACTUALIZADO, documento);
    }

    public void encolar(Documento documento, Integer motivo) {
        Paciente paciente = pacientes.buscar(documento).orElseThrow(() ->
                new OperacionInvalidaException("El paciente debe estar registrado para ingresar a la cola."));
        ingresar(paciente, false, motivo);
    }

    private void ingresar(Paciente paciente, boolean nuevo, Integer codigo) {
        Motivo motivo = motivo(Validacion.requerido(codigo, "Selecciona un motivo de atención."));
        repositorio.ingresar(paciente, nuevo, motivo, LocalDateTime.now(reloj));
        if (nuevo) {
            eventos.publicar(EventosTriaje.Tipo.PACIENTE_REGISTRADO, paciente.getDocumento());
        }
        eventos.publicar(EventosTriaje.Tipo.EPISODIO_ENCOLADO, paciente.getDocumento());
    }

    private Motivo motivo(int codigo) {
        return motivos().stream().filter(item -> item.codigo() == codigo).findFirst()
                .orElseThrow(() -> new OperacionInvalidaException("El motivo seleccionado no existe."));
    }

    public LocalDateTime ahora() {
        return LocalDateTime.now(reloj);
    }

    public void reevaluar(long id, int codigo, String justificacion) {
        Motivo criterio = motivo(codigo);
        String razon = Validacion.texto(justificacion, "Justificación");
        reevaluar(id, criterio.triaje(), criterio.prioridad(), criterio.descripcion() + " · " + razon);
    }

    public void reevaluar(long id, int nivel, int prioridad, String razon) {
        Reevaluacion.validarClasificacion(nivel, prioridad);
        Documento documento = repositorio.reevaluar(id, nivel, prioridad, Validacion.texto(razon, "Motivo de reevaluación"), ahora());
        eventos.publicar(EventosTriaje.Tipo.EPISODIO_REEVALUADO, documento);
    }

    public List<Reevaluacion> reevaluaciones(Documento documento) {
        return repositorio.reevaluaciones(documento);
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
    public int posicionPendiente(Documento documento) {
        int posicion = 1;
        for (PacienteTriaje visita : pendientes()) {
            if (visita.paciente().getDocumento().equals(documento)) return posicion;
            posicion++;
        }
        return 0;
    }

    public SituacionPaciente situacion(Documento documento) {
        int posicion = posicionPendiente(documento);
        return new SituacionPaciente(posicion, posicion == 0 && repositorio.enAtencion(documento));
    }

    public PacienteTriaje seleccionarSiguiente(long id) {
        List<PacienteTriaje> pendientes = pendientes();
        if (pendientes.isEmpty() || pendientes.getFirst().id() != id) {
            throw new OperacionInvalidaException("La cola cambió. Selecciona el episodio que ahora figura primero.");
        }
        return pendientes.getFirst();
    }
}
