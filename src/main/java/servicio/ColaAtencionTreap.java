package servicio;

import estructuras.treap.Treap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import objetos.PacienteTriaje;

public final class ColaAtencionTreap implements ColaAtencion {
    private final Comparator<PacienteTriaje> criterio;

    public ColaAtencionTreap(Comparator<? super PacienteTriaje> criterio) {
        Objects.requireNonNull(criterio);
        Comparator<PacienteTriaje> orden = criterio::compare;
        this.criterio = orden.thenComparingLong(PacienteTriaje::id);
    }

    @Override
    public List<PacienteTriaje> ordenar(Iterable<? extends PacienteTriaje> pendientes) {
        var cola = new Treap<PacienteTriaje>(criterio);
        pendientes.forEach(cola::insertar);
        var resultado = new ArrayList<PacienteTriaje>();
        cola.recorrerEnOrden(resultado::add);
        return List.copyOf(resultado);
    }
}
