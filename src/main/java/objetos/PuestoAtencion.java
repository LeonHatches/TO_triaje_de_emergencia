package objetos;

import java.time.LocalDateTime;

public record PuestoAtencion(int numero, PacienteTriaje episodio, LocalDateTime inicio) {
    public boolean ocupado() {
        return episodio != null;
    }
}
