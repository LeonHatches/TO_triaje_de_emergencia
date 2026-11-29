package repositorio;

import java.util.Optional;
import objetos.DatosClinicos;
import objetos.Paciente;

public interface PacienteRepository {
    Optional<Paciente> buscar(String dni);
    DatosClinicos datosClinicos(String dni);
    void guardarDatosClinicos(String dni, DatosClinicos datos);
}
