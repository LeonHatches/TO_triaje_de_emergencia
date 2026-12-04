package servicio;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.Objects;
import objetos.PacienteTriaje;

public final class PrioridadClinica implements EstrategiaOrdenAtencion {
    @Override
    public String nombre() { return "Clínica con Aging"; }

    @Override
    public Comparator<PacienteTriaje> comparador(LocalDateTime referencia) {
        return PrioridadTriaje.porUrgencia(Objects.requireNonNull(referencia));
    }

    @Override
    public String toString() { return nombre(); }
}
