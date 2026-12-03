package repositorio;

import objetos.Paciente.Documento;
import java.time.LocalDateTime;
import java.util.List;
import objetos.Motivo;
import objetos.Paciente;
import objetos.PacienteTriaje;
import objetos.Reevaluacion;

public interface TriajeRepository {
    List<Motivo> motivos();
    List<PacienteTriaje> pendientes();

    Documento reevaluar(long id, int nivel, int prioridad, String razon, LocalDateTime fecha);
    List<Reevaluacion> reevaluaciones(Documento documento);
    List<Integer> intervalos();
    void guardarIntervalos(List<Integer> minutos);
    record Conteo(int enAtencion, int atendidosHoy, int puestos) {}

    Conteo conteo(LocalDateTime desde, LocalDateTime hasta);
    boolean enAtencion(Documento documento);

    /** Si es un paciente nuevo, guarda sus datos y el episodio en una sola operación. */
    void ingresar(Paciente paciente, boolean nuevo, Motivo motivo, LocalDateTime llegada);
}
