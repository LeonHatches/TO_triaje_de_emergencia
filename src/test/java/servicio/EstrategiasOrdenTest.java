package servicio;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import objetos.Motivo;
import objetos.Paciente;
import objetos.PacienteTriaje;
import org.junit.jupiter.api.Test;
import static objetos.Paciente.Documento.dni;
import static org.junit.jupiter.api.Assertions.*;

class EstrategiasOrdenTest {
    private static final LocalDateTime INICIO = LocalDateTime.of(2000, 1, 1, 0, 0);

    private PacienteTriaje episodio(long id, int nivel, int prioridad, int minuto) {
        var paciente = new Paciente("Paciente", "Ficticio", LocalDate.of(1970, 1, 1), "Laboratorio",
                dni("%08d".formatted(id)));
        var motivo = new Motivo(nivel * 100 + prioridad, "Motivo ficticio", nivel, prioridad);
        return new PacienteTriaje(id, paciente, motivo, nivel, prioridad, INICIO.plusMinutes(minuto),
                PacienteTriaje.Estado.EN_ESPERA);
    }

    @Test
    void intercambiaElOrdenDelTreapSinModificarLosEpisodios() {
        var primero = episodio(1, 4, 1, 0);
        var urgente = episodio(2, 2, 1, 1);
        var originales = List.of(primero, urgente);
        var referencia = INICIO.plusMinutes(5);

        var clinica = new ColaAtencionTreap(new PrioridadClinica().comparador(referencia)).ordenar(originales);
        var fifo = new ColaAtencionTreap(new FifoExperimental().comparador(referencia)).ordenar(originales);

        assertEquals(List.of(urgente, primero), clinica);
        assertEquals(List.of(primero, urgente), fifo);
        assertSame(primero, fifo.getFirst());
        assertSame(urgente, clinica.getFirst());
        assertEquals(List.of(primero, urgente), originales);
        assertEquals(PacienteTriaje.Estado.EN_ESPERA, primero.estado());
        assertEquals(4, primero.triaje());
        assertEquals(1, primero.prioridad());
    }

    @Test
    void ambasEstrategiasDesempatanPorFechaCompletaEIdSinPerderClaves() {
        var idMayor = episodio(9, 3, 1, 1);
        var idMenor = episodio(1, 3, 1, 1);
        var anterior = episodio(12, 3, 1, 0);
        for (var estrategia : List.of(new PrioridadClinica(), new FifoExperimental())) {
            var comparador = estrategia.comparador(INICIO.plusMinutes(2));
            var orden = new ColaAtencionTreap(comparador).ordenar(List.of(idMayor, idMenor, anterior));
            assertEquals(List.of(anterior, idMenor, idMayor), orden);
            assertTrue(comparador.compare(idMenor, idMayor) < 0);
            assertTrue(comparador.compare(idMayor, idMenor) > 0);
            assertEquals(0, comparador.compare(idMenor, idMenor));
        }
    }

    @Test
    void laEstrategiaClinicaConservaAgingYUnaReferenciaEstable() {
        var antiguo = episodio(1, 3, 3, 0);
        var reciente = episodio(2, 3, 1, 1);
        var clinica = new PrioridadClinica();
        var antes = clinica.comparador(INICIO.plusMinutes(20).minusNanos(1));
        var despues = clinica.comparador(INICIO.plusMinutes(40));

        assertTrue(antes.compare(antiguo, reciente) > 0);
        assertEquals(3, PrioridadTriaje.prioridadEfectiva(antiguo, INICIO.plusMinutes(20).minusNanos(1)));
        assertEquals(2, PrioridadTriaje.prioridadEfectiva(antiguo, INICIO.plusMinutes(20)));
        assertEquals(2, PrioridadTriaje.prioridadEfectiva(antiguo, INICIO.plusMinutes(40).minusNanos(1)));
        assertTrue(despues.compare(antiguo, reciente) < 0);
        assertTrue(antes.compare(antiguo, reciente) > 0);
        assertEquals(1, PrioridadTriaje.prioridadEfectiva(antiguo, INICIO.plusDays(1)));
        assertTrue(despues.compare(episodio(3, 2, 5, 40), antiguo) < 0);
        assertEquals(3, antiguo.triaje());
        assertEquals(3, antiguo.prioridad());
        assertEquals(INICIO, antiguo.llegada());
    }
}
