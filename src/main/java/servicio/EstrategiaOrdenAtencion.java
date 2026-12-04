package servicio;

import java.time.LocalDateTime;
import java.util.Comparator;
import objetos.PacienteTriaje;

/** Política intercambiable del simulador; cada comparador conserva un instante fijo. */
public interface EstrategiaOrdenAtencion {
    String nombre();

    /** Orden total con ID como desempate, sin modificar episodios ni consultar un reloj cambiante. */
    Comparator<PacienteTriaje> comparador(LocalDateTime referencia);
}
