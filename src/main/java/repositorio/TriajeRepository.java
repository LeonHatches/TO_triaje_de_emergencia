package repositorio;

import java.time.LocalDateTime;
import java.util.List;
import objetos.Motivo;
import objetos.Paciente;
import objetos.PacienteTriaje;

public interface TriajeRepository {
    List<Motivo> motivos();
    List<PacienteTriaje> pendientes();

    /** Si es un paciente nuevo, guarda sus datos y el episodio en una sola operación. */
    void ingresar(Paciente paciente, boolean nuevo, Motivo motivo, LocalDateTime llegada);
}
