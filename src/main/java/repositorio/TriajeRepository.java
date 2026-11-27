package repositorio;

import java.time.LocalDateTime;
import java.util.List;
import objetos.Motivo;
import objetos.Paciente;
import objetos.PacienteTriaje;
import objetos.Reevaluacion;

public interface TriajeRepository {
    List<Motivo> motivos();
    List<PacienteTriaje> pendientes();

    String reevaluar(long id, int nivel, int prioridad, String razon, LocalDateTime fecha);
    List<Reevaluacion> reevaluaciones(String dni);
    List<Integer> intervalos();
    void guardarIntervalos(List<Integer> minutos);
    record Conteo(int enAtencion, int atendidosHoy, int puestos) {}

    Conteo conteo(LocalDateTime desde, LocalDateTime hasta);
    boolean enAtencion(String dni);

    /** Si es un paciente nuevo, guarda sus datos y el episodio en una sola operación. */
    void ingresar(Paciente paciente, boolean nuevo, Motivo motivo, LocalDateTime llegada);
}
