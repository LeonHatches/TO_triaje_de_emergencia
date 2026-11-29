package servicio;

import excepciones.OperacionInvalidaException;
import java.util.List;
import java.util.Optional;
import objetos.DatosClinicos;
import objetos.Paciente;
import objetos.Reevaluacion;
import objetos.Registro;
import objetos.Validacion;
import repositorio.AtencionRepository;
import repositorio.PacienteRepository;
import repositorio.TriajeRepository;

public final class ServicioPacientes {
    public record Ficha(Paciente paciente, DatosClinicos datos, List<Registro> historial, List<Reevaluacion> reevaluaciones) {
        public Ficha {
            historial = List.copyOf(historial);
            reevaluaciones = List.copyOf(reevaluaciones);
        }
    }

    private final PacienteRepository pacientes;
    private final AtencionRepository atenciones;
    private final TriajeRepository triaje;

    public ServicioPacientes(PacienteRepository pacientes, AtencionRepository atenciones, TriajeRepository triaje) {
        this.pacientes = pacientes;
        this.atenciones = atenciones;
        this.triaje = triaje;
    }

    public Optional<Paciente> buscar(String dni) {
        return pacientes.buscar(Validacion.dni(dni));
    }

    public Optional<Ficha> buscarFicha(String dni) {
        return buscar(dni).map(paciente -> {
            String documento = paciente.getDni();
            return new Ficha(paciente, pacientes.datosClinicos(documento), atenciones.historial(documento),
                    triaje.reevaluaciones(documento));
        });
    }

    public void guardarDatosClinicos(String dni, DatosClinicos datos) {
        var paciente = buscar(dni).orElseThrow(() -> new OperacionInvalidaException("Paciente no registrado."));
        pacientes.guardarDatosClinicos(paciente.getDni(), Validacion.requerido(datos, "Indica los datos clínicos."));
    }

    public Ficha consultarFicha(String dni) {
        return buscarFicha(dni).orElseThrow(() -> new OperacionInvalidaException("Paciente no registrado."));
    }
}
