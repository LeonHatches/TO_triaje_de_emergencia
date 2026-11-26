package servicio;

import excepciones.OperacionInvalidaException;
import java.util.List;
import java.util.Optional;
import objetos.Paciente;
import objetos.Registro;
import objetos.Validacion;
import repositorio.AtencionRepository;
import repositorio.PacienteRepository;

public final class ServicioPacientes {
    public record Ficha(Paciente paciente, List<Registro> historial) {
        public Ficha {
            historial = List.copyOf(historial);
        }
    }

    private final PacienteRepository pacientes;
    private final AtencionRepository atenciones;

    public ServicioPacientes(PacienteRepository pacientes, AtencionRepository atenciones) {
        this.pacientes = pacientes;
        this.atenciones = atenciones;
    }

    public Optional<Paciente> buscar(String dni) {
        return pacientes.buscar(Validacion.dni(dni));
    }

    public Optional<Ficha> buscarFicha(String dni) {
        return buscar(dni).map(paciente -> new Ficha(paciente, atenciones.historial(paciente.getDni())));
    }

    public Ficha consultarFicha(String dni) {
        return buscarFicha(dni).orElseThrow(() -> new OperacionInvalidaException("Paciente no registrado."));
    }
}
