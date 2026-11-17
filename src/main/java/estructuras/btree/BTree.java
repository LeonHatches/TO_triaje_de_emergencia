package estructuras.btree;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;

public final class BTree<E extends Comparable<? super E>> {

    private BNode<E> root;
    private final int orden;
    private boolean  up;
    private BNode<E> nDes;

    public BTree (int orden) {
        if (orden < 3) {
            throw new IllegalArgumentException("El orden del B-Tree debe ser al menos 3.");
        }
        this.orden = orden;
        this.root  = null;
    }

    public boolean isEmpty () {
        return this.root == null;
    }

    public E search(E clave) {
        Objects.requireNonNull(clave);
        return buscarPorClave(elemento -> elemento.compareTo(clave));
    }

    /** La función compara cada elemento con la clave buscada siguiendo el orden natural del árbol. */
    public E buscarPorClave(ToIntFunction<? super E> comparar) {
        Objects.requireNonNull(comparar);
        BNode<E> nodo = root;
        while (nodo != null) {
            int posicion = nodo.posicion(comparar);
            if (posicion < nodo.count && comparar.applyAsInt(nodo.keys.get(posicion)) == 0) {
                return nodo.keys.get(posicion);
            }
            nodo = nodo.childs.get(posicion);
        }
        return null;
    }

    public void recorrerEnOrden(Consumer<? super E> accion) {
        recorrerEnOrden(root, Objects.requireNonNull(accion));
    }

    private void recorrerEnOrden(BNode<E> nodo, Consumer<? super E> accion) {
        if (nodo == null) {
            return;
        }
        for (int i = 0; i < nodo.count; i++) {
            recorrerEnOrden(nodo.childs.get(i), accion);
            accion.accept(nodo.keys.get(i));
        }
        recorrerEnOrden(nodo.childs.get(nodo.count), accion);
    }

    public void insert (E cl) {
        Objects.requireNonNull(cl);
        this.up = false;
        BNode<E> pnew;
        E mediana = push(this.root, cl);

        if (this.up) {
            pnew = new BNode<>(this.orden);
            pnew.count = 1;
            pnew.keys.set(0, mediana);
            pnew.childs.set(0, this.root);
            pnew.childs.set(1, this.nDes);
            this.root = pnew;
        }
    }

    private E push (BNode<E> current, E cl) {
        E mediana;

        if (current == null) {
            this.up   = true;
            this.nDes = null;
            return cl;

        } else {

            int pos = current.posicion(elemento -> elemento.compareTo(cl));
            if (pos < current.count && current.keys.get(pos).compareTo(cl) == 0) {
                return null;
            }
            mediana = push(current.childs.get(pos), cl);

            if (this.up) {

                if (current.nodeFull(this.orden)) {
                    mediana = divideNode(current, mediana, pos);

                } else {
                    putNode(current, mediana, this.nDes, pos);
                    Objects.requireNonNull(cl);
        this.up = false;
                }
            }
            return mediana;
        }
    }

    private void putNode (BNode<E> current, E cl, BNode<E> rd, int k) {

        int i;
        for(i = current.count - 1 ; i >= k ; i--) {
            current.keys.set(i + 1, current.keys.get(i));
            current.childs.set(i + 2, current.childs.get(i + 1));
        }

        current.keys.set(k, cl);
        current.childs.set(k + 1, rd);
        current.count++;
    }

    private E divideNode (BNode<E> current, E cl, int k) {
        BNode<E> rd = this.nDes;
        int i, posMdna;
        posMdna = (k <= this.orden / 2) ? this.orden / 2 : this.orden / 2 + 1;

        this.nDes = new BNode<>(this.orden);
        for (i = posMdna ; i < this.orden - 1 ; i++) {
            this.nDes.keys.set(i - posMdna, current.keys.get(i));
            this.nDes.childs.set(i - posMdna + 1, current.childs.get(i + 1));
        }

        this.nDes.count = (this.orden - 1) - posMdna;
        current.count   = posMdna;

        if (k <= this.orden / 2)
            putNode(current, cl, rd, k);
        else
            putNode(this.nDes, cl, rd, k - posMdna);

        E median = current.keys.get(current.count - 1);
        this.nDes.childs.set(0, current.childs.get(current.count));
        current.count--;
        for (int fueraDelNodo = current.count; fueraDelNodo < orden; fueraDelNodo++) {
            current.keys.set(fueraDelNodo, null);
            if (fueraDelNodo > current.count) {
                current.childs.set(fueraDelNodo, null);
            }
        }
        return median;
    }

    @Override
    public String toString () {
        if (isEmpty())
            return "El arbol esta vacio...";

        return writeTree(this.root, 1);
    }


    private String writeTree (BNode<E> node, int level) {
        if (node == null)
            return "";

        String str = "";
        String tab = "";

        for (int i = 1 ; i < level ; i++) {
            tab += "\t";
        }
        str += tab + "└──" + node + "\n";

        for (int i = 0 ; i <= node.count ; i++) {
            str += writeTree(node.childs.get(i), level + 1);
        }
        return str;
    }

    public void remove (E clave) {
        Objects.requireNonNull(clave);

        remove(this.root, clave);
        if (this.root != null && this.root.count == 0) {
            this.root = this.root.childs.get(0);
        }
    }

    private void remove (BNode<E> current, E clave) {
        if (current == null)
            return;

        int pos = current.posicion(elemento -> elemento.compareTo(clave));

        if (pos < current.count && current.keys.get(pos).compareTo(clave) == 0) {

            if (current.isLeaf()) {
                removeLeaf(current, pos);

            } else {

                BNode<E> nodoAntecesor = current.childs.get(pos);

                E antecesor = getAntecesor(nodoAntecesor);
                current.keys.set(pos, antecesor);
                remove(nodoAntecesor, antecesor);

                if (nodoAntecesor.tieneDeficit(orden))
                    rebalance(current, pos);
            }

        } else if (!current.isLeaf()) {
            BNode<E> hijo = current.childs.get(pos);
            remove(hijo, clave);

            if (hijo.tieneDeficit(orden))
                rebalance(current, pos);
        }
    }

    private void removeLeaf (BNode<E> current, int pos) {

        for (int i = pos ; i < current.count - 1 ; i++)
            current.keys.set(i, current.keys.get(i + 1));

        current.keys.set(current.count - 1, null);
        current.count--;
    }

    private E getAntecesor (BNode<E> current) {

        while(!current.isLeaf())
            current = current.childs.get(current.count);

        return current.keys.get(current.count - 1);
    }

    private void rebalance (BNode<E> padre, int pos) {

        BNode<E> hijo       = padre.childs.get(pos);
        BNode<E> hermanoIzq = pos > 0 ? padre.childs.get(pos - 1) : null;
        BNode<E> hermanoDer = pos < padre.count ?  padre.childs.get(pos + 1) : null;

        if (hermanoIzq != null && hermanoIzq.puedeCeder(orden))
            rotacionADerecha(padre, pos, hijo, hermanoIzq);

        else if (hermanoDer != null && hermanoDer.puedeCeder(orden))
            rotacionAIzquierda(padre, pos, hijo, hermanoDer);

        else if (hermanoIzq != null)
            fusion(padre, pos - 1, hermanoIzq, hijo);

        else if (hermanoDer != null)
            fusion(padre, pos, hijo, hermanoDer);
    }

    private void rotacionADerecha (BNode<E> padre, int pos, BNode<E> hijo, BNode<E> hermanoIzq) {

        for (int i = hijo.count ; i > 0 ; i--) {
            hijo.keys.set(i, hijo.keys.get(i - 1));
            hijo.childs.set(i + 1, hijo.childs.get(i));
        }

        hijo.childs.set(1, hijo.childs.get(0));
        hijo.keys.set(0, padre.keys.get(pos - 1));
        hijo.childs.set(0, hermanoIzq.childs.get(hermanoIzq.count));
        hijo.count++;

        padre.keys.set(pos - 1, hermanoIzq.keys.get(hermanoIzq.count - 1));
        hermanoIzq.keys.set(hermanoIzq.count - 1, null);
        hermanoIzq.childs.set(hermanoIzq.count, null);
        hermanoIzq.count--;
    }

    private void rotacionAIzquierda (BNode<E> padre, int pos, BNode<E> hijo, BNode<E> hermanoDer) {

        hijo.keys.set(hijo.count, padre.keys.get(pos));
        hijo.childs.set(hijo.count + 1, hermanoDer.childs.get(0));
        hijo.count++;

        padre.keys.set(pos, hermanoDer.keys.get(0));

        for (int i = 0 ; i < hermanoDer.count - 1 ; i++) {
            hermanoDer.keys.set(i, hermanoDer.keys.get(i + 1));
            hermanoDer.childs.set(i, hermanoDer.childs.get(i + 1));
        }

        hermanoDer.childs.set(hermanoDer.count - 1, hermanoDer.childs.get(hermanoDer.count));
        hermanoDer.keys.set(hermanoDer.count - 1, null);
        hermanoDer.childs.set(hermanoDer.count, null);
        hermanoDer.count--;
    }

    private void fusion (BNode<E> padre, int pos, BNode<E> hermanoIzq, BNode<E> hermanoDer) {

        hermanoIzq.keys.set(hermanoIzq.count, padre.keys.get(pos));
        hermanoIzq.count++;

        for (int i = 0 ; i < hermanoDer.count ; i++) {
            hermanoIzq.keys.set(hermanoIzq.count, hermanoDer.keys.get(i));
            hermanoIzq.childs.set(hermanoIzq.count, hermanoDer.childs.get(i));
            hermanoIzq.count++;
        }
        hermanoIzq.childs.set(hermanoIzq.count, hermanoDer.childs.get(hermanoDer.count));

        for (int i = pos ; i < padre.count - 1 ; i++) {
            padre.keys.set(i, padre.keys.get(i + 1));
            padre.childs.set(i + 1, padre.childs.get(i + 2));
        }

        padre.keys.set(padre.count - 1, null);
        padre.childs.set(padre.count, null);
        padre.count--;
    }
}
