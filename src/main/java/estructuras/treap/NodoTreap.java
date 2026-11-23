package estructuras.treap;

import java.util.concurrent.ThreadLocalRandom;

final class NodoTreap<T> {
    final T dato;
    final long prioridad = ThreadLocalRandom.current().nextLong();
    NodoTreap<T> izquierda;
    NodoTreap<T> derecha;

    NodoTreap(T dato) {
        this.dato = dato;
    }
}
