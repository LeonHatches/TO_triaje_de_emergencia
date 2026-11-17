package estructuras.treap;

import java.util.Comparator;
import java.util.Objects;
import java.util.function.Consumer;

/** El comparador ordena las claves. La prioridad aleatoria solo balancea el árbol. */
public final class Treap<T> {
    private final Comparator<? super T> comparador;
    private NodoTreap<T> raiz;

    public Treap(Comparator<? super T> comparador) {
        this.comparador = Objects.requireNonNull(comparador);
    }

    public void insertar(T dato) {
        raiz = insertar(raiz, Objects.requireNonNull(dato));
    }

    private NodoTreap<T> insertar(NodoTreap<T> nodo, T dato) {
        if (nodo == null) {
            return new NodoTreap<>(dato);
        }
        int orden = comparador.compare(dato, nodo.dato);
        if (orden < 0) {
            nodo.izquierda = insertar(nodo.izquierda, dato);
            if (nodo.izquierda.prioridad < nodo.prioridad) {
                return rotarDerecha(nodo);
            }
        } else if (orden > 0) {
            nodo.derecha = insertar(nodo.derecha, dato);
            if (nodo.derecha.prioridad < nodo.prioridad) {
                return rotarIzquierda(nodo);
            }
        }
        return nodo;
    }

    private NodoTreap<T> rotarDerecha(NodoTreap<T> nodo) {
        NodoTreap<T> hijo = nodo.izquierda;
        nodo.izquierda = hijo.derecha;
        hijo.derecha = nodo;
        return hijo;
    }

    private NodoTreap<T> rotarIzquierda(NodoTreap<T> nodo) {
        NodoTreap<T> hijo = nodo.derecha;
        nodo.derecha = hijo.izquierda;
        hijo.izquierda = nodo;
        return hijo;
    }

    public T buscar(T clave) {
        Objects.requireNonNull(clave);
        NodoTreap<T> nodo = raiz;
        while (nodo != null) {
            int orden = comparador.compare(clave, nodo.dato);
            if (orden == 0) {
                return nodo.dato;
            }
            nodo = orden < 0 ? nodo.izquierda : nodo.derecha;
        }
        return null;
    }

    public T obtenerProximo() {
        NodoTreap<T> nodo = raiz;
        if (nodo == null) {
            return null;
        }
        while (nodo.izquierda != null) {
            nodo = nodo.izquierda;
        }
        return nodo.dato;
    }

    public void eliminar(T clave) {
        raiz = eliminar(raiz, Objects.requireNonNull(clave));
    }

    private NodoTreap<T> eliminar(NodoTreap<T> nodo, T clave) {
        if (nodo == null) {
            return null;
        }
        int orden = comparador.compare(clave, nodo.dato);
        if (orden < 0) {
            nodo.izquierda = eliminar(nodo.izquierda, clave);
        } else if (orden > 0) {
            nodo.derecha = eliminar(nodo.derecha, clave);
        } else {
            return fusionar(nodo.izquierda, nodo.derecha);
        }
        return nodo;
    }

    private NodoTreap<T> fusionar(NodoTreap<T> izquierda, NodoTreap<T> derecha) {
        if (izquierda == null) {
            return derecha;
        }
        if (derecha == null) {
            return izquierda;
        }
        if (izquierda.prioridad < derecha.prioridad) {
            izquierda.derecha = fusionar(izquierda.derecha, derecha);
            return izquierda;
        }
        derecha.izquierda = fusionar(izquierda, derecha.izquierda);
        return derecha;
    }

    public void recorrerEnOrden(Consumer<? super T> accion) {
        recorrerEnOrden(raiz, Objects.requireNonNull(accion));
    }

    private void recorrerEnOrden(NodoTreap<T> nodo, Consumer<? super T> accion) {
        if (nodo == null) {
            return;
        }
        recorrerEnOrden(nodo.izquierda, accion);
        accion.accept(nodo.dato);
        recorrerEnOrden(nodo.derecha, accion);
    }
}
