package repositorio;

import java.util.List;
import objetos.Registro;

public interface AtencionRepository {
    List<Registro> historial(String dni);

    /** Guarda el registro y cierra el episodio pendiente de forma atómica. */
    void finalizar(Registro registro);
}
