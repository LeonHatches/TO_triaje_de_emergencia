package persistencia;

import estructuras.linkedlist.LinkedList;
import excepciones.OperacionInvalidaException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import objetos.Registro;
import repositorio.AtencionRepository;

public final class AtencionesSQLite implements AtencionRepository {
    private final BaseSQLite base;

    public AtencionesSQLite(BaseSQLite base) {
        this.base = base;
    }

    @Override
    public List<Registro> historial(String dni) {
        return base.consultar(conexion -> {
            var historial = new LinkedList<Registro>();
            try (var consulta = conexion.prepareStatement("SELECT " + FilasSQLite.COLUMNAS_EPISODIO
                    + ", a.inicio, a.fin, a.enfermedad, a.receta " + FilasSQLite.TABLAS_EPISODIO + """
                    JOIN atenciones a ON a.episodio_id = e.id
                    WHERE e.dni = ? ORDER BY a.fin DESC, e.id DESC
                    """)) {
                consulta.setString(1, dni);
                try (var filas = consulta.executeQuery()) {
                    while (filas.next()) {
                        historial.agregarAlFinal(new Registro(FilasSQLite.episodio(filas),
                                LocalDateTime.parse(filas.getString("inicio"), FilasSQLite.FECHA),
                                LocalDateTime.parse(filas.getString("fin"), FilasSQLite.FECHA),
                                filas.getString("enfermedad"), filas.getString("receta")));
                    }
                }
            }
            var resultado = new ArrayList<Registro>(historial.getSize());
            historial.forEach(resultado::add);
            return List.copyOf(resultado);
        });
    }

    @Override
    public void finalizar(Registro registro) {
        base.transaccion(conexion -> {
            try (var episodio = conexion.prepareStatement("""
                    UPDATE episodios SET estado = 'ATENDIDO'
                    WHERE id = ? AND dni = ? AND estado = 'EN_ESPERA' AND llegada <= ?
                    """);
                 var atencion = conexion.prepareStatement("""
                    INSERT INTO atenciones(episodio_id, inicio, fin, enfermedad, receta) VALUES (?, ?, ?, ?, ?)
                    """)) {
                String inicio = registro.inicio().format(FilasSQLite.FECHA);
                episodio.setLong(1, registro.episodio().id());
                episodio.setString(2, registro.episodio().paciente().getDni());
                episodio.setString(3, inicio);
                if (episodio.executeUpdate() != 1) {
                    throw new OperacionInvalidaException("El episodio ya no está pendiente de atención o su fecha de inicio es inválida.");
                }

                atencion.setLong(1, registro.episodio().id());
                atencion.setString(2, inicio);
                atencion.setString(3, registro.fin().format(FilasSQLite.FECHA));
                atencion.setString(4, registro.enfermedad());
                atencion.setString(5, registro.receta());
                atencion.executeUpdate();
            }
            return null;
        });
    }
}
