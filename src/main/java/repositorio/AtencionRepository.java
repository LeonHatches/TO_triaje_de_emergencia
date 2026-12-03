package repositorio;

import objetos.Paciente.Documento;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import objetos.PacienteTriaje;
import objetos.PuestoAtencion;
import objetos.Registro;

public interface AtencionRepository {
    List<Registro> historial(Documento documento);
    List<PuestoAtencion> puestos();
    void configurarPuestos(int cantidad);

    /** Asigna solo si el episodio esperado sigue primero y el puesto está disponible. */
    PuestoAtencion asignar(int puesto, long idEsperado, Clock reloj,
                         Function<LocalDateTime, Comparator<PacienteTriaje>> ordenPorInstante);

    /** Guarda el registro, cierra la asignación concreta y deja el puesto disponible. */
    void finalizar(int puesto, Registro registro);
}
