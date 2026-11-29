package persistencia;

import estructuras.btree.BTree;
import java.util.Optional;
import objetos.DatosClinicos;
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

    @Override
    public DatosClinicos datosClinicos(String dni) {
        return base.consultar(conexion -> {
            try (var consulta = conexion.prepareStatement("""
                    SELECT antecedentes, alergias, medicamentos FROM datos_clinicos WHERE dni = ?
                    """)) {
                consulta.setString(1, dni);
                try (var fila = consulta.executeQuery()) {
                    return fila.next() ? new DatosClinicos(fila.getString(1), fila.getString(2), fila.getString(3))
                            : DatosClinicos.VACIOS;
                }
            }
        });
    }

    @Override
    public void guardarDatosClinicos(String dni, DatosClinicos datos) {
        base.transaccion(conexion -> {
            try (var guardar = conexion.prepareStatement("""
                    INSERT INTO datos_clinicos(dni, antecedentes, alergias, medicamentos)
                    VALUES (?, ?, ?, ?) ON CONFLICT(dni) DO UPDATE SET antecedentes = excluded.antecedentes,
                        alergias = excluded.alergias, medicamentos = excluded.medicamentos
                    """)) {
                guardar.setString(1, dni);
                guardar.setString(2, datos.antecedentes());
                guardar.setString(3, datos.alergias());
                guardar.setString(4, datos.medicamentos());
                guardar.executeUpdate();
            }
            return null;
        });
    }
}
