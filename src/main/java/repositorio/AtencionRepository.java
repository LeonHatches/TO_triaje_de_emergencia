package repositorio;

import java.time.LocalDateTime;
import java.util.List;
import objetos.PuestoAtencion;
import objetos.Registro;

public interface AtencionRepository {
    List<Registro> historial(String dni);
    List<PuestoAtencion> puestos();
    void configurarPuestos(int cantidad);

    /** Asigna solo si el episodio esperado sigue primero y el puesto está disponible. */
    PuestoAtencion asignar(int puesto, long idEsperado, LocalDateTime inicio);

    /** Guarda el registro, cierra la asignación concreta y deja el puesto disponible. */
    void finalizar(int puesto, Registro registro);
}
