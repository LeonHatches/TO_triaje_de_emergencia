package estructuras.btree;

import java.util.ArrayList;

final class BNode<E> {

    final ArrayList<BNode<E>> childs;
    final ArrayList<E>        keys;
    int count;

    BNode (int orden) {

        this.keys   = new ArrayList<E>(orden);
        this.childs = new ArrayList<BNode<E>>(orden);
        this.count  = 0;

        for (int i = 0 ; i < orden ; i++) {
            this.keys.add(null);
            this.childs.add(null);
        }
    }

    boolean nodeFull (int orden) {
        return count == orden - 1;
    }

    boolean tieneDeficit(int orden) {
        return count < (orden - 1) / 2;
    }

    boolean puedeCeder(int orden) {
        return count > (orden - 1) / 2;
    }

    int posicion(java.util.function.ToIntFunction<? super E> comparar) {
        int posicion = 0;
        while (posicion < count && comparar.applyAsInt(keys.get(posicion)) < 0) {
            posicion++;
        }
        return posicion;
    }

    boolean isLeaf() {
        return childs.getFirst() == null;
    }

    @Override
    public String toString () {

        String str = "[" + this.keys.getFirst();

        for (int i = 1 ; i < this.count ; i++)
            str += " , " + this.keys.get(i);

        str += "]";
        return str;
    }
}
