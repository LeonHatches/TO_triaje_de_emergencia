package objetos;

public record SituacionPaciente(int posicion, boolean enAtencion) {
    public boolean activa() {
        return posicion > 0 || enAtencion;
    }
}
