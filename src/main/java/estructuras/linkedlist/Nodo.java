package estructuras.linkedlist;

final class Nodo<T> {
    final T dato;
    Nodo<T> siguiente;

    Nodo(T dato) {
        this.dato = dato;
    }
}
