package repositorio;

import objetos.Paciente.Documento;
import java.util.Optional;
import java.time.LocalDate;
import objetos.DatosClinicos;
import objetos.Paciente;

public interface PacienteRepository {
    Optional<Paciente> buscar(Documento documento);
    void completarNacimiento(Documento documento, LocalDate nacimiento);
    DatosClinicos datosClinicos(Documento documento);
    void guardarDatosClinicos(Documento documento, DatosClinicos datos);
}
