package servicio;

import excepciones.OperacionInvalidaException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import objetos.Motivo;
import objetos.Paciente;
import objetos.PacienteTriaje;
import objetos.Validacion;
import repositorio.PacienteRepository;
import repositorio.TriajeRepository;

public final class ServicioTriaje {
    private final PacienteRepository pacientes;
    private final TriajeRepository repositorio;
    private final ColaAtencion cola;
    private final EventosTriaje eventos;
    private final Clock reloj;

    public ServicioTriaje(PacienteRepository pacientes, TriajeRepository repositorio, ColaAtencion cola,
                          EventosTriaje eventos, Clock reloj) {
        this.pacientes = pacientes;
        this.repositorio = repositorio;
        this.cola = cola;
        this.eventos = eventos;
        this.reloj = reloj;
    }

    public List<Motivo> motivos() {
        return repositorio.motivos();
    }

    public void registrar(String nombre, String apellidos, String edad, String domicilio, String dni, Integer motivo) {
        int años;
        try {
            años = Integer.parseInt(Validacion.texto(edad, "Edad"));
        } catch (NumberFormatException ex) {
            throw new OperacionInvalidaException("La edad debe ser un número entero.");
        }
        ingresar(new Paciente(nombre, apellidos, años, domicilio, dni), true, motivo);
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

    public List<PacienteTriaje> pendientes() {
        return cola.ordenar(repositorio.pendientes());
    }

    public PacienteTriaje seleccionarSiguiente(long id) {
        List<PacienteTriaje> pendientes = pendientes();
        if (pendientes.isEmpty() || pendientes.getFirst().id() != id) {
            throw new OperacionInvalidaException("La cola cambió. Selecciona el episodio que ahora figura primero.");
        }
        return pendientes.getFirst();
    }
}
