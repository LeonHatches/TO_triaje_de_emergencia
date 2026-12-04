package servicio;

import excepciones.OperacionInvalidaException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import servicio.ServicioSimulacion.Configuracion;
import servicio.ServicioSimulacion.Configuracion.Builder;
import servicio.ServicioSimulacion.Escenario;
import servicio.ServicioSimulacion.ModoComparacion;
import static org.junit.jupiter.api.Assertions.*;

class ConfiguracionSimulacionTest {
    private Builder completoExcepto(String omitido) {
        var campos = new LinkedHashMap<String, Consumer<Builder>>();
        campos.put("pacientes", b -> b.pacientes(30));
        campos.put("puestosA", b -> b.puestosA(2));
        campos.put("puestosB", b -> b.puestosB(4));
        campos.put("intervalo", b -> b.intervalo(3));
        campos.put("duracionMinima", b -> b.duracionMinima(5));
        campos.put("duracionMaxima", b -> b.duracionMaxima(9));
        campos.put("horizonte", b -> b.horizonte(120));
        campos.put("semilla", b -> b.semilla(0));
        campos.put("escenario", b -> b.escenario(Escenario.HABITUAL));
        campos.put("modo", b -> b.modo(ModoComparacion.CAPACIDAD));
        campos.put("estrategia", b -> b.estrategia(new PrioridadClinica()));
        var builder = Configuracion.builder();
        campos.forEach((nombre, configurar) -> {
            if (!nombre.equals(omitido)) configurar.accept(builder);
        });
        return builder;
    }

    @Test
    void construyeParametrosNombradosYConservaElConstructorAnterior() {
        var configuracion = completoExcepto("").build();
        assertEquals(30, configuracion.pacientes());
        assertEquals(2, configuracion.puestosA());
        assertEquals(4, configuracion.puestosB());
        assertEquals(3, configuracion.intervalo());
        assertEquals(5, configuracion.duracionMinima());
        assertEquals(9, configuracion.duracionMaxima());
        assertEquals(120, configuracion.horizonte());
        assertEquals(0, configuracion.semilla());
        assertEquals(Escenario.HABITUAL, configuracion.escenario());
        assertEquals(ModoComparacion.CAPACIDAD, configuracion.modo());
        assertInstanceOf(PrioridadClinica.class, configuracion.estrategia());

        var motor = new ServicioSimulacion(objetos.BancoMotivos.iniciales());
        assertEquals(motor.comparar(new Configuracion(30, 2, 4, 3, 5, 9, 120, 0, Escenario.HABITUAL)),
                motor.comparar(configuracion));
    }

    @Test
    void construyeComparacionDeEstrategiasConPuestosComunes() {
        var configuracion = completoExcepto("estrategia").modo(ModoComparacion.ESTRATEGIAS).puestosComunes(3).build();
        assertEquals(3, configuracion.puestosA());
        assertEquals(3, configuracion.puestosB());
        assertNull(configuracion.estrategia());
    }

    @ParameterizedTest
    @ValueSource(strings = {"pacientes", "puestosA", "puestosB", "intervalo", "duracionMinima", "duracionMaxima",
            "horizonte", "semilla", "escenario", "modo", "estrategia"})
    void rechazaCadaParametroObligatorioAusente(String omitido) {
        assertThrows(OperacionInvalidaException.class, () -> completoExcepto(omitido).build());
    }

    @Test
    void elRecordMantieneLasValidacionesDeRangosYDeLlegadas() {
        List<Consumer<Builder>> invalidos = List.of(b -> b.pacientes(0), b -> b.pacientes(5001),
                b -> b.puestosA(0), b -> b.puestosB(21), b -> b.intervalo(0), b -> b.intervalo(1441),
                b -> b.duracionMinima(0), b -> b.duracionMaxima(1441), b -> b.duracionMinima(10),
                b -> b.horizonte(0), b -> b.horizonte(10081), b -> b.horizonte(86));
        for (var configurar : invalidos) {
            var builder = completoExcepto("");
            configurar.accept(builder);
            assertThrows(OperacionInvalidaException.class, builder::build);
        }
        assertThrows(OperacionInvalidaException.class,
                () -> new Configuracion(0, 2, 4, 3, 5, 9, 120, 0, Escenario.HABITUAL));
    }

    @Test
    void rechazaMezclarPoliticasYCapacidadesEnElModoDeEstrategias() {
        assertThrows(OperacionInvalidaException.class,
                () -> completoExcepto("estrategia").modo(ModoComparacion.ESTRATEGIAS).build());
        assertThrows(OperacionInvalidaException.class,
                () -> completoExcepto("").modo(ModoComparacion.ESTRATEGIAS).puestosComunes(2).build());
        assertThrows(OperacionInvalidaException.class,
                () -> new Configuracion(30, 2, 3, 3, 5, 9, 120, 0, Escenario.HABITUAL,
                        ModoComparacion.ESTRATEGIAS, null));
    }
}
