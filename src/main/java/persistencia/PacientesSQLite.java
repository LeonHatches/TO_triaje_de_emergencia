package persistencia;

import estructuras.btree.BTree;
import java.util.Optional;
import objetos.Paciente;
import repositorio.PacienteRepository;

public final class PacientesSQLite implements PacienteRepository {
    private final BaseSQLite base;
    private final BTree<Paciente> indice = new BTree<>(5);

    public PacientesSQLite(BaseSQLite base) {
        this.base = base;
    }

    @Override
    public synchronized Optional<Paciente> buscar(String dni) {
        Paciente paciente = indice.buscarPorClave(guardado -> guardado.getDni().compareTo(dni));
        if (paciente != null) {
            return Optional.of(paciente);
        }

        // El índice contiene solo pacientes confirmados y nunca guarda búsquedas fallidas.
        Optional<Paciente> resultado = base.consultar(conexion -> {
            try (var consulta = conexion.prepareStatement("""
                    SELECT dni, nombre, apellidos, edad, domicilio FROM pacientes WHERE dni = ?
                    """)) {
                consulta.setString(1, dni);
                try (var filas = consulta.executeQuery()) {
                    return filas.next() ? Optional.of(FilasSQLite.paciente(filas)) : Optional.empty();
                }
            }
        });
        resultado.ifPresent(indice::insert);
        return resultado;
    }
}
