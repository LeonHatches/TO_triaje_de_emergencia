package servicio;

import objetos.Paciente.Documento;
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

    public Optional<Paciente> buscar(Documento documento) {
        return pacientes.buscar(Validacion.requerido(documento, "Indica el documento del paciente."));
    }

    public Optional<Ficha> buscarFicha(Documento documento) {
        return buscar(documento).map(paciente -> {
            return new Ficha(paciente, pacientes.datosClinicos(documento), atenciones.historial(documento),
                    triaje.reevaluaciones(documento));
        });
    }

    public void guardarDatosClinicos(Documento documento, DatosClinicos datos) {
        var paciente = buscar(documento).orElseThrow(() -> new OperacionInvalidaException("Paciente no registrado."));
        pacientes.guardarDatosClinicos(paciente.getDocumento(), Validacion.requerido(datos, "Indica los datos clínicos."));
    }

    public Ficha consultarFicha(Documento documento) {
        return buscarFicha(documento).orElseThrow(() -> new OperacionInvalidaException("Paciente no registrado."));
    }
}
