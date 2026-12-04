package servicio;

import excepciones.OperacionInvalidaException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import objetos.Diagnostico;
import objetos.PuestoAtencion;
import objetos.Registro;
import objetos.Validacion;
import repositorio.AtencionRepository;

public final class ServicioAtencion {
    public static final int MAX_PUESTOS = 20;

    private final AtencionRepository atenciones;
    private final EventosTriaje eventos;
    private final Clock reloj;

    public ServicioAtencion(AtencionRepository atenciones, EventosTriaje eventos, Clock reloj) {
        this.atenciones = atenciones;
        this.eventos = eventos;
        this.reloj = reloj;
    }

    public List<PuestoAtencion> puestos() {
        return atenciones.puestos();
    }

    public void configurarPuestos(int cantidad) {
        if (cantidad < 1 || cantidad > MAX_PUESTOS) {
            throw new OperacionInvalidaException("Configura entre 1 y " + MAX_PUESTOS + " puestos.");
        }
        atenciones.configurarPuestos(cantidad);
        eventos.publicar(EventosTriaje.Tipo.PUESTOS_ACTUALIZADOS, null);
    }

    public PuestoAtencion asignar(int puesto, long idEsperado) {
        var asignacion = atenciones.asignar(puesto, idEsperado, reloj, PrioridadTriaje::porUrgencia);
        eventos.publicar(EventosTriaje.Tipo.ATENCION_ASIGNADA, asignacion.episodio().paciente().getDocumento());
        return asignacion;
    }

    public PuestoAtencion reanudar(int puesto, long idEsperado) {
        return puestos().stream().filter(p -> p.numero() == puesto && p.ocupado() && p.episodio().id() == idEsperado)
                .findFirst().orElseThrow(() -> new OperacionInvalidaException("La asignación del puesto cambió."));
    }

    public void finalizar(PuestoAtencion asignacion, String enfermedad, String receta) {
        finalizar(asignacion, List.of(new Diagnostico(enfermedad)), receta);
    }

    public void finalizar(PuestoAtencion asignacion, List<Diagnostico> diagnosticos, String receta) {
        if (!Validacion.requerido(asignacion, "Abre una atención antes de guardarla.").ocupado()) {
            throw new OperacionInvalidaException("Selecciona un puesto con una atención activa.");
        }
        atenciones.finalizar(asignacion.numero(), new Registro(asignacion.episodio(), asignacion.inicio(),
                LocalDateTime.now(reloj), diagnosticos, receta));
        eventos.publicar(EventosTriaje.Tipo.ATENCION_FINALIZADA, asignacion.episodio().paciente().getDocumento());
    }
}
