package repositorio;

import java.util.Optional;
import objetos.Paciente;

public interface PacienteRepository {
    Optional<Paciente> buscar(String dni);
}
