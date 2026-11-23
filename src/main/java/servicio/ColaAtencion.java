package servicio;

import java.util.List;
import objetos.PacienteTriaje;

public interface ColaAtencion {
    List<PacienteTriaje> ordenar(Iterable<? extends PacienteTriaje> pendientes);
}
