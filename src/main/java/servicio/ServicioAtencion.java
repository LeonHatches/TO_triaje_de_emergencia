package servicio;

import excepciones.OperacionInvalidaException;
import java.time.Clock;
import java.time.LocalDateTime;
import objetos.PacienteTriaje;
import objetos.Registro;
import objetos.Validacion;
import repositorio.AtencionRepository;

public final class ServicioAtencion {
    public record Consulta(PacienteTriaje episodio, LocalDateTime inicio) {
        public Consulta {
            Validacion.requerido(episodio, "Selecciona un episodio para atender.");
            Validacion.requerido(inicio, "La atención requiere una fecha de inicio.");
            if (episodio.estado() != PacienteTriaje.Estado.EN_ESPERA || inicio.isBefore(episodio.llegada())) {
                throw new OperacionInvalidaException("El episodio no está pendiente o aún no ha ingresado.");
            }
        }
    }

    private final AtencionRepository atenciones;
    private final EventosTriaje eventos;
    private final Clock reloj;

    public ServicioAtencion(AtencionRepository atenciones, EventosTriaje eventos, Clock reloj) {
        this.atenciones = atenciones;
        this.eventos = eventos;
        this.reloj = reloj;
    }

    public Consulta abrir(PacienteTriaje episodio) {
        return new Consulta(episodio, LocalDateTime.now(reloj));
    }

    public void finalizar(Consulta consulta, String enfermedad, String receta) {
        Validacion.requerido(consulta, "Abre una atención antes de guardarla.");
        atenciones.finalizar(new Registro(consulta.episodio(), consulta.inicio(), LocalDateTime.now(reloj),
                enfermedad, receta));
        eventos.publicar(EventosTriaje.Tipo.ATENCION_FINALIZADA, consulta.episodio().paciente().getDni());
    }
}
